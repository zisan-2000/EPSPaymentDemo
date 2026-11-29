
package com.example.epspaymentdemo.network

import android.net.Uri

import com.example.epspaymentdemo.config.EpsConfig
import com.example.epspaymentdemo.model.GetTokenRequest
import com.example.epspaymentdemo.model.GetTokenResponse
import com.example.epspaymentdemo.model.InitializePaymentRequest
import com.example.epspaymentdemo.model.InitializePaymentResponse
import com.example.epspaymentdemo.model.VerifyPaymentResponse
import com.example.epspaymentdemo.utils.HashUtils

import io.ktor.client.call.body
import io.ktor.client.request.*
import io.ktor.http.*

object EpsApiService {

    private val client = EpsHttpClient.client

    // ========================================
    // SANDBOX CONFIGURATION VALIDATION
    // ========================================

    private fun validateSandboxConfig() {

        require(EpsConfig.ENV == "sandbox") {
            "Only EPS Sandbox is allowed"
        }

        require(
            EpsConfig.BASE_URL ==
                    "https://sandboxpgapi.eps.com.bd/v1"
        ) {
            "Invalid EPS Sandbox Base URL"
        }
    }

    // ========================================
    // API 01 - GET TOKEN
    // ========================================

    suspend fun getToken(): GetTokenResponse {

        validateSandboxConfig()

        // Generate x-hash using username
        val hash = HashUtils.generateHash(
            EpsConfig.USERNAME
        )

        // Create request body
        val request = GetTokenRequest(
            userName = EpsConfig.USERNAME,
            password = EpsConfig.PASSWORD
        )

        // Send POST request
        val response = client.post(
            EpsConfig.BASE_URL + EpsConfig.GET_TOKEN
        ) {

            contentType(ContentType.Application.Json)

            header("x-hash", hash)

            setBody(request)
        }

        // Validate HTTP response
        if (!response.status.isSuccess()) {

            throw IllegalStateException(
                "EPS Authentication HTTP Error: ${response.status.value}"
            )
        }

        // Parse JSON response
        val result = response.body<GetTokenResponse>()

        // Validate authentication response
        if (
            result.token.isNullOrBlank() ||
            !result.errorCode.isNullOrBlank() ||
            !result.errorMessage.isNullOrBlank()
        ) {

            throw IllegalStateException(
                "EPS Authentication Failed"
            )
        }

        return result
    }

    // ========================================
    // API 02 - INITIALIZE PAYMENT
    // ========================================

    suspend fun initializePayment(
        request: InitializePaymentRequest,
        token: String
    ): InitializePaymentResponse {

        validateSandboxConfig()

        require(token.isNotBlank()) {
            "Authentication token is missing"
        }

        require(
            request.merchantTransactionId.matches(
                Regex("[0-9]{10,30}")
            )
        ) {
            "Invalid Merchant Transaction ID"
        }

        // Generate x-hash using Transaction ID
        val hash = HashUtils.generateHash(
            request.merchantTransactionId
        )

        // Send POST request
        val response = client.post(
            EpsConfig.BASE_URL + EpsConfig.INITIALIZE
        ) {

            contentType(ContentType.Application.Json)

            header("x-hash", hash)

            header(
                HttpHeaders.Authorization,
                "Bearer $token"
            )

            setBody(request)
        }

        // Validate HTTP response
        if (!response.status.isSuccess()) {

            throw IllegalStateException(
                "EPS Initialization HTTP Error: ${response.status.value}"
            )
        }

        // Parse JSON response
        val result =
            response.body<InitializePaymentResponse>()

        // Validate EPS response
        if (
            !result.errorCode.isNullOrBlank() ||
            !result.errorMessage.isNullOrBlank() ||
            result.redirectUrl.isNullOrBlank()
        ) {

            throw IllegalStateException(
                "Payment initialization not confirmed. Verify before retrying."
            )
        }

        // Validate Redirect URL
        val uri = Uri.parse(result.redirectUrl)

        val host = uri.host
            .orEmpty()
            .lowercase()

        require(
            uri.scheme == "https" &&
                    uri.userInfo == null &&
                    (
                            host == "eps.com.bd" ||
                                    host.endsWith(".eps.com.bd")
                            )
        ) {
            "Invalid EPS Redirect URL"
        }

        return result
    }

    // ========================================
    // API 03 - VERIFY TRANSACTION
    // ========================================

    suspend fun verifyPayment(
        merchantTransactionId: String,
        token: String
    ): VerifyPaymentResponse {

        validateSandboxConfig()

        require(token.isNotBlank()) {
            "Authentication token is missing"
        }

        // Validate Merchant Transaction ID
        require(
            merchantTransactionId.matches(
                Regex("[0-9]{10,30}")
            )
        ) {
            "Invalid Merchant Transaction ID"
        }

        // Generate x-hash using Transaction ID
        val hash = HashUtils.generateHash(
            merchantTransactionId
        )

        // Send GET request
        val response = client.get(
            EpsConfig.BASE_URL + EpsConfig.VERIFY
        ) {

            header("x-hash", hash)

            header(
                HttpHeaders.Authorization,
                "Bearer $token"
            )

            parameter(
                "merchantTransactionId",
                merchantTransactionId
            )
        }

        // Validate HTTP response
        if (!response.status.isSuccess()) {

            throw IllegalStateException(
                "EPS Verification HTTP Error: ${response.status.value}"
            )
        }

        // Parse JSON response
        return response.body<VerifyPaymentResponse>()
    }
}
