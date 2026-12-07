package com.paypal.android.utils

import android.app.UiAutomation
import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import androidx.test.uiautomator.Configurator

/** Keeps accessibility services alive so Chromium browsers expose web content to UiAutomator. */
class AccessibilityAwareTestRunner : AndroidJUnitRunner() {
    override fun onCreate(arguments: Bundle?) {
        Configurator.getInstance().uiAutomationFlags =
            UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        super.onCreate(arguments)
    }
}
