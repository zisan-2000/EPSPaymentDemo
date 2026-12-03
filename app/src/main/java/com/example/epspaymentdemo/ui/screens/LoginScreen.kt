package com.example.epspaymentdemo.ui.screens

import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onRegisterClick: () -> Unit
) {

    // State Management
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    Column(

        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),

        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally

    ) {

        Text(
            text = "Welcome Back",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )

        Text("Login to your account")

        Spacer(Modifier.height(32.dp))

        // Email Input
        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                message = ""
            },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        // Password Input
        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                message = ""
            },
            label = { Text("Password") },
            singleLine = true,

            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },

            trailingIcon = {

                TextButton(
                    onClick = {
                        passwordVisible = !passwordVisible
                    }
                ) {
                    Text(
                        if (passwordVisible) "Hide" else "Show"
                    )
                }
            },

            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))

        // Login Button
        Button(

            onClick = {

                message = when {

                    email.isBlank() ->
                        "Please enter your email"

                    !Patterns.EMAIL_ADDRESS
                        .matcher(email.trim()).matches() ->
                        "Enter a valid email"

                    password.length < 8 ->
                        "Password must be at least 8 characters"

                    else -> ""
                }

                if (message.isEmpty()) {
                    onLoginSuccess()
                }
            },

            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)

        ) {
            Text("Login")
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = message,
            color = MaterialTheme.colorScheme.error
        )

        // NEW: Navigate to Registration
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text("Don't have an account?")

            TextButton(
                onClick = onRegisterClick
            ) {
                Text("Register")
            }
        }
    }
}


@Preview(showBackground = true, showSystemUi = true)
@Composable
fun LoginScreenPreview() {

    MaterialTheme {

        LoginScreen(
            onLoginSuccess = {},
            onRegisterClick = {}
        )
    }
}