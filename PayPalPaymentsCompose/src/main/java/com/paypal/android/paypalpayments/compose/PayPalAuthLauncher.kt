
package com.paypal.android.paypalpayments.compose

import android.app.Activity
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.paypal.android.paypalpayments.LaunchPayPal
import com.paypal.android.paypalpayments.PayPalAuthChallenge
import com.paypal.android.paypalpayments.PayPalAuthResult

/** Presents a [PayPalAuthChallenge]. Create one with [rememberPayPalAuthLauncher]. */
class PayPalAuthLauncher internal constructor(
    private val launchForResult: (PayPalAuthChallenge) -> Unit,
    private val launchWithoutResult: (PayPalAuthChallenge) -> Unit,
) {
    fun launch(challenge: PayPalAuthChallenge) {
        when (challenge) {
            is PayPalAuthChallenge.ChromeCustomTab -> launchWithoutResult(challenge)
            is PayPalAuthChallenge.AuthTabWithRedirectScheme,
            is PayPalAuthChallenge.AuthTabWithRedirectHostAndPath -> launchForResult(challenge)
        }
    }
}

/**
 * Creates a [PayPalAuthLauncher] and reports every way the buyer can return to [onResult]; pass
 * each result to `PayPalClient.finishStart(PayPalAuthResult)`, which decides success, cancel or
 * failure:
 * - **Auth Tab:** its activity result, with `RESULT_CANCELED` when the buyer closes the tab. The
 *   cancel is delivered one main-looper turn late so a return link that arrives with it wins.
 * - **Custom Tab fallback or PayPal app switch:** the return link, delivered as `RESULT_OK` from
 *   `onNewIntent` or the host activity's launch intent. Custom Tabs are launched without an
 *   activity result, which would only ever report a misleading `RESULT_CANCELED`.
 *
 * The host activity must be a [ComponentActivity] that can receive the return link, for example
 * with `launchMode="singleTop"`.
 */
@Composable
fun rememberPayPalAuthLauncher(
    onResult: (PayPalAuthResult) -> Unit,
): PayPalAuthLauncher {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)

    val resultLauncher = rememberLauncherForActivityResult(LaunchPayPal()) { result ->
        if (result.resultCode == Activity.RESULT_CANCELED) {
            Handler(Looper.getMainLooper()).post { currentOnResult(result) }
        } else {
            currentOnResult(result)
        }
    }
    HandleReturnLinkEffect { intent ->
        currentOnResult(PayPalAuthResult(Activity.RESULT_OK, intent))
    }

    return remember(resultLauncher, context) {
        PayPalAuthLauncher(
            launchForResult = { resultLauncher.launch(it) },
            launchWithoutResult = { context.startActivity(LaunchPayPal().createIntent(context, it)) },
        )
    }
}

/** Reports the host activity's launch intent on each resume, and every later `onNewIntent`, if it has a link. */
@Composable
private fun HandleReturnLinkEffect(onReturnLink: (Intent) -> Unit) {
    val activity = LocalActivityResultRegistryOwner.current as? ComponentActivity ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnReturnLink by rememberUpdatedState(onReturnLink)
    DisposableEffect(activity, lifecycle) {
        var lastDelivered: Intent? = null
        val deliver = { intent: Intent ->
            if (intent.data != null && intent !== lastDelivered) {
                lastDelivered = intent
                currentOnReturnLink(intent)
            }
        }
        val newIntentListener = Consumer<Intent> { deliver(it) }
        val resumeObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) deliver(activity.intent)
        }
        activity.addOnNewIntentListener(newIntentListener)
        lifecycle.addObserver(resumeObserver)
        onDispose {
            activity.removeOnNewIntentListener(newIntentListener)
            lifecycle.removeObserver(resumeObserver)
        }
    }
}
