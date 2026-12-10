package com.paypal.android.paypalpayments

import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import com.paypal.android.corepayments.BrowserSwitchRequestCodes.PAYPAL_CHECKOUT
import com.paypal.android.corepayments.BrowserSwitchRequestCodes.PAYPAL_VAULT
import com.paypal.android.corepayments.ReturnToAppStrategy
import com.paypal.android.corepayments.browserswitch.BrowserSwitchClient
import com.paypal.android.corepayments.browserswitch.BrowserSwitchOptions
import com.paypal.android.corepayments.browserswitch.BrowserSwitchPendingState
import com.paypal.android.corepayments.browserswitch.BrowserSwitchStartResult
import com.paypal.android.corepayments.model.TokenType
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import org.json.JSONObject
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import strikt.api.expectThat
import strikt.assertions.isEqualTo

@Suppress("LargeClass")
@RunWith(RobolectricTestRunner::class)
class PayPalAuthChallengeLauncherUnitTest {

    private lateinit var browserSwitchClient: BrowserSwitchClient
    private lateinit var sut: PayPalAuthChallengeLauncher

    // TODO: consider using androidx.test activity instead of mockk
    // Ref: https://robolectric.org/androidx_test/#activities
    private val activity: FragmentActivity = mockk(relaxed = true)
    private val intent = Intent()

    @Before
    fun beforeEach() {
        browserSwitchClient = mockk(relaxed = true)
    }

    @Test
    fun `launchPayPalCheckout() browser switches to SANDBOX PayPal web checkout`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://www.sandbox.paypal.com/checkoutnow"),
            "fake-order-id",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("fake-order-id")
            get { returnUrlScheme }.isEqualTo("com.example.app")
            get { targetUri }.isEqualTo(Uri.parse("https://www.sandbox.paypal.com/checkoutnow"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
        }
    }

    @Test
    fun `launchPayPalCheckout() browser switches to LIVE PayPal web checkout`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://www.paypal.com/checkoutnow"),
            "fake-order-id",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("fake-order-id")
            get { returnUrlScheme }.isEqualTo("com.example.app")
            get { targetUri }.isEqualTo(Uri.parse("https://www.paypal.com/checkoutnow"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
        }
    }

    @Test
    fun `launchPayPalCheckout() browser switches to PayPal Credit web checkout`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://www.paypal.com/checkoutnow"),
            "fake-order-id",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("fake-order-id")
            get { returnUrlScheme }.isEqualTo("com.example.app")
            get { targetUri }.isEqualTo(Uri.parse("https://www.paypal.com/checkoutnow"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
        }
    }

    @Test
    fun `launchPayPalCheckout() browser switches to PayPal Pay Later web checkout`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://www.paypal.com/checkoutnow"),
            "fake-order-id",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("fake-order-id")
            get { returnUrlScheme }.isEqualTo("com.example.app")
            get { targetUri }.isEqualTo(Uri.parse("https://www.paypal.com/checkoutnow"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
        }
    }

    @Test
    fun `launchPayPalCheckout() returns an error when it cannot browser switch`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val browserSwitchError = Exception("error message from browser switch")
        every {
            browserSwitchClient.start(context = any(), options = any<BrowserSwitchOptions>())
        } returns BrowserSwitchStartResult.Failure(browserSwitchError)

