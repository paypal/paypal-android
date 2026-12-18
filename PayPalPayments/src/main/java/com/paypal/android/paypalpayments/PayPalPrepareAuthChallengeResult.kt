package com.paypal.android.paypalpayments

import com.paypal.android.corepayments.PayPalSDKError

sealed class PayPalPrepareAuthChallengeResult {
    data class Success(val authChallenge: PayPalAuthChallenge) : PayPalPrepareAuthChallengeResult()
    data class Failure(val error: PayPalSDKError) : PayPalPrepareAuthChallengeResult()
}
