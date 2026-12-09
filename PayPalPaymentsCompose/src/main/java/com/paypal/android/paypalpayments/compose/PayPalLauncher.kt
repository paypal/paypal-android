package com.paypal.android.paypalpayments.compose

import android.app.Activity
import com.paypal.android.corepayments.model.TokenType
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.PayPalResultCallback
import com.paypal.android.paypalpayments.PayPalUserAction
import com.paypal.android.paypalpayments.PayPalUserIdentity
import com.paypal.android.paypalpayments.ReturnToAppUrlConfig

/**
 * Starts PayPal checkout and delivers every checkout result to the `onResult` passed to
 * [rememberPayPalLauncher]. Create one with [rememberPayPalLauncher].
 */
class PayPalLauncher internal constructor(
    private val payPalClient: PayPalClient,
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
     */
    fun start(activity: Activity, orderId: String, callback: PayPalResultCallback) =
        payPalClient.start(activity, orderId, callback)
}
