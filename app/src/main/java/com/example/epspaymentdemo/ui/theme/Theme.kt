package com.example.epspaymentdemo.ui.theme

import android.os.Build
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext


// Dark Theme (for future use)
private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)


// Light Theme
private val LightColorScheme = lightColorScheme(

    primary = Color(0xFF2563EB),
    onPrimary = Color.White,

    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),

    secondary = Color(0xFF64748B),
    onSecondary = Color.White,

    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),

    surface = Color.White,
    onSurface = Color(0xFF0F172A),

    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),

    outline = Color(0xFF94A3B8),

    error = Color(0xFFDC2626),
    onError = Color.White
)


@Composable
fun EPSPaymentDemoTheme(

    // Force Light Theme for now
    darkTheme: Boolean = false,

    // Disable wallpaper-based colors
    dynamicColor: Boolean = false,

    content: @Composable () -> Unit

) {

    val colorScheme = when {

        dynamicColor &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {

            val context = LocalContext.current

            if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
        }

        darkTheme -> DarkColorScheme

        else -> LightColorScheme
    }


    MaterialTheme(

        colorScheme = colorScheme,

        typography = Typography

    ) {

        Surface(

            modifier = Modifier.fillMaxSize(),

            color = MaterialTheme.colorScheme.background,

            contentColor = MaterialTheme.colorScheme.onBackground

        ) {

            content()
        }
    }
}