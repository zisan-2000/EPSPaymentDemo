package com.example.epspaymentdemo.model

import kotlinx.serialization.Serializable

@Serializable
data class GetTokenResponse(
    val token: String? = null,
    val expireDate: String? = null,
    val errorMessage: String? = null,
    val errorCode: String? = null
)