
package com.example.epspaymentdemo.ui.screens

import android.net.Uri

import androidx.browser.customtabs.CustomTabsIntent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import com.example.epspaymentdemo.config.EpsConfig
import com.example.epspaymentdemo.model.InitializePaymentRequest
import com.example.epspaymentdemo.utils.TransactionUtils
import com.example.epspaymentdemo.viewmodel.PaymentViewModel
import com.example.epspaymentdemo.ui.components.PaymentResetButton

@Composable
fun CheckoutScreen(
    paymentViewModel: PaymentViewModel = viewModel()
) {

    val context = LocalContext.current

    val uiState by paymentViewModel.uiState
        .collectAsStateWithLifecycle()

    var browserError by remember {
        mutableStateOf("")
    }

    val amount = 1.00

    // ========================================
    // COLORS
    // ========================================

    val primaryColor = Color(0xFF2563EB)
    val successColor = Color(0xFF16A34A)
    val errorColor = Color(0xFFDC2626)
    val warningColor = Color(0xFFD97706)
    val textColor = Color(0xFF0F172A)
    val mutedColor = Color(0xFF64748B)

    val hasTransaction =
        uiState.merchantTransactionId.isNotBlank()

    val isSuccess =
        uiState.status == "Success"

    val isCancelled =
        uiState.status == "Cancelled"

    val isFailed = uiState.status == "Failed"

    val isRecoveryRequired =
        uiState.status == "RecoveryRequired"

    val isBusy =
        uiState.isLoading || uiState.isVerifying

    Column(

        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)

    ) {

        // ========================================
        // HEADER
        // ========================================

        Text(
            text = "EPS SANDBOX",
            color = primaryColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Checkout",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )

        Text(
            text = "Secure payment testing environment",
            color = mutedColor,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(24.dp))

        // ========================================
        // ORDER SUMMARY
        // ========================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(20.dp),

            colors = CardDefaults.cardColors(
                containerColor = Color.White
            )

        ) {

            Column(
                modifier = Modifier.padding(20.dp)
            ) {

                Text(
                    text = "Order Summary",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )

                Spacer(Modifier.height(16.dp))

                CheckoutRow(
                    label = "Product",
                    value = "EPS Test Product"
                )

                CheckoutRow(
                    label = "Quantity",
                    value = "1"
                )

                CheckoutRow(
                    label = "Customer",
                    value = "Test Customer"
                )

                CheckoutRow(
                    label = "Environment",
                    value = "Sandbox"
                )

                HorizontalDivider(
                    modifier = Modifier.padding(
                        vertical = 16.dp
                    )
                )

                Text(
                    text = "Total Payable",
                    color = mutedColor,
                    fontSize = 13.sp
                )

                Text(
                    text = if (hasTransaction) {
                        "৳${uiState.expectedAmount}"
                    } else {
                        "৳1.00"
                    },
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryColor
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // ========================================
        // INITIALIZE PAYMENT BUTTON
        // ========================================

        Button(

            onClick = {

                browserError = ""

                val transactionId =
                    TransactionUtils.generateTransactionId()

                val request = InitializePaymentRequest(

                    merchantId =
                        EpsConfig.MERCHANT_ID,

                    storeId =
                        EpsConfig.STORE_ID,

                    customerOrderId =
                        "ORDER-$transactionId",

                    merchantTransactionId =
                        transactionId,

                    transactionTypeId =
                        EpsConfig.TRANSACTION_TYPE_ID,

                    totalAmount =
                        amount,

                    successUrl =
                        com.example.epspaymentdemo.utils.PaymentCallbacks.url("success"),

                    failUrl =
                        com.example.epspaymentdemo.utils.PaymentCallbacks.url("fail"),

                    cancelUrl =
                        com.example.epspaymentdemo.utils.PaymentCallbacks.url("cancel"),

                    customerName =
                        "Test Customer",

                    customerEmail =
                        "test@example.com",

                    customerAddress =
                        "Dhaka, Bangladesh",

                    customerCity =
                        "Dhaka",

                    customerState =
                        "Dhaka",

                    customerPostcode =
                        "1206",

                    customerCountry =
                        "Bangladesh",

                    customerPhone =
                        "01700000000",

                    productName =
                        "EPS Test Product"
                )

                paymentViewModel.startPayment(request)
            },

            enabled =
                !isBusy &&
                        !hasTransaction &&
                        !isRecoveryRequired,

            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),

            shape = RoundedCornerShape(14.dp),

            colors = ButtonDefaults.buttonColors(
                containerColor = primaryColor
            )

        ) {

            if (uiState.isLoading) {

                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(10.dp))

                Text("Initializing Payment...")

            } else {

                Text(
                    text = if (hasTransaction) {
                        "Transaction Exists"
                    } else {
                        "Pay ৳1.00 with EPS"
                    },

                    fontSize = 16.sp,

                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // ========================================
        // PAYMENT STATUS CARD
        // ========================================

        if (uiState.status != "Idle") {

            Spacer(Modifier.height(20.dp))

            val statusColor = when (uiState.status) {

                "Success" -> successColor

                "Cancelled",
                "Failed",
                "Error",
                "RecoveryRequired" -> errorColor

                "Pending" -> warningColor

                else -> primaryColor
            }

            val statusBackground = when (
                uiState.status
            ) {

                "Success" ->
                    Color(0xFFF0FDF4)

                "Cancelled",
                "Failed",
                "Error",
                "RecoveryRequired" ->
                    Color(0xFFFEF2F2)

                "Pending" ->
                    Color(0xFFFFFBEB)

                else ->
                    Color(0xFFEFF6FF)
            }

            Card(

                modifier = Modifier.fillMaxWidth(),

                shape = RoundedCornerShape(20.dp),

                colors = CardDefaults.cardColors(
                    containerColor = statusBackground
                )

            ) {

                Column(
                    modifier = Modifier.padding(20.dp)
                ) {

                    Text(

                        text = when (uiState.status) {

                            "Success" ->
                                "Payment Verified"

                            "Cancelled" ->
                                "Payment Cancelled"

                            "Failed" ->
                                "Payment Failed (Sandbox)"

                            "Initialized" ->
                                "Payment Initialized"

                            "Initializing" ->
                                "Initializing Payment"

                            "Verifying" ->
                                "Verifying Payment"

                            "Pending" ->
                                "Payment Not Confirmed"

                            "RecoveryRequired" ->
                                "Recovery Required"

                            "Error" ->
                                "Payment Error"

                            else ->
                                uiState.status
                        },

                        color = statusColor,

                        fontSize = 22.sp,

                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = uiState.message,
                        color = textColor,
                        fontSize = 14.sp
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(
                            vertical = 16.dp
                        )
                    )

                    if (hasTransaction) {

                        CheckoutRow(

                            label = "Merchant Transaction ID",

                            value =
                                uiState.merchantTransactionId
                        )
                    }

                    if (
                        uiState.epsTransactionId.isNotBlank()
                    ) {

                        CheckoutRow(

                            label = "EPS Transaction ID",

                            value =
                                uiState.epsTransactionId
                        )
                    }

                    CheckoutRow(
                        label = "Expected Amount",
                        value = "৳${uiState.expectedAmount}"
                    )

                    CheckoutRow(
                        label = "Application Status",
                        value = uiState.status
                    )

                    if (uiState.responseTime > 0) {

                        CheckoutRow(

                            label = "Initialization Time",

                            value =
                                "${uiState.responseTime} ms"
                        )
                    }
                }
            }
        }

        // ========================================
        // PROCEED TO EPS PAYMENT GATEWAY
        // ========================================

        if (

            uiState.status == "Initialized" &&

            uiState.redirectUrl.isNotBlank() &&

            !isBusy

        ) {

            Spacer(Modifier.height(20.dp))

            Button(

                onClick = {

                    browserError = ""

                    try {

                        val uri = Uri.parse(
                            uiState.redirectUrl
                        )

                        val host =
                            uri.host.orEmpty()

                        val isValidUrl =

                            uri.scheme.equals(
                                "https",
                                ignoreCase = true
                            ) &&

                                    uri.userInfo == null &&

                                    (
                                            host.equals(
                                                "eps.com.bd",
                                                ignoreCase = true
                                            ) ||

                                                    host.endsWith(
                                                        ".eps.com.bd",
                                                        ignoreCase = true
                                                    )
                                            )

                        if (!isValidUrl) {

                            browserError =
                                "Invalid EPS payment URL."

                        } else {

                            val customTabsIntent =
                                CustomTabsIntent.Builder()
                                    .setShowTitle(true)
                                    .build()

                            customTabsIntent.launchUrl(
                                context,
                                uri
                            )
                            paymentViewModel.onGatewayOpened()
                        }

                    } catch (e: Exception) {

                        browserError =
                            "Unable to open payment gateway."
                    }
                },

                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),

                shape = RoundedCornerShape(14.dp),

                colors = ButtonDefaults.buttonColors(
                    containerColor = successColor
                )

            ) {

                Text(

                    text = "Proceed to Payment",

                    fontSize = 16.sp,

                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (browserError.isNotBlank()) {

            Spacer(Modifier.height(12.dp))

            Text(
                text = browserError,
                color = errorColor,
                fontSize = 13.sp
            )
        }

        // ========================================
        // PAYMENT RECOVERY INFORMATION
        // ========================================

        if (

            hasTransaction &&

            uiState.status == "Pending" &&

            uiState.redirectUrl.isBlank()

        ) {

            Spacer(Modifier.height(20.dp))

            Card(

                modifier = Modifier.fillMaxWidth(),

                shape = RoundedCornerShape(16.dp),

                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFFFFBEB)
                )

            ) {

                Column(
                    modifier = Modifier.padding(16.dp)
                ) {

                    Text(

                        text = "Transaction Recovery",

                        color = warningColor,

                        fontSize = 16.sp,

                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(

                        text = "An existing transaction is saved on this device. Verify its status before attempting another payment.",

                        color = mutedColor,

                        fontSize = 13.sp
                    )
                }
            }
        }

        // ========================================
        // VERIFY PAYMENT BUTTON
        // ========================================

        if (

            hasTransaction &&

            !isSuccess &&

            !isRecoveryRequired

        ) {

            Spacer(Modifier.height(16.dp))

            OutlinedButton(

                onClick = {

                    browserError = ""

                    paymentViewModel.verifyPayment()
                },

                enabled = !isBusy,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),

                shape = RoundedCornerShape(14.dp)

            ) {

                if (uiState.isVerifying) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = primaryColor,
                        strokeWidth = 2.dp
                    )

                    Spacer(Modifier.width(10.dp))

                    Text("Verifying...")

                } else {

                    Text(
                        text = "Verify Payment",
                        color = primaryColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // ========================================
        // VERIFICATION RESULT
        // ========================================

        if (uiState.verificationResponseTime > 0) {

            Spacer(Modifier.height(20.dp))

            val resultColor = when {

                isSuccess -> successColor

                isCancelled || isFailed -> errorColor

                else -> warningColor
            }

            val resultBackground = when {

                isSuccess ->
                    Color(0xFFF0FDF4)

                isCancelled || isFailed ->
                    Color(0xFFFEF2F2)

                else ->
                    Color(0xFFFFFBEB)
            }

            Card(

                modifier = Modifier.fillMaxWidth(),

                shape = RoundedCornerShape(20.dp),

                colors = CardDefaults.cardColors(
                    containerColor = resultBackground
                )

            ) {

                Column(
                    modifier = Modifier.padding(20.dp)
                ) {

                    Text(

                        text = when {

                            isSuccess ->
                                "Payment Verified"

                            isCancelled ->
                                "Payment Cancelled"

                            isFailed ->
                                "Payment Failed (Sandbox)"

                            else ->
                                "Payment Not Confirmed"
                        },

                        color = resultColor,

                        fontSize = 22.sp,

                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = uiState.message,
                        color = textColor,
                        fontSize = 13.sp
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(
                            vertical = 16.dp
                        )
                    )

                    CheckoutRow(

                        label = "Gateway Status",

                        value =
                            uiState.gatewayStatus.ifBlank {
                                "Unavailable"
                            }
                    )

                    CheckoutRow(

                        label = "Verified Amount",

                        value =
                            if (
                                uiState.verifiedAmount
                                    .isNotBlank()
                            ) {
                                "৳${uiState.verifiedAmount}"
                            } else {
                                "Unavailable"
                            }
                    )

                    CheckoutRow(

                        label = "Payment Method",

                        value =
                            uiState.financialEntity.ifBlank {
                                "Unavailable"
                            }
                    )

                    CheckoutRow(

                        label = "Transaction Date",

                        value =
                            uiState.transactionDate.ifBlank {
                                "Unavailable"
                            }
                    )

                    CheckoutRow(

                        label = "Verification Time",

                        value =
                            "${uiState.verificationResponseTime} ms"
                    )
                }
            }
        }

        // ========================================
        // SAFE PAYMENT RESET COMPONENT
        // ========================================

        PaymentResetButton(
            paymentViewModel = paymentViewModel
        )

        Spacer(Modifier.height(24.dp))

        // ========================================
        // SANDBOX INFORMATION
        // ========================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(16.dp),

            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFEFF6FF)
            )

        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(

                    text = "Sandbox Environment",

                    color = primaryColor,

                    fontSize = 14.sp,

                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                Text(

                    text = "This application is intended for EPS sandbox testing only. Always verify transaction status before starting another payment.",

                    fontSize = 12.sp,

                    color = mutedColor
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ========================================
// REUSABLE CHECKOUT ROW
// ========================================

@Composable
private fun CheckoutRow(

    label: String,

    value: String

) {

    Row(

        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)

    ) {

        Text(

            text = label,

            color = Color(0xFF64748B),

            fontSize = 13.sp,

            modifier = Modifier.weight(1f)
        )

        Text(

            text = value,

            color = Color(0xFF0F172A),

            fontSize = 13.sp,

            fontWeight = FontWeight.Medium,

            modifier = Modifier.weight(1.2f)
        )
    }
}
