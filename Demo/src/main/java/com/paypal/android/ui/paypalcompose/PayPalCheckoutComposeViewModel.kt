package com.paypal.android.ui.paypalcompose

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paypal.android.api.model.OrderIntent
import com.paypal.android.api.model.PaymentMethodSelected
import com.paypal.android.api.services.SDKSampleServerAPI
import com.paypal.android.corepayments.CoreConfig
import com.paypal.android.customenvironment.CustomEnvironmentRepository
import com.paypal.android.fraudprotection.PayPalDataCollector
import com.paypal.android.fraudprotection.PayPalDataCollectorRequest
import com.paypal.android.models.OrderRequest
import com.paypal.android.paypalpayments.PayPalCheckoutFundingSource
import com.paypal.android.paypalpayments.PayPalClient
import com.paypal.android.paypalpayments.PayPalFinishStartResult
import com.paypal.android.paypalpayments.PayPalResultCallbackV2
import com.paypal.android.paypalpayments.PayPalUserAction
import com.paypal.android.paypalpayments.PayPalUserIdentity
import com.paypal.android.paypalpayments.compose.PayPalLauncherResultV2
import com.paypal.android.uishared.enums.StoreInVaultOption
import com.paypal.android.uishared.state.ActionState
import com.paypal.android.usecase.CompleteOrderUseCase
import com.paypal.android.usecase.CreateOrderUseCase
import com.paypal.android.ui.paypal.PayPalUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Holds demo state only. The auth tab launcher, which owns the PayPalClient, is created by the
 * composable via `rememberPayPalLauncher`.
 */
@HiltViewModel
class PayPalCheckoutComposeViewModel @Inject constructor(
    @ApplicationContext val applicationContext: Context,
    val createOrderUseCase: CreateOrderUseCase,
    val completeOrderUseCase: CompleteOrderUseCase,
    customEnvironmentRepository: CustomEnvironmentRepository,
) : ViewModel() {

    companion object {
        private val TAG = PayPalCheckoutComposeViewModel::class.qualifiedName
    }

    val coreConfig: CoreConfig = customEnvironmentRepository.getCoreConfig(
        CoreConfig(SDKSampleServerAPI.clientId, SDKSampleServerAPI.merchantId)
    )

    private val payPalDataCollector = PayPalDataCollector(coreConfig)
    private val paypalClient: PayPalClient = PayPalClient(applicationContext, coreConfig)

    private val _uiState = MutableStateFlow(PayPalUiState())
    val uiState = _uiState.asStateFlow()

    var intentOption: OrderIntent
        get() = _uiState.value.intentOption
        set(value) {
            _uiState.update { it.copy(intentOption = value) }
        }

    var shouldVault: StoreInVaultOption
        get() = _uiState.value.shouldVaultOption
        set(value) {
            _uiState.update { it.copy(shouldVaultOption = value) }
        }

    var paymentMethodOption: PayPalCheckoutFundingSource
        get() = _uiState.value.paymentMethodOption
        set(value) {
            _uiState.update { it.copy(paymentMethodOption = value) }
        }

    var amount: String
        get() = _uiState.value.amount
        set(value) {
            _uiState.update { it.copy(amount = value) }
        }

    var userIdentity: PayPalUserIdentity?
        get() = _uiState.value.userIdentity
        set(value) {
            _uiState.update { it.copy(userIdentity = value) }
        }

    var userAction: PayPalUserAction
        get() = _uiState.value.userAction
        set(value) {
            _uiState.update { it.copy(userAction = value) }
        }

    private var createOrderState
        get() = _uiState.value.createOrderState
        set(value) {
            _uiState.update { it.copy(createOrderState = value) }
        }

    private var payPalCheckoutState
        get() = _uiState.value.payPalCheckoutState
        set(value) {
            _uiState.update { it.copy(payPalCheckoutState = value) }
        }

    private var completeOrderState
        get() = _uiState.value.completeOrderState
        set(value) {
            _uiState.update { it.copy(completeOrderState = value) }
        }

    val createdOrderId: String?
        get() = (createOrderState as? ActionState.Success)?.value?.id

    fun createOrder() {
        viewModelScope.launch {
            createOrderState = ActionState.Loading
            val orderRequest = _uiState.value.run {
                OrderRequest(
                    intentOption,
                    shouldVaultOption == StoreInVaultOption.ON_SUCCESS,
                    amount,
                    paymentMethodOption.toPaymentMethodSelected()
                )
            }
            createOrderState = createOrderUseCase(orderRequest).mapToActionState()
        }
    }

    private fun PayPalCheckoutFundingSource.toPaymentMethodSelected(): PaymentMethodSelected =
        when (this) {
            PayPalCheckoutFundingSource.PAYPAL_CREDIT -> PaymentMethodSelected.PAYPAL_CREDIT
            PayPalCheckoutFundingSource.PAY_LATER -> PaymentMethodSelected.PAYPAL_PAY_LATER
            PayPalCheckoutFundingSource.PAYPAL -> PaymentMethodSelected.PAYPAL
        }

    fun onCheckoutStarting() {
        payPalCheckoutState = ActionState.Loading
    }

    fun onMissingOrder() {
        payPalCheckoutState = ActionState.Failure(Exception("Create an order to continue."))
    }

    fun onFinishStartV2(result: PayPalLauncherResultV2) =
        paypalClient.finishStart(Intent(Intent.ACTION_VIEW, result.data))?.let { payPalAuthResult ->
            when (payPalAuthResult) {
                is PayPalFinishStartResult.Success -> {
                    payPalCheckoutState = ActionState.Success(payPalAuthResult)
                }

                is PayPalFinishStartResult.Canceled -> {
                    val error = Exception("USER CANCELED")
                    payPalCheckoutState = ActionState.Failure(error)
                }

                is PayPalFinishStartResult.Failure -> {
                    Log.i(TAG, "Checkout Error: ${payPalAuthResult.error.errorDescription}")
                    payPalCheckoutState = ActionState.Failure(payPalAuthResult.error)
                }

                PayPalFinishStartResult.NoResult -> {
                    // no result; re-enable PayPal button so user can retry
                    payPalCheckoutState = ActionState.Idle
                }
            }
        }

    fun onFinishStartResult(result: PayPalFinishStartResult) {
        Log.d(TAG, "finishStart result: $result")
        when (result) {
            is PayPalFinishStartResult.Success ->
                payPalCheckoutState = ActionState.Success(result)

            is PayPalFinishStartResult.Canceled ->
                payPalCheckoutState = ActionState.Failure(Exception("USER CANCELED"))

            is PayPalFinishStartResult.Failure -> {
                Log.i(TAG, "Checkout Error: ${result.error.errorDescription}")
                payPalCheckoutState = ActionState.Failure(result.error)
            }

            PayPalFinishStartResult.NoResult -> payPalCheckoutState = ActionState.Idle
        }
    }

    fun completeOrder(context: Context) {
        val orderId = createdOrderId
        if (orderId == null) {
            completeOrderState = ActionState.Failure(Exception("Create an order to continue."))
        } else {
            viewModelScope.launch {
                completeOrderState = ActionState.Loading
                val cmid = payPalDataCollector.collectDeviceData(
                    context,
                    PayPalDataCollectorRequest(hasUserLocationConsent = false)
                )
                completeOrderState =
                    completeOrderUseCase(orderId, intentOption, cmid).mapToActionState()
            }
        }
    }

    fun requestPayPalAuthChallenge( callback: PayPalResultCallbackV2 ) {
        val orderId = createdOrderId
        paypalClient.startV2(orderId!!, callback)
    }
}
