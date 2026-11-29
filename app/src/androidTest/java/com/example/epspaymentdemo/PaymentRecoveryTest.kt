package com.example.epspaymentdemo

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.epspaymentdemo.storage.PaymentStorage
import com.example.epspaymentdemo.viewmodel.PaymentViewModel
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Uses a separate preference file; never modifies the user's payment record or calls EPS. */
@RunWith(AndroidJUnit4::class)
class PaymentRecoveryTest {
    private lateinit var application: Application
    private lateinit var context: Context
    private val preferenceName = "eps_payment_recovery_test"

    @Before
    fun setUp() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) =
                target.getSharedPreferences(preferenceName, mode)
        }
        application = object : Application() {
            override fun getApplicationContext(): Context = context
        }
        assertTrue(context.getSharedPreferences(preferenceName, 0).edit().clear().commit())
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(preferenceName, 0).edit().clear().commit()
    }

    @Test
    fun savedTransactionSurvivesNewStorageAndViewModel() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.25))
        val restored = PaymentViewModel(application)
        assertEquals("Pending", restored.uiState.value.status)
        assertEquals("123456789012345", restored.uiState.value.merchantTransactionId)
        assertEquals(1.25, restored.uiState.value.expectedAmount, 0.0)
        assertEquals("", restored.uiState.value.redirectUrl)
        assertEquals(1.25, PaymentStorage(context).getAmount()!!, 0.0)
        restored.resetPayment(cancellationConfirmed = true)
        assertEquals("Pending", restored.uiState.value.status)
        assertTrue(PaymentStorage(context).hasTransaction())
    }

    @Test
    fun partialRecordRequiresRecoveryAndCannotBeReset() {
        context.getSharedPreferences(preferenceName, 0).edit().putString("amount", "1.00").commit()
        assertTrue(PaymentStorage(context).hasTransaction())
        val restored = PaymentViewModel(application)
        assertEquals("RecoveryRequired", restored.uiState.value.status)
        restored.resetPayment(cancellationConfirmed = true)
        restored.verifyPayment()
        assertEquals("RecoveryRequired", restored.uiState.value.status)
        assertTrue(PaymentStorage(context).hasTransaction())
    }

    @Test
    fun invalidAmountIsRetainedForManualRecovery() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", Double.NaN))
        val restored = PaymentViewModel(application)
        assertEquals("RecoveryRequired", restored.uiState.value.status)
        restored.resetPayment()
        assertTrue(PaymentStorage(context).hasTransaction())
    }

    @Test
    fun wrongPreferenceTypesRequireRecoveryWithoutCrashing() {
        context.getSharedPreferences(preferenceName, 0).edit()
            .putInt("transaction_id", 123)
            .putBoolean("amount", true)
            .commit()
        assertEquals("RecoveryRequired", PaymentViewModel(application).uiState.value.status)
        assertTrue(PaymentStorage(context).hasTransaction())
    }

    // Deliberately invalid ID: even a regressed duplicate guard cannot initiate payment.
    private fun invalidRequest() = com.example.epspaymentdemo.model.InitializePaymentRequest(
        merchantId = "", storeId = "", customerOrderId = "",
        merchantTransactionId = "invalid", transactionTypeId = 1, totalAmount = 1.0,
        successUrl = "", failUrl = "", cancelUrl = "", customerName = "",
        customerEmail = "", customerAddress = "", customerCity = "",
        customerState = "", customerPostcode = "", customerCountry = "",
        customerPhone = "", productName = ""
    )

    // Seed offline outcomes without network calls or production test hooks.
    @Suppress("UNCHECKED_CAST")
    private fun seedState(
        model: PaymentViewModel,
        state: com.example.epspaymentdemo.viewmodel.PaymentUiState
    ) {
        val field = PaymentViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        (field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<
            com.example.epspaymentdemo.viewmodel.PaymentUiState>).value = state
    }

    @Test
    fun restoredTransactionBlocksRepeatedStarts() {
        val storage = PaymentStorage(context)
        assertTrue(storage.saveTransaction("123456789012345", 1.25))
        val model = PaymentViewModel(application)
        val before = model.uiState.value
        repeat(5) { model.startPayment(invalidRequest()) }
        assertEquals(before, model.uiState.value)
        assertEquals("123456789012345", storage.getTransactionId())
        assertEquals(1.25, storage.getAmount()!!, 0.0)
    }

    @Test
    fun partialRecordBlocksNewPaymentEvenWithoutTransactionId() {
        context.getSharedPreferences(preferenceName, 0).edit().putString("amount", "1").commit()
        val model = PaymentViewModel(application)
        val before = model.uiState.value
        model.startPayment(invalidRequest())
        assertEquals(before, model.uiState.value)
    }

    @Test
    fun invalidInputDoesNotCreateStoredTransaction() {
        val model = PaymentViewModel(application)
        model.startPayment(invalidRequest())
        assertEquals("Error", model.uiState.value.status)
        assertFalse(PaymentStorage(context).hasTransaction())
    }

    @Test
    fun successResetClearsOnlyIsolatedRecord() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.0))
        val model = PaymentViewModel(application)
        seedState(model, model.uiState.value.copy(status = "Success"))
        model.resetPayment()
        assertEquals("Idle", model.uiState.value.status)
        assertFalse(PaymentStorage(context).hasTransaction())
        assertEquals("", model.uiState.value.merchantTransactionId)
        assertEquals("", model.uiState.value.redirectUrl)
    }

    @Test
    fun cancelledResetRequiresExplicitConfirmation() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.0))
        val model = PaymentViewModel(application)
        seedState(model, model.uiState.value.copy(status = "Cancelled"))
        model.resetPayment()
        assertEquals("Cancelled", model.uiState.value.status)
        assertTrue(PaymentStorage(context).hasTransaction())
        model.resetPayment(cancellationConfirmed = true)
        assertEquals("Idle", model.uiState.value.status)
        assertFalse(PaymentStorage(context).hasTransaction())
    }

    @Test
    fun busyStatesBlockResetAndStart() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.0))
        val model = PaymentViewModel(application)
        for (verifying in listOf(false, true)) {
            val busy = model.uiState.value.copy(
                status = "Success", isLoading = !verifying, isVerifying = verifying
            )
            seedState(model, busy)
            model.resetPayment(cancellationConfirmed = true)
            model.startPayment(invalidRequest())
            model.verifyPayment()
            assertEquals(busy, model.uiState.value)
            assertTrue(PaymentStorage(context).hasTransaction())
        }
    }

    @Test
    fun unresolvedStatusesCannotResetEvenWithConfirmation() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.0))
        val model = PaymentViewModel(application)
        for (status in listOf("Initialized", "Pending", "Failed", "Error", "RecoveryRequired")) {
            seedState(model, model.uiState.value.copy(status = status))
            model.resetPayment(cancellationConfirmed = true)
            assertEquals(status, model.uiState.value.status)
            assertTrue(PaymentStorage(context).hasTransaction())
        }
    }

    @Test
    fun malformedStoredValuesRequireRecovery() {
        for ((id, amount) in listOf(
            "" to "1", "abc" to "1", "123456789012345" to "bad",
            "123456789012345" to "0", "123456789012345" to "-1",
            "123456789012345" to "Infinity"
        )) {
            context.getSharedPreferences(preferenceName, 0).edit()
                .putString("transaction_id", id).putString("amount", amount).commit()
            assertEquals("RecoveryRequired", PaymentViewModel(application).uiState.value.status)
            assertTrue(PaymentStorage(context).hasTransaction())
        }
    }

    @Test
    fun emptyStateVerificationIsNoOp() {
        val model = PaymentViewModel(application)
        val before = model.uiState.value
        model.verifyPayment()
        assertEquals(before, model.uiState.value)
        assertFalse(PaymentStorage(context).hasTransaction())
    }

    @Test
    fun restoredPaymentAutomaticallyVerifiesOnResume() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.25))
        var calls = 0
        val model = PaymentViewModel(application) { id, amount ->
            calls++
            assertEquals("123456789012345", id)
            assertEquals(1.25, amount, 0.0)
            com.example.epspaymentdemo.repository.PaymentVerificationResult(
                "Success", "Verified test result",
                com.example.epspaymentdemo.model.VerifyPaymentResponse(
                    merchantTransactionId = id, totalAmount = "1.25", status = "Success"
                )
            )
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model.onAppResumed()
            model.onAppResumed()
        }
        assertEquals(1, calls)
        assertEquals("Success", model.uiState.value.status)
        assertTrue(PaymentStorage(context).hasTransaction())
    }

    @Test
    fun rapidResumesDoNotRepeatedlyVerifyPendingPayment() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.0))
        var calls = 0
        val model = PaymentViewModel(application) { _, _ ->
            calls++
            com.example.epspaymentdemo.repository.PaymentVerificationResult(
                "Pending", "Not confirmed",
                com.example.epspaymentdemo.model.VerifyPaymentResponse()
            )
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            repeat(5) { model.onAppResumed() }
        }
        assertEquals(1, calls)
        assertEquals("Pending", model.uiState.value.status)
        assertFalse(model.uiState.value.isVerifying)
    }

    @Test
    fun gatewayReturnNetworkFailureRetainsTransactionAndDiscardsSessionUrl() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.0))
        val model = PaymentViewModel(application) { _, _ ->
            throw java.io.IOException("Offline test")
        }
        seedState(model, model.uiState.value.copy(
            status = "Initialized", redirectUrl = "https://sandboxpg.eps.com.bd/test"
        ))
        model.onGatewayOpened()
        assertEquals("Pending", model.uiState.value.status)
        assertEquals("", model.uiState.value.redirectUrl)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { model.onAppResumed() }
        assertEquals("Pending", model.uiState.value.status)
        assertFalse(model.uiState.value.isVerifying)
        assertTrue(PaymentStorage(context).hasTransaction())
        assertEquals("123456789012345", PaymentStorage(context).getTransactionId())
    }

    @Test
    fun resumeBeforeGatewayLaunchDoesNotVerifyOrDiscardUrl() {
        assertTrue(PaymentStorage(context).saveTransaction("123456789012345", 1.0))
        var calls = 0
        val model = PaymentViewModel(application) { _, _ ->
            calls++
            error("Verification must not run before gateway launch")
        }
        seedState(model, model.uiState.value.copy(
            status = "Initialized", redirectUrl = "https://sandboxpg.eps.com.bd/test"
        ))
        model.onAppResumed()
        assertEquals(0, calls)
        assertEquals("Initialized", model.uiState.value.status)
        assertTrue(model.uiState.value.redirectUrl.isNotBlank())
    }

    @Test
    fun unsafeRecoveryDoesNotAutomaticallyVerify() {
        context.getSharedPreferences(preferenceName, 0).edit().putString("amount", "1").commit()
        var calls = 0
        val model = PaymentViewModel(application) { _, _ ->
            calls++
            error("Invalid recovery must not call EPS")
        }
        model.onAppResumed()
        assertEquals(0, calls)
        assertEquals("RecoveryRequired", model.uiState.value.status)
    }

    @Test
    fun callbackPathsAcceptOnlyBoundTransactionAndState() {
        val id = "123456789012345"
        val state = com.example.epspaymentdemo.utils.PaymentCallbacks.newState()
        for (kind in listOf("success", "fail", "cancel")) {
            val uri = android.net.Uri.parse(
                com.example.epspaymentdemo.utils.PaymentCallbacks.url(kind, id, state)
            )
            assertTrue(com.example.epspaymentdemo.utils.PaymentCallbacks.matches(uri, id, state))
            assertFalse(com.example.epspaymentdemo.utils.PaymentCallbacks.matches(uri, id, "wrong"))
            assertFalse(com.example.epspaymentdemo.utils.PaymentCallbacks.matches(uri, "999999999999999", state))
            assertFalse(com.example.epspaymentdemo.utils.PaymentCallbacks.matches(uri, id, ""))
        }
    }

    @Test
    fun forgedAndAmbiguousCallbacksAreRejected() {
        val id = "123456789012345"
        val state = "test-state"
        val valid = com.example.epspaymentdemo.utils.PaymentCallbacks.url("success", id, state)
        for (url in listOf(
            valid.replace("https:", "http:"),
            valid.replace(com.example.epspaymentdemo.BuildConfig.EPS_CALLBACK_HOST, "evil.example"),
            valid.replace("/eps/success", "/eps/success/extra"),
            "$valid&state=duplicate",
            "$valid&attempt=999999999999999",
            "$valid&MerchantTransactionId=999999999999999",
            "$valid#fragment"
        )) {
            assertFalse(com.example.epspaymentdemo.utils.PaymentCallbacks.matches(
                android.net.Uri.parse(url), id, state
            ))
        }
    }

    @Test
    fun callbackSuccessDoesNotDeclareSuccessAndReplayIsIgnored() {
        val id = "123456789012345"
        val state = "test-state"
        val storage = PaymentStorage(context)
        assertTrue(storage.saveTransaction(id, 1.0, state))
        var calls = 0
        val model = PaymentViewModel(application) { requestedId, amount ->
            calls++
            assertEquals(id, requestedId)
            assertEquals(1.0, amount, 0.0)
            com.example.epspaymentdemo.repository.PaymentVerificationResult(
                "Pending", "Unconfirmed", com.example.epspaymentdemo.model.VerifyPaymentResponse()
            )
        }
        val uri = android.net.Uri.parse(
            com.example.epspaymentdemo.utils.PaymentCallbacks.url("success", id, state) + "&Status=Success"
        )
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model.onAppResumed() // Sets the normal resume cooldown.
            assertTrue(model.handleCallback(uri)) // Callback still verifies immediately.
            assertFalse(model.handleCallback(uri)) // Consumed state blocks replay.
        }
        assertEquals(2, calls)
        assertEquals("Pending", model.uiState.value.status)
        assertTrue(storage.hasTransaction())
        assertEquals("", storage.getCallbackState())
    }

    @Test
    fun mismatchedCallbackDoesNotVerifyOrModifyStoredAttempt() {
        val id = "123456789012345"
        val storage = PaymentStorage(context)
        assertTrue(storage.saveTransaction(id, 1.0, "saved-state"))
        var calls = 0
        val model = PaymentViewModel(application) { _, _ ->
            calls++
            error("Forged callback must not verify")
        }
        val uri = android.net.Uri.parse(
            com.example.epspaymentdemo.utils.PaymentCallbacks.url("success", id, "wrong-state")
        )
        assertFalse(model.handleCallback(uri))
        assertEquals(0, calls)
        assertEquals(id, storage.getTransactionId())
        assertEquals("saved-state", storage.getCallbackState())
    }

    @Test
    fun sandboxFailureRequiresConfirmationAndRetainsEvidenceAfterReset() {
        val id = "123456789012345"
        val storage = PaymentStorage(context)
        assertTrue(storage.saveTransaction(id, 1.0, "saved-callback-state"))
        val model = PaymentViewModel(application) { requestedId, amount ->
            com.example.epspaymentdemo.repository.EpsRepository.evaluateVerification(
                com.example.epspaymentdemo.model.VerifyPaymentResponse(
                    merchantTransactionId = requestedId, totalAmount = "1.00", status = "Fail"
                ), requestedId, amount, "sandbox"
            )
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync { model.verifyPayment() }
        assertEquals("Failed", model.uiState.value.status)
        assertEquals("Fail", storage.getFailedTransaction(id)!!.response.status)
        assertEquals("sandbox", storage.getFailedTransaction(id)!!.environment)
        model.resetPayment()
        model.resetPayment(cancellationConfirmed = true)
        assertEquals("Failed", model.uiState.value.status)
        assertTrue(storage.hasTransaction())
        // Restart restores conservatively, requiring a fresh verification.
        assertEquals("Pending", PaymentViewModel(application).uiState.value.status)
        model.resetPayment(failedConfirmed = true)
        assertEquals("Idle", model.uiState.value.status)
        assertFalse(storage.hasTransaction())
        assertEquals("", storage.getCallbackState())
        assertEquals(id, PaymentStorage(context).getFailedTransaction(id)!!.merchantTransactionId)
        assertEquals(1.0, storage.getFailedTransaction(id)!!.expectedAmount, 0.0)
        val generatedIds = (1..100).map {
            com.example.epspaymentdemo.utils.TransactionUtils.generateTransactionId()
        }
        assertEquals(100, generatedIds.toSet().size)
        assertFalse(generatedIds.contains(id))
    }

    @Test
    fun verificationFailureAfterFailRemainsPendingAndCannotReset() {
        val id = "123456789012345"
        val storage = PaymentStorage(context)
        assertTrue(storage.saveTransaction(id, 1.0))
        var calls = 0
        val model = PaymentViewModel(application) { requestedId, amount ->
            if (++calls > 1) throw java.io.IOException("Offline test")
            com.example.epspaymentdemo.repository.EpsRepository.evaluateVerification(
                com.example.epspaymentdemo.model.VerifyPaymentResponse(
                    merchantTransactionId = requestedId, totalAmount = "1.00", status = "Fail"
                ), requestedId, amount, "sandbox"
            )
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model.verifyPayment()
            model.verifyPayment()
        }
        assertEquals("Pending", model.uiState.value.status)
        model.resetPayment(failedConfirmed = true)
        assertTrue(storage.hasTransaction())
        assertTrue(storage.hasFailedTransaction(id))
        assertEquals("Pending", model.uiState.value.status)
    }

    @Test
    fun clearRemovesBothFields() {
        val storage = PaymentStorage(context)
        assertTrue(storage.saveTransaction("123456789012345", 1.0))
        assertTrue(storage.clearTransaction())
        assertFalse(PaymentStorage(context).hasTransaction())
        assertNull(storage.getAmount())
        assertEquals("Idle", PaymentViewModel(application).uiState.value.status)
    }
}
