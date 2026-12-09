package com.paypal.android.paypalpayments.compose

import android.app.Activity
import com.paypal.android.corepayments.model.TokenType
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.PayPalFinishStartResult
import com.paypal.android.paypalpayments.PayPalPresentAuthChallengeResult
import com.paypal.android.paypalpayments.PayPalUserAction
import com.paypal.android.paypalpayments.PayPalUserIdentity
import com.paypal.android.paypalpayments.ReturnToAppUrlConfig

/**
 * Starts PayPal checkout and delivers every checkout result to the `onResult` passed to
 * [rememberPayPalLauncher]. Create one with [rememberPayPalLauncher].
 */
class PayPalLauncher internal constructor(
    private val payPalClient: PayPalClient,
    private val onResult: (PayPalFinishStartResult) -> Unit,
) {

    /** Pre-warms the checkout session. See [PayPalClient.createPayPalSession]. */
    fun createPayPalSession(
        tokenType: TokenType,
        userIdentity: PayPalUserIdentity?,
        urlConfig: ReturnToAppUrlConfig,
        userAction: PayPalUserAction = PayPalUserAction.CONTINUE,
    ) = payPalClient.createPayPalSession(tokenType, userIdentity, urlConfig, userAction)

    /**
     * Presents checkout in an Auth Tab when the default browser supports it, otherwise in a Custom
     * Tab. The app link URL in the `urlConfig` passed to [createPayPalSession] must match the
     * success URL in the order's `experience_context` so the Auth Tab can close automatically on
     * completion. See [PayPalClient.start].
     *
     * If checkout cannot be launched (for example [createPayPalSession] was not called first),
     * the `onResult` passed to [rememberPayPalLauncher] receives a [PayPalFinishStartResult.Failure].
     */
    fun start(activity: Activity, orderId: String) {
        payPalClient.start(activity, orderId) { result ->
            if (result is PayPalPresentAuthChallengeResult.Failure) {
                onResult(PayPalFinishStartResult.Failure(result.error, orderId))
            }
        }
    }
}
