package com.paypal.android.paypalpayments.analytics

import com.paypal.android.corepayments.LinkType
import com.paypal.android.corepayments.model.CreateShopperSessionWithAppSwitchEligibilityResponse

/**
 * Bundles every value [PayPalAnalytics.notify] needs to log an analytics event, so it can be
 * threaded through as a single argument instead of a long list of individual parameters.
 */
internal data class AnalyticsEventParams(

    /**
     * The id being approved — an order id for a checkout flow (set by
     * [PayPalClient.start]) or a setup token id for a vault flow (set by
     * [PayPalClient.vault]). Which one it is can be determined from [isVault].
     */
    val orderIdOrSetupTokenId: String? = null,

    /**
     * The shopper session returned by [PayPalClient.createPayPalSession].
     */
    val shopperSession: CreateShopperSessionWithAppSwitchEligibilityResponse? = null,

    /**
     * Whether the shopper session was resolved from an existing PayPal session
     * ([PayPalUserIdentity.existingPayPalSessionId]) rather than freshly created.
     */
    val isCachedSession: Boolean? = null,

    /**
     * The call-to-action label requested for the PayPal checkout page, from [PayPalUserAction].
     */
    val userActionValue: String? = null,

    /**
     * Whether an app switch (as opposed to a browser/webview auth challenge) was actually attempted
     * for the current launch. Determines whether `APP_SWITCH_*` or `AUTH_CHALLENGE_PRESENTATION_*`
     * events are logged for the launch and its outcome.
     */
    val appSwitchEnabled: Boolean = false,

    /**
     * The URL used in an intent — the app-switch URL when [appSwitchEnabled] is true,
     * or the browser/Custom Tabs URL otherwise. Refreshed with the return intent's URL when
     * [PayPalClient.finishStart]/[PayPalClient.finishVault] are called.
     */
    val url: String? = null,

    /**
     * Whether this is a vault (setup token) flow rather than a checkout (order) flow.
     */
    val isVault: Boolean? = null,

    /**
     * Merchant id from [com.paypal.android.corepayments.CoreConfig]. Constant for the lifetime of
     * the owning [PayPalClient] instance
     */
    val merchantId: String? = null,

    /**
     * BN code from [com.paypal.android.corepayments.CoreConfig]. Constant for the lifetime of the
     * owning [PayPalClient] instance
     */
    val bnCode: String? = null,

    /**
     * Client id from [com.paypal.android.corepayments.CoreConfig]. Constant for the lifetime of the
     * owning [PayPalClient] instance
     */
    val clientId: String? = null,

    /**
     * Whether the PayPal native app is installed and able to handle an app switch. See
     * [PayPalClient.canAttemptPayPalAppSwitch].
     */
    val paypalInstalled: String? = null,

    /**
     * App link URL used to return to the merchant app after checkout/vault completes.
     */
    val returnAppUrl: String? = null,

    /**
     * App link URL used to return to the merchant app after checkout/vault is canceled.
     */
    val cancelAppUrl: String? = null,

    /**
     * Custom URL scheme used as a deep-link fallback when returning via app link isn't available.
     */
    val fallbackSchemeUrl: String? = null,

    /**
     * The return-link strategy actually chosen for the launch (App Link vs deep link), reported via
     * the `link_type` analytics param. Set once the strategy is resolved at launch time.
     */
    val linkType: LinkType? = null,

    /**
     * Whether the device's default browser supports Auth Tabs, reported via the
     * `auth_tab_supported` analytics param. Set once at launch time.
     */
    val authTabSupported: Boolean? = null,
)
