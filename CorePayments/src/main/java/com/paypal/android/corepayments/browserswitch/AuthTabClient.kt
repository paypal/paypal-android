package com.paypal.android.corepayments.browserswitch

import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.RestrictTo
import androidx.browser.auth.AuthTabIntent
import androidx.core.net.toUri

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class AuthTabClient {
    /**
     * Launches [launchUri] in an Auth Tab. The Auth Tab closes itself when the browser navigates to
     * the return URL and delivers the result to [activityResultLauncher].
     *
     * @param launchUri The URL to open.
     * @param activityResultLauncher Receives the Auth Tab result. Register it before the activity starts.
     * @param appLinkUrl The App Link return URL. Takes precedence over [returnUrlScheme].
     * @param returnUrlScheme The custom URL scheme return URL, used when [appLinkUrl] has no host and path.
     * @throws IllegalArgumentException if neither a usable app link URL nor a return URL scheme is given.
     */
    fun launchAuthTab(
        launchUri: Uri,
        activityResultLauncher: ActivityResultLauncher<Intent>,
        appLinkUrl: String? = null,
        returnUrlScheme: String? = null
    ) {
        val appLinkUri = appLinkUrl?.toUri()
        val redirectHost = appLinkUri?.host
        val redirectPath = appLinkUri?.path
        val authTabIntent = AuthTabIntent.Builder().build()

        when {
            redirectHost != null && redirectPath != null -> {
                authTabIntent.launch(
                    activityResultLauncher,
                    launchUri,
                    redirectHost,
                    redirectPath
                )
            }

            returnUrlScheme != null -> {
                authTabIntent.launch(
                    activityResultLauncher,
                    launchUri,
                    returnUrlScheme
                )
            }

            else -> {
                throw IllegalArgumentException("Either appLinkUrl or returnUrlScheme must be provided")
            }
        }
    }
}
