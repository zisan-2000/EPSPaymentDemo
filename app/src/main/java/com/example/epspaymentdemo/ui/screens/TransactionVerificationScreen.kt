
package com.example.epspaymentdemo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions

import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.epspaymentdemo.repository.EpsRepository
import com.example.epspaymentdemo.repository.PaymentVerificationResult

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun TransactionVerificationScreen() {

    val scope = rememberCoroutineScope()

    // ========================================
    // UI STATES
    // ========================================

    var transactionId by remember {
        mutableStateOf("")
    }

    var amount by remember {
        mutableStateOf("1.00")
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var result by remember {
        mutableStateOf<PaymentVerificationResult?>(null)
    }

    var responseTime by remember {
        mutableStateOf(0L)
    }

    // ========================================
    // COLORS
    // ========================================

    val primaryColor = Color(0xFF2563EB)
    val successColor = Color(0xFF16A34A)
    val warningColor = Color(0xFFD97706)
    val errorColor = Color(0xFFDC2626)
    val textColor = Color(0xFF0F172A)
    val mutedColor = Color(0xFF64748B)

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
            text = "Verify Transaction",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )

        Text(
            text = "Check an existing EPS payment attempt",
            color = mutedColor,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(24.dp))

        // ========================================
        // TRANSACTION INPUT CARD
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
                    text = "Transaction Details",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )

                Spacer(Modifier.height(20.dp))

                // Merchant Transaction ID

                OutlinedTextField(

                    value = transactionId,

                    onValueChange = {

                        transactionId = it.filter { char ->
                            char in '0'..'9'
                        }.take(30)

                        result = null
                        errorMessage = ""
                        responseTime = 0L
                    },

                    label = {
                        Text("Merchant Transaction ID")
                    },

                    placeholder = {
                        Text("Enter transaction ID")
                    },

                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),

                    singleLine = true,

                    enabled = !isLoading,

                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))

                // Original Payment Amount

                OutlinedTextField(

                    value = amount,

                    onValueChange = {

                        amount = it

                        result = null
                        errorMessage = ""
                        responseTime = 0L
                    },

                    label = {
                        Text("Original Payment Amount (BDT)")
                    },

                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),

                    singleLine = true,

                    enabled = !isLoading,

                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(20.dp))

                // ========================================
                // VERIFY TRANSACTION BUTTON
                // ========================================

                Button(

                    onClick = {

                        errorMessage = ""
                        result = null
                        responseTime = 0L

                        val expectedAmount =
                            amount.toDoubleOrNull()

                        // Validate Transaction ID

                        if (
                            !transactionId.matches(
                                Regex("[0-9]{10,30}")
                            )
                        ) {

                            errorMessage =
                                "Enter a valid transaction ID."

                        } else if (

                            expectedAmount == null ||

                            !expectedAmount.isFinite() ||

                            expectedAmount <= 0 ||

                            !amount.matches(
                                Regex("[0-9]{1,8}(\\.[0-9]{1,2})?")
                            )

                        ) {

                            errorMessage =
                                "Enter a valid payment amount."

                        } else {

                            isLoading = true

                            scope.launch {

                                val startTime =
                                    android.os.SystemClock
                                        .elapsedRealtime()

                                try {

                                    result =
                                        EpsRepository.verifyPayment(

                                            merchantTransactionId =
                                                transactionId,

                                            expectedAmount =
                                                expectedAmount
                                        )

                                } catch (
                                    e: CancellationException
                                ) {

                                    throw e

                                } catch (e: Exception) {

                                    errorMessage =
                                        "Verification unavailable. Try again later."

                                } finally {

                                    responseTime =
                                        android.os.SystemClock
                                            .elapsedRealtime() -
                                                startTime

                                    isLoading = false
                                }
                            }
                        }
                    },

                    enabled = !isLoading,

                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),

                    shape = RoundedCornerShape(14.dp),

                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor
                    )
                ) {

                    if (isLoading) {

                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )

                        Spacer(Modifier.width(10.dp))

                        Text("Verifying...")

                    } else {

                        Text(
                            text = "Verify Transaction",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Error Message

                if (errorMessage.isNotBlank()) {

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = errorMessage,
                        color = errorColor,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // ========================================
        // VERIFICATION RESULT CARD
        // ========================================

        result?.let { verification ->

            val isSuccess =
                verification.status == "Success"

            val isCancelled =
                verification.status == "Cancelled"

            val isFailed = verification.status == "Failed"

            val resultColor = when {

                isSuccess -> successColor

                isCancelled || isFailed -> errorColor

                else -> warningColor
            }

            val resultBackground = when {

                isSuccess -> Color(0xFFF0FDF4)

                isCancelled || isFailed -> Color(0xFFFEF2F2)

                else -> Color(0xFFFFFBEB)
            }

            Spacer(Modifier.height(20.dp))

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

                    // ========================================
                    // PAYMENT RESULT TITLE
                    // ========================================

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
                        text = verification.message,
                        color = textColor,
                        fontSize = 14.sp
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(
                            vertical = 16.dp
                        )
                    )

                    // ========================================
                    // TRANSACTION INFORMATION
                    // ========================================

                    VerificationRow(

                        label = "Transaction ID",

                        value = verification.response
                            .merchantTransactionId
                            ?: "Unavailable"
                    )

                    VerificationRow(

                        label = "Gateway Status",

                        value = verification.response
                            .status
                            ?: "Unavailable",

                        valueColor = resultColor
                    )

                    VerificationRow(

                        label = "Reported Amount",

                        value = verification.response
                            .totalAmount
                            ?.let { "৳$it" }
                            ?: "Unavailable"
                    )

                    VerificationRow(

                        label = "Payment Method",

                        value = verification.response
                            .financialEntity
                            ?.ifBlank { "Unavailable" }
                            ?: "Unavailable"
                    )

                    VerificationRow(

                        label = "Transaction Date",

                        value = verification.response
                            .transactionDate
                            ?: "Unavailable"
                    )

                    VerificationRow(

                        label = "Response Time",

                        value = "$responseTime ms"
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(
                            vertical = 16.dp
                        )
                    )

                    // ========================================
                    // PAYMENT STATUS MESSAGE
                    // ========================================

                    Text(

                        text = when {

                            isSuccess ->

                                "Transaction ID and payment amount have been verified successfully."

                            isCancelled ->

                                "EPS reported this transaction as cancelled. Confirm its final status before starting another payment."

                            isFailed ->

                                "Sandbox-only Fail result. Official finality is unconfirmed; retry requires explicit confirmation in Checkout."

                            else ->

                                "Payment status is not confirmed. Verify again before starting another payment."
                        },

                        color = resultColor,

                        fontSize = 13.sp,

                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // ========================================
        // INFORMATION MESSAGE
        // ========================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(14.dp),

            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFEFF6FF)
            )
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    text = "Verification Only",
                    color = primaryColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "This screen only checks existing transactions. It does not initiate new payments.",
                    color = mutedColor,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ========================================
// REUSABLE VERIFICATION ROW
// ========================================

@Composable
private fun VerificationRow(

    label: String,

    value: String,

    valueColor: Color = Color(0xFF0F172A)

) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
    ) {

        Text(
            text = label,
            color = Color(0xFF64748B),
            fontSize = 12.sp
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = value,
            color = valueColor,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp
        )
    }
}
