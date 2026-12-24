package com.example.ui.study

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Chapter
import com.example.data.ContentItem
import com.example.data.EnglishChaptersSeed
import com.example.data.StudentSubject
import com.example.data.Subject
import com.example.ui.components.localizedSubjectName
import com.example.ui.theme.fontForText
import kotlin.math.roundToInt

@Composable
fun NotesScreen(
    subject: Subject,
    record: StudentSubject?,
    allContent: List<ContentItem>,
    onBack: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleRead: (String) -> Unit,
    chapters: List<Chapter> = emptyList(),
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val subjectName = localizedSubjectName(subject.id, subject.name)
    val allNotes = remember(allContent) { allContent.filter { it.type == ContentItem.TYPE_NOTE } }
    val availableChapters = remember(chapters, allNotes) {
        (chapters.sortedBy { it.number }.map { EnglishChaptersSeed.displayLabel(it) } +
            allNotes.map { it.chapter }).distinct()
    }
    val isSample = allNotes.any { it.isSample }

    var showPortionPicker by remember { mutableStateOf(true) }
    var usePageRange by remember { mutableStateOf(false) }
    var selectedChapters by remember { mutableStateOf<Set<String>>(emptySet()) }
    var fromPageText by remember { mutableStateOf("") }
    var toPageText by remember { mutableStateOf("") }
    var fontScaleSp by remember { mutableFloatStateOf(16f) }

    val matchingNotes = remember(allNotes, usePageRange, selectedChapters, fromPageText, toPageText) {
        val fromPage = if (usePageRange) fromPageText.toIntOrNull() else null
        val toPage = if (usePageRange) toPageText.toIntOrNull() else null
        allNotes.filter { item ->
            if (usePageRange) {
                item.matchesChapterOrPages(emptySet(), fromPage, toPage)
            } else {
                item.matchesChapterOrPages(selectedChapters, null, null)
            }
        }
    }

    val bookmarkedIds = remember(record) { record?.bookmarkedNoteIds.orEmpty().toSet() }
    val readIds = remember(record) { record?.readNoteIds.orEmpty().toSet() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.study_act_notes),
                subtitle = subjectName,
                isSample = isSample,
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("notes_screen")
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                if (allNotes.isEmpty() && chapters.isEmpty()) {
                    item { ContentComingSoonCard() }
                    return@LazyColumn
                }

                if (showPortionPicker) {
                    item {
                        PortionFilterCard(
                            availableChapters = availableChapters,
                            usePageRange = usePageRange,
                            selectedChapters = selectedChapters,
                            fromPageText = fromPageText,
                            toPageText = toPageText,
                            onModeChange = { usePageRange = it },
                            onToggleChapter = { ch ->
                                selectedChapters = if (ch in selectedChapters) {
                                    selectedChapters - ch
                                } else {
                                    selectedChapters + ch
                                }
                            },
                            onFromPageChange = { fromPageText = it },
                            onToPageChange = { toPageText = it }
                        )
                    }
                    item {
                        Button(
                            onClick = { showPortionPicker = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("notes_show_button")
                        ) {
                            Text(stringResource(R.string.notes_show_button))
                        }
                    }
                } else {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.notes_text_size)}: ${fontScaleSp.roundToInt()} sp",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    TextButton(
                                        onClick = { showPortionPicker = true },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.notes_change_portion))
                                    }
                                }
                                Slider(
                                    value = fontScaleSp,
                                    onValueChange = { fontScaleSp = it },
                                    valueRange = 13f..24f,
                                    steps = 10,
                                    modifier = Modifier.testTag("notes_text_size_slider")
                                )
                            }
                        }
                    }

                    if (matchingNotes.isEmpty()) {
                        item {
                            ContentComingSoonCard(
                                title = stringResource(R.string.notes_none_match),
                                message = stringResource(R.string.study_coming_soon_body)
                            )
                        }
                    } else {
                        items(items = matchingNotes, key = { it.id }) { note ->
                            val isBookmarked = note.id in bookmarkedIds
                            val isRead = note.id in readIds
                            Card(
                                shape = MaterialTheme.shapes.extraLarge,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("note_card_${note.id}")
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = note.topic,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = fontForText(
                                                        note.topic,
                                                        MaterialTheme.typography.labelSmall.fontFamily!!
                                                    )
                                                ),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        note.pageLabel()?.let { pg ->
                                            Text(
                                                text = pg,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    if (note.title.isNotBlank()) {
                                        Text(
                                            text = note.title,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = (fontScaleSp + 2f).sp,
                                                fontFamily = fontForText(
                                                    note.title,
                                                    MaterialTheme.typography.titleMedium.fontFamily!!
                                                )
                                            ),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    Text(
                                        text = note.body,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = fontScaleSp.sp,
                                            lineHeight = (fontScaleSp * 1.5f).sp,
                                            fontFamily = fontForText(
                                                note.body,
                                                MaterialTheme.typography.bodyLarge.fontFamily!!
                                            )
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = isBookmarked,
                                            onClick = { onToggleBookmark(note.id) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    if (isBookmarked) stringResource(R.string.notes_bookmarked)
                                                    else stringResource(R.string.notes_bookmark)
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("note_bookmark_${note.id}")
                                        )
                                        FilterChip(
                                            selected = isRead,
                                            onClick = { onToggleRead(note.id) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (isRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    if (isRead) stringResource(R.string.notes_read)
                                                    else stringResource(R.string.notes_mark_read)
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("note_read_${note.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
