package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ClassCodePreview
import com.example.data.ClassMembership
import com.example.security.AppLockManager
import com.example.security.VerifyResult

@Composable
fun PasswordSetupDialog(
    title: String,
    requireCurrentPassword: Boolean,
    appLockManager: AppLockManager,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showText by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val wrongCurrentErr = stringResource(R.string.lock_error_wrong_current)
    val minLenErr = stringResource(R.string.lock_error_min_length)
    val mismatchErr = stringResource(R.string.lock_error_mismatch)
    val saveErr = stringResource(R.string.lock_error_save)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (requireCurrentPassword) {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it; error = null },
                        label = { Text(stringResource(R.string.lock_current_password_label)) },
                        singleLine = true,
                        visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; error = null },
                    label = { Text(stringResource(R.string.lock_new_password_label)) },
                    singleLine = true,
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showText = !showText }) {
                            Icon(
                                imageVector = if (showText) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showText) stringResource(R.string.lock_hide_password)
                                else stringResource(R.string.lock_show_password)
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; error = null },
                    label = { Text(stringResource(R.string.lock_confirm_password_label)) },
                    singleLine = true,
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (requireCurrentPassword) {
                        val check = appLockManager.verifyPassword(currentPassword)
                        if (check !is VerifyResult.Success) {
                            error = wrongCurrentErr
                            return@Button
                        }
                    }
                    when {
                        newPassword.length < AppLockManager.MIN_PASSWORD_LENGTH -> error = minLenErr
                        newPassword != confirmPassword -> error = mismatchErr
                        appLockManager.setPassword(newPassword) -> onSaved()
                        else -> error = saveErr
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = stringResource(R.string.settings_save_password))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun DisableLockDialog(
    appLockManager: AppLockManager,
    onDismiss: () -> Unit,
    onDisabled: () -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var showText by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val wrongCurrentErr = stringResource(R.string.lock_error_wrong_current)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_turn_off_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_turn_off_body),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; error = null },
                    label = { Text(stringResource(R.string.lock_current_password_label)) },
                    singleLine = true,
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showText = !showText }) {
                            Icon(
                                imageVector = if (showText) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showText) stringResource(R.string.lock_hide_password)
                                else stringResource(R.string.lock_show_password)
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = appLockManager.verifyPassword(currentPassword)
                    if (result is VerifyResult.Success) {
                        appLockManager.clearLock()
                        onDisabled()
                    } else {
                        error = wrongCurrentErr
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = stringResource(R.string.settings_turn_off_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ReminderPermissionRationaleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = Icons.Filled.Notifications, contentDescription = null) },
        title = { Text(text = stringResource(R.string.settings_reminder_permission_title)) },
        text = {
            Text(
                text = stringResource(R.string.settings_reminder_permission_body),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reminder_rationale_confirm")
            ) {
                Text(text = stringResource(R.string.settings_reminder_permission_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ClassJoinPreviewDialog(
    preview: ClassCodePreview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = Icons.Filled.School, contentDescription = null) },
        title = { Text(text = stringResource(R.string.settings_class_preview_title)) },
        text = {
            Text(
                text = stringResource(
                    R.string.settings_class_preview_body,
                    preview.className,
                    preview.teacherName,
                    preview.grade.toInt()
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_join_class_button")
            ) {
                Text(text = stringResource(R.string.settings_class_confirm_join))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun LeaveClassConfirmDialog(
    membership: ClassMembership,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.settings_class_leave_title, membership.className))
        },
        text = {
            Text(
                text = stringResource(R.string.settings_class_leave_body),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_leave_class_button")
            ) {
                Text(text = stringResource(R.string.settings_class_leave))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}
