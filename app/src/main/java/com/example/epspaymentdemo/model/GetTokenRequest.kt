package com.example.epspaymentdemo.model

import kotlinx.serialization.Serializable

@Serializable
data class GetTokenRequest(
    val userName: String,
    val password: String
)