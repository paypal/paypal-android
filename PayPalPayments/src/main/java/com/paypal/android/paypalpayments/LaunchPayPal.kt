package com.paypal.android.paypalpayments

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent


class LaunchPayPal : ActivityResultContract<PayPalAuthChallenge, PayPalAuthResult>() {

    override fun createIntent(
        context: Context,
        input: PayPalAuthChallenge
    ): Intent {
        val intent: Intent
        if (hasAuthTabSupport(context)) {
            val customTabsIntent = CustomTabsIntent.Builder().build()
            intent = customTabsIntent.intent.apply {
                data = input.launchUri
            }
        } else {
            val authTabIntent = AuthTabIntent.Builder().build()
            intent = authTabIntent.intent.apply {
                data = input.launchUri
            }
            intent.putExtra(AuthTabIntent.EXTRA_REDIRECT_SCHEME, input.returnUrlScheme)
        }
        return intent
    }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?
    ): PayPalAuthResult {
        TODO("Not yet implemented")
    }

    // Ref: https://github.com/GoogleChrome/android-browser-helper/blob/98a2586d9e6a89a609eca065b7e93d0236b3f8e7/demos/custom-tabs-auth-tab/src/main/java/com/google/androidbrowserhelper/demos/customtabsauthtab/AuthManager.java#L70
    private fun hasAuthTabSupport(context: Context): Boolean =
        CustomTabsClient.getPackageName(context, null)?.let { packageName ->
            CustomTabsClient.isAuthTabSupported(context, packageName)
        } ?: false
}