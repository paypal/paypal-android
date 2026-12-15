package com.paypal.android.paypalpayments.compose

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.auth.AuthTabIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.paypal.android.corepayments.CoreConfig
import com.paypal.android.paypalpayments.PayPalAuthChallengeHandler
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.PayPalFinishStartResult

data class PayPalLauncherResultV2(val resultCode: Int, val data: Uri)

@Composable
fun rememberPayPalLauncherV2(onResult: (PayPalLauncherResultV2) -> Unit) = rememberLauncherForActivityResult(
    contract = AuthTabIntent.AuthenticateUserResultContract(),
    onResult = { result ->
        when (result.resultCode) {
            AuthTabIntent.RESULT_OK -> {
                result.resultUri?.let { uri -> onResult(PayPalLauncherResultV2(result.resultCode, uri)) }
//                result.resultUri?.let { uri -> onAuthSuccess(uri) }
            }
            AuthTabIntent.RESULT_CANCELED -> {
//                onAuthError("Sign-in canceled by user.")
            }
            AuthTabIntent.RESULT_VERIFICATION_FAILED -> {
//                onAuthError("Digital Asset Links verification failed.")
            }
            AuthTabIntent.RESULT_VERIFICATION_TIMED_OUT -> {
//                onAuthError("Verification timed out.")
            }
            else -> {
//                onAuthError("Authentication failed.")
            }
        }
    }
)

/**
 * Creates and remembers a [PayPalLauncher] that starts PayPal checkout and reports the outcome
 * to [onResult]. A new launcher is created only when [coreConfig] changes. The in-flight checkout
 * session survives configuration changes and process death.
 *
 * ## Result delivery
 * [onResult] is the single return path for every outcome, regardless of how the buyer returns:
 * - **Auth Tab** (when the default browser supports it): [onResult] is called when the Auth Tab
 *   closes. If the buyer dismisses the Auth Tab without completing checkout, the result is
 *   [PayPalFinishStartResult.Canceled]. If the browser cannot verify the return app link (for
 *   example the Digital Asset Links are misconfigured) or verification times out, the result is
 *   [PayPalFinishStartResult.Failure].
 * - **Custom Tab fallback or PayPal app switch**: [onResult] is called when the return link
 *   reaches the host activity, either through `onNewIntent` or as its launch intent.
 *
 * ## Requirements
 * - The host activity must be a [ComponentActivity], for example one that calls `setContent`.
 *   Compose provides the `LocalActivityResultRegistryOwner` this function reads. If the owner
 *   is not a [ComponentActivity], Auth Tab results are still delivered, but return links
 *   (Custom Tab fallback, PayPal app switch) are not.
 * - The host activity must be able to receive the return link, for example with
 *   `launchMode="singleTop"`.
 *
 * ## Limitations
 * Results that arrive while the calling composable is not in composition are not delivered.
 *
 * @param coreConfig the configuration used to create the underlying [PayPalClient].
 * @param onResult called with the checkout result once the buyer returns to the app.
 * @return a [PayPalLauncher] used to start checkout.
 */
@Composable
fun rememberPayPalLauncher(
    coreConfig: CoreConfig,
    onResult: (PayPalFinishStartResult) -> Unit,
): PayPalLauncher {
    val context = LocalContext.current.applicationContext
    val currentOnResult by rememberUpdatedState(onResult)

    // The launcher callback and return-link handler run only after composition, once `client` is set.
    lateinit var client: PayPalClient
    fun deliver(result: PayPalFinishStartResult?) {
        if (result != null && result != PayPalFinishStartResult.NoResult) currentOnResult(result)
    }

    val activityResultLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        deliver(client.finishAuthTab(result.resultCode, result.data))
    }

    fun createClient() = PayPalClient(
        context,
        coreConfig,
        PayPalAuthChallengeHandler(context, activityResultLauncher),
    )

    client = rememberSaveable(
        coreConfig,
        saver = Saver(
            save = { it.instanceState },
            restore = { createClient().apply { restore(it) } },
        ),
        init = ::createClient,
    )

    HandleReturnToAppEffect { intent -> deliver(client.finishStart(intent)) }
    return remember(client) { PayPalLauncher(client, ::deliver) }
}

/** Reports the host activity's launch intent on each resume, and every later `onNewIntent`. */
@Composable
private fun HandleReturnToAppEffect(onReturnLink: (Intent) -> Unit) {
    val activity = LocalActivityResultRegistryOwner.current as? ComponentActivity ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnReturnLink by rememberUpdatedState(onReturnLink)
    DisposableEffect(activity, lifecycle) {
        val newIntentListener = Consumer<Intent> { currentOnReturnLink(it) }
        val resumeObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) currentOnReturnLink(activity.intent)
        }
        activity.addOnNewIntentListener(newIntentListener)
        lifecycle.addObserver(resumeObserver)
        onDispose {
            activity.removeOnNewIntentListener(newIntentListener)
            lifecycle.removeObserver(resumeObserver)
        }
    }
}
