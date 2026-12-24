package com.example.ui.study

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Chapter
import com.example.data.ContentImportParseResult
import com.example.data.ContentItem
import com.example.data.ContentJsonParser
import com.example.data.ParsedContentImport
import com.example.data.Subject
import com.example.data.SubjectCatalog
import com.example.data.UiState
import com.example.ui.components.LoadingStateCard
import com.example.ui.theme.fontForText
import com.example.viewmodel.StudyActionState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorContentScreen(
    isEditor: Boolean,
    editorContentState: UiState<List<ContentItem>>,
    editorChaptersState: UiState<List<Chapter>>,
    actionState: StudyActionState,
    onBack: () -> Unit,
    onSelectSubject: (String) -> Unit,
    onImportItems: (subjectId: String, items: List<ContentItem>, onDone: (Int?) -> Unit) -> Unit,
    onSetReviewed: (subjectId: String, contentId: String, reviewed: Boolean) -> Unit,
    onMarkAllPendingReviewed: (subjectId: String, pendingIds: List<String>) -> Unit,
    onDeleteItem: (subjectId: String, contentId: String) -> Unit,
    onLoadEnglishChaptersOnce: () -> Unit,
    onSaveChapter: (
        subjectId: String,
        chapterId: String,
        number: Long,
        title: String,
        firstPage: Long,
        lastPage: Long,
        topics: List<String>,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onDeleteChapter: (subjectId: String, chapterId: String) -> Unit,
    onClearActionState: () -> Unit,
    subjects: List<Subject> = SubjectCatalog.officialSubjects,
    onSaveSubjectBook: (Subject, String, String, Long, (Boolean) -> Unit) -> Unit = { _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    if (!isEditor) {
        Scaffold(
            topBar = {
                StudyTopBar(title = stringResource(R.string.editor_title), onBack = onBack)
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                ContentComingSoonCard(
                    title = stringResource(R.string.editor_title),
                    message = stringResource(R.string.editor_access_denied)
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedSubjectId by remember { mutableStateOf("mathematics") }
    val selectedSubject = subjects.firstOrNull { it.id == selectedSubjectId }
        ?: subjects.firstOrNull()
        ?: SubjectCatalog.officialSubjects.first()
    var dropdownExpanded by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Chapters, 1 = Content, 2 = Book
    var showAddChapterDialog by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<Chapter?>(null) }
    var deletingChapter by remember { mutableStateOf<Chapter?>(null) }

    var previewImport by remember { mutableStateOf<ParsedContentImport?>(null) }
    var importErrors by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(selectedSubject.id) {
        onSelectSubject(selectedSubject.id)
    }

    LaunchedEffect(actionState) {
        when (actionState) {
            is StudyActionState.Success -> {
                snackbarHostState.showSnackbar(actionState.message)
                onClearActionState()
            }
            is StudyActionState.Error -> {
                snackbarHostState.showSnackbar(actionState.message)
                onClearActionState()
            }
            else -> Unit
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: ""
            when (val result = ContentJsonParser.parse(raw)) {
                is ContentImportParseResult.Valid -> {
                    importErrors = emptyList()
                    previewImport = result.payload
                    val matched = subjects.firstOrNull { it.id == result.payload.resolvedSubjectId }
                    if (matched != null) selectedSubjectId = matched.id
                }
                is ContentImportParseResult.Invalid -> {
                    previewImport = null
                    importErrors = result.errors
                }
            }
        } catch (e: Exception) {
            previewImport = null
            importErrors = listOf("Could not read file: ${e.message ?: "unknown error"}")
        }
    }

    val allItems = (editorContentState as? UiState.Success)?.data.orEmpty()
    val pendingItems = remember(allItems) { allItems.filter { !it.reviewed } }
    val reviewedItems = remember(allItems) { allItems.filter { it.reviewed } }
    val allChapters = (editorChaptersState as? UiState.Success)?.data.orEmpty()
    val existingChapterIds = remember(allChapters) { allChapters.map { it.id }.toSet() }
    val isWorking = actionState is StudyActionState.Working

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.editor_title),
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("editor_content_screen")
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
                    .widthIn(max = 760.dp)
            ) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            ExposedDropdownMenuBox(
                                expanded = dropdownExpanded,
                                onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedSubject.name,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(stringResource(R.string.editor_subject_label)) },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                                    },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = dropdownExpanded,
                                    onDismissRequest = { dropdownExpanded = false }
                                ) {
                                    subjects.forEach { subj ->
                                        DropdownMenuItem(
                                            text = { Text(subj.name) },
                                            onClick = {
                                                selectedSubjectId = subj.id
                                                dropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = activeTab == 0,
                                    onClick = { activeTab = 0 },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.editor_tab_chapters),
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_tab_chapters")
                                )
                                FilterChip(
                                    selected = activeTab == 1,
                                    onClick = { activeTab = 1 },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.editor_tab_content),
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_tab_content")
                                )
                                FilterChip(
                                    selected = activeTab == 2,
                                    onClick = { activeTab = 2 },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.editor_tab_book),
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_tab_book")
                                )
                            }
                            if (activeTab == 1) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.editor_import_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        filePicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    enabled = !isWorking,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("editor_import_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FileUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.editor_import_json))
                                }
                            }
                        }
                    }
                }

                if (activeTab == 0) {
                    editorChaptersItems(
                        subjectId = selectedSubject.id,
                        chaptersState = editorChaptersState,
                        isWorking = isWorking,
                        onLoadEnglishChaptersOnce = onLoadEnglishChaptersOnce,
                        onAddChapterClick = { showAddChapterDialog = true },
                        onEditChapterClick = { editingChapter = it },
                        onDeleteChapterClick = { deletingChapter = it }
                    )
                }

                if (activeTab == 2) {
                    item {
                        EditorBookSection(
                            subject = selectedSubject,
                            isWorking = isWorking,
                            onSaveBook = { title, url, offset ->
                                onSaveSubjectBook(selectedSubject, title, url, offset) {}
                            }
                        )
                    }
                }

                if (activeTab == 1 && importErrors.isNotEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_errors_card")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stringResource(R.string.editor_errors_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                importErrors.take(15).forEach { err ->
                                    Text(
                                        text = "• $err",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeTab == 1) previewImport?.let { preview ->
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_preview_card")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stringResource(R.string.editor_preview_title, preview.items.size),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${preview.subject} • ${preview.chapter}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                preview.items.forEachIndexed { idx, item ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "#${idx + 1} [${item.type}] ${item.topic}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            val headline = item.title.ifBlank { item.body.take(80) }
                                            Text(
                                                text = headline,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = fontForText(
                                                        headline,
                                                        MaterialTheme.typography.bodySmall.fontFamily!!
                                                    )
                                                ),
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { previewImport = null },
                                        enabled = !isWorking,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.editor_cancel_preview))
                                    }
                                    Button(
                                        onClick = {
                                            onImportItems(preview.resolvedSubjectId, preview.items) { saved ->
                                                if (saved != null) previewImport = null
                                            }
                                        },
                                        enabled = !isWorking,
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .heightIn(min = 48.dp)
                                            .testTag("editor_save_pending_button")
                                    ) {
                                        if (isWorking) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(stringResource(R.string.editor_save_pending))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeTab == 1) when (editorContentState) {
                    is UiState.Loading -> item { LoadingStateCard() }
                    is UiState.Error -> item {
                        ContentComingSoonCard(
                            title = stringResource(R.string.state_error_generic),
                            message = editorContentState.message
                        )
                    }
                    is UiState.Success -> {
                        if (allItems.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.editor_empty_subject),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        } else {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.editor_pending_section, pendingItems.size),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (pendingItems.isNotEmpty()) {
                                        TextButton(
                                            onClick = {
                                                onMarkAllPendingReviewed(
                                                    selectedSubject.id,
                                                    pendingItems.map { it.id }
                                                )
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(stringResource(R.string.editor_mark_all_reviewed))
                                        }
                                    }
                                }
                            }
                            items(items = pendingItems, key = { "p_${it.id}" }) { item ->
                                EditorContentItemCard(
                                    item = item,
                                    onToggleReviewed = { onSetReviewed(selectedSubject.id, item.id, true) },
                                    onDelete = { onDeleteItem(selectedSubject.id, item.id) }
                                )
                            }

                            item {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.editor_reviewed_section, reviewedItems.size),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(items = reviewedItems, key = { "r_${it.id}" }) { item ->
                                EditorContentItemCard(
                                    item = item,
                                    onToggleReviewed = { onSetReviewed(selectedSubject.id, item.id, false) },
                                    onDelete = { onDeleteItem(selectedSubject.id, item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddChapterDialog || editingChapter != null) {
        ChapterEditorDialog(
            initialChapter = editingChapter,
            existingIds = existingChapterIds,
            isWorking = isWorking,
            onDismiss = {
                showAddChapterDialog = false
                editingChapter = null
            },
            onSave = { chapterId, number, title, firstPage, lastPage, topics ->
                onSaveChapter(
                    selectedSubject.id,
                    chapterId,
                    number,
                    title,
                    firstPage,
                    lastPage,
                    topics
                ) { success ->
                    if (success) {
                        showAddChapterDialog = false
                        editingChapter = null
                    }
                }
            }
        )
    }

    deletingChapter?.let { target ->
        DeleteChapterConfirmDialog(
            chapter = target,
            isWorking = isWorking,
            onDismiss = { deletingChapter = null },
            onConfirm = {
                onDeleteChapter(selectedSubject.id, target.id)
                deletingChapter = null
            }
        )
    }
}

@Composable
private fun EditorContentItemCard(
    item: ContentItem,
    onToggleReviewed: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (item.reviewed) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = item.type,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = item.chapter,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                item.pageLabel()?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            val headline = item.title.ifBlank { item.body.take(100) }
            Text(
                text = headline,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = fontForText(headline, MaterialTheme.typography.titleSmall.fontFamily!!)
                ),
                maxLines = 2
            )
            Text(
                text = item.topic,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = fontForText(item.topic, MaterialTheme.typography.bodySmall.fontFamily!!)
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onToggleReviewed,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (item.reviewed) stringResource(R.string.editor_unreview)
                        else stringResource(R.string.editor_mark_reviewed)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.editor_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
