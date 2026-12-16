package com.paypal.android.corepayments.browserswitch

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.RestrictTo
import androidx.browser.auth.AuthTabIntent
import androidx.core.net.toUri
import com.paypal.android.corepayments.ReturnToAppStrategy

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class AuthTabClient {
    /**
     * Launches [launchUri] in an Auth Tab. The Auth Tab closes itself when the browser navigates to
     * the return URL and delivers the result to [activityResultLauncher].
     *
     * @param launchUri The URL to open.
     * @param activityResultLauncher Receives the Auth Tab result. Register it before the activity starts.
     * @param returnToAppStrategy How the buyer returns to the app: an [ReturnToAppStrategy.AppLink]
     * must have a host, a [ReturnToAppStrategy.CustomUrlScheme] is matched by scheme.
     * @return [BrowserSwitchStartResult.Success] once the Auth Tab is launched, or
     * [BrowserSwitchStartResult.Failure] if there is no usable return URL or the launch is rejected.
     */
    fun launchAuthTab(
        launchUri: Uri,
        activityResultLauncher: ActivityResultLauncher<Intent>,
        returnToAppStrategy: ReturnToAppStrategy,
    ): BrowserSwitchStartResult {
        val authTabIntent = AuthTabIntent.Builder().build()

        return try {
            when (returnToAppStrategy) {
                is ReturnToAppStrategy.AppLink -> {
                    val appLinkUri = returnToAppStrategy.appLinkUrl.toUri()
                    val host = appLinkUri.host
                        ?: return BrowserSwitchStartResult.Failure(
                            Exception("The app link return url must be a valid url with a host.")
                        )
                    authTabIntent.launch(activityResultLauncher, launchUri, host, appLinkUri.path.orEmpty())
                }

                is ReturnToAppStrategy.CustomUrlScheme ->
                    authTabIntent.launch(activityResultLauncher, launchUri, returnToAppStrategy.urlScheme)
            }
            BrowserSwitchStartResult.Success
        } catch (e: ActivityNotFoundException) {
            BrowserSwitchStartResult.Failure(e)
        }
    }
}
