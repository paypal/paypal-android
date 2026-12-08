package com.paypal.android.paypalpayments.compose

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.PayPalFinishStartResult

/**
 * Registers the [ActivityResultLauncher] needed for the PayPal auth tab flow. Pass the result to
 * `PayPalClient.start(activity, orderId, activityResultLauncher, callback)`.
 *
 * The Auth Tab result, including the user closing the tab, is completed with
 * [PayPalClient.finishStart] and delivered to [onResult].
 *
 * This launcher is only one of two return paths. If the default browser doesn't support Auth
 * Tabs, or checkout switches to the PayPal app, the result arrives as an intent instead and
 * never reaches [onResult]. Also forward the activity's `onNewIntent` intent to
 * `PayPalClient.finishStart(intent)`.
 *
 * @param payPalClient the client that started the checkout.
 * @param onResult called with the checkout result when the auth tab returns to the app.
 */
@Composable
fun rememberPayPalAuthTabLauncher(
    payPalClient: PayPalClient,
    onResult: (PayPalFinishStartResult) -> Unit,
): ActivityResultLauncher<Intent> {
    val currentClient by rememberUpdatedState(payPalClient)
    val currentOnResult by rememberUpdatedState(onResult)
    return rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        currentClient.finishStart(result.resultCode, result.data)?.let(currentOnResult)
    }
}
