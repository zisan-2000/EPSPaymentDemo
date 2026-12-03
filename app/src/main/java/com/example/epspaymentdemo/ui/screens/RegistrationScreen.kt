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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RegistrationScreen(
    onRegistrationSuccess: () -> Unit,
    onLoginClick: () -> Unit
) {

    // State Management
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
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
            text = "Create Account",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )

        Text("Start your shopping journey")

        Spacer(Modifier.height(32.dp))

        // Name Input
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                message = ""
            },
            label = { Text("Full Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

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
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        // Confirm Password Input
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
                confirmPassword = it
                message = ""
            },
            label = { Text("Confirm Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))

        // Registration Button
        Button(

            onClick = {

                message = when {

                    name.isBlank() ->
                        "Please enter your name"

                    email.isBlank() ->
                        "Please enter your email"

                    !Patterns.EMAIL_ADDRESS
                        .matcher(email.trim()).matches() ->
                        "Enter a valid email"

                    password.length < 8 ->
                        "Password must be at least 8 characters"

                    confirmPassword.isBlank() ->
                        "Please confirm your password"

                    password != confirmPassword ->
                        "Passwords do not match"

                    else -> ""
                }

                // If validation is successful
                if (message.isEmpty()) {
                    onRegistrationSuccess()
                }
            },

            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)

        ) {

            Text("Create Account")
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = message,
            color = MaterialTheme.colorScheme.error
        )

        Spacer(Modifier.height(12.dp))

        Text("Demo only — no account is saved.")

        // Navigate to Login
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text("Already have an account?")

            TextButton(
                onClick = onLoginClick
            ) {
                Text("Login")
            }
        }
    }
}


@Preview(showBackground = true, showSystemUi = true)
@Composable
fun RegistrationScreenPreview() {

    MaterialTheme {

        RegistrationScreen(
            onRegistrationSuccess = {},
            onLoginClick = {}
        )
    }
}