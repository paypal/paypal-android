package com.paypal.android.utils

import com.paypal.android.DemoConstants
import com.paypal.android.paypalpayments.ReturnToAppUrlConfig

/**
 * Return/cancel URL shapes used to verify the SDK recognizes success and cancel redirects
 * from the configured URLs rather than from hardcoded path keywords.
 */
enum class ReturnUrlScenario(returnPath: String, cancelPath: String) {
    DEFAULT_PATHS("/paypal-return", "/paypal-cancel"),
    CANCEL_WITHOUT_KEYWORD("/paypal-return", "/paypal-void"),
    NESTED_PATHS("/checkout/done", "/checkout/abort"),
    CANCEL_WITH_QUERY("/paypal-return?src=demo", "/paypal-void?src=demo"),
    SUCCESS_PATH_CONTAINS_CANCEL("/cancel-free-return", "/paypal-void");

    val urlConfig = ReturnToAppUrlConfig(
        returnAppUrl = "${DemoConstants.APP_URL}$returnPath",
        cancelAppUrl = "${DemoConstants.APP_URL}$cancelPath",
        fallbackSchemeUrl = DemoConstants.APP_CUSTOM_URL_SCHEME
    )

    fun apply() {
        DemoConstants.overrideReturnToAppUrlConfig(urlConfig)
    }
}
