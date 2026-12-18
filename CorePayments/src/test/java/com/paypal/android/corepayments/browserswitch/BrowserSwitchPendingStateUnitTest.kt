package com.paypal.android.corepayments.browserswitch

import android.util.Base64
import androidx.core.net.toUri
import com.paypal.android.corepayments.ReturnToAppStrategy
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BrowserSwitchPendingStateUnitTest {

    private val targetUri = "https://example.com/auth".toUri()

    @Test
    fun `round trips a custom url scheme strategy`() {
        val options = BrowserSwitchOptions(targetUri, 1, ReturnToAppStrategy.CustomUrlScheme("com.example.app"))

        val restored = BrowserSwitchPendingState.fromBase64(
            BrowserSwitchPendingState(options).toBase64EncodedJSON()
        )

        assertEquals(options, restored?.originalOptions)
    }

    @Test
    fun `round trips an app link strategy`() {
        val options = BrowserSwitchOptions(targetUri, 1, ReturnToAppStrategy.AppLink("https://example.com/return"))

        val restored = BrowserSwitchPendingState.fromBase64(
            BrowserSwitchPendingState(options).toBase64EncodedJSON()
        )

        assertEquals(options, restored?.originalOptions)
    }

    @Test
    fun `writes the legacy json keys`() {
        val appLink = BrowserSwitchOptions(targetUri, 1, ReturnToAppStrategy.AppLink("https://example.com/return"))
        val scheme = BrowserSwitchOptions(targetUri, 1, ReturnToAppStrategy.CustomUrlScheme("com.example.app"))

        val appLinkJson = decode(BrowserSwitchPendingState(appLink).toBase64EncodedJSON())
        val schemeJson = decode(BrowserSwitchPendingState(scheme).toBase64EncodedJSON())

        assertEquals("https://example.com/return", appLinkJson.getString("appLinkUrl"))
        assertEquals(false, appLinkJson.has("returnUrlScheme"))
        assertEquals("com.example.app", schemeJson.getString("returnUrlScheme"))
        assertEquals(false, schemeJson.has("appLinkUrl"))
    }

    @Test
    fun `restores state saved by an earlier version with blank values for the unused key`() {
        val legacy = JSONObject()
            .put("targetUri", targetUri)
            .put("requestCode", 1)
            .put("returnUrlScheme", "com.example.app")
            .put("appLinkUrl", "")

        val restored = BrowserSwitchPendingState.fromBase64(encode(legacy))

        assertEquals(
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            restored?.originalOptions?.returnToAppStrategy
        )
    }

    @Test
    fun `returns null when neither return key is present`() {
        val json = JSONObject().put("targetUri", targetUri).put("requestCode", 1)

        assertNull(BrowserSwitchPendingState.fromBase64(encode(json)))
    }

    private fun encode(json: JSONObject) =
        Base64.encodeToString(json.toString().toByteArray(), Base64.DEFAULT or Base64.NO_WRAP)

    private fun decode(base64: String) = JSONObject(String(Base64.decode(base64, Base64.DEFAULT)))
}
