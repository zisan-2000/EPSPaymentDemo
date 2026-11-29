
package com.example.epspaymentdemo.viewmodel

import android.app.Application
import com.example.epspaymentdemo.config.EpsConfig
import android.net.Uri
import com.example.epspaymentdemo.utils.PaymentCallbacks
import android.os.SystemClock

import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope

import com.example.epspaymentdemo.model.InitializePaymentRequest
import com.example.epspaymentdemo.repository.EpsRepository
import com.example.epspaymentdemo.repository.PaymentVerificationResult
import com.example.epspaymentdemo.storage.PaymentStorage

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// ========================================
// PAYMENT UI STATE
// ========================================

data class PaymentUiState(

    val isLoading: Boolean = false,

    val isVerifying: Boolean = false,

    val status: String = "Idle",

    val message: String = "",

    val merchantTransactionId: String = "",

    val epsTransactionId: String = "",

    val redirectUrl: String = "",

    val responseTime: Long = 0L,

    val expectedAmount: Double = 1.00,

    val verifiedAmount: String = "",

    val gatewayStatus: String = "",

    val financialEntity: String = "",

    val transactionDate: String = "",

    val verificationResponseTime: Long = 0L
)

// ========================================
// PAYMENT VIEW MODEL
// ========================================

class PaymentViewModel @JvmOverloads constructor(
    application: Application,
    private val verifyTransaction: suspend (String, Double) -> PaymentVerificationResult =
        { id, amount -> EpsRepository.verifyPayment(id, amount) }
) : AndroidViewModel(application) {

    private val storage = PaymentStorage(application)

    private val _uiState =
        MutableStateFlow(PaymentUiState())

    val uiState = _uiState.asStateFlow()

    // Restore previous payment when app starts
    init {
        restoreTransaction()
    }

    // ========================================
    // RESTORE PREVIOUS TRANSACTION
    // ========================================

    private fun restoreTransaction() {

        if (!storage.hasTransaction()) return

        val transactionId =
            storage.getTransactionId()

        val amount =
            storage.getAmount()

        if (
            !transactionId.matches(Regex("[0-9]{10,30}")) ||
            amount == null ||
            !amount.isFinite() ||
            amount <= 0
        ) {

            _uiState.value = PaymentUiState(
                status = "RecoveryRequired",
                message = "Stored transaction data is invalid. Manual review required.",
                merchantTransactionId = transactionId
            )

            return
        }

        _uiState.value = PaymentUiState(

            status = "Pending",

            message =
                "Previous transaction restored. Verify payment before starting another attempt.",

            merchantTransactionId = transactionId,

            expectedAmount = amount
        )
    }

    // ========================================
    // INITIALIZE PAYMENT
    // ========================================

    fun startPayment(
        request: InitializePaymentRequest
    ) {

        // Prevent duplicate payment attempts
        if (
            _uiState.value.isLoading ||
            _uiState.value.isVerifying ||
            _uiState.value.merchantTransactionId.isNotBlank() ||
            storage.hasTransaction()
        ) return

        // Validate transaction information
        if (
            !request.merchantTransactionId.matches(
                Regex("[0-9]{10,30}")
            ) ||
            !request.totalAmount.isFinite() ||
            request.totalAmount <= 0
        ) {

            _uiState.value = PaymentUiState(
                status = "Error",
                message = "Invalid transaction information."
            )

            return
        }

        if (storage.hasFailedTransaction(request.merchantTransactionId)) {
            _uiState.value = PaymentUiState(
                status = "Error",
                message = "This transaction ID was already used. Generate a new merchant transaction ID."
            )
            return
        }

        val callbackState = PaymentCallbacks.newState()
        val callbackRequest = request.copy(
            successUrl = PaymentCallbacks.url("success", request.merchantTransactionId, callbackState),
            failUrl = PaymentCallbacks.url("fail", request.merchantTransactionId, callbackState),
            cancelUrl = PaymentCallbacks.url("cancel", request.merchantTransactionId, callbackState)
        )

        // Save transaction BEFORE sending API request
        val saved = storage.saveTransaction(
            transactionId = request.merchantTransactionId,
            amount = request.totalAmount,
            callbackState = callbackState
        )

        if (!saved) {

            _uiState.value = PaymentUiState(
                status = "Error",
                message = "Could not save transaction. Payment was not initiated."
            )

            return
        }

        _uiState.value = PaymentUiState(

            isLoading = true,

            status = "Initializing",

            message = "Connecting to EPS Sandbox...",

            merchantTransactionId =
                request.merchantTransactionId,

            expectedAmount = request.totalAmount
        )

        viewModelScope.launch {

            val startTime =
                SystemClock.elapsedRealtime()

            try {

                val response =
                    EpsRepository.startPayment(callbackRequest)

                _uiState.value = _uiState.value.copy(

                    isLoading = false,

                    status = "Initialized",

                    message =
                        "Payment initialized successfully",

                    epsTransactionId =
                        response.transactionId.orEmpty(),

                    redirectUrl =
                        response.redirectUrl.orEmpty(),

                    responseTime =
                        SystemClock.elapsedRealtime() -
                                startTime
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                _uiState.value = _uiState.value.copy(

                    isLoading = false,

                    status = "Pending",

                    message =
                        "Initialization not confirmed. Transaction saved. Verify before retrying.",

                    responseTime =
                        SystemClock.elapsedRealtime() -
                                startTime
                )
            }
        }
    }

    // Browser close/return is only a reason to verify, never a payment outcome.
    // Consume the URL once opened; without a documented expiry it cannot be safely reused.
    fun onGatewayOpened() {
        val state = _uiState.value
        if (state.status != "Initialized" || state.isLoading || state.isVerifying) return
        _uiState.value = state.copy(
            status = "Pending",
            redirectUrl = "",
            message = "Gateway opened. Return to the app to verify payment."
        )
    }

    fun handleCallback(uri: Uri?): Boolean {
        val state = _uiState.value
        if (state.status == "RecoveryRequired" ||
            !PaymentCallbacks.matches(uri, state.merchantTransactionId, storage.getCallbackState())) return false
        if (!storage.consumeCallbackState()) return false
        // Callback fields never supply the amount or payment outcome.
        // Bypass only the resume cooldown; verifyPayment retains its in-flight guard.
        if (state.status != "Success") {
            _uiState.value = state.copy(redirectUrl = "")
            verifyPayment()
        }
        return true
    }

    private var lastAutomaticVerification: Long? = null

    fun onAppResumed() {
        val state = _uiState.value
        if (state.status != "Pending" || state.isLoading || state.isVerifying ||
            state.merchantTransactionId.isBlank()) return
        val now = SystemClock.elapsedRealtime()
        // Avoid repeated requests on rapid foreground transitions. This is not session expiry.
        if (lastAutomaticVerification?.let { now - it < 30_000L } == true) return
        lastAutomaticVerification = now
        verifyPayment()
    }

    // ========================================
    // VERIFY PAYMENT
    // ========================================

    fun verifyPayment() {

        val currentState = _uiState.value

        if (
            currentState.isLoading ||
            currentState.isVerifying ||
            currentState.merchantTransactionId.isBlank() ||
            currentState.status == "Success" ||
            currentState.status == "RecoveryRequired"
        ) return

        val transactionId =
            currentState.merchantTransactionId

        val expectedAmount =
            currentState.expectedAmount

        _uiState.value = currentState.copy(

            isVerifying = true,

            status = "Verifying",

            message = "Checking payment status with EPS...",

            gatewayStatus = "",

            verifiedAmount = "",

            financialEntity = "",

            transactionDate = "",

            verificationResponseTime = 0L
        )

        viewModelScope.launch {

            val startTime =
                SystemClock.elapsedRealtime()

            try {

                val result =
                    verifyTransaction(transactionId, expectedAmount)

                if (result.status == "Failed" &&
                    !storage.archiveFailedTransaction(transactionId, expectedAmount, result.response)) {
                    throw IllegalStateException("Could not retain failed transaction evidence")
                }

                _uiState.value = _uiState.value.copy(

                    isVerifying = false,

                    status = result.status,

                    message = result.message,

                    gatewayStatus =
                        result.response.status.orEmpty(),

                    verifiedAmount =
                        if (result.status == "Success") {
                            result.response.totalAmount.orEmpty()
                        } else {
                            ""
                        },

                    financialEntity =
                        result.response.financialEntity.orEmpty(),

                    transactionDate =
                        result.response.transactionDate.orEmpty(),

                    verificationResponseTime =
                        SystemClock.elapsedRealtime() -
                                startTime
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                _uiState.value = _uiState.value.copy(

                    isVerifying = false,

                    status = "Pending",

                    message =
                        "Verification unavailable. Saved transaction is retained.",

                    verificationResponseTime =
                        SystemClock.elapsedRealtime() -
                                startTime
                )
            }
        }
    }

    // ========================================
// RESET VERIFIED PAYMENT
// ========================================

    fun resetPayment(
        cancellationConfirmed: Boolean = false,
        failedConfirmed: Boolean = false
    ) {

        val currentState = _uiState.value

        // Block reset during API requests
        if (
            currentState.isLoading ||
            currentState.isVerifying
        ) return

        // Explicit Sandbox-only override; EPS has not confirmed Fail finality.
        // An archived verification record is required before clearing the active attempt.
        val failedRecord = storage.getFailedTransaction(currentState.merchantTransactionId)
        val canResetSandboxFailure =
            EpsConfig.ENV == "sandbox" && currentState.status == "Failed" && failedConfirmed &&
                failedRecord?.merchantTransactionId == currentState.merchantTransactionId &&
                failedRecord.expectedAmount == currentState.expectedAmount

        // Allow reset only after confirmed resolution or the explicit Sandbox override.
        val canReset =
            currentState.status == "Success" ||
                    (
                            currentState.status == "Cancelled" &&
                                    cancellationConfirmed
                            ) || canResetSandboxFailure

        if (!canReset) {

            _uiState.value = currentState.copy(
                message = "Resolve the current transaction before starting another payment."
            )

            return
        }

        // Clear saved transaction
        val cleared = storage.clearTransaction()

        if (!cleared) {

            _uiState.value = currentState.copy(
                message = "Could not clear saved transaction."
            )

            return
        }

        // Reset UI state
        lastAutomaticVerification = null
        _uiState.value = PaymentUiState()
    }
}
