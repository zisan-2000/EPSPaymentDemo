package com.example.epspaymentdemo.utils

import android.net.Uri
import com.example.epspaymentdemo.BuildConfig
import java.security.SecureRandom

object PaymentCallbacks {
    private val paths = setOf("/eps/success", "/eps/fail", "/eps/cancel")

    fun newState(): String = ByteArray(32).also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it) }

    fun url(kind: String, transactionId: String = "", state: String = ""): String {
        require("/eps/$kind" in paths)
        return Uri.Builder().scheme("https").authority(BuildConfig.EPS_CALLBACK_HOST)
            .path("/eps/$kind").apply {
                if (transactionId.isNotBlank()) appendQueryParameter("attempt", transactionId)
                if (state.isNotBlank()) appendQueryParameter("state", state)
            }.build().toString()
    }

    fun matches(uri: Uri?, transactionId: String, state: String): Boolean {
        if (uri == null || uri.toString().length > 8192 || state.isBlank() ||
            !transactionId.matches(Regex("[0-9]{10,30}"))) return false
        return try {
            uri.scheme == "https" && uri.host == BuildConfig.EPS_CALLBACK_HOST &&
                uri.port == -1 && uri.userInfo == null && uri.fragment == null &&
                uri.path in paths &&
                uri.getQueryParameters("attempt") == listOf(transactionId) &&
                uri.getQueryParameters("state") == listOf(state) &&
                listOf("MerchantTransactionId", "merchantTransactionId").all { key ->
                    uri.getQueryParameters(key).all { it == transactionId }
                }
        } catch (_: UnsupportedOperationException) {
            false
        }
    }
}
