
package com.example.epspaymentdemo.repository

import com.example.epspaymentdemo.config.EpsConfig
import com.example.epspaymentdemo.model.InitializePaymentRequest
import com.example.epspaymentdemo.model.InitializePaymentResponse
import com.example.epspaymentdemo.model.VerifyPaymentResponse
import com.example.epspaymentdemo.network.EpsApiService
import java.math.BigDecimal

data class PaymentVerificationResult(
    val status: String,
    val message: String,
    val response: VerifyPaymentResponse
)

object EpsRepository {

    // ========================================
    // START PAYMENT
    // ========================================

    suspend fun startPayment(
        request: InitializePaymentRequest
    ): InitializePaymentResponse {

        val authResponse = EpsApiService.getToken()

        val token = authResponse.token
            ?: throw IllegalStateException(
                "Authentication token not found"
            )

        return EpsApiService.initializePayment(
            request = request,
            token = token
        )
    }

    // ========================================
    // VERIFY PAYMENT
    // ========================================

    suspend fun verifyPayment(
        merchantTransactionId: String,
        expectedAmount: Double
    ): PaymentVerificationResult {

        // Get fresh authentication token
        val authResponse = EpsApiService.getToken()

        val token = authResponse.token
            ?: throw IllegalStateException(
                "Authentication token not found"
            )

        // Check transaction status
        val response = EpsApiService.verifyPayment(
            merchantTransactionId = merchantTransactionId,
            token = token
        )

        return evaluateVerification(response, merchantTransactionId, expectedAmount, EpsConfig.ENV)
    }

    /**
     * Sandbox policy based on observed exact "Fail" responses, not confirmed EPS finality.
     * Production and unknown statuses retain the conservative Pending fallback.
     */
    internal fun evaluateVerification(
        response: VerifyPaymentResponse,
        merchantTransactionId: String,
        expectedAmount: Double,
        environment: String
    ): PaymentVerificationResult {
        if (!expectedAmount.isFinite() || expectedAmount <= 0) {
            return PaymentVerificationResult("Pending", "Invalid expected amount.", response)
        }

        // Validate Transaction ID
        val isTransactionValid =
            response.merchantTransactionId ==
                    merchantTransactionId

        // Validate Payment Amount
        val actualAmount =
            response.totalAmount?.toBigDecimalOrNull()

        val requiredAmount =
            BigDecimal.valueOf(expectedAmount)

        val isAmountValid =
            actualAmount != null &&
                    actualAmount.compareTo(requiredAmount) == 0

        // Validate EPS errors
        val hasError =
            !response.errorCode.isNullOrBlank() ||
                    !response.errorMessage.isNullOrBlank()

        // Transaction or amount mismatch
        if (!isTransactionValid || !isAmountValid) {

            return PaymentVerificationResult(
                status = "Pending",
                message = "Transaction ID or amount mismatch.",
                response = response
            )
        }

        // Confirm successful payment
        if (response.status == "Success" && !hasError) {

            return PaymentVerificationResult(
                status = "Success",
                message = "Payment verified successfully.",
                response = response
            )
        }

        // Handle cancelled payment
        if (response.status == "Cancel" && !hasError) {

            return PaymentVerificationResult(
                status = "Cancelled",
                message = "EPS reported the payment as cancelled.",
                response = response
            )
        }

        if (environment == "sandbox" && response.status == "Fail" && !hasError) {
            return PaymentVerificationResult(
                status = "Failed",
                message = "EPS Sandbox reported Fail. Finality is not officially confirmed; retry requires explicit confirmation.",
                response = response
            )
        }

        // Unconfirmed payment status
        return PaymentVerificationResult(
            status = "Pending",
            message = "Payment status is not confirmed.",
            response = response
        )
    }
}
