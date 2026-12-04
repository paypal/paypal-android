package com.paypal.android.ui.paypalcompose

import android.content.Intent
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paypal.android.R
import com.paypal.android.corepayments.model.TokenType
import com.paypal.android.DemoConstants
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.compose.rememberPayPalAuthTabLauncher
import com.paypal.android.paypalpayments.compose.rememberPayPalClient
import com.paypal.android.ui.paypal.PayPalCheckoutResultView
import com.paypal.android.ui.paypal.PayPalUiState
import com.paypal.android.uishared.components.ActionButtonColumn
import com.paypal.android.uishared.components.AmountForm
import com.paypal.android.uishared.components.CreateOrderForm
import com.paypal.android.uishared.components.EnumOptionList
import com.paypal.android.uishared.components.ErrorView
import com.paypal.android.uishared.components.OrderView
import com.paypal.android.uishared.components.PayPalUserIdentityForm
import com.paypal.android.uishared.components.StepHeader
import com.paypal.android.uishared.components.StoreInVaultOptionForm
import com.paypal.android.uishared.state.ActionState
import com.paypal.android.uishared.state.CompletedActionState
import com.paypal.android.utils.OnLifecycleOwnerResumeEffect
import com.paypal.android.utils.OnNewIntentEffect
import com.paypal.android.utils.UIConstants
import com.paypal.android.utils.getActivityOrNull

private const val TAG = "PayPalCheckoutCompose"

@Composable
fun PayPalCheckoutComposeView(
    viewModel: PayPalCheckoutComposeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    LaunchedEffect(scrollState.maxValue) {
        if (uiState.createOrderState !is ActionState.Idle) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val payPalClient = rememberPayPalClient(viewModel.coreConfig)
    LaunchedEffect(payPalClient) {
        Log.d(TAG, "Auth tab supported on this device: ${payPalClient.isAuthTabSupported}")
    }
    val context = LocalContext.current
    val authTabLauncher = rememberPayPalAuthTabLauncher(payPalClient) { result ->
        Log.d(TAG, "Auth tab result: $result")
        viewModel.onFinishStartResult(result)
    }

    // Browsers without auth tab support return the result as a deep link instead of through the
    // launcher. finishStart is a no-op once a result has been consumed, so handling both is safe.
    OnLifecycleOwnerResumeEffect {
        context.getActivityOrNull()?.intent?.let { intent ->
            payPalClient.finishStart(intent)?.let { result ->
                Log.d(TAG, "Deep link on resume handled: $result")
                viewModel.onFinishStartResult(result)
            }
        }
    }
    OnNewIntentEffect { intent ->
        Log.d(TAG, "onNewIntent received: ${intent.data}")
        payPalClient.finishStart(intent)?.let { result ->
            Log.d(TAG, "Deep link on new intent handled: $result")
            viewModel.onFinishStartResult(result)
        }
    }

    val contentPadding = UIConstants.paddingMedium
    Column(
        verticalArrangement = UIConstants.spacingLarge,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = contentPadding)
            .verticalScroll(scrollState)
    ) {
        Step1CreateOrder(uiState, viewModel, payPalClient)
        if (uiState.isCreateOrderSuccessful) {
            Step2StartCheckout(uiState, viewModel, payPalClient, authTabLauncher)
        }
        if (uiState.isPayPalCheckoutSuccessful) {
            Step3CompleteOrder(uiState, viewModel)
        }
        Spacer(modifier = Modifier.size(contentPadding))
    }
}

