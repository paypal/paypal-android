package com.paypal.android.paypalpayments

import android.net.Uri

sealed class PayPalAuthChallenge {

    internal data class AuthTabWithRedirectScheme(val launchUri: Uri, val returnUrlScheme: String) :
        PayPalAuthChallenge()

    internal data class AuthTabWithRedirectHostAndPath(
        val launchUri: Uri,
        val redirectHost: String,
        val redirectPath: String
    ) :
        PayPalAuthChallenge()

    internal data class ChromeCustomTab(val launchUri: Uri) : PayPalAuthChallenge()
}
