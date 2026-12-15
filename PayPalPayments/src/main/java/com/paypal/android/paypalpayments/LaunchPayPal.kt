package com.paypal.android.paypalpayments

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsIntent


class LaunchPayPal : ActivityResultContract<PayPalAuthChallenge, PayPalAuthResult>() {

    override fun createIntent(
        context: Context,
        input: PayPalAuthChallenge
    ): Intent {
        val intent: Intent
        when (input) {
            is PayPalAuthChallenge.AuthTabWithRedirectHostAndPath -> {
                val authTabIntent = AuthTabIntent.Builder().build()
                intent = authTabIntent.intent.apply { data = input.launchUri }
                intent.putExtra(AuthTabIntent.EXTRA_HTTPS_REDIRECT_HOST, input.redirectHost)
                intent.putExtra(AuthTabIntent.EXTRA_HTTPS_REDIRECT_PATH, input.redirectPath)
            }

            is PayPalAuthChallenge.AuthTabWithRedirectScheme -> {
                val authTabIntent = AuthTabIntent.Builder().build()
                intent = authTabIntent.intent.apply { data = input.launchUri }
                intent.putExtra(AuthTabIntent.EXTRA_REDIRECT_SCHEME, input.returnUrlScheme)
            }

            is PayPalAuthChallenge.ChromeCustomTab -> {
                val customTabsIntent = CustomTabsIntent.Builder().build()
                intent = customTabsIntent.intent.apply { data = input.launchUri }
            }
        }
        return intent
    }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?
    ) = PayPalAuthResult(resultCode, intent)
}