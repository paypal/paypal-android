package com.paypal.android.corepayments.browserswitch

import android.util.Base64
import androidx.annotation.RestrictTo
import androidx.core.net.toUri
import com.paypal.android.corepayments.ReturnToAppStrategy
import org.json.JSONObject
import java.nio.charset.StandardCharsets

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class BrowserSwitchPendingState(val originalOptions: BrowserSwitchOptions) {

    fun toBase64EncodedJSON(): String {
        val json = JSONObject()
            .put(KEY_TARGET_URI, originalOptions.targetUri)
            .put(KEY_REQUEST_CODE, originalOptions.requestCode)
            .putOpt(KEY_METADATA, originalOptions.metadata)
        // The keys are kept as-is so state saved by earlier SDK versions can still be restored.
        when (val strategy = originalOptions.returnToAppStrategy) {
            is ReturnToAppStrategy.CustomUrlScheme -> json.put(KEY_RETURN_URL_SCHEME, strategy.urlScheme)
            is ReturnToAppStrategy.AppLink -> json.put(KEY_APP_LINK_URL, strategy.appLinkUrl)
        }
        val jsonBytes: ByteArray? = json.toString().toByteArray(StandardCharsets.UTF_8)
        val flags = Base64.DEFAULT or Base64.NO_WRAP
        return Base64.encodeToString(jsonBytes, flags)
    }

    @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
    companion object {

        const val KEY_TARGET_URI = "targetUri"
        const val KEY_REQUEST_CODE = "requestCode"
        const val KEY_RETURN_URL_SCHEME = "returnUrlScheme"
        const val KEY_APP_LINK_URL = "appLinkUrl"
        const val KEY_METADATA = "metadata"

        fun fromBase64(base64EncodedJSON: String): BrowserSwitchPendingState? {
            val data = Base64.decode(base64EncodedJSON, Base64.DEFAULT)
            val requestJSONString = String(data, StandardCharsets.UTF_8)
            val json = JSONObject(requestJSONString)
            val appLinkUrl = json.optString(KEY_APP_LINK_URL).takeIf { it.isNotBlank() }
            val returnUrlScheme = json.optString(KEY_RETURN_URL_SCHEME).takeIf { it.isNotBlank() }
            val returnToAppStrategy = appLinkUrl?.let { ReturnToAppStrategy.AppLink(it) }
                ?: returnUrlScheme?.let { ReturnToAppStrategy.CustomUrlScheme(it) }
                ?: return null
            val options = BrowserSwitchOptions(
                targetUri = json.getString(KEY_TARGET_URI).toUri(),
                requestCode = json.getInt(KEY_REQUEST_CODE),
                returnToAppStrategy = returnToAppStrategy,
                metadata = json.optJSONObject(KEY_METADATA)
            )
            return BrowserSwitchPendingState(options)
        }
    }
}
