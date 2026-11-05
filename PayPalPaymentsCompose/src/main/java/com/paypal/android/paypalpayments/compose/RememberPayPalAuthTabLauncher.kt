package com.paypal.android.paypalpayments.compose

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.paypal.android.paypalpayments.PayPalClient



/**
 * Registers the [ActivityResultLauncher] needed for the PayPal auth tab flow. Pass the result to
 * `PayPalClient.start(activity, orderId, activityResultLauncher, callback)`.
 *
 * @param onResult called with the intent to pass to [PayPalClient.finishStart] when the auth tab
 *   returns to the app.
 * @param onCanceled called when the user closes the auth tab without completing.
 */
@Composable
fun rememberPayPalAuthTabLauncher(
    onResult: (Intent) -> Unit,
    onCanceled: () -> Unit,
): ActivityResultLauncher<Intent> {
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnCanceled by rememberUpdatedState(onCanceled)
    return rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        when (result.resultCode) {
            Activity.RESULT_OK -> result.data?.let(currentOnResult)
            Activity.RESULT_CANCELED -> currentOnCanceled()
        }
    }
}
