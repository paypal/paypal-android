package com.paypal.android.paypalpayments.compose

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.paypal.android.paypalpayments.PayPalAuthChallengeLauncher
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.PayPalFinishStartResult

/**
 * Creates and remembers a [PayPalLauncher] for the given [coreConfig]. A new launcher is
 * created only if [coreConfig] changes. The in-flight checkout session survives configuration
 * changes and process death.
 *
 * [onResult] is the single return path for every outcome, however the buyer comes back: the Auth
 * Tab closing (including the buyer dismissing it, reported as `Canceled`), or, when the browser
 * has no Auth Tab support or checkout switches to the PayPal app, the return link arriving through
 * the host activity's `onNewIntent` or its launch intent. The activity must receive the return
 * link (for example `launchMode="singleTop"`). Returns that arrive while the calling composable is
 * not in composition are not delivered.
 *
 * The host must be a [ComponentActivity] (for example one that calls `setContent`), which provides
 * the `LocalActivityResultRegistryOwner` this function reads. Without one
 * composition throws `IllegalStateException: No ActivityResultRegistryOwner was provided via
 * LocalActivityResultRegistryOwner`. If the owner is not a [ComponentActivity], Auth Tab results
 * are still delivered but return links (Custom Tab fallback, PayPal app switch) are not.
 *
 * @param coreConfig the configuration used to create the underlying [PayPalClient].
 * @param onResult called with the checkout result once the buyer returns to the app.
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
        deliver(
            if (result.resultCode == Activity.RESULT_CANCELED) {
                client.cancel()
            } else {
                result.data?.let(client::finishStart)
            }
        )
    }

    client = rememberSaveable(
        coreConfig,
        saver = Saver(
            save = { it.instanceState },
            restore = {
                PayPalClient(
                    context,
                    coreConfig,
                    PayPalAuthChallengeLauncher(context, activityResultLauncher),
                ).apply { restore(it) }
            },
        ),
    ) {
        PayPalClient(
            context,
            coreConfig,
            PayPalAuthChallengeLauncher(context, activityResultLauncher),
        )
    }

    ReturnLinkEffect { intent -> deliver(client.finishStart(intent)) }
    return remember(client) { PayPalLauncher(client, ::deliver) }
}

/** Reports the host activity's launch intent on each resume, and every later `onNewIntent`. */
@Composable
private fun ReturnLinkEffect(onReturnLink: (Intent) -> Unit) {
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
