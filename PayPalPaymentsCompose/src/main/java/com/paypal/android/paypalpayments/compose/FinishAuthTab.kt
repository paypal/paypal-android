package com.paypal.android.paypalpayments.compose

import android.app.Activity
import android.content.Intent
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.PayPalFinishStartResult

/**
 * Completes the checkout session from the result of an Auth Tab. The Auth Tab has already closed,
 * so every result other than "no session" resolves to a final result.
 *
 * @param resultCode The Auth Tab result code (`AuthTabIntent.RESULT_*`, where OK and CANCELED match
 * [Activity.RESULT_OK] and [Activity.RESULT_CANCELED]).
 * @param data The Auth Tab result intent, which holds the return link for `RESULT_OK`.
 * @return [PayPalFinishStartResult.Success] for `RESULT_OK` with a valid return link,
 * [PayPalFinishStartResult.Canceled] for `RESULT_CANCELED` and a [PayPalFinishStartResult.Failure]
 * for anything else. Returns `null` only if there is no checkout session in progress.
 */
internal fun PayPalClient.finishAuthTab(resultCode: Int, data: Intent?): PayPalFinishStartResult? =
    when (resultCode) {
        Activity.RESULT_OK -> finishWithReturnLinkOrFail(data)
        Activity.RESULT_CANCELED -> cancel()
        else -> failAuthChallenge("Auth Tab closed with an unexpected result (result code $resultCode).")
    }

private fun PayPalClient.finishWithReturnLinkOrFail(data: Intent?): PayPalFinishStartResult? {
    val result = data?.let(::finishStart)
    return if (result == null || result == PayPalFinishStartResult.NoResult) {
        failAuthChallenge("Auth Tab returned without a valid return URL.")
    } else {
        result
    }
}
