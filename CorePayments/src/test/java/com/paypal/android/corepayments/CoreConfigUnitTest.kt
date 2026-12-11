package com.paypal.android.corepayments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreConfigUnitTest {

    @Test
    fun `it should default to SANDBOX environment`() {
        val sut = CoreConfig("fake-client-id", "fake-merchant-id")
        assertEquals(CoreEnvironment.SANDBOX, sut.coreEnvironment)
    }

    // TEST TO SEE IF COVERAGE REPORT UPDATES
    fun `it should test kover`() {
        assertTrue(true)
    }
}
