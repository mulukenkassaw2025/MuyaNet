package com.muyanet.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.muyanet.app.ui.theme.MuyaNetTheme

@Preview(showBackground = true)
@Composable
private fun SharedComponentsPreview() {
    MuyaNetTheme {
        val (name, setName) = remember { mutableStateOf("") }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Shared components", style = MaterialTheme.typography.headlineSmall)
            CustomTextField(
                value = name,
                onValueChange = setName,
                label = "Full name",
                placeholder = "Enter your name"
            )
            CustomButton(
                text = "Continue",
                onClick = {},
                fullWidth = true
            )
            CustomOutlinedButton(
                text = "Secondary action",
                onClick = {},
                fullWidth = true
            )
            LoadingIndicator(message = "Loading technicians...")
            FeedbackMessage(
                message = "Check your details and try again.",
                type = FeedbackType.ERROR
            )
            FeedbackMessage(
                message = "Your profile was saved.",
                type = FeedbackType.SUCCESS
            )
        }
    }
}
