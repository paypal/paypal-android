package com.paypal.android.corepayments.browserswitch

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.RestrictTo
import androidx.core.net.toUri
import com.paypal.android.corepayments.ReturnToAppStrategy
import com.paypal.android.corepayments.common.DeviceInspector

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class BrowserSwitchClient(
    private val chromeCustomTabsClient: ChromeCustomTabsClient,
    private val authTabClient: AuthTabClient,
    private val deviceInspector: DeviceInspector
) {

    constructor(context: Context) : this(
        ChromeCustomTabsClient(),
        AuthTabClient(),
        DeviceInspector(context)
    )

    fun start(
        context: Context,
        options: BrowserSwitchOptions
    ): BrowserSwitchStartResult = validate(context, options) ?: launchCustomTab(context, options)

    private fun validate(
        context: Context,
        options: BrowserSwitchOptions
    ): BrowserSwitchStartResult.Failure? {
        val activity = context as? Activity
        val returnToAppStrategy = options.returnToAppStrategy
        return if (activity != null && activity.isFinishing) {
            Failure.ActivityIsFinishing
        } else if (returnToAppStrategy is ReturnToAppStrategy.CustomUrlScheme &&
            !hasValidDeepLinkConfig(returnToAppStrategy.urlScheme)
        ) {
            Failure.ManifestDeepLinkConfigurationInvalid
        } else if (returnToAppStrategy is ReturnToAppStrategy.AppLink &&
            returnToAppStrategy.appLinkUrl.toUri().host.isNullOrEmpty()
        ) {
            Failure.AppLinkMissingHost
        } else {
            null
        }
    }

    private fun launchCustomTab(
        context: Context,
        options: BrowserSwitchOptions
    ): BrowserSwitchStartResult {
        val cctOptions = ChromeCustomTabOptions(launchUri = options.targetUri)
        return when (chromeCustomTabsClient.launch(context, cctOptions)) {
            LaunchChromeCustomTabResult.Success -> BrowserSwitchStartResult.Success
            LaunchChromeCustomTabResult.ActivityNotFound -> Failure.NoWebBrowser
        }
    }

    // check for invalid deep link configuration in AndroidManifest.xml
    private fun hasValidDeepLinkConfig(returnUrlScheme: String) =
        deviceInspector.isDeepLinkConfiguredInManifest(returnUrlScheme)

    internal companion object {
        object Failure {
            val ActivityIsFinishing = BrowserSwitchStartResult.Failure(
                Exception(
                    "Unable to launch Chrome Custom Tab while the source Activity is finishing."
                )
            )
            val NoWebBrowser = BrowserSwitchStartResult.Failure(
                Exception(
                    "Unable to launch Chrome Custom Tab on device without a web browser."
                )
            )
            val AppLinkMissingHost = BrowserSwitchStartResult.Failure(
                Exception("The app link return url must be a valid url with a host.")
            )
            val ManifestDeepLinkConfigurationInvalid = BrowserSwitchStartResult.Failure(
                Exception(
                    "This app is not correctly configured to handle deep links from the return url scheme provided."
                )
            )
        }
    }

    fun start(
        activityResultLauncher: ActivityResultLauncher<Intent>,
        options: BrowserSwitchOptions,
        context: Context
    ): BrowserSwitchStartResult {
        val validationResult = validate(context, options)
        return when {
            validationResult != null -> validationResult
            deviceInspector.isAuthTabSupported -> authTabClient.launchAuthTab(
                launchUri = options.targetUri,
                activityResultLauncher = activityResultLauncher,
                returnToAppStrategy = options.returnToAppStrategy,
            )
            else -> launchCustomTab(context, options)
        }
    }
}
