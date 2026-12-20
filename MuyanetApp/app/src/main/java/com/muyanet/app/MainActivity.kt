package com.muyanet.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.res.colorResource
import androidx.compose.material3.Text
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.muyanet.app.navigation.AppNavigation
import com.muyanet.app.ui.theme.MuyaNetTheme
import com.muyanet.app.ui.auth.AuthEntryScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            MuyaNetTheme {
                var showSplash by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    delay(900)
                    showSplash = false
                }
                if (showSplash) {
                    MuyaNetSplashScreen()
                } else {
                    AppNavigation(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun MuyaNetSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(com.muyanet.app.R.color.splash_background)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Cursive,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Normal,
                        fontSize = 44.sp
                    )
                ) {
                    append("M")
                }
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append("uya Net")
                }
            },
            color = ComposeColor.White,
            fontSize = 38.sp
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AppNavigationPreview() {
    MuyaNetTheme {
        AuthEntryScreen(
            onSignIn = {},
            onRegisterCustomer = {},
            onRegisterTechnician = {}
        )
    }
}