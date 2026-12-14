package com.muyanet.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Person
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionHeader(
                title = "MuyaNet Design System",
                subtitle = "Reusable Material 3 components"
            )
            MuyaNetCard {
                CustomTextField(
                    value = name,
                    onValueChange = setName,
                    label = "Full name",
                    placeholder = "Enter your name",
                    leadingIcon = Icons.Rounded.Person
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(text = "Available", tone = BadgeTone.SUCCESS)
                    StatusBadge(text = "Pending", tone = BadgeTone.WARNING)
                    StatusBadge(text = "Offline", tone = BadgeTone.NEUTRAL)
                }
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
            }
            FeedbackMessage(
                message = "Check your details and try again.",
                type = FeedbackType.ERROR
            )
            FeedbackMessage(
                message = "Your profile was saved.",
                type = FeedbackType.SUCCESS
            )
            EmptyStateView(
                icon = Icons.Rounded.Engineering,
                title = "No items yet",
                message = "Items will appear here once added."
            )
            Text(
                text = "Preview complete",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
