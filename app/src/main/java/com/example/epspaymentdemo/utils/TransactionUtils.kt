package com.example.epspaymentdemo.utils

import java.security.SecureRandom

object TransactionUtils {

    private val random = SecureRandom()

    fun generateTransactionId(): String {

        val timestamp = System.currentTimeMillis()

        val randomDigits = (1..10).joinToString("") {
            random.nextInt(10).toString()
        }

        return "$timestamp$randomDigits"
    }
}