package com.example.epspaymentdemo

import android.os.Bundle
import android.content.Intent

import androidx.activity.viewModels
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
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

// NEW IMPORT
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.epspaymentdemo.ui.components.BottomNavBar

import com.example.epspaymentdemo.ui.screens.AuthenticationScreen
import com.example.epspaymentdemo.ui.screens.CheckoutScreen
import com.example.epspaymentdemo.ui.screens.TransactionVerificationScreen
import com.example.epspaymentdemo.ui.screens.WelcomeScreen
import com.example.epspaymentdemo.ui.screens.LoginScreen
import com.example.epspaymentdemo.ui.screens.RegistrationScreen
import com.example.epspaymentdemo.ui.screens.HomeScreen
import com.example.epspaymentdemo.ui.screens.CartScreen

import com.example.epspaymentdemo.ui.theme.EPSPaymentDemoTheme

import com.example.epspaymentdemo.viewmodel.PaymentViewModel
import com.example.epspaymentdemo.viewmodel.CartViewModel

import com.example.epspaymentdemo.gps.GpsPermissionScreen
import com.example.epspaymentdemo.gps.GpsLocationScreen
import com.example.epspaymentdemo.gps.FusedLocationScreen
import com.example.epspaymentdemo.gps.HighAccuracyScreen
import com.example.epspaymentdemo.gps.HybridLocationScreen
import com.example.epspaymentdemo.gps.LastKnownLocationScreen
import com.example.epspaymentdemo.gps.CurrentLocationScreen
import com.example.epspaymentdemo.gps.LocationSettingsScreen
import com.example.epspaymentdemo.gps.LocationPriorityScreen
import com.example.epspaymentdemo.gps.LocationRecoveryScreen
import com.example.epspaymentdemo.gps.LiveTrackingScreen
import org.maplibre.android.MapLibre
import com.example.epspaymentdemo.gps.MapLibreTestScreen

class MainActivity : ComponentActivity() {

    private val paymentViewModel: PaymentViewModel by viewModels()

    private val cartViewModel: CartViewModel by viewModels()

    private var checkoutRequest by mutableIntStateOf(0)


    // EXISTING PAYMENT CALLBACK
    private fun handleReturn(intent: Intent?) {

        if (
            intent?.action == Intent.ACTION_VIEW &&
            paymentViewModel.handleCallback(intent.data)
        ) {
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

        MapLibre.getInstance(this)

        handleReturn(intent)

        enableEdgeToEdge(

            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {

            MaterialTheme {
                LiveTrackingScreen()
            }
//            EPSPaymentDemoTheme {
//
//                EpsMainScreen(
//
//                    paymentViewModel = paymentViewModel,
//
//                    cartViewModel = cartViewModel,
//
//                    checkoutRequest = checkoutRequest
//                )
//            }
        }
    }
}


@Composable
fun EpsMainScreen(
    paymentViewModel: PaymentViewModel = viewModel(),
    checkoutRequest: Int = 0,
    cartViewModel: CartViewModel = viewModel()
) {

    // BOTTOM NAVIGATION STATE
    var selectedTab by rememberSaveable {
        mutableIntStateOf(0)
    }

    // CURRENT SCREEN STATE
    var currentScreen by rememberSaveable {
        mutableStateOf("welcome")
    }


    // ========================================
    // NEW: COLLECT STATEFLOW
    // ========================================

    val cartUiState by cartViewModel
        .uiState
        .collectAsStateWithLifecycle()


    // ========================================
    // EXISTING PAYMENT CALLBACK
    // ========================================

    LaunchedEffect(checkoutRequest) {

        if (checkoutRequest > 0) {

            currentScreen = "main"

            selectedTab = 2
        }
    }


    // EXISTING PAYMENT VERIFICATION
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {

        paymentViewModel.onAppResumed()
    }


    // LOGIN AND REGISTRATION BACK BUTTON
    BackHandler(
        enabled = currentScreen == "login" ||
                currentScreen == "register"
    ) {

        currentScreen = when (currentScreen) {

            "register" -> "login"

            "login" -> "welcome"

            else -> currentScreen
        }
    }


    // CART BACK BUTTON
    BackHandler(
        enabled = currentScreen == "main" &&
                selectedTab == 4
    ) {

        selectedTab = 0
    }


    // ========================================
    // SCREEN NAVIGATION
    // ========================================

    when (currentScreen) {

        // WELCOME SCREEN
        "welcome" -> {

            WelcomeScreen(

                onGetStarted = {

                    currentScreen = "login"
                }
            )
        }


        // LOGIN SCREEN
        "login" -> {

            LoginScreen(

                onLoginSuccess = {

                    currentScreen = "main"

                    selectedTab = 0
                },

                onRegisterClick = {

                    currentScreen = "register"
                }
            )
        }


        // REGISTRATION SCREEN
        "register" -> {

            RegistrationScreen(

                onRegistrationSuccess = {

                    currentScreen = "login"
                },

                onLoginClick = {

                    currentScreen = "login"
                }
            )
        }


        // MAIN APPLICATION
        "main" -> {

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

                        // HOME SCREEN
                        0 -> HomeScreen(

                            cartCount = cartUiState.cartCount,

                            onAddToCart = { product, quantity ->

                                cartViewModel.addToCart(
                                    product,
                                    quantity
                                )
                            },

                            onCartClick = {

                                selectedTab = 4
                            }
                        )


                        // AUTHENTICATION SCREEN
                        1 -> AuthenticationScreen()


                        // EPS CHECKOUT SCREEN
                        2 -> CheckoutScreen(

                            paymentViewModel = paymentViewModel
                        )


                        // TRANSACTION VERIFICATION
                        3 -> TransactionVerificationScreen()


                        // SHOPPING CART SCREEN
                        4 -> CartScreen(

                            cartItems = cartUiState.cartItems,

                            onQuantityChange = { id, quantity ->

                                cartViewModel.updateQuantity(
                                    id,
                                    quantity
                                )
                            },

                            onRemove = { id ->

                                cartViewModel.removeFromCart(id)
                            },

                            onContinueShopping = {

                                selectedTab = 0
                            }
                        )
                    }
                }
            }
        }
    }
}