@Composable
private fun Step1CreateOrder(
    uiState: PayPalUiState,
    viewModel: PayPalCheckoutComposeViewModel,
    payPalClient: PayPalClient
) {
    Column(verticalArrangement = UIConstants.spacingMedium) {
        StepHeader(stepNumber = 1, title = "Create an Order")
        PayPalUserIdentityForm(
            userIdentity = uiState.userIdentity,
            onUserIdentityChange = { value -> viewModel.userIdentity = value },
            modifier = Modifier.fillMaxWidth()
        )
        EnumOptionList(
            title = stringResource(R.string.user_action_title),
            stringArrayResId = R.array.user_action_options,
            onSelectedOptionChange = { value -> viewModel.userAction = value },
            selectedOption = uiState.userAction,
            modifier = Modifier.fillMaxWidth()
        )
        CreateOrderForm(
            orderIntent = uiState.intentOption,
            onOrderIntentChange = { value -> viewModel.intentOption = value },
        )
        EnumOptionList(
            title = stringResource(R.string.payment_method_title),
            stringArrayResId = R.array.pay_pal_funding_source_options,
            onSelectedOptionChange = { value -> viewModel.paymentMethodOption = value },
            selectedOption = uiState.paymentMethodOption,
            modifier = Modifier.fillMaxWidth()
        )
        StoreInVaultOptionForm(
            modifier = Modifier.fillMaxWidth(),
            shouldVault = uiState.shouldVaultOption,
            onShouldVaultChanged = { value -> viewModel.shouldVault = value }
        )
        AmountForm(
            amount = uiState.amount,
            onAmountChange = { value -> viewModel.amount = value },
            modifier = Modifier.fillMaxWidth()
        )
        ActionButtonColumn(
            defaultTitle = "CREATE ORDER",
            successTitle = "ORDER CREATED",
            state = uiState.createOrderState,
            onClick = {
                payPalClient.createPayPalSession(
                    tokenType = TokenType.ORDER_ID,
                    userIdentity = uiState.userIdentity,
                    urlConfig = DemoConstants.returnToAppUrlConfig,
                    userAction = uiState.userAction
                )
                viewModel.createOrder()
            },
            modifier = Modifier.fillMaxWidth()
        ) { state ->
            when (state) {
                is CompletedActionState.Failure -> ErrorView(error = state.value)
                is CompletedActionState.Success -> OrderView(order = state.value)
            }
        }
    }
}

@Composable
private fun Step2StartCheckout(
    uiState: PayPalUiState,
    viewModel: PayPalCheckoutComposeViewModel,
    payPalClient: PayPalClient,
    authTabLauncher: ActivityResultLauncher<Intent>
) {
    val context = LocalContext.current
    Column(verticalArrangement = UIConstants.spacingMedium) {
        StepHeader(stepNumber = 2, title = stringResource(R.string.launch_paypal))
        ActionButtonColumn(
            defaultTitle = "START CHECKOUT",
            successTitle = "CHECKOUT COMPLETE",
            state = uiState.payPalCheckoutState,
            onClick = {
                val activity = context.getActivityOrNull()
                val orderId = viewModel.createdOrderId
                when {
                    activity == null -> Unit
                    orderId == null -> viewModel.onMissingOrder()
                    else -> {
                        viewModel.onCheckoutStarting()
                        payPalClient.start(activity, orderId, authTabLauncher) { result ->
                            viewModel.onPresentAuthChallengeResult(result)
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { state ->
            when (state) {
                is CompletedActionState.Failure -> ErrorView(error = state.value)
                is CompletedActionState.Success -> state.value.run {
                    PayPalCheckoutResultView(orderId, payerId)
                }
            }
        }
    }
}

@Composable
private fun Step3CompleteOrder(
    uiState: PayPalUiState,
    viewModel: PayPalCheckoutComposeViewModel
) {
    val context = LocalContext.current
    Column(verticalArrangement = UIConstants.spacingMedium) {
        StepHeader(stepNumber = 3, title = "Complete Order")
        ActionButtonColumn(
            defaultTitle = "COMPLETE ORDER",
            successTitle = "ORDER COMPLETED",
            state = uiState.completeOrderState,
            onClick = { viewModel.completeOrder(context) },
            modifier = Modifier.fillMaxWidth()
        ) { state ->
            when (state) {
                is CompletedActionState.Failure -> ErrorView(error = state.value)
                is CompletedActionState.Success -> OrderView(order = state.value)
            }
        }
    }
}
