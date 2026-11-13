package com.paypal.android

import android.util.Log
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.paypal.android.paypalpayments.PayPalUserAction
import com.paypal.android.robots.DemoRobot
import com.paypal.android.robots.DeviceSettingsRobot
import com.paypal.android.uishared.enums.ReturnToAppStrategyOption
import com.paypal.android.uishared.enums.StoreInVaultOption
import com.paypal.android.utils.ReturnUrlScenario
import com.paypal.android.utils.TestConfig
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class PayPalCheckoutTest {

    companion object {
        private const val TAG = "PayPalCheckoutTest"
    }

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private val checkoutRobot by lazy { DemoRobot(composeTestRule) }
    private val deviceSettingsRobot = DeviceSettingsRobot()

    @Before
    fun setUp() {
        deviceSettingsRobot.disablePasswordManagers()
        deviceSettingsRobot.resetAppLinksToDefaults()
    }

    @After
    fun tearDown() {
        DemoConstants.resetReturnToAppUrlConfig()
        deviceSettingsRobot.resetAppLinksToDefaults()
    }

    @Test
    fun shouldCreateAndCheckoutOrderWith(
        @TestParameter("AUTHORIZE", "CAPTURE") intent: String,
        @TestParameter userAction: PayPalUserAction,
        @TestParameter storeInVaultOption: StoreInVaultOption,
        /*
          * Want to run CUSTOM_URL_SCHEME tests first to ensure app links are configured before they are executed
          * since app links configuration takes time, running CUSTOM_URL_SCHEME gives extra time
         */
        @TestParameter(
            "CUSTOM_URL_SCHEME",
            "APP_LINKS"
        ) returnToAppStrategy: ReturnToAppStrategyOption,
    ) {

        if (returnToAppStrategy == ReturnToAppStrategyOption.APP_LINKS) {
            deviceSettingsRobot.setupAppLinksForCurrentApp()
        }

        checkoutRobot
            .navigateToPayPalCheckout()
            .setUserAction(userAction)
            .setStoreInVaultOption(storeInVaultOption)
            .createOrder(intent)
            .startCheckoutWithLogin(TestConfig.TEST_EMAIL, TestConfig.TEST_PASSWORD)
            .completeOrder()

        Log.d(TAG, "✅ Test completed successfully!")
    }

    @Test
    fun shouldCheckoutWithReturnUrlScenario(
        @TestParameter scenario: ReturnUrlScenario,
        @TestParameter(
            "CUSTOM_URL_SCHEME",
            "APP_LINKS"
        ) returnToAppStrategy: ReturnToAppStrategyOption
    ) {
        scenario.apply()
        if (returnToAppStrategy == ReturnToAppStrategyOption.APP_LINKS) {
            deviceSettingsRobot.setupAppLinksForCurrentApp()
        }

        checkoutRobot
            .navigateToPayPalCheckout()
            .setUserAction(PayPalUserAction.CONTINUE)
            .setStoreInVaultOption(StoreInVaultOption.NO)
            .createOrder("CAPTURE")
            .startCheckoutWithLogin(TestConfig.TEST_EMAIL, TestConfig.TEST_PASSWORD)
            .completeOrder()

        Log.d(TAG, "✅ Checkout succeeded with $scenario / $returnToAppStrategy")
    }

    @Test
    fun shouldCancelCheckoutWith(
        @TestParameter scenario: ReturnUrlScenario,
        @TestParameter(
            "CUSTOM_URL_SCHEME",
            "APP_LINKS"
        ) returnToAppStrategy: ReturnToAppStrategyOption
    ) {
        scenario.apply()
        if (returnToAppStrategy == ReturnToAppStrategyOption.APP_LINKS) {
            deviceSettingsRobot.setupAppLinksForCurrentApp()
        }

        checkoutRobot
            .navigateToPayPalCheckout()
            .setUserAction(PayPalUserAction.CONTINUE)
            .setStoreInVaultOption(StoreInVaultOption.NO)
            .createOrder("CAPTURE")
            .startCheckoutAndCancel(TestConfig.TEST_EMAIL, TestConfig.TEST_PASSWORD)

        Log.d(TAG, "✅ Checkout cancel recognized with $scenario / $returnToAppStrategy")
    }
}
