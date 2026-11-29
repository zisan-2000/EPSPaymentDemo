
package com.example.epspaymentdemo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.epspaymentdemo.network.EpsApiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AuthenticationScreen() {

    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Not Connected") }
    var message by remember { mutableStateOf("Ready to test EPS API") }
    var expiryDate by remember { mutableStateOf("") }
    var responseTime by remember { mutableStateOf(0L) }

    val primaryColor = Color(0xFF2563EB)
    val successColor = Color(0xFF16A34A)
    val errorColor = Color(0xFFDC2626)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .safeDrawingPadding()
            .padding(24.dp)
    ) {

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "EPS Sandbox",
            color = primaryColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Authentication",
            fontSize = 30.sp,
            color = Color(0xFF0F172A),
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Test your EPS API connection",
            color = Color(0xFF64748B),
            fontSize = 15.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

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
                    text = "API ENDPOINT",
                    fontSize = 12.sp,
                    color = Color.Gray
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "POST /Auth/GetToken",
                    fontWeight = FontWeight.SemiBold,
                    color = primaryColor
                )

                Spacer(modifier = Modifier.height(20.dp))

                HorizontalDivider()

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Connection Status",
                    color = Color.Gray,
                    fontSize = 13.sp
                )

                Text(
                    text = status,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (status) {
                        "Connected" -> successColor
                        "Failed" -> errorColor
                        else -> Color(0xFF64748B)
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = message,
                    color = Color(0xFF64748B),
                    fontSize = 14.sp
                )

                if (responseTime > 0) {

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Response Time: $responseTime ms")
                }

                if (expiryDate.isNotBlank()) {

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Token Expiry: $expiryDate",
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {

                isLoading = true
                status = "Connecting..."
                message = "Sending authentication request"
                expiryDate = ""
                responseTime = 0L

                scope.launch {

                    val startTime =
                        android.os.SystemClock.elapsedRealtime()

                    try {

                        val result = EpsApiService.getToken()

                        status = "Connected"

                        message =
                            "Authentication token received successfully."

                        expiryDate = result.expireDate.orEmpty()

                    } catch (e: CancellationException) {

                        throw e

                    } catch (e: Exception) {

                        status = "Failed"

                        message =
                            "Authentication request failed. Check configuration and network."

                    } finally {

                        responseTime =
                            android.os.SystemClock.elapsedRealtime() -
                                    startTime

                        isLoading = false
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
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

                Spacer(modifier = Modifier.width(12.dp))

                Text("Connecting...")

            } else {

                Text(
                    text = "Get Token",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