        val result = sut.launchWithUrl(
            activity,
            Uri.parse("https://www.sandbox.paypal.com/checkoutnow"),
            "fake-order-id",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            null
        )
                as PayPalPresentAuthChallengeResult.Failure
        assertEquals("error message from browser switch", result.error.errorDescription)
    }

    @Test
    fun `launchPayPalVault() browser switches to SANDBOX PayPal vault checkout`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://sandbox.paypal.com/agreements/approve"),
            "fake-setup-token",
            TokenType.VAULT_ID,
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("setup_token_id") }.isEqualTo("fake-setup-token")
            get { returnUrlScheme }.isEqualTo("com.example.app")
            get { targetUri }.isEqualTo(Uri.parse("https://sandbox.paypal.com/agreements/approve"))
            get { requestCode }.isEqualTo(PAYPAL_VAULT)
        }
    }

    @Test
    fun `launchPayPalVault() browser switches to LIVE PayPal vault checkout`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://paypal.com/agreements/approve"),
            "fake-setup-token",
            TokenType.VAULT_ID,
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("setup_token_id") }.isEqualTo("fake-setup-token")
            get { returnUrlScheme }.isEqualTo("com.example.app")
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/agreements/approve"))
            get { requestCode }.isEqualTo(PAYPAL_VAULT)
        }
    }

    @Test
    fun `launchPayPalVault() returns an error when it cannot browser switch`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val browserSwitchError = Exception("error message from browser switch")
        every {
            browserSwitchClient.start(context = any(), options = any<BrowserSwitchOptions>())
        } returns BrowserSwitchStartResult.Failure(browserSwitchError)

        val result = sut.launchWithUrl(
            activity,
            Uri.parse("https://www.sandbox.paypal.com/checkoutnow"),
            "fake-order-id",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            null
        )
                as PayPalPresentAuthChallengeResult.Failure
        assertEquals("error message from browser switch", result.error.errorDescription)
    }

    @Test
    fun `completeCheckoutAuthRequest() parses successful checkout result`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_CHECKOUT,
            returnUrlScheme = "com.example.app",
            appLinkUrl = null,
            metadata = createCheckoutMetadata("fake-order-id")
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = createCheckoutDeepLinkUrl("fake-payer-id")

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeCheckoutAuthRequest(intent, authState)
                as PayPalFinishStartResult.Success
        assertEquals("fake-order-id", result.orderId)
        assertEquals("fake-payer-id", result.payerId)
    }

    @Test
    fun `completeCheckoutAuthRequest() parses cancellation when Payer Id is blank and path is not a cancel path`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_CHECKOUT,
            returnUrlScheme = "com.example.app",
            appLinkUrl = null,
            metadata = createCheckoutMetadata("fake-order-id")
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = createCheckoutDeepLinkUrl("")

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeCheckoutAuthRequest(intent, authState)
                as PayPalFinishStartResult.Canceled
        assertEquals("fake-order-id", result.orderId)
    }

    @Test
    fun `completeCheckoutAuthRequest() parses checkout failure when Order Id is blank`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_CHECKOUT,
            returnUrlScheme = "com.example.app",
            appLinkUrl = null,
            metadata = createCheckoutMetadata("")
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = createCheckoutDeepLinkUrl("fake-payer-id")

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeCheckoutAuthRequest(intent, authState)
                as PayPalFinishStartResult.Failure
        val expectedDescription =
            "Result did not contain the expected data. Payer ID or Order ID is null."
        assertEquals(expectedDescription, result.error.errorDescription)
    }

    @Test
    fun `completeCheckoutAuthRequest() parses checkout failure when metadata is null`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_CHECKOUT,
            returnUrlScheme = "com.example.app",
            appLinkUrl = null,
            metadata = null
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = createCheckoutDeepLinkUrl("fake-payer-id")

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeCheckoutAuthRequest(intent, authState)
                as PayPalFinishStartResult.Failure
        val expectedDescription =
            "An unknown error occurred. Contact developer.paypal.com/support."
        assertEquals(expectedDescription, result.error.errorDescription)
    }

    @Test
    fun `completeCheckoutAuthRequest() parses cancellation when redirect matches the configured cancel url`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_CHECKOUT,
            returnUrlScheme = "com.example.app",
            appLinkUrl = null,
            metadata = createCheckoutMetadata("fake-order-id")
                .put("cancel_url", "com.example.app://testurl.com/checkout/cancel")
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = "com.example.app://testurl.com/checkout/cancel?PayerID=fake-payer-id".toUri()

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeCheckoutAuthRequest(intent, authState)
                as PayPalFinishStartResult.Canceled
        assertEquals("fake-order-id", result.orderId)
    }

    @Test
    fun `completeVaultAuthRequest() parses successful vault result`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_VAULT,
            returnUrlScheme = "com.example.app",
            appLinkUrl = null,
            metadata = createVaultMetadata("fake-setup-token-id")
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = createVaultDeepLinkUrl("fake-approval-session-id")

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeVaultAuthRequest(intent, authState)
                as PayPalFinishVaultResult.Success
        assertEquals("fake-approval-session-id", result.approvalSessionId)
    }

    @Test
    fun `completeVaultAuthRequest() parses cancellation when redirect matches the configured cancel url`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_VAULT,
            returnUrlScheme = "com.example.app",
            appLinkUrl = null,
            metadata = createVaultMetadata("fake-setup-token-id")
                .put("cancel_url", "com.example.app://testurl.com/checkout/cancel")
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data =
            "com.example.app://testurl.com/checkout/cancel?approval_session_id=fake-approval-session-id".toUri()

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeVaultAuthRequest(intent, authState)
        assertTrue(result is PayPalFinishVaultResult.Canceled)
    }

    @Test
    fun `completeVaultAuthRequest() parses cancellation for an app link cancel url without the word cancel`() {
        val cancelUrl = "https://example.com/paypal-void"
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_VAULT,
            returnUrlScheme = null,
            appLinkUrl = "https://example.com/paypal-return",
            metadata = createVaultMetadata("fake-setup-token-id").put("cancel_url", cancelUrl)
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = "$cancelUrl?approval_session_id=fake-approval-session-id".toUri()

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeVaultAuthRequest(intent, authState)
        assertTrue(result is PayPalFinishVaultResult.Canceled)
    }

    @Test
    fun `completeVaultAuthRequest() does not treat redirect as cancel when path differs from cancel url`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_VAULT,
            returnUrlScheme = null,
            appLinkUrl = "https://example.com/paypal-return",
            metadata = createVaultMetadata("fake-setup-token-id")
                .put("cancel_url", "https://example.com/paypal-void")
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = "https://example.com/paypal-return?approval_session_id=fake-approval-session-id".toUri()

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeVaultAuthRequest(intent, authState)
        assertTrue(result is PayPalFinishVaultResult.Success)
    }

    @Test
    fun `completeVaultAuthRequest() parses vault failure when approval session id is blank`() {
        val originalOptions = BrowserSwitchOptions(
            targetUri = "https://www.sandbox.paypal.com/checkoutnow".toUri(),
            requestCode = PAYPAL_VAULT,
            returnUrlScheme = "com.example.app",
            appLinkUrl = null,
            metadata = createVaultMetadata("fake-setup-token-id")
        )
        val authState = BrowserSwitchPendingState(originalOptions).toBase64EncodedJSON()
        intent.data = createVaultDeepLinkUrl("")

        sut = PayPalAuthChallengeLauncher(browserSwitchClient)
        val result = sut.completeVaultAuthRequest(intent, authState)
                as PayPalFinishVaultResult.Failure
        val expectedDescription =
            "Result did not contain the expected data. Payer ID or Order ID is null."
        assertEquals(expectedDescription, result.error.errorDescription)
    }

    private fun createCheckoutMetadata(orderId: String) = JSONObject()
        .put("order_id", orderId)

    private fun createCheckoutDeepLinkUrl(payerId: String) =
        Uri.parse("com.example.app://testurl.com/checkout?PayerID=$payerId")

    private fun createVaultMetadata(setupTokenId: String) = JSONObject()
        .put("setup_token_id", setupTokenId)

    private fun createVaultDeepLinkUrl(approvalSessionId: String) =
        Uri.parse("com.example.app://testurl.com/checkout?approval_session_id=$approvalSessionId")

    // LAUNCH WITH URL TESTS

    @Test
    fun `launchWithUrl() launches with ORDER_ID token type and correct request code`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://paypal.com/app-switch"),
            "order-123",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("custom_url_scheme"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("order-123")
            get { returnUrlScheme }.isEqualTo("custom_url_scheme")
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/app-switch"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
        }
    }

    @Test
    fun `launchWithUrl() launches with VAULT_ID token type and correct request code`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://paypal.com/vault-switch"),
            "setup-456",
            TokenType.VAULT_ID,
            ReturnToAppStrategy.CustomUrlScheme("custom_url_scheme"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("setup_token_id") }.isEqualTo("setup-456")
            get { returnUrlScheme }.isEqualTo("custom_url_scheme")
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/vault-switch"))
            get { requestCode }.isEqualTo(PAYPAL_VAULT)
        }
    }

    @Test
    fun `launchWithUrl() returns error when browser switch fails`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val browserSwitchError = Exception("error message from browser switch")
        every {
            browserSwitchClient.start(context = any(), options = any<BrowserSwitchOptions>())
        } returns BrowserSwitchStartResult.Failure(browserSwitchError)

        val result =
            sut.launchWithUrl(
                activity,
                Uri.parse("https://test.com"),
                "token-123",
                TokenType.ORDER_ID,
                ReturnToAppStrategy.CustomUrlScheme("custom_url_scheme"),
            null
            )
                    as PayPalPresentAuthChallengeResult.Failure
        assertEquals("error message from browser switch", result.error.errorDescription)
    }

    @Test
    fun `launchWithUrl() with AppLink sets appLinkUri and returnUrlScheme`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        val appLinkUrl = "https://example.com/return"
        sut.launchWithUrl(
            activity,
            Uri.parse("https://paypal.com/checkout"),
            "order-123",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.AppLink(appLinkUrl),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("order-123")
            get { returnUrlScheme }.isEqualTo(null)
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/checkout"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
            get { this.appLinkUrl }.isEqualTo(appLinkUrl)
        }
    }

    @Test
    fun `launchWithUrl() with null AppLink uses returnUrlScheme`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        sut.launchWithUrl(
            activity,
            Uri.parse("https://paypal.com/checkout"),
            "order-123",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("custom_url_scheme"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("order-123")
            get { returnUrlScheme }.isEqualTo("custom_url_scheme")
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/checkout"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
            get { appLinkUrl }.isEqualTo(null)
        }
    }

    @Test
    fun `launchWithUrl() with vault token and AppLink works correctly`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        val appLinkUrl = "https://example.com/vault/return"
        sut.launchWithUrl(
            activity,
            Uri.parse("https://paypal.com/vault"),
            "setup-456",
            TokenType.VAULT_ID,
            ReturnToAppStrategy.AppLink(appLinkUrl),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("setup_token_id") }.isEqualTo("setup-456")
            get { returnUrlScheme }.isEqualTo(null)
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/vault"))
            get { requestCode }.isEqualTo(PAYPAL_VAULT)
            get { this.appLinkUrl }.isEqualTo(appLinkUrl)
        }
    }

    @Test
    fun `launchWithUrl() with default parameters maintains backward compatibility`() {
        sut = PayPalAuthChallengeLauncher(browserSwitchClient)

        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activity, capture(slot))
        } returns BrowserSwitchStartResult.Success

        // Call with CustomUrlScheme
        sut.launchWithUrl(
            activity,
            Uri.parse("https://paypal.com/checkout"),
            "order-123",
            TokenType.ORDER_ID,
            ReturnToAppStrategy.CustomUrlScheme("custom_url_scheme"),
            null
        )

        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("order-123")
            get { returnUrlScheme }.isEqualTo("custom_url_scheme")
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/checkout"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
            get { appLinkUrl }.isEqualTo(null)
        }
    }

    // ACTIVITY RESULT LAUNCHER TESTS

    @Test
    fun `launchWithUrl() with activity result launcher launches auth tab successfully`() {
        val activityResultLauncher = mockk<ActivityResultLauncher<Intent>>(relaxed = true)
        sut = PayPalAuthChallengeLauncher(browserSwitchClient, activityResultLauncher)
        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activityResultLauncher, capture(slot), any())
        } returns BrowserSwitchStartResult.Success

        val result = sut.launchWithUrl(
            uri = Uri.parse("https://paypal.com/checkout"),
            token = "order-123",
            tokenType = TokenType.ORDER_ID,
            returnToAppStrategy = ReturnToAppStrategy.AppLink("https://example.com/return"),
            context = activity,
            cancelUrl = null
        )

        assertTrue(result is PayPalPresentAuthChallengeResult.Success)
        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("order-123")
            get { returnUrlScheme }.isEqualTo(null)
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/checkout"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
            get { appLinkUrl }.isEqualTo("https://example.com/return")
        }
    }

    @Test
    fun `launchWithUrl() with activity result launcher and vault token works correctly`() {
        val activityResultLauncher = mockk<ActivityResultLauncher<Intent>>(relaxed = true)
        sut = PayPalAuthChallengeLauncher(browserSwitchClient, activityResultLauncher)
        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activityResultLauncher, capture(slot), any())
        } returns BrowserSwitchStartResult.Success

        val result = sut.launchWithUrl(
            uri = Uri.parse("https://paypal.com/vault"),
            token = "setup-456",
            tokenType = TokenType.VAULT_ID,
            returnToAppStrategy = ReturnToAppStrategy.AppLink("https://example.com/vault/return"),
            context = activity,
            cancelUrl = null
        )

        assertTrue(result is PayPalPresentAuthChallengeResult.Success)
        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("setup_token_id") }.isEqualTo("setup-456")
            get { returnUrlScheme }.isEqualTo(null)
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/vault"))
            get { requestCode }.isEqualTo(PAYPAL_VAULT)
            get { appLinkUrl }.isEqualTo("https://example.com/vault/return")
        }
    }

    @Test
    fun `launchWithUrl() with activity result launcher returns error when browser switch fails`() {
        val activityResultLauncher = mockk<ActivityResultLauncher<Intent>>(relaxed = true)
        sut = PayPalAuthChallengeLauncher(browserSwitchClient, activityResultLauncher)
        val browserSwitchError = Exception("Auth tab launch failed")
        every {
            browserSwitchClient.start(activityResultLauncher, any(), any())
        } returns BrowserSwitchStartResult.Failure(browserSwitchError)

        val result = sut.launchWithUrl(
            uri = Uri.parse("https://paypal.com/checkout"),
            token = "order-123",
            tokenType = TokenType.ORDER_ID,
            returnToAppStrategy = ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            context = activity,
            cancelUrl = null
        ) as PayPalPresentAuthChallengeResult.Failure

        assertEquals("Auth tab launch failed", result.error.errorDescription)
    }

    @Test
    fun `launchWithUrl() with activity result launcher and custom url scheme uses returnUrlScheme`() {
        val activityResultLauncher = mockk<ActivityResultLauncher<Intent>>(relaxed = true)
        sut = PayPalAuthChallengeLauncher(browserSwitchClient, activityResultLauncher)
        val slot = slot<BrowserSwitchOptions>()
        every {
            browserSwitchClient.start(activityResultLauncher, capture(slot), any())
        } returns BrowserSwitchStartResult.Success

        val result = sut.launchWithUrl(
            uri = Uri.parse("https://paypal.com/checkout"),
            token = "order-123",
            tokenType = TokenType.ORDER_ID,
            returnToAppStrategy = ReturnToAppStrategy.CustomUrlScheme("com.example.app"),
            context = activity,
            cancelUrl = null
        )

        assertTrue(result is PayPalPresentAuthChallengeResult.Success)
        val browserSwitchOptions = slot.captured
        expectThat(browserSwitchOptions) {
            get { metadata?.get("order_id") }.isEqualTo("order-123")
            get { returnUrlScheme }.isEqualTo("com.example.app")
            get { targetUri }.isEqualTo(Uri.parse("https://paypal.com/checkout"))
            get { requestCode }.isEqualTo(PAYPAL_CHECKOUT)
            get { appLinkUrl }.isEqualTo(null)
        }
    }
}
