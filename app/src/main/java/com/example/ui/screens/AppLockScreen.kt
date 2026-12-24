package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.security.AppLockManager
import com.example.security.BiometricAvailability
import com.example.security.VerifyResult
import com.example.security.checkBiometricAvailability
import com.example.security.showBiometricPrompt
import kotlinx.coroutines.delay

@Composable
fun AppLockScreen(
    appLockManager: AppLockManager,
    onUnlocked: () -> Unit,
    onForgotPasswordConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lockStatus by appLockManager.status.collectAsStateWithLifecycle()
    val bioAvailable = remember(context) {
        checkBiometricAvailability(context) == BiometricAvailability.AVAILABLE
    }
    val canUseBio = lockStatus.isBiometricEnabled && bioAvailable

    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableIntStateOf(lockStatus.remainingLockoutSeconds()) }

    val bioTitle = stringResource(R.string.lock_bio_prompt_title)
    val bioSubtitle = stringResource(R.string.lock_bio_prompt_subtitle)
    val usePasswordText = stringResource(R.string.lock_use_password)

    LaunchedEffect(lockStatus.lockoutUntilEpochMs) {
        var secs = lockStatus.remainingLockoutSeconds()
        remainingSeconds = secs
        while (secs > 0) {
            delay(1000L)
            secs = lockStatus.remainingLockoutSeconds()
            remainingSeconds = secs
        }
    }

    fun triggerBiometric() {
        if (!canUseBio || remainingSeconds > 0) return
        appLockManager.setSuppressNextBackgroundLock(true)
        showBiometricPrompt(
            context = context,
            title = bioTitle,
            subtitle = bioSubtitle,
            negativeButtonText = usePasswordText,
            onSuccess = {
                appLockManager.onBiometricUnlockSuccess()
                onUnlocked()
            },
            onError = { msg ->
                appLockManager.setSuppressNextBackgroundLock(false)
                if (!msg.isNullOrBlank()) {
                    errorMessage = msg
                }
            }
        )
    }

    // Automatically offer fingerprint prompt once when lock screen opens (password stays ready as fallback).
    LaunchedEffect(Unit) {
        if (canUseBio && remainingSeconds == 0) {
            delay(250L)
            triggerBiometric()
        }
    }

    val waitFormatted = remember(remainingSeconds) {
        val m = remainingSeconds / 60
        val s = remainingSeconds % 60
        "%d:%02d".format(m, s)
    }
    val waitMessage = stringResource(R.string.lock_error_wait, waitFormatted)

    val contextResources = context.resources
    fun attemptPasswordUnlock() {
        if (remainingSeconds > 0 || password.isEmpty()) return
        when (val result = appLockManager.verifyPassword(password)) {
            VerifyResult.Success -> {
                password = ""
                errorMessage = null
                onUnlocked()
            }
            is VerifyResult.WrongPassword -> {
                password = ""
                if (result.lockoutSeconds > 0) {
                    remainingSeconds = result.lockoutSeconds
                    errorMessage = null
                } else {
                    errorMessage = contextResources.getString(
                        R.string.lock_error_wrong,
                        result.attemptsLeftBeforeLockout
                    )
                }
            }
            is VerifyResult.LockedOut -> {
                remainingSeconds = result.remainingSeconds
                errorMessage = null
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("app_lock_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp)
        ) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.lock_title),
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.lock_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        enabled = remainingSeconds == 0,
                        label = { Text(stringResource(R.string.lock_password_label)) },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { attemptPasswordUnlock() }),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) stringResource(R.string.lock_hide_password)
                                    else stringResource(R.string.lock_show_password)
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_password_input")
                    )

                    val shownError = if (remainingSeconds > 0) waitMessage else errorMessage
                    if (!shownError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = shownError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("lock_error_text")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = ::attemptPasswordUnlock,
                        enabled = remainingSeconds == 0 && password.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("lock_unlock_button")
                    ) {
                        Text(text = stringResource(R.string.lock_unlock_button))
                    }

                    if (canUseBio) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = ::triggerBiometric,
                            enabled = remainingSeconds == 0,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("lock_fingerprint_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.lock_fingerprint_button))
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { showForgotDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("lock_forgot_button")
                    ) {
                        Text(text = stringResource(R.string.lock_forgot_button))
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text(text = stringResource(R.string.lock_forgot_title)) },
            text = { Text(text = stringResource(R.string.lock_forgot_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showForgotDialog = false
                        onForgotPasswordConfirmed()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lock_forgot_confirm_button")
                ) {
                    Text(text = stringResource(R.string.lock_forgot_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showForgotDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
