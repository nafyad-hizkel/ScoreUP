package com.example.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookLinkParser
import com.example.data.Subject

@Composable
fun EditorBookSection(
    subject: Subject,
    isWorking: Boolean,
    onSaveBook: (title: String, url: String, offset: Long) -> Unit
) {
    var title by remember(subject.id, subject.bookTitle) {
        mutableStateOf(subject.bookTitle)
    }
    var url by remember(subject.id, subject.bookUrl) {
        mutableStateOf(subject.bookUrl)
    }
    var offsetText by remember(subject.id, subject.bookPageOffset) {
        mutableStateOf(subject.bookPageOffset.toString())
    }
    var errorMessage by remember(subject.id) { mutableStateOf<String?>(null) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    val errInvalidUrl = stringResource(R.string.editor_book_error_url)
    val errInvalidOffset = stringResource(R.string.editor_book_error_offset)
    val detectedDriveId = remember(url) { BookLinkParser.extractGoogleDriveFileId(url) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = stringResource(R.string.editor_book_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.editor_book_subtitle, subject.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.editor_book_field_title)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_book_title_input")
            )

            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.editor_book_field_url)) },
                supportingText = {
                    Text(stringResource(R.string.editor_book_url_help))
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null
                    )
                },
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_book_url_input")
            )

            if (detectedDriveId != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.editor_book_drive_detected),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            OutlinedTextField(
                value = offsetText,
                onValueChange = { input ->
                    if (input.isEmpty() || input == "-" || input.toIntOrNull() != null) {
                        offsetText = input
                        errorMessage = null
                    }
                },
                label = { Text(stringResource(R.string.editor_book_field_offset)) },
                supportingText = {
                    val text = if (subject.id == "english") {
                        stringResource(R.string.editor_book_offset_help_english)
                    } else {
                        stringResource(R.string.editor_book_offset_help)
                    }
                    Text(text)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_book_offset_input")
            )

            if (subject.id == "english" && offsetText.toIntOrNull() != 10) {
                OutlinedButton(
                    onClick = {
                        offsetText = "10"
                        errorMessage = null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("editor_book_use_english_offset")
                ) {
                    Text(stringResource(R.string.editor_book_use_english_offset))
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val trimmedUrl = url.trim()
                    val parsedOffset = offsetText.trim().let {
                        if (it.isEmpty()) 0 else it.toIntOrNull()
                    }
                    when {
                        trimmedUrl.isNotEmpty() && !BookLinkParser.isValidHttpUrl(trimmedUrl) -> {
                            errorMessage = errInvalidUrl
                        }
                        parsedOffset == null || parsedOffset !in -500..500 -> {
                            errorMessage = errInvalidOffset
                        }
                        else -> {
                            errorMessage = null
                            onSaveBook(title.trim(), trimmedUrl, parsedOffset.toLong())
                        }
                    }
                },
                enabled = !isWorking,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("editor_book_save_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.editor_book_save))
            }

            if (subject.bookUrl.isNotBlank() || subject.bookTitle.isNotBlank()) {
                OutlinedButton(
                    onClick = { showRemoveConfirm = true },
                    enabled = !isWorking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("editor_book_remove_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.editor_book_remove),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text(stringResource(R.string.editor_book_remove_confirm_title)) },
            text = { Text(stringResource(R.string.editor_book_remove_confirm_body, subject.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirm = false
                        title = ""
                        url = ""
                        offsetText = "0"
                        onSaveBook("", "", 0L)
                    },
                    modifier = Modifier.testTag("editor_book_remove_confirm")
                ) {
                    Text(
                        text = stringResource(R.string.editor_book_remove),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
