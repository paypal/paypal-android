package com.paypal.android

import androidx.annotation.VisibleForTesting
import com.paypal.android.paypalpayments.ReturnToAppUrlConfig

object DemoConstants {
    const val APP_URL = "https://ppcp-mobile-demo-sandbox-87bbd7f0a27f.herokuapp.com"
    const val APP_CUSTOM_URL_SCHEME = "com.paypal.android.demo"

    private val defaultReturnToAppUrlConfig = ReturnToAppUrlConfig(
        returnAppUrl = "$APP_URL/paypal-return",
        cancelAppUrl = "$APP_URL/paypal-cancel",
        fallbackSchemeUrl = APP_CUSTOM_URL_SCHEME
    )

    var returnToAppUrlConfig = defaultReturnToAppUrlConfig
        private set

    @VisibleForTesting
    internal fun overrideReturnToAppUrlConfig(config: ReturnToAppUrlConfig) {
        returnToAppUrlConfig = config
    }

    @VisibleForTesting
    internal fun resetReturnToAppUrlConfig() {
        returnToAppUrlConfig = defaultReturnToAppUrlConfig
    }
}
