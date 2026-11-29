package com.example.epspaymentdemo.utils

import android.util.Base64
import com.example.epspaymentdemo.config.EpsConfig
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object HashUtils {

    fun generateHash(input: String): String {

        val mac = Mac.getInstance("HmacSHA512")

        val secretKey = SecretKeySpec(
            EpsConfig.HASH_KEY.toByteArray(Charsets.UTF_8),
            "HmacSHA512"
        )

        mac.init(secretKey)

        val hash = mac.doFinal(
            input.toByteArray(Charsets.UTF_8)
        )

        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }
}