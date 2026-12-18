package com.paypal.android.ui.features

import androidx.annotation.StringRes
import com.paypal.android.R
import com.paypal.android.ui.DemoAppDestinations

enum class Feature(@StringRes val stringRes: Int, val routeName: String) {
    CARD_APPROVE_ORDER(R.string.feature_approve_order, DemoAppDestinations.CARD_APPROVE_ORDER),
    CARD_VAULT(R.string.feature_vault, DemoAppDestinations.CARD_VAULT),
    PAYPAL_CHECKOUT(R.string.feature_paypal_checkout, DemoAppDestinations.PAYPAL_CHECKOUT),
    PAYPAL_CHECKOUT_COMPOSE(
        R.string.feature_paypal_checkout_compose,
        DemoAppDestinations.PAYPAL_CHECKOUT_COMPOSE
    ),
    PAYPAL_VAULT(R.string.feature_paypal_vault, DemoAppDestinations.PAYPAL_VAULT),
    PAYPAL_BUTTONS(R.string.feature_paypal_buttons, DemoAppDestinations.PAYPAL_BUTTONS),
    PAYPAL_STATIC_BUTTONS(
        R.string.feature_paypal_static_buttons,
        DemoAppDestinations.PAYPAL_STATIC_BUTTONS
    ),
    PAY_WITH_VENMO(R.string.feature_pay_with_venmo, DemoAppDestinations.PAY_WITH_VENMO)
}
