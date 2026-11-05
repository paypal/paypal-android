package com.paypal.android.paypalpayments.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.paypal.android.corepayments.CoreConfig
import com.paypal.android.paypalpayments.PayPalClient

/**
 * Creates and remembers a [PayPalClient] for the given [coreConfig]. A new client is created only
 * if [coreConfig] changes.
 */
@Composable
fun rememberPayPalClient(coreConfig: CoreConfig): PayPalClient {
    val context = LocalContext.current.applicationContext
    return remember(coreConfig) { PayPalClient(context, coreConfig) }
}
