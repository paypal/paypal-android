package com.paypal.android.paypalpayments.errors

import com.paypal.android.corepayments.PayPalSDKError

internal object PayPalError {

    // 0. An unknown error occurred.
    val unknownError = PayPalSDKError(
        code = PayPalErrorCode.UNKNOWN.ordinal,
        errorDescription = "An unknown error occurred. Contact developer.paypal.com/support."
    )

    // 1. Result did not contain the expected data.
    val malformedResultError = PayPalSDKError(
        code = PayPalErrorCode.MALFORMED_RESULT.ordinal,
        errorDescription = "Result did not contain the expected data. Payer ID or Order ID is null."
    )

    // 2. An error occurred while browser switching
    fun browserSwitchError(cause: Exception) = PayPalSDKError(
        code = PayPalErrorCode.BROWSER_SWITCH.ordinal,
        errorDescription = cause.message ?: "Unable to Browser Switch"
    )

    // 3. ReturnToAppStrategy or urlScheme is required
    val noReturnToAppStrategyError = PayPalSDKError(
        code = PayPalErrorCode.NO_RETURN_TO_APP_STRATEGY.ordinal,
        errorDescription = "ReturnToAppStrategy or urlScheme is required. "
    )

    // 4. PayPal Session was not created
    val sessionNotCreatedError = PayPalSDKError(
        code = PayPalErrorCode.SESSION_NOT_CREATED.ordinal,
        errorDescription = "PayPal Session must be created. Call createPayPalSession()"
    )

    // 5. PayPal Session creation failed
    val sessionCreationFailedError = PayPalSDKError(
        code = PayPalErrorCode.SESSION_CREATION_FAILED.ordinal,
        errorDescription = "Failed to create PayPal Session"
    )

    // 6. Neither returnAppUrl nor fallbackSchemeUrl was provided on ReturnToAppUrlConfig.
    val returnToAppUrlConfigMissingError = PayPalSDKError(
        code = PayPalErrorCode.RETURN_TO_APP_URL_CONFIG_MISSING.ordinal,
        errorDescription = "ReturnToAppUrlConfig must set returnAppUrl or fallbackSchemeUrl. " +
            "At least one is required to return to the merchant app after checkout."
    )

    // 7. The Auth Tab closed without a usable result
    fun authTabError(description: String) = PayPalSDKError(
        code = PayPalErrorCode.AUTH_TAB_VERIFICATION_ERROR.ordinal,
        errorDescription = description
    )
}
