package com.paypal.android.paypalpayments

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import com.paypal.android.corepayments.ReturnToAppStrategy

class LaunchPayPal : ActivityResultContract<PayPalAuthChallenge, PayPalAuthResult>() {

    override fun createIntent(
        context: Context,
        input: PayPalAuthChallenge
    ): Intent {
        val intent: Intent
        if (input.usesAuthTab(context)) {
            val authTabIntent = AuthTabIntent.Builder().build()
            intent = authTabIntent.intent.apply { data = input.launchUri }
            when (val strategy = input.returnToAppStrategy) {
                is ReturnToAppStrategy.AppLink -> {
                    val appLinkUri = strategy.appLinkUrl.toUri()
                    intent.putExtra(AuthTabIntent.EXTRA_HTTPS_REDIRECT_HOST, appLinkUri.host)
                    intent.putExtra(AuthTabIntent.EXTRA_HTTPS_REDIRECT_PATH, appLinkUri.path.orEmpty())
                }

                is ReturnToAppStrategy.CustomUrlScheme ->
                    intent.putExtra(AuthTabIntent.EXTRA_REDIRECT_SCHEME, strategy.urlScheme)
            }
        } else {
            val customTabsIntent = CustomTabsIntent.Builder().build()
            intent = customTabsIntent.intent.apply { data = input.launchUri }
        }
        return intent
    }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?
    ) = PayPalAuthResult(resultCode, intent)
}
