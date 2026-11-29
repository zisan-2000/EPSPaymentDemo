package com.example.epspaymentdemo

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.example.epspaymentdemo.viewmodel.PaymentViewModel
import org.junit.Rule
import org.junit.Test

class CallbackNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun callbackRequestSelectsExistingCheckoutScreen() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val isolated = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) =
                target.getSharedPreferences("eps_callback_navigation_test", mode)
        }
        isolated.getSharedPreferences("", 0).edit().clear().commit()
        val app = object : Application() {
            override fun getApplicationContext(): Context = isolated
        }
        val model = PaymentViewModel(app)
        val request = mutableIntStateOf(0)
        compose.setContent { EpsMainScreen(model, request.intValue) }
        compose.onNodeWithText("Get Token").assertIsDisplayed()
        compose.runOnIdle { request.intValue++ }
        compose.onNodeWithText("Pay ৳1.00 with EPS").assertIsDisplayed()
        // The payment button is only inspected, never clicked.
    }
}
