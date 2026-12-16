package com.paypal.android.paypalpayments

import android.net.Uri

sealed class PayPalAuthChallenge {

    data class AuthTabWithRedirectScheme(val launchUri: Uri, val returnUrlScheme: String) :
        PayPalAuthChallenge()

    data class AuthTabWithRedirectHostAndPath(
        val launchUri: Uri,
        val redirectHost: String,
        val redirectPath: String
    ) : PayPalAuthChallenge()

    data class ChromeCustomTab(val launchUri: Uri) : PayPalAuthChallenge()
}
