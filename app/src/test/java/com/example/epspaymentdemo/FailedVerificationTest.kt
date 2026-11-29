package com.example.epspaymentdemo

import com.example.epspaymentdemo.model.VerifyPaymentResponse
import com.example.epspaymentdemo.repository.EpsRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class FailedVerificationTest {
    private val id = "123456789012345"
    private val fail = VerifyPaymentResponse(merchantTransactionId = id, totalAmount = "1.00", status = "Fail")
    private fun status(response: VerifyPaymentResponse = fail, env: String = "sandbox", amount: Double = 1.0) =
        EpsRepository.evaluateVerification(response, id, amount, env).status

    @Test fun exactFailMapsOnlyInSandbox() {
        assertEquals("Failed", status())
        for (env in listOf("production", "live", "Sandbox", "")) assertEquals("Pending", status(env = env))
    }

    @Test fun unknownStatusesRemainPending() {
        for (value in listOf("Failed", "FAIL", "fail", "Fail ", "Pending", "Unknown", "")) {
            assertEquals("Pending", status(fail.copy(status = value)))
        }
        assertEquals("Pending", status(fail.copy(status = null)))
    }

    @Test fun mismatchAndErrorResponsesRemainPending() {
        for (response in listOf(
            fail.copy(merchantTransactionId = "999999999999999"),
            fail.copy(totalAmount = "2.00"),
            fail.copy(totalAmount = null),
            fail.copy(totalAmount = "invalid"),
            fail.copy(errorCode = "ERROR"),
            fail.copy(errorMessage = "Verification error")
        )) assertEquals("Pending", status(response))
        assertEquals("Pending", status(amount = Double.NaN))
        assertEquals("Pending", status(amount = 0.0))
    }

    @Test fun existingSuccessAndCancellationArePreserved() {
        assertEquals("Success", status(fail.copy(status = "Success")))
        assertEquals("Cancelled", status(fail.copy(status = "Cancel")))
        assertEquals("Pending", status(fail.copy(status = "Success", errorCode = "ERROR")))
    }
}
