package com.example.epspaymentdemo.network

import com.example.epspaymentdemo.config.EpsConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object EpsHttpClient {

    val client = HttpClient(OkHttp) {

        // JSON Request and Response
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                prettyPrint = true
            })
        }

        // Request Timeout
        install(HttpTimeout) {
            requestTimeoutMillis = EpsConfig.TIMEOUT
            connectTimeoutMillis = EpsConfig.TIMEOUT
            socketTimeoutMillis = EpsConfig.TIMEOUT
        }

        // Prevent automatic redirects for API requests
        followRedirects = false

        // Handle HTTP errors manually
        expectSuccess = false
    }
}