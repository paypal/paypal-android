package com.paypal.android.paypalpayments

import android.content.Context
import android.net.Uri
import androidx.annotation.RestrictTo
import androidx.core.net.toUri
import com.paypal.android.corepayments.ReturnToAppStrategy
import com.paypal.android.corepayments.common.DeviceInspector

data class PayPalAuthChallenge(
    val launchUri: Uri,
    val returnToAppStrategy: ReturnToAppStrategy,
) {
    /**
     * Whether to present [launchUri] in an Auth Tab, which reports the return as an activity result.
     * Otherwise it opens in a Custom Tab (or the PayPal app), which returns through a link.
     */
    @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
    fun usesAuthTab(context: Context): Boolean {
        val hasRedirectTarget = when (returnToAppStrategy) {
            is ReturnToAppStrategy.AppLink ->
                !returnToAppStrategy.appLinkUrl.toUri().host.isNullOrEmpty()

            is ReturnToAppStrategy.CustomUrlScheme -> true
        }
        return hasRedirectTarget && DeviceInspector(context).isAuthTabSupported
    }
}
