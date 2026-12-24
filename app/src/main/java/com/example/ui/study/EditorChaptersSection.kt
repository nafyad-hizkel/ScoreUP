package com.example.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.Chapter
import com.example.data.EnglishChaptersSeed
import com.example.data.UiState
import com.example.ui.components.LoadingStateCard
import com.example.ui.theme.fontForText

fun LazyListScope.editorChaptersItems(
    subjectId: String,
    chaptersState: UiState<List<Chapter>>,
    isWorking: Boolean,
    onLoadEnglishChaptersOnce: () -> Unit,
    onAddChapterClick: () -> Unit,
    onEditChapterClick: (Chapter) -> Unit,
    onDeleteChapterClick: (Chapter) -> Unit
) {
    if (subjectId == EnglishChaptersSeed.ENGLISH_SUBJECT_ID) {
        item(key = "english_seed_loader") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.LibraryBooks,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.editor_load_english_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.editor_load_english_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onLoadEnglishChaptersOnce,
                        enabled = !isWorking,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("editor_load_english_button")
                    ) {
                        if (isWorking) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(stringResource(R.string.editor_load_english_button))
                        }
                    }
                }
            }
        }
    } else {
        item(key = "other_subject_coming_soon_note") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.editor_chapters_coming_soon_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }

    item(key = "add_chapter_row") {
        OutlinedButton(
            onClick = onAddChapterClick,
            enabled = !isWorking,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("editor_add_chapter_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.editor_add_chapter))
        }
    }

    when (chaptersState) {
        is UiState.Loading -> item(key = "chapters_loading") { LoadingStateCard() }
        is UiState.Error -> item(key = "chapters_error") {
            ContentComingSoonCard(
                title = stringResource(R.string.state_error_generic),
                message = chaptersState.message
            )
        }
        is UiState.Success -> {
            val sorted = chaptersState.data.sortedBy { it.number }
            if (sorted.isEmpty()) {
                item(key = "chapters_empty") {
                    Text(
                        text = stringResource(R.string.editor_chapters_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(items = sorted, key = { "ch_${it.id}" }) { chapter ->
                    EditorChapterCard(
                        chapter = chapter,
                        onEdit = { onEditChapterClick(chapter) },
                        onDelete = { onDeleteChapterClick(chapter) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorChapterCard(
    chapter: Chapter,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val unitTitle = stringResource(R.string.editor_chapter_unit_prefix, chapter.number, chapter.title)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_chapter_card_${chapter.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = unitTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = fontForText(
                                unitTitle,
                                MaterialTheme.typography.titleMedium.fontFamily!!
                            )
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.editor_chapter_page_range,
                                chapter.firstPage,
                                chapter.lastPage
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.editor_chapter_topics_count, chapter.topics.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("editor_edit_chapter_${chapter.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.editor_chapter_edit_desc, unitTitle),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("editor_delete_chapter_${chapter.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.editor_chapter_delete_desc, unitTitle),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            if (chapter.topics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chapter.topics.forEach { topic ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = topic,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = fontForText(
                                        topic,
                                        MaterialTheme.typography.bodySmall.fontFamily!!
                                    )
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChapterEditorDialog(
    initialChapter: Chapter?,
    existingIds: Set<String>,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        chapterId: String,
        number: Long,
        title: String,
        firstPage: Long,
        lastPage: Long,
        topics: List<String>
    ) -> Unit
) {
    val isEditing = initialChapter != null
    var numberText by remember(initialChapter) {
        mutableStateOf(initialChapter?.number?.toString().orEmpty())
    }
    var titleText by remember(initialChapter) {
        mutableStateOf(initialChapter?.title.orEmpty())
    }
    var firstPageText by remember(initialChapter) {
        mutableStateOf(initialChapter?.firstPage?.toString().orEmpty())
    }
    var lastPageText by remember(initialChapter) {
        mutableStateOf(initialChapter?.lastPage?.toString().orEmpty())
    }
    var topicsText by remember(initialChapter) {
        mutableStateOf(initialChapter?.topics?.joinToString("\n").orEmpty())
    }
    var errorResId by remember(initialChapter) { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = {
            Text(
                stringResource(if (isEditing) R.string.editor_edit_chapter else R.string.editor_add_chapter)
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = numberText,
                    onValueChange = { numberText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.editor_chapter_number_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chapter_dialog_number_input")
                )
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text(stringResource(R.string.editor_chapter_title_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chapter_dialog_title_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = firstPageText,
                        onValueChange = { firstPageText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.editor_chapter_first_page_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chapter_dialog_first_page_input")
                    )
                    OutlinedTextField(
                        value = lastPageText,
                        onValueChange = { lastPageText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.editor_chapter_last_page_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chapter_dialog_last_page_input")
                    )
                }
                OutlinedTextField(
                    value = topicsText,
                    onValueChange = { topicsText = it },
                    label = { Text(stringResource(R.string.editor_chapter_topics_label)) },
                    placeholder = { Text(stringResource(R.string.editor_chapter_topics_hint)) },
                    minLines = 4,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chapter_dialog_topics_input")
                )
                errorResId?.let { resId ->
                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val number = numberText.toLongOrNull()
                    val title = titleText.trim()
                    val firstPage = firstPageText.toLongOrNull()
                    val lastPage = lastPageText.toLongOrNull()
                    val topics = topicsText.lineSequence()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .toList()

                    when {
                        number == null || number !in 1L..100L -> {
                            errorResId = R.string.editor_chapter_error_number
                        }
                        title.isEmpty() || title.length > 200 -> {
                            errorResId = R.string.editor_chapter_error_title
                        }
                        firstPage == null || firstPage !in 1L..2000L ||
                            lastPage == null || lastPage < firstPage || lastPage > 2000L -> {
                            errorResId = R.string.editor_chapter_error_pages
                        }
                        topics.isEmpty() || topics.size > 100 -> {
                            errorResId = R.string.editor_chapter_error_topics
                        }
                        else -> {
                            errorResId = null
                            val resolvedId = initialChapter?.id ?: run {
                                val candidate = "ch_%02d".format(number)
                                if (candidate !in existingIds) candidate
                                else "ch_${number}_${System.currentTimeMillis()}"
                            }
                            onSave(resolvedId, number, title, firstPage, lastPage, topics)
                        }
                    }
                },
                enabled = !isWorking,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("chapter_dialog_save_button")
            ) {
                Text(stringResource(R.string.editor_chapter_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isWorking,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.editor_cancel_preview))
            }
        }
    )
}

@Composable
fun DeleteChapterConfirmDialog(
    chapter: Chapter,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val label = stringResource(R.string.editor_chapter_unit_prefix, chapter.number, chapter.title)
    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = { Text(stringResource(R.string.editor_delete_chapter_title)) },
        text = { Text(stringResource(R.string.editor_delete_chapter_body, label)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isWorking,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("chapter_delete_confirm_button")
            ) {
                Text(stringResource(R.string.editor_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isWorking,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.editor_cancel_preview))
            }
        }
    )
}
