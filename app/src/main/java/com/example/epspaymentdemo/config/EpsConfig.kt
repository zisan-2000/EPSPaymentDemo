package com.example.epspaymentdemo.config

import com.example.epspaymentdemo.BuildConfig

object EpsConfig {

    val ENV = BuildConfig.EPS_ENV

    val BASE_URL = BuildConfig.EPS_BASE_URL

    val MERCHANT_ID = BuildConfig.EPS_MERCHANT_ID

    val STORE_ID = BuildConfig.EPS_STORE_ID

    val USERNAME = BuildConfig.EPS_USERNAME

    val PASSWORD = BuildConfig.EPS_PASSWORD

    val HASH_KEY = BuildConfig.EPS_HASH_KEY

    // API Endpoints
    const val GET_TOKEN = "/Auth/GetToken"

    const val INITIALIZE = "/EPSEngine/InitializeEPS"

    const val VERIFY = "/EPSEngine/CheckMerchantTransactionStatus"

    // Android Transaction Type (Sandbox-এ যাচাই করা হবে)
    const val TRANSACTION_TYPE_ID = 2

    const val TIMEOUT = 20_000L
}