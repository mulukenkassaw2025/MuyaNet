package com.muyanet.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.ui.components.CustomTextField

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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.personal_details),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        CustomTextField(
            value = displayName,
            onValueChange = onDisplayNameChange,
            label = stringResource(R.string.full_name),
            leadingIcon = Icons.Rounded.Person,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            )
        )
        CustomTextField(
            value = phoneNumber,
            onValueChange = onPhoneNumberChange,
            label = stringResource(R.string.phone_number),
            placeholder = "+251 9XX XXX XXX",
            leadingIcon = Icons.Rounded.Phone,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next
            )
        )
        CustomTextField(
            value = city,
            onValueChange = onCityChange,
            label = stringResource(R.string.city),
            leadingIcon = Icons.Rounded.LocationCity,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            )
        )
        CustomTextField(
            value = address,
            onValueChange = onAddressChange,
            label = if (role == UserRole.TECHNICIAN) stringResource(R.string.service_address) else stringResource(R.string.home_address),
            leadingIcon = Icons.Rounded.Home,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            )
        )
        HorizontalDivider(
            modifier = Modifier.padding(top = 6.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
        Text(
            stringResource(R.string.account_credentials),
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
    }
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CustomTextField(
            value = email,
            onValueChange = onEmailChange,
            label = stringResource(R.string.email_address),
            leadingIcon = Icons.Rounded.Email,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                autoCorrectEnabled = false,
                imeAction = if (mode == AuthMode.PASSWORD_RESET) ImeAction.Done else ImeAction.Next
            )
        )
        if (mode != AuthMode.PASSWORD_RESET) {
            CustomTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = stringResource(R.string.password),
                leadingIcon = Icons.Rounded.Lock,
                enabled = enabled,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                    imeAction = if (mode == AuthMode.REGISTER) ImeAction.Next else ImeAction.Done
                ),
                isPasswordField = true
            )
            if (mode == AuthMode.REGISTER) {
                CustomTextField(
                    value = confirmPassword,
                    onValueChange = onConfirmPasswordChange,
                    label = stringResource(R.string.confirm_password_label),
                    leadingIcon = Icons.Rounded.Lock,
                    enabled = enabled,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    ),
                    isPasswordField = true
                )
            }
        }
    }
}
