package com.paypal.android.paypalpayments

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.core.net.toUri
import com.paypal.android.corepayments.CoreConfig
import com.paypal.android.corepayments.HttpRoundTripTiming
import com.paypal.android.corepayments.PayPalSDKError
import com.paypal.android.corepayments.ReturnToAppStrategy
import com.paypal.android.corepayments.analytics.AnalyticsService
import com.paypal.android.corepayments.api.CreateShopperSessionWithAppSwitchEligibilityAPI
import com.paypal.android.corepayments.common.DeviceInspector
import com.paypal.android.corepayments.linkType
import com.paypal.android.corepayments.model.APIResult
import com.paypal.android.corepayments.model.CreateShopperSessionWithAppSwitchEligibilityParams
import com.paypal.android.corepayments.model.CreateShopperSessionWithAppSwitchEligibilityResponse
import com.paypal.android.corepayments.model.TokenType
import com.paypal.android.corepayments.usecase.GetReturnToAppStrategyResult
import com.paypal.android.corepayments.usecase.GetReturnToAppStrategyUseCase
import com.paypal.android.paypalpayments.analytics.AnalyticsEventParams
import com.paypal.android.paypalpayments.analytics.CreatePayPalSessionEvent
import com.paypal.android.paypalpayments.analytics.LatencyEndpoint
import com.paypal.android.paypalpayments.analytics.LatencyFlow
import com.paypal.android.paypalpayments.analytics.PayPalAnalytics
import com.paypal.android.paypalpayments.analytics.PayPalEvent
import com.paypal.android.paypalpayments.analytics.PresentationType
import com.paypal.android.paypalpayments.errors.PayPalError
import com.paypal.android.paypalpayments.usecase.GetEffectiveReturnUrlConfigUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Use this client to approve an order using PayPal web checkout.
 */
