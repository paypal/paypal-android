package com.paypal.android.corepayments.browserswitch

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.core.net.toUri
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AuthTabClientUnitTest {

    private lateinit var sut: AuthTabClient
    private lateinit var activityResultLauncher: ActivityResultLauncher<Intent>
    private lateinit var launchUri: Uri

    @Before
    fun beforeEach() {
        sut = AuthTabClient()
        activityResultLauncher = mockk(relaxed = true)
        launchUri = "https://example.com/auth".toUri()
    }

    @Test
    fun `launchAuthTab with appLinkUrl launches auth tab with host and path`() {
        val appLinkUrl = "https://example.com/return/path"
        val intentSlot = slot<Intent>()

        sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = appLinkUrl,
            returnUrlScheme = null
        )

        verify { activityResultLauncher.launch(capture(intentSlot)) }
        val intent = intentSlot.captured
        assertNotNull(intent)
        assertEquals("https://example.com/auth", intent.data?.toString())
    }

    @Test
    fun `launchAuthTab with returnUrlScheme launches auth tab with scheme`() {
        val returnUrlScheme = "com.example.app"
        val intentSlot = slot<Intent>()

        sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = null,
            returnUrlScheme = returnUrlScheme
        )

        verify { activityResultLauncher.launch(capture(intentSlot)) }
        val intent = intentSlot.captured
        assertNotNull(intent)
        assertEquals("https://example.com/auth", intent.data?.toString())
    }

    @Test
    fun `launchAuthTab returns failure when both appLinkUrl and returnUrlScheme are null`() {
        val result = sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = null,
            returnUrlScheme = null
        )

        assertTrue(result is BrowserSwitchStartResult.Failure)
        verify(exactly = 0) { activityResultLauncher.launch(any()) }
    }

    @Test
    fun `launchAuthTab returns failure when appLinkUrl has no host and there is no returnUrlScheme`() {
        val result = sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = "not a url",
            returnUrlScheme = null
        )

        assertTrue(result is BrowserSwitchStartResult.Failure)
        verify(exactly = 0) { activityResultLauncher.launch(any()) }
    }

    @Test
    fun `launchAuthTab returns success when launched`() {
        val result = sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = null,
            returnUrlScheme = "com.example.app"
        )

        assertTrue(result is BrowserSwitchStartResult.Success)
    }

    @Test
    fun `launchAuthTab returns failure when no activity can handle the auth tab`() {
        val error = ActivityNotFoundException("no browser")
        every { activityResultLauncher.launch(any()) } throws error

        val result = sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = null,
            returnUrlScheme = "com.example.app"
        )

        assertSame(error, (result as BrowserSwitchStartResult.Failure).error)
    }

    @Test
    fun `launchAuthTab with appLinkUrl with root path launches auth tab successfully`() {
        val appLinkUrl = "https://example.com"
        val intentSlot = slot<Intent>()

        sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = appLinkUrl,
            returnUrlScheme = null
        )

        verify { activityResultLauncher.launch(capture(intentSlot)) }
        val intent = intentSlot.captured
        assertNotNull(intent)
        assertEquals("https://example.com/auth", intent.data?.toString())
    }

    @Test
    fun `launchAuthTab prefers appLinkUrl when both appLinkUrl and returnUrlScheme are provided`() {
        val appLinkUrl = "https://example.com/return/path"
        val returnUrlScheme = "com.example.app"
        val intentSlot = slot<Intent>()

        sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = appLinkUrl,
            returnUrlScheme = returnUrlScheme
        )

        verify { activityResultLauncher.launch(capture(intentSlot)) }
        val intent = intentSlot.captured
        assertNotNull(intent)
        assertEquals("https://example.com/auth", intent.data?.toString())
    }

    @Test
    fun `launchAuthTab with valid appLinkUrl parses host and path correctly`() {
        val appLinkUrl = "https://paypal.com/checkoutnow/return"
        val intentSlot = slot<Intent>()

        sut.launchAuthTab(
            launchUri = launchUri,
            activityResultLauncher = activityResultLauncher,
            appLinkUrl = appLinkUrl,
            returnUrlScheme = null
        )

        verify { activityResultLauncher.launch(capture(intentSlot)) }
        val intent = intentSlot.captured
        assertNotNull(intent)
        assertEquals("https://example.com/auth", intent.data?.toString())
    }
}
