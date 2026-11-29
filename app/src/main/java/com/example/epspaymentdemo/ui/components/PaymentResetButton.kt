
package com.example.epspaymentdemo.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.epspaymentdemo.viewmodel.PaymentViewModel
import com.example.epspaymentdemo.config.EpsConfig
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PaymentResetButton(
    paymentViewModel: PaymentViewModel
) {

    val uiState by paymentViewModel.uiState
        .collectAsStateWithLifecycle()

    var showDialog by remember {
        mutableStateOf(false)
    }

    var cancellationConfirmed by remember {
        mutableStateOf(false)
    }

    val isSuccess = uiState.status == "Success"

    val isCancelled = uiState.status == "Cancelled"
    val isFailed = EpsConfig.ENV == "sandbox" && uiState.status == "Failed"
    var failedConfirmed by remember { mutableStateOf(false) }

    if (
        (isSuccess || isCancelled || isFailed) &&
        !uiState.isLoading &&
        !uiState.isVerifying
    ) {

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                cancellationConfirmed = false
                failedConfirmed = false
                showDialog = true
            },

            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),

            shape = RoundedCornerShape(14.dp),

            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF2563EB)
            )
        ) {

            Text(
                text = "Start New Payment",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    // Reset Confirmation Dialog

    if (showDialog) {

        AlertDialog(

            onDismissRequest = {
                showDialog = false
            },

            title = {
                Text("Start New Payment?")
            },

            text = {

                Column {

                    Text(
                        if (isFailed) "The active attempt will be cleared. Failed transaction evidence will be retained."
                        else "The current local transaction record will be cleared."
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "This will not delete the transaction from EPS."
                    )

                    if (isFailed) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Sandbox only: EPS reported Fail. Official finality is unconfirmed.",
                            color = Color(0xFFDC2626)
                        )
                        Row {
                            Checkbox(
                                checked = failedConfirmed,
                                onCheckedChange = { failedConfirmed = it }
                            )
                            Text(
                                "I accept starting a separate Sandbox attempt with a new transaction ID.",
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }

                    if (isCancelled) {

                        Spacer(Modifier.height(16.dp))

                        Text(
                            text = "Confirm final cancellation with EPS before continuing.",
                            color = Color(0xFFDC2626)
                        )

                        Row {

                            Checkbox(
                                checked = cancellationConfirmed,
                                onCheckedChange = {
                                    cancellationConfirmed = it
                                }
                            )

                            Text(
                                text = "EPS has confirmed that this cancellation is final.",
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                }
            },

            confirmButton = {

                TextButton(

                    enabled =
                        isSuccess ||
                                (isCancelled && cancellationConfirmed) ||
                                (isFailed && failedConfirmed),

                    onClick = {

                        paymentViewModel.resetPayment(
                            cancellationConfirmed =
                                cancellationConfirmed,
                            failedConfirmed = failedConfirmed
                        )

                        showDialog = false
                    }
                ) {
                    Text("Continue")
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        showDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
