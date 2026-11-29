package com.example.epspaymentdemo

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.epspaymentdemo.model.VerifyPaymentResponse
import com.example.epspaymentdemo.repository.EpsRepository
import com.example.epspaymentdemo.storage.PaymentStorage
import com.example.epspaymentdemo.ui.components.PaymentResetButton
import com.example.epspaymentdemo.ui.screens.CheckoutScreen
import com.example.epspaymentdemo.viewmodel.PaymentViewModel
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class FailedPaymentUiTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var isolated: Context
    private lateinit var storage: PaymentStorage
    private lateinit var model: PaymentViewModel
    private val id = "123456789012345"

    @Before fun setUp() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        isolated = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) =
                target.getSharedPreferences("eps_failed_ui_test", mode)
        }
        isolated.getSharedPreferences("", 0).edit().clear().commit()
        val app = object : Application() {
            override fun getApplicationContext(): Context = isolated
        }
        storage = PaymentStorage(isolated)
        storage.saveTransaction(id, 1.0)
        model = PaymentViewModel(app) { requestedId, amount ->
            EpsRepository.evaluateVerification(
                VerifyPaymentResponse(merchantTransactionId = requestedId, totalAmount = "1.00", status = "Fail"),
                requestedId, amount, "sandbox"
            )
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync { model.verifyPayment() }
    }

    @After fun tearDown() {
        isolated.getSharedPreferences("", 0).edit().clear().commit()
    }

    @Test fun failedResultUsesExistingCheckoutDesign() {
        compose.setContent { CheckoutScreen(model) }
        compose.onAllNodesWithText("Payment Failed (Sandbox)").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Transaction Exists").assertIsDisplayed()
        assertTrue(storage.hasTransaction())
    }

    @Test fun failedResetRequiresCheckboxAndCancelPreservesAttempt() {
        compose.setContent { Column { PaymentResetButton(model) } }
        compose.onNodeWithText("Start New Payment").performClick()
        compose.onNodeWithText("Continue").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        assertTrue(storage.hasTransaction())
        compose.onNodeWithText("Start New Payment").performClick()
        compose.onNode(isToggleable()).performClick()
        compose.onNodeWithText("Continue").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals("Idle", model.uiState.value.status)
            assertFalse(storage.hasTransaction())
            assertTrue(storage.hasFailedTransaction(id))
        }
        // Confirm only clears the isolated active attempt; it never initiates payment.
    }
}
