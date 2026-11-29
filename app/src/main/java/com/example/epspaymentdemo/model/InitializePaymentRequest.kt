package com.example.epspaymentdemo.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class InitializePaymentRequest(

    val merchantId: String,

    val storeId: String,

    @SerialName("CustomerOrderId")
    val customerOrderId: String,

    val merchantTransactionId: String,

    val transactionTypeId: Int,

    val totalAmount: Double,

    val successUrl: String,

    val failUrl: String,

    val cancelUrl: String,

    val customerName: String,

    val customerEmail: String,

    val customerAddress: String,

    val customerCity: String,

    val customerState: String,

    val customerPostcode: String,

    val customerCountry: String,

    val customerPhone: String,

    val productName: String
)