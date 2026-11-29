
package com.example.epspaymentdemo

import android.os.Bundle
import android.content.Intent
import androidx.activity.viewModels
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

import com.example.epspaymentdemo.ui.components.BottomNavBar
import com.example.epspaymentdemo.ui.screens.AuthenticationScreen
import com.example.epspaymentdemo.ui.screens.CheckoutScreen
import com.example.epspaymentdemo.ui.screens.TransactionVerificationScreen
import com.example.epspaymentdemo.ui.theme.EPSPaymentDemoTheme
import com.example.epspaymentdemo.viewmodel.PaymentViewModel

class MainActivity : ComponentActivity() {
    private val paymentViewModel: PaymentViewModel by viewModels()
    private var checkoutRequest by mutableIntStateOf(0)

    private fun handleReturn(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW &&
            paymentViewModel.handleCallback(intent.data)) {
            checkoutRequest++
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleReturn(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        handleReturn(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {

            EPSPaymentDemoTheme {

                EpsMainScreen(paymentViewModel, checkoutRequest)
            }
        }
    }
}

@Composable
fun EpsMainScreen(
    paymentViewModel: PaymentViewModel = viewModel(),
    checkoutRequest: Int = 0
) {

    var selectedTab by rememberSaveable {
        mutableIntStateOf(0)
    }

    LaunchedEffect(checkoutRequest) {
        if (checkoutRequest > 0) selectedTab = 1
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        paymentViewModel.onAppResumed()
    }

    Scaffold(

        bottomBar = {

            BottomNavBar(

                selectedTab = selectedTab,

                onTabSelected = { index ->

                    selectedTab = index
                }
            )
        }
    ) { innerPadding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {

            when (selectedTab) {

                0 -> AuthenticationScreen()

                1 -> CheckoutScreen(
                    paymentViewModel = paymentViewModel
                )

                2 -> TransactionVerificationScreen()
            }
        }
    }
}
