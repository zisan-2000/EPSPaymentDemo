package com.example.epspaymentdemo.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class InitializePaymentResponse(

    @SerialName("TransactionId")
    val transactionId: String? = null,

    @SerialName("RedirectURL")
    val redirectUrl: String? = null,

    @SerialName("ErrorMessage")
    val errorMessage: String? = null,

    @SerialName("ErrorCode")
    val errorCode: String? = null
)