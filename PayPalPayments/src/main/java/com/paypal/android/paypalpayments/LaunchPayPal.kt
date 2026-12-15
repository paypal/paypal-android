package com.paypal.android.paypalpayments

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.browser.customtabs.CustomTabsIntent

class LaunchPayPal: ActivityResultContract<PayPalAuthChallenge, PayPalAuthResult>() {

    override fun createIntent(
        context: Context,
        input: PayPalAuthChallenge
    ): Intent {
        val customTabsIntent = CustomTabsIntent.Builder().build()
        return customTabsIntent.intent.apply {
            data = input.launchUri
        }
    }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?
    ): PayPalAuthResult {
        TODO("Not yet implemented")
    }

}