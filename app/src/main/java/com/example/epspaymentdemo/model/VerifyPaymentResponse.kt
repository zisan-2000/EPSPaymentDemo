package com.example.epspaymentdemo.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class VerifyPaymentResponse(

    @SerialName("MerchantTransactionId")
    val merchantTransactionId: String? = null,

    @SerialName("Status")
    val status: String? = null,

    @SerialName("TotalAmount")
    val totalAmount: String? = null,

    @SerialName("TransactionDate")
    val transactionDate: String? = null,

    @SerialName("TransactionType")
    val transactionType: String? = null,

    @SerialName("FinancialEntity")
    val financialEntity: String? = null,

    @SerialName("ErrorCode")
    val errorCode: String? = null,

    @SerialName("ErrorMessage")
    val errorMessage: String? = null
)