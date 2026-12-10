package com.paypal.android.paypalpayments.compose

import android.app.Activity
import android.content.Intent
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.PayPalFinishStartResult
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class FinishAuthTabUnitTest {

    private val client = mockk<PayPalClient>()
    private val intent = mockk<Intent>()
    private val failure = PayPalFinishStartResult.Failure(mockk(relaxed = true), "order-id")

    @Test
    fun `RESULT_OK with a return link finishes checkout`() {
        val success = PayPalFinishStartResult.Success("order-id", "payer-id")
        every { client.finishStart(intent) } returns success

        assertSame(success, client.finishAuthTab(Activity.RESULT_OK, intent))
    }

    @Test
    fun `RESULT_OK without data fails`() {
        every { client.failAuthChallenge(any()) } returns failure

        assertSame(failure, client.finishAuthTab(Activity.RESULT_OK, null))
    }

    @Test
    fun `RESULT_OK with an unrecognised return link fails instead of no result`() {
        every { client.finishStart(intent) } returns PayPalFinishStartResult.NoResult
        every { client.failAuthChallenge(any()) } returns failure

        assertSame(failure, client.finishAuthTab(Activity.RESULT_OK, intent))
    }

    @Test
    fun `RESULT_CANCELED cancels`() {
        val canceled = PayPalFinishStartResult.Canceled("order-id")
        every { client.cancel() } returns canceled

        assertSame(canceled, client.finishAuthTab(Activity.RESULT_CANCELED, null))
    }

    @Test
    fun `other result codes fail with the result code in the description`() {
        listOf(
            2, // AuthTabIntent.RESULT_VERIFICATION_FAILED
            3, // AuthTabIntent.RESULT_VERIFICATION_TIMED_OUT
            -2 // AuthTabIntent.RESULT_UNKNOWN_CODE
        ).forEach { code ->
            val description = slot<String>()
            every { client.failAuthChallenge(capture(description)) } returns failure

            assertSame(failure, client.finishAuthTab(code, intent))
            assert(description.captured.contains("result code $code"))
        }
        verify(exactly = 0) { client.finishStart(any()) }
    }

    @Test
    fun `returns null when there is no session`() {
        every { client.finishStart(intent) } returns null
        every { client.failAuthChallenge(any()) } returns null

        assertNull(client.finishAuthTab(Activity.RESULT_OK, intent))
    }
}