@Suppress(
    "LongParameterList", // Manual constructor injection, one dependency per collaborator (see adr/2)
    "LargeClass", // Handles start, vault, and shopper-session orchestration for both app-switch link types
)
class PayPalClient internal constructor(
    private val analytics: PayPalAnalytics,
    private val payPalLauncher: PayPalLauncher,
    private val sessionStore: PayPalSessionStore,
    private val deviceInspector: DeviceInspector,
    private val coreConfig: CoreConfig,
    private val createShopperSessionAPI: CreateShopperSessionWithAppSwitchEligibilityAPI,
    private val getReturnToAppStrategyUseCase: GetReturnToAppStrategyUseCase,
    private val getEffectiveReturnUrlConfigUseCase: GetEffectiveReturnUrlConfigUseCase,
    private val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob()),
) {

    private var appSwitchEnabled: Boolean = false
    private var analyticsEventParams: AnalyticsEventParams = AnalyticsEventParams()

    // Shopper Session id (v3) — set by createPayPalSession(), awaited by start() / vault()
    @VisibleForTesting
    internal var shopperSessionDeferred: Deferred<CreateShopperSessionWithAppSwitchEligibilityResponse?>? =
        null
    private var returnToAppUrlConfig: ReturnToAppUrlConfig? = null
    private var sessionTokenType: TokenType? = null

    // Resolved once per createPayPalSession so the URLs sent to the server and the launch agree.
    @Volatile
    private var resolvedReturnToApp: ResolvedReturnToApp? = null

    private data class ResolvedReturnToApp(
        val sourceUrlConfig: ReturnToAppUrlConfig,
        val strategy: ReturnToAppStrategy,
        val effectiveUrlConfig: ReturnToAppUrlConfig,
    )

    constructor(
        context: Context,
        configuration: CoreConfig
    ) : this(
        analytics = PayPalAnalytics(AnalyticsService(context.applicationContext, configuration)),
        payPalLauncher = PayPalLauncher(context),
        sessionStore = PayPalSessionStore(),
        deviceInspector = DeviceInspector(context),
        coreConfig = configuration,
        createShopperSessionAPI = CreateShopperSessionWithAppSwitchEligibilityAPI(
            configuration,
            context.applicationContext,
        ),
        getReturnToAppStrategyUseCase = GetReturnToAppStrategyUseCase(context.applicationContext),
        getEffectiveReturnUrlConfigUseCase = GetEffectiveReturnUrlConfigUseCase(),
    )

    // region Public API & Core Flow

    /**
     * Capture instance state for later restoration. This can be useful for recovery during a
     * process kill.
     */
    val instanceState: String
        get() = sessionStore.toBase64EncodedJSON()

    /**
     * Restore a feature client using instance state. @see [instanceState]
     */
    fun restore(instanceState: String) {
        sessionStore.restore(instanceState)
    }

    /**
     * Pre-warms the shopper session in the background. Must be called before [start] or [vault].
     *
     * Fire and forget — returns immediately.
     *
     * @param tokenType Whether the session is for an order (checkout), a setup token (vault), or
     * a billing agreement token. This also determines the query param name used for the token on
     * the launch uri built by [start]/[vault] (see [appendTokenQueryParam]).
     * @param userIdentity Shopper identity used to pre-identify the payer.
     * @param urlConfig Return-to-app URLs used after checkout completes or is cancelled.
     * @param userAction Controls the call-to-action label on the PayPal checkout page.
     */
    fun createPayPalSession(
        tokenType: TokenType,
        userIdentity: PayPalUserIdentity?,
        urlConfig: ReturnToAppUrlConfig,
        userAction: PayPalUserAction = PayPalUserAction.CONTINUE,
    ) {
        initAnalyticsEventParams()
        sessionTokenType = tokenType
        returnToAppUrlConfig = urlConfig
        resolvedReturnToApp = null

        // Neither returnAppUrl nor fallbackSchemeUrl is usable — fail fast instead of starting a
        // shopper-session fetch; start()/vault() re-check this to report the error.
        if (!urlConfig.isValid()) {
            shopperSessionDeferred = null
            return
        }

        shopperSessionDeferred = applicationScope.async {
            createShopperSessionWithAppSwitchEligibility(
                "ppcp_android",
                tokenType,
                urlConfig,
                userIdentity,
                userAction
            )
        }
    }

    /**
     * Initiates PayPal checkout using the session pre-warmed by [createPayPalSession].
     *
     * If the session fetch is still in progress this method awaits its completion before
     * launching checkout. If [createPayPalSession] was never called the callback receives a
     * [PayPalPresentAuthChallengeResult.Failure].
     *
     * @param activity The Activity to launch the PayPal checkout from.
     * @param orderId The id of the order to be approved.
     * @param callback Callback to receive the auth-challenge result.
     */
    @Suppress("TooGenericExceptionCaught")
    fun start(
        activity: Activity,
        orderId: String,
        callback: PayPalResultCallback,
    ) {
        val startTime = System.currentTimeMillis()
        val urlConfig = returnToAppUrlConfig
        val deferred = shopperSessionDeferred
        if (deferred == null) {
            initAnalyticsEventParams()
        }
        analyticsEventParams = analyticsEventParams.copy(
            orderIdOrSetupTokenId = orderId,
            isVault = false,
        )
        if (urlConfig != null && !urlConfig.isValid()) {
            notifyCheckoutReturnToAppUrlConfigInvalid(orderId, callback, startTime)
            return
        }
        if (deferred == null) {
            notifyCheckoutSessionNotStarted(callback, startTime)
            return
        }
        applicationScope.launch {
            try {
                val shopperSession = deferred.await()
                shopperSessionDeferred = null
                analytics.notify(PayPalEvent.STARTED, params = analyticsEventParams)

                if (shopperSession != null) {
                    val result = launchCheckout(
                        activity = activity,
                        shopperSession = shopperSession,
                        orderId = orderId,
                        startTime = startTime,
                    )
                    withContext(Dispatchers.Main) {
                        callback.onPayPalResult(result)
                    }
                } else {
                    throw PayPalError.sessionCreationFailedError
                }
            } catch (e: Exception) {
                analytics.notify(
                    event = PayPalEvent.FAILED,
                    params = analyticsEventParams,
                    errorDescription = e.message
                )
                shopperSessionDeferred = null
                withContext(Dispatchers.Main) {
                    callback.onPayPalResult(
                        PayPalPresentAuthChallengeResult.Failure(
                            e as? PayPalSDKError ?: PayPalError.unknownError
                        )
                    )
                }
            }
        }
    }

    private fun createAuthChallenge(
        launchUri: Uri,
        returnToAppStrategy: ReturnToAppStrategy,
    ): PayPalAuthChallenge {
        val authTabSupported = deviceInspector.isAuthTabSupported
        return when (returnToAppStrategy) {
            is ReturnToAppStrategy.AppLink -> {
                val appLinkUri = returnToAppStrategy.appLinkUrl.toUri()
                val redirectHost = appLinkUri.host
                if (authTabSupported && !redirectHost.isNullOrEmpty()) {
                    PayPalAuthChallenge.AuthTabWithRedirectHostAndPath(
                        launchUri,
                        redirectHost,
                        appLinkUri.path.orEmpty()
                    )
                } else {
                    PayPalAuthChallenge.ChromeCustomTab(launchUri)
                }
            }

            is ReturnToAppStrategy.CustomUrlScheme -> {
                if (authTabSupported) {
                    PayPalAuthChallenge.AuthTabWithRedirectScheme(
                        launchUri,
                        returnToAppStrategy.urlScheme
                    )
                } else {
                    PayPalAuthChallenge.ChromeCustomTab(launchUri)
                }
            }
        }
    }

    /**
     * Prepares the auth challenge for [orderId] using the session pre-warmed by [createPayPalSession],
     * so the caller can present it with [LaunchPayPal]. Return the result of the challenge with
     * [finishStart].
     */
    @Suppress("TooGenericExceptionCaught")
    suspend fun prepareAuthChallenge(orderId: String): PayPalPrepareAuthChallengeResult {
        val deferred = shopperSessionDeferred
        shopperSessionDeferred = null
        if (deferred == null) {
            initAnalyticsEventParams()
        }
        analyticsEventParams = analyticsEventParams.copy(
            orderIdOrSetupTokenId = orderId,
            isVault = false,
        )
        return if (deferred == null) {
            PayPalPrepareAuthChallengeResult.Failure(PayPalError.sessionNotCreatedError)
        } else {
            try {
                val session = deferred.await() ?: throw PayPalError.sessionCreationFailedError
                val resolved = returnToAppUrlConfig?.let { resolveReturnToApp(it) }
                    ?: throw PayPalError.returnToAppUrlConfigMissingError
                val returnToAppStrategy = resolved.strategy
                appSwitchEnabled = session.appSwitchEligible && canAttemptPayPalAppSwitch()
                val launchUri = session.getLaunchUri(orderId)
                analyticsEventParams = analyticsEventParams.copy(
                    appSwitchEnabled = appSwitchEnabled,
                    linkType = returnToAppStrategy.linkType,
                    authTabSupported = deviceInspector.isAuthTabSupported,
                    url = launchUri.toString(),
                )
                sessionStore.authState = payPalLauncher.createAuthState(
                    uri = launchUri,
                    token = orderId,
                    tokenType = TokenType.ORDER_ID,
                    returnToAppStrategy = returnToAppStrategy,
                    cancelUrl = resolved.effectiveUrlConfig.cancelAppUrl,
                )
                PayPalPrepareAuthChallengeResult.Success(
                    createAuthChallenge(launchUri, returnToAppStrategy)
                )
            } catch (e: Exception) {
                val reason = e as? PayPalSDKError ?: PayPalError.unknownError
                PayPalPrepareAuthChallengeResult.Failure(reason)
            }
        }
    }

    /**
     * Initiates PayPal vault using the session pre-warmed by [createPayPalSession].
     *
     * If the session fetch is still in progress this method awaits its completion before
     * launching the vault flow. If [createPayPalSession] was never called the callback receives a
     * [PayPalPresentAuthChallengeResult.Failure].
     *
     * @param activity The Activity to launch the PayPal vault flow from.
     * @param setupTokenId The setup token id associated with the vault approval.
     * @param callback Callback to receive the vault result.
     */
    @Suppress("TooGenericExceptionCaught")
    fun vault(
        activity: Activity,
        setupTokenId: String,
        callback: PayPalResultCallback,
    ) {
        val startTime = System.currentTimeMillis()
        val urlConfig = returnToAppUrlConfig
        val deferred = shopperSessionDeferred
        if (deferred == null) {
            initAnalyticsEventParams()
        }
        analyticsEventParams = analyticsEventParams.copy(
            orderIdOrSetupTokenId = setupTokenId,
            isVault = true,
        )
        if (urlConfig != null && !urlConfig.isValid()) {
            notifyVaultReturnToAppUrlConfigInvalid(setupTokenId, callback, startTime)
            return
        }
        if (deferred == null) {
            notifyVaultSessionNotStarted(callback, startTime)
            return
        }
        applicationScope.launch {
            try {
                val shopperSession = deferred.await()
                shopperSessionDeferred = null
                analytics.notify(PayPalEvent.STARTED, params = analyticsEventParams)

                if (shopperSession != null) {
                    val result = launchVault(
                        activity = activity,
                        shopperSession = shopperSession,
                        setupTokenId = setupTokenId,
                        startTime = startTime,
                    )
                    withContext(Dispatchers.Main) {
                        callback.onPayPalResult(result)
                    }
                } else {
                    throw PayPalError.sessionCreationFailedError
                }
            } catch (e: Exception) {
                analytics.notify(
                    event = PayPalEvent.FAILED,
                    params = analyticsEventParams,
                    errorDescription = e.message
                )
                shopperSessionDeferred = null
                withContext(Dispatchers.Main) {
                    callback.onPayPalResult(
                        PayPalPresentAuthChallengeResult.Failure(
                            e as? PayPalSDKError ?: PayPalError.unknownError
                        )
                    )
                }
            }
        }
    }

    /**
     * After a merchant app has re-entered the foreground following an auth challenge
     * (@see [PayPalClient.start]), call this method to see if a user has
     * successfully authorized a PayPal account as a payment source.
     *
     * @param [intent] An Android intent that holds the deep link put the merchant app
     * back into the foreground after an auth challenge.
     */
    fun finishStart(intent: Intent): PayPalFinishStartResult? =
        sessionStore.authState?.let { authState ->
            analyticsEventParams = analyticsEventParams.copy(url = intent.data?.toString())
            analytics.notify(PayPalEvent.HANDLE_RETURN_STARTED, params = analyticsEventParams)
            val result = payPalLauncher.completeCheckoutAuthRequest(intent, authState)
            logCheckoutResult(result)
            if (result != PayPalFinishStartResult.NoResult) {
                sessionStore.clear()
            }
            result
        }

    /**
     * Completes checkout from the result of [LaunchPayPal]'s auth challenge, or from a return link
     * wrapped as `RESULT_OK`. This decides whether the checkout succeeded, was canceled or failed:
     * - `RESULT_OK` with a return link: parsed like [finishStart] with an intent.
     * - `RESULT_OK` with a link unrelated to this checkout: [PayPalFinishStartResult.NoResult], and
     *   the checkout stays in progress.
     * - `RESULT_OK` without an intent: a failure.
     * - `RESULT_CANCELED`: the buyer dismissed the auth challenge, reported as canceled.
     * - any other code: a failure.
     *
     * @return the result, or `null` if there is no checkout session in progress.
     */
    fun finishStart(authResult: PayPalAuthResult): PayPalFinishStartResult? =
        sessionStore.authState?.let {
            when (authResult.resultCode) {
                Activity.RESULT_OK -> {
                    authResult.intent?.let { finishStart(it) }
                        ?: failAuthChallenge("Auth Tab returned without a return URL.")
                }

                Activity.RESULT_CANCELED -> dismissAuthChallenge()
                else -> failAuthChallenge(
                    "Auth Tab closed with an unexpected result (result code ${authResult.resultCode})."
                )
            }
        }

    private fun dismissAuthChallenge(): PayPalFinishStartResult {
        val result = PayPalFinishStartResult.Canceled(analyticsEventParams.orderIdOrSetupTokenId)
        // the buyer closed the auth challenge, so nothing was returned to the app: log the dismissal
        // instead of handle-return to tell it apart from a cancel on the PayPal page
        analytics.notify(PayPalEvent.AUTH_CHALLENGE_DISMISSED, params = analyticsEventParams)
        analytics.notify(PayPalEvent.CANCELED, params = analyticsEventParams)
        sessionStore.clear()
        return result
    }

    private fun failAuthChallenge(description: String): PayPalFinishStartResult {
        val error = PayPalError.authTabError(description)
        val result = PayPalFinishStartResult.Failure(error, analyticsEventParams.orderIdOrSetupTokenId)
        analytics.notify(
            event = PayPalEvent.FAILED,
            params = analyticsEventParams,
            errorDescription = error.errorDescription
        )
        sessionStore.clear()
        return result
    }

    /**
     * After a merchant app has re-entered the foreground following an auth challenge
     * (@see [PayPalClient.vault]), call this method to see if a user has
     * successfully authorized a PayPal account for vaulting.
     *
     * @param [intent] An Android intent that holds the deep link put the merchant app
     * back into the foreground after an auth challenge.
     */
    fun finishVault(intent: Intent): PayPalFinishVaultResult? =
        sessionStore.authState?.let { authState ->
            analyticsEventParams = analyticsEventParams.copy(url = intent.data?.toString())
            analytics.notify(PayPalEvent.HANDLE_RETURN_STARTED, params = analyticsEventParams)
            val result = payPalLauncher.completeVaultAuthRequest(intent, authState)
            logVaultResult(result)
            if (result != PayPalFinishVaultResult.NoResult) {
                sessionStore.clear()
            }
            result
        }

    /**
     * Launches the PayPal checkout UI after the shopper session has been resolved. @see [launch].
     */
    private fun launchCheckout(
        activity: Activity,
        shopperSession: CreateShopperSessionWithAppSwitchEligibilityResponse,
        orderId: String,
        startTime: Long,
    ): PayPalPresentAuthChallengeResult =
        launch(activity, shopperSession, orderId, TokenType.ORDER_ID, startTime)

    /**
     * Launches the PayPal vault UI after the shopper session has been resolved. @see [launch].
     */
    private fun launchVault(
        activity: Activity,
        shopperSession: CreateShopperSessionWithAppSwitchEligibilityResponse,
        setupTokenId: String,
        startTime: Long,
    ): PayPalPresentAuthChallengeResult =
        launch(activity, shopperSession, setupTokenId, TokenType.VAULT_ID, startTime)

    /**
     * Launches the PayPal checkout/vault UI after the shopper session has been resolved.
     *
     * Attempts a PayPal app switch (App Link) if the PayPal app is installed and eligible;
     * otherwise falls back to Chrome Custom Tabs.
     *
     * @param activity The Activity needed to launch the checkout/vault UI.
     * @param shopperSession The resolved shopper session containing launch URLs and eligibility.
     * @param token The order id (checkout) or setup token id (vault) to approve.
     * @param tokenType Whether this is a checkout ([TokenType.ORDER_ID]) or vault
     *   ([TokenType.VAULT_ID]) launch — determines the [LatencyFlow] reported for latency.
     */
    private fun launch(
        activity: Activity,
        shopperSession: CreateShopperSessionWithAppSwitchEligibilityResponse,
        token: String,
        tokenType: TokenType,
        startTime: Long,
    ): PayPalPresentAuthChallengeResult {
        val isVault = tokenType == TokenType.VAULT_ID

        // Shouldn't return null in practice: start()/vault() already validate urlConfig before here.
        val resolved = returnToAppUrlConfig?.let { resolveReturnToApp(it) }
            ?: return handleReturnToAppStrategyFailure(startTime = startTime, isVault = isVault)
        val returnToAppStrategy = resolved.strategy
        appSwitchEnabled = shopperSession.appSwitchEligible && canAttemptPayPalAppSwitch()
        analyticsEventParams = analyticsEventParams.copy(
            appSwitchEnabled = appSwitchEnabled,
            linkType = returnToAppStrategy.linkType,
            authTabSupported = deviceInspector.isAuthTabSupported,
        )
        val launchUri = shopperSession.getLaunchUri(token)
        analyticsEventParams = analyticsEventParams.copy(url = launchUri.toString())
        if (appSwitchEnabled) {
            analytics.notify(PayPalEvent.APP_SWITCH_STARTED, params = analyticsEventParams)
        } else {
            analytics.notify(
                PayPalEvent.AUTH_CHALLENGE_PRESENTATION_STARTED,
                params = analyticsEventParams
            )
        }
        val endTime = System.currentTimeMillis()

        val result = payPalLauncher.launchWithUrl(
            context = activity,
            uri = launchUri,
            token = token,
            tokenType = tokenType,
            returnToAppStrategy = returnToAppStrategy,
            cancelUrl = resolved.effectiveUrlConfig.cancelAppUrl,
        )
        logPresentAuthChallengeResult(result, isVault, startTime, endTime)
        return result
    }

    /**
     * Creates the shopper session used to launch checkout/vault.
     *
     * @param token The order id (checkout) or setup token id (vault) to request a session for.
     * @param tokenType Whether this is a checkout ([TokenType.ORDER_ID]) or vault
     *   ([TokenType.VAULT_ID]) session request.
     * @param urlConfig Return-to-app URLs used after checkout/vault completes or is canceled.
     * @param userIdentity Shopper identity used to pre-identify the payer, if available.
     * @param userAction Controls the call-to-action label on the PayPal checkout page.
     * @return The resolved session response, or `null` if the return-to-app strategy couldn't be
     *   resolved or the session request itself failed.
     */
    @VisibleForTesting
    internal suspend fun createShopperSessionWithAppSwitchEligibility(
        token: String,
        tokenType: TokenType,
        urlConfig: ReturnToAppUrlConfig,
        userIdentity: PayPalUserIdentity?,
        userAction: PayPalUserAction,
    ): CreateShopperSessionWithAppSwitchEligibilityResponse? {
        val isVaultRequest = tokenType != TokenType.ORDER_ID

        val resolved = resolveReturnToApp(urlConfig, ::notifyCreateSessionFailed) ?: return null
        val returnToAppStrategy = resolved.strategy
        val effectiveUrlConfig = resolved.effectiveUrlConfig

        analyticsEventParams = analyticsEventParams.copy(
            isCachedSession = userIdentity?.existingPayPalSessionId != null,
            userActionValue = userAction.toExternalPaymentType(),
            isVault = isVaultRequest,
            merchantId = coreConfig.merchantId,
            bnCode = coreConfig.bnCode,
            clientId = coreConfig.clientId,
            paypalInstalled = canAttemptPayPalAppSwitch().toString(),
            returnAppUrl = effectiveUrlConfig.returnAppUrl,
            cancelAppUrl = effectiveUrlConfig.cancelAppUrl,
            fallbackSchemeUrl = effectiveUrlConfig.fallbackSchemeUrl,
            linkType = returnToAppStrategy.linkType,
        )
        analytics.notify(CreatePayPalSessionEvent.STARTED, params = analyticsEventParams)

        val result = createShopperSessionAPI(
            token = token,
            tokenType = tokenType,
            params = CreateShopperSessionWithAppSwitchEligibilityParams(
                returnAppUrl = effectiveUrlConfig.returnAppUrl,
                cancelAppUrl = effectiveUrlConfig.cancelAppUrl,
                fallbackSchemeUrl = effectiveUrlConfig.fallbackSchemeUrl,
                paymentType = userAction.toExternalPaymentType(),
                paypalNativeAppInstalled = canAttemptPayPalAppSwitch(),
                countryCode = userIdentity?.phone?.countryCode,
                nationalNumber = userIdentity?.phone?.nationalNumber,
                buyerEmailAddressMerchantPassed = userIdentity?.email,
                existingPayPalSessionId = userIdentity?.existingPayPalSessionId,
                bnCode = coreConfig.bnCode,
            ),
        )

        val shopperSessionWithAppSwitchEligibility = when (result) {
            is APIResult.Success -> {
                setShopperSessionAnalyticsParams(result.data)
                analyticsEventParams = analyticsEventParams.copy(
                    shopperSession = result.data,
                )
                analytics.notify(CreatePayPalSessionEvent.SUCCEEDED, params = analyticsEventParams)
                result.data
            }
            // Session creation failed (or timed out); start()/vault() report this as a failure.
            is APIResult.Failure -> {
                analytics.notify(
                    CreatePayPalSessionEvent.FAILED,
                    params = analyticsEventParams,
                    errorDescription = result.error.errorDescription,
                )
                null
            }
        }
        logApiRequestLatency(LatencyEndpoint.CREATE_SESSION, result.roundTripTiming)
        return shopperSessionWithAppSwitchEligibility
    }
// endregion

    // region Private Helpers
    private fun initAnalyticsEventParams() {
        analyticsEventParams = AnalyticsEventParams(
            merchantId = coreConfig.merchantId,
            bnCode = coreConfig.bnCode,
            clientId = coreConfig.clientId,
        )
    }

    private fun setShopperSessionAnalyticsParams(
        shopperSession: CreateShopperSessionWithAppSwitchEligibilityResponse?
    ) {
        analyticsEventParams = analyticsEventParams.copy(
            shopperSession = shopperSession,
            paypalInstalled = canAttemptPayPalAppSwitch().toString(),
        )
    }

    /**
     * Whether an app-switch attempt into the PayPal app is worth making — requires not just that
     * the app is installed, but that it will actually resolve the app-switch URI
     */
    private fun canAttemptPayPalAppSwitch(): Boolean =
        deviceInspector.isPayPalInstalled && deviceInspector.canResolvePayPalAppSwitch()

    private fun CreateShopperSessionWithAppSwitchEligibilityResponse.getLaunchUri(token: String): Uri {
        val launchUrl = if (appSwitchEnabled) redirectUrl else checkoutFallbackUrl
        // Drop a trailing '&' so appendQueryParameter doesn't produce a double separator.
        val baseUri = launchUrl.removeSuffix("&").toUri()
        return baseUri.buildUpon().apply {
            appendTokenQueryParam(token)
            appendShopperSessionIdQueryParam(shopperSessionConfig.id)
            appendObservabilityQueryParams()
        }.build()
    }

    /**
     * Appends the given token as a query param.
     */
    private fun Uri.Builder.appendTokenQueryParam(token: String) {
        val tokenType = requireNotNull(sessionTokenType) {
            "sessionTokenType must be set by createPayPalSession() before appendTokenQueryParam() is called."
        }
        val paramName = when (tokenType) {
            TokenType.ORDER_ID -> "token"
            TokenType.VAULT_ID -> "approval_session_id"
            TokenType.BILLING_TOKEN -> "ba_token"
        }
        appendQueryParameter(paramName, token)
    }

    /**
     * Appends the given shopperSessionId as a query param, if it's not blank
     */
    private fun Uri.Builder.appendShopperSessionIdQueryParam(shopperSessionId: String) {
        if (shopperSessionId.isNotBlank()) {
            appendQueryParameter("shopperSessionId", shopperSessionId)
        }
    }

    /**
     * Appends query params that are required for PayPal observability
     */
    private fun Uri.Builder.appendObservabilityQueryParams() {
        val tokenType = requireNotNull(sessionTokenType) {
            "sessionTokenType must be set by createPayPalSession() before appendObservabilityQueryParams() is called."
        }
        val flowType = when (tokenType) {
            TokenType.ORDER_ID -> "ecs"
            TokenType.VAULT_ID, TokenType.BILLING_TOKEN -> "va"
        }
        appendQueryParameter("source", "pda")
        appendQueryParameter("merchant", coreConfig.merchantId)
        appendQueryParameter("flow_type", flowType)
        appendQueryParameter("switch_initiated_time", System.currentTimeMillis().toString())
    }

    /**
     * True when this config has a usable App Link return URL or a fallback scheme, so there is a
     * way to return to the merchant app after checkout/vault.
     */
    private fun ReturnToAppUrlConfig.isValid(): Boolean =
        returnAppUrl.isNotBlank() || fallbackSchemeUrl.isNotBlank()

    /**
     * Builds and logs the [PayPalPresentAuthChallengeResult.Failure] used when
     * [GetReturnToAppStrategyUseCase] fails. This shouldn't happen in practice, since start()/vault()
     * already validate the [ReturnToAppUrlConfig] before checkout/vault launch is attempted.
     *
     * @param startTime Used for latency reporting.
     * @param isVault Selects the vault or checkout flow: which [LatencyFlow] to report latency
     *   against, and whether the failure is logged via [logPresentAuthChallengeResult]
     */
    private fun handleReturnToAppStrategyFailure(
        startTime: Long,
        isVault: Boolean
    ): PayPalPresentAuthChallengeResult {
        val error = PayPalError.returnToAppUrlConfigMissingError
        val failureResult = PayPalPresentAuthChallengeResult.Failure(error)
        logPresentAuthChallengeResult(failureResult, isVault, startTime, System.currentTimeMillis())
        return failureResult
    }

    private fun notifyCreateSessionFailed(error: String) {
        analytics.notify(
            CreatePayPalSessionEvent.FAILED,
            params = analyticsEventParams,
            errorDescription = error,
        )
    }

    /**
     * Resolves, once per session, the [ReturnToAppStrategy] and the URLs derived from it. The
     * session request and the later launch both read this, so the URLs sent to the server always
     * match what the Auth Tab / Custom Tab waits for. Returns `null` when
     * [GetReturnToAppStrategyUseCase] fails, after reporting the error to [onFailure].
     */
    private fun resolveReturnToApp(
        urlConfig: ReturnToAppUrlConfig,
        onFailure: (String) -> Unit = {},
    ): ResolvedReturnToApp? {
        resolvedReturnToApp?.takeIf { it.sourceUrlConfig == urlConfig }?.let { return it }
        return when (
            val result = getReturnToAppStrategyUseCase(
                appLinkReturnUrl = urlConfig.returnAppUrl,
                fallbackSchemeUrl = urlConfig.fallbackSchemeUrl,
            )
        ) {
            is GetReturnToAppStrategyResult.Success -> ResolvedReturnToApp(
                sourceUrlConfig = urlConfig,
                strategy = result.returnToAppStrategy,
                effectiveUrlConfig = getEffectiveReturnUrlConfigUseCase(
                    urlConfig,
                    result.returnToAppStrategy.linkType
                ),
            ).also {
                // A fetch from a superseded createPayPalSession must not overwrite the current session's result.
                if (urlConfig == returnToAppUrlConfig) resolvedReturnToApp = it
            }

            is GetReturnToAppStrategyResult.Failure -> {
                onFailure(result.error)
                null
            }
        }
    }

    private fun PayPalUserAction.toExternalPaymentType(): String = when (this) {
        PayPalUserAction.CONTINUE -> "CONTINUE"
        PayPalUserAction.PAY_NOW -> "PAY"
        PayPalUserAction.SETUP_NOW -> "COMMIT"
    }
// endregion

// region analytics methods
    /**
     * Logs the handle-return event and the corresponding checkout outcome event for a [finishStart] result.
     */
    private fun logCheckoutResult(result: PayPalFinishStartResult) {
        val (handleReturnResult, checkoutResult, errorDescription) = when (result) {
            is PayPalFinishStartResult.Success ->
                Triple(PayPalEvent.HANDLE_RETURN_SUCCEEDED, PayPalEvent.SUCCEEDED, null)

            is PayPalFinishStartResult.Canceled ->
                Triple(PayPalEvent.HANDLE_RETURN_SUCCEEDED, PayPalEvent.CANCELED, null)

            is PayPalFinishStartResult.Failure ->
                Triple(
                    PayPalEvent.HANDLE_RETURN_FAILED,
                    PayPalEvent.FAILED,
                    result.error.errorDescription
                )

            PayPalFinishStartResult.NoResult -> return // no analytics tracking required at the moment
        }

        analytics.notify(
            event = handleReturnResult,
            params = analyticsEventParams,
            errorDescription = errorDescription
        )
        analytics.notify(
            event = checkoutResult,
            params = analyticsEventParams,
            errorDescription = errorDescription
        )
    }

    /**
     * Logs the handle-return event and the corresponding vault outcome event for a [finishVault] result.
     */
    private fun logVaultResult(result: PayPalFinishVaultResult) {
        val (handleReturnResult, vaultResult, errorDescription) = when (result) {
            is PayPalFinishVaultResult.Success ->
                Triple(PayPalEvent.HANDLE_RETURN_SUCCEEDED, PayPalEvent.SUCCEEDED, null)

            PayPalFinishVaultResult.Canceled ->
                Triple(PayPalEvent.HANDLE_RETURN_SUCCEEDED, PayPalEvent.CANCELED, null)

            is PayPalFinishVaultResult.Failure ->
                Triple(
                    PayPalEvent.HANDLE_RETURN_FAILED,
                    PayPalEvent.FAILED,
                    result.error.errorDescription
                )

            PayPalFinishVaultResult.NoResult -> return // no analytics tracking required at the moment
        }

        analytics.notify(
            event = handleReturnResult,
            params = analyticsEventParams,
            errorDescription = errorDescription
        )
        analytics.notify(
            event = vaultResult,
            params = analyticsEventParams,
            errorDescription = errorDescription
        )
    }

    /**
     * Logs the app-switch/auth-challenge success or failure event for a launch [result].
     */
    private fun logPresentAuthChallengeResult(
        result: PayPalPresentAuthChallengeResult,
        isVault: Boolean,
        startTime: Long,
        endTime: Long
    ) {
        val flowType = if (isVault) LatencyFlow.VAULT else LatencyFlow.CHECKOUT
        when (result) {
            is PayPalPresentAuthChallengeResult.Success -> {
                val event = if (appSwitchEnabled) {
                    PayPalEvent.APP_SWITCH_SUCCEEDED
                } else {
                    PayPalEvent.AUTH_CHALLENGE_PRESENTATION_SUCCEEDED
                }
                analytics.notify(event, params = analyticsEventParams)
                sessionStore.authState = result.authState
                logUserPerceivedLatency(flowType, result, startTime, endTime)
            }

            is PayPalPresentAuthChallengeResult.Failure -> {
                val event = if (appSwitchEnabled) {
                    PayPalEvent.APP_SWITCH_FAILED
                } else {
                    PayPalEvent.AUTH_CHALLENGE_PRESENTATION_FAILED
                }
                val errorDescription = result.error.errorDescription
                analytics.notify(
                    event,
                    params = analyticsEventParams,
                    errorDescription = errorDescription
                )
                analytics.notify(
                    PayPalEvent.FAILED,
                    params = analyticsEventParams,
                    errorDescription = errorDescription
                )
                logUserPerceivedLatencyError(flowType, startTime, errorDescription, endTime)
            }
        }
    }

    /**
     * Logs the user-perceived latency for a completed launch [result].
     */
    private fun logUserPerceivedLatency(
        flow: String,
        result: PayPalPresentAuthChallengeResult,
        startTime: Long,
        endTime: Long
    ) {
        val presentationType = when (result) {
            is PayPalPresentAuthChallengeResult.Success ->
                if (appSwitchEnabled) PresentationType.APP_SWITCH else PresentationType.BROWSER

            is PayPalPresentAuthChallengeResult.Failure -> PresentationType.ERROR
        }
        analytics.notifyUserPerceivedLatency(
            flow,
            presentationType,
            startTime,
            endTime,
            params = analyticsEventParams
        )
    }

    /**
     * Logs the user-perceived latency for a launch that failed before a [PayPalPresentAuthChallengeResult] was reached.
     */
    private fun logUserPerceivedLatencyError(
        flow: String,
        startTime: Long,
        errorDescription: String,
        endTime: Long = System.currentTimeMillis(),
    ) {
        analytics.notifyUserPerceivedLatency(
            flow = flow,
            presentationType = PresentationType.ERROR,
            startTime = startTime,
            endTime = endTime,
            errorDescription = errorDescription,
            params = analyticsEventParams,
        )
    }

    /**
     * Logs the API round-trip latency for [endpoint], if [roundTripTiming] was captured.
     */
    private fun logApiRequestLatency(endpoint: String, roundTripTiming: HttpRoundTripTiming?) {
        roundTripTiming?.let {
            analytics.notifyApiRequestLatency(
                endpoint,
                it.startTime,
                it.endTime,
                analyticsEventParams
            )
        }
    }

    /**
     * Logs [PayPalEvent.SESSION_NOT_STARTED] and notifies the merchant that [start] was called
     * before [createPayPalSession].
     */
    private fun notifyCheckoutSessionNotStarted(callback: PayPalResultCallback, startTime: Long) {
        val errorDescription = "startPayPalSession() must be called before start()."
        applicationScope.launch(Dispatchers.Main) {
            analytics.notify(
                PayPalEvent.SESSION_NOT_STARTED,
                params = analyticsEventParams,
                errorDescription = errorDescription
            )
            logUserPerceivedLatencyError(LatencyFlow.CHECKOUT, startTime, errorDescription)
            callback.onPayPalResult(
                PayPalPresentAuthChallengeResult.Failure(PayPalError.sessionNotCreatedError)
            )
        }
    }

    /**
     * Logs [PayPalEvent.SESSION_NOT_STARTED] and notifies the merchant that [vault] was called
     * before [createPayPalSession].
     */
    private fun notifyVaultSessionNotStarted(callback: PayPalResultCallback, startTime: Long) {
        val errorDescription = "startPayPalSession() must be called before vault()."
        applicationScope.launch(Dispatchers.Main) {
            analytics.notify(
                PayPalEvent.SESSION_NOT_STARTED,
                params = analyticsEventParams,
                errorDescription = errorDescription
            )
            logUserPerceivedLatencyError(LatencyFlow.VAULT, startTime, errorDescription)
            callback.onPayPalResult(
                PayPalPresentAuthChallengeResult.Failure(PayPalError.sessionNotCreatedError)
            )
        }
    }

    /**
     * Logs [PayPalEvent.FAILED] and notifies the merchant that [start] was called with a [returnToAppUrlConfig]
     * that has neither a usable return app URL nor a fallback scheme.
     */
    private fun notifyCheckoutReturnToAppUrlConfigInvalid(
        orderId: String,
        callback: PayPalResultCallback,
        startTime: Long
    ) {
        applicationScope.launch(Dispatchers.Main) {
            val error = PayPalError.returnToAppUrlConfigMissingError
            analytics.notify(
                PayPalEvent.FAILED,
                params = analyticsEventParams.copy(orderIdOrSetupTokenId = orderId),
                errorDescription = error.errorDescription
            )
            logUserPerceivedLatencyError(LatencyFlow.CHECKOUT, startTime, error.errorDescription)
            callback.onPayPalResult(PayPalPresentAuthChallengeResult.Failure(error))
        }
    }

    /**
     * Logs [PayPalEvent.FAILED] and notifies the merchant that [vault] was called with a [returnToAppUrlConfig]
     * that has neither a usable return app URL nor a fallback scheme.
     */
    private fun notifyVaultReturnToAppUrlConfigInvalid(
        setupTokenId: String,
        callback: PayPalResultCallback,
        startTime: Long
    ) {
        applicationScope.launch(Dispatchers.Main) {
            val error = PayPalError.returnToAppUrlConfigMissingError
            analytics.notify(
                PayPalEvent.FAILED,
                params = analyticsEventParams.copy(orderIdOrSetupTokenId = setupTokenId),
                errorDescription = error.errorDescription
            )
            logUserPerceivedLatencyError(LatencyFlow.VAULT, startTime, error.errorDescription)
            callback.onPayPalResult(PayPalPresentAuthChallengeResult.Failure(error))
        }
    }
// endregion
}
