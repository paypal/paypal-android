package com.paypal.android.corepayments.browserswitch

import android.net.Uri
import androidx.annotation.RestrictTo
import com.paypal.android.corepayments.ReturnToAppStrategy
import org.json.JSONObject

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class BrowserSwitchOptions(
    val targetUri: Uri,
    val requestCode: Int,
    val returnToAppStrategy: ReturnToAppStrategy,
    val metadata: JSONObject? = null
)
