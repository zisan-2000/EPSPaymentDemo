package com.example.epspaymentdemo.storage

import android.content.Context
import com.example.epspaymentdemo.model.VerifyPaymentResponse
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FailedTransactionRecord(
    val merchantTransactionId: String,
    val expectedAmount: Double,
    val response: VerifyPaymentResponse,
    val verifiedAt: Long,
    val environment: String = "sandbox"
)

class PaymentStorage(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(
            "eps_payment_storage",
            Context.MODE_PRIVATE
        )

    fun saveTransaction(
        transactionId: String,
        amount: Double,
        callbackState: String = ""
    ): Boolean {

        return preferences.edit()
            .putString("transaction_id", transactionId)
            .putString("amount", amount.toString())
            .putString("callback_state", callbackState)
            .commit()
    }

    fun getTransactionId(): String {

        return try {
            preferences.getString("transaction_id", "").orEmpty()
        } catch (_: ClassCastException) {
            "" // Keep the record and require manual recovery.
        }
    }

    fun getAmount(): Double? {

        return try {
            preferences.getString("amount", null)?.toDoubleOrNull()
        } catch (_: ClassCastException) {
            null
        }
    }

    fun hasTransaction(): Boolean {

        // Partial or corrupt records must also block a new payment.
        return preferences.contains("transaction_id") || preferences.contains("amount")
    }

    fun getCallbackState(): String = try {
        preferences.getString("callback_state", "").orEmpty()
    } catch (_: ClassCastException) {
        ""
    }

    fun consumeCallbackState(): Boolean =
        preferences.edit().remove("callback_state").commit()

    // Sandbox evidence is retained even after the user clears the active attempt.
    fun archiveFailedTransaction(
        transactionId: String,
        amount: Double,
        response: VerifyPaymentResponse
    ): Boolean = preferences.edit().putString(
        "failed_transaction_$transactionId",
        Json.encodeToString(FailedTransactionRecord(transactionId, amount, response, System.currentTimeMillis()))
    ).commit()

    fun hasFailedTransaction(transactionId: String): Boolean =
        preferences.contains("failed_transaction_$transactionId")

    fun getFailedTransaction(transactionId: String): FailedTransactionRecord? = try {
        preferences.getString("failed_transaction_$transactionId", null)?.let {
            Json.decodeFromString<FailedTransactionRecord>(it)
        }
    } catch (_: Exception) {
        null
    }

    fun clearTransaction(): Boolean {

        return preferences.edit()
            .remove("transaction_id")
            .remove("amount")
            .remove("callback_state")
            .commit()
    }
}