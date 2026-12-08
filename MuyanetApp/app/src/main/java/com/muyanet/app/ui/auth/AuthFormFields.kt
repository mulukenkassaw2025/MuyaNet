package com.muyanet.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RectangleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.sp
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.ui.components.CustomTextField
import androidx.compose.foundation.text.KeyboardOptions

@Composable
internal fun AuthPersonalDetailsFields(
    role: UserRole?,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    phoneNumber: String,
    onPhoneNumberChange: (String) -> Unit,
    city: String,
    onCityChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    enabled: Boolean
) {
    Text(
        "PERSONAL DETAILS",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp
    )
    CustomTextField(
        value = displayName,
        onValueChange = onDisplayNameChange,
        label = "Full name",
        enabled = enabled,
        shape = RectangleShape
    )
    CustomTextField(
        value = phoneNumber,
        onValueChange = onPhoneNumberChange,
        label = "Phone number",
        placeholder = "+251 9XX XXX XXX",
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        shape = RectangleShape
    )
    CustomTextField(
        value = city,
        onValueChange = onCityChange,
        label = "City",
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        shape = RectangleShape
    )
    CustomTextField(
        value = address,
        onValueChange = onAddressChange,
        label = if (role == UserRole.TECHNICIAN) "Service address" else "Home address",
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        shape = RectangleShape
    )
    Text(
        "ACCOUNT DETAILS",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp
    )
}

@Composable
internal fun AuthAccountDetailsFields(
    mode: AuthMode,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    confirmPassword: String,
    onConfirmPasswordChange: (String) -> Unit,
    enabled: Boolean
) {
    CustomTextField(
        value = email,
        onValueChange = onEmailChange,
        label = "Email address",
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        shape = RectangleShape
    )
    if (mode != AuthMode.PASSWORD_RESET) {
        CustomTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = "Password",
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = PasswordVisualTransformation(),
            shape = RectangleShape
        )
        if (mode == AuthMode.REGISTER) {
            CustomTextField(
                value = confirmPassword,
                onValueChange = onConfirmPasswordChange,
                label = "Confirm password",
                enabled = enabled,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = PasswordVisualTransformation(),
                shape = RectangleShape
            )
        }
    }
}
