package com.example.ui.study

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookAnnotation
import com.example.data.BookAnnotationGeometry
import com.example.data.BookError
import com.example.data.BookLinkParser
import com.example.data.BookOperationException
import com.example.data.BookPageMapper
import com.example.data.Chapter
import com.example.data.LocalBookInfo
import com.example.data.Subject
import com.example.data.SubjectBookStorage
import com.example.ui.components.localizedSubjectName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

private sealed class BookReaderState {
    data object Loading : BookReaderState()
    data object Empty : BookReaderState()
    data class NotDownloaded(val remoteUrl: String, val sizeBytes: Long?) : BookReaderState()
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : BookReaderState()
    data class Ready(val info: LocalBookInfo) : BookReaderState()
    data class Failed(val error: BookError, val canRetryDownload: Boolean) : BookReaderState()
}

private class PdfRendererSession(file: File) : AutoCloseable {
    private val mutex = Mutex()
    private val fd: ParcelFileDescriptor =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer: PdfRenderer = PdfRenderer(fd)
    val pageCount: Int = renderer.pageCount
    private val cache = LruCache<Int, Bitmap>(6)
    @Volatile
    private var closed = false

    suspend fun readPageAspectRatio(index: Int): Float = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (closed || index !in 0 until pageCount) return@withLock 0.72f
            renderer.openPage(index).use { page ->
                if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.72f
            }
        }
    }

    suspend fun renderPage(index: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        cache.get(index)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        mutex.withLock {
            if (closed || index !in 0 until pageCount) return@withContext null
            cache.get(index)?.let { cached ->
                if (!cached.isRecycled) return@withContext cached
            }
            renderer.openPage(index).use { page ->
                val safeWidth = targetWidthPx.coerceIn(600, 1600)
                val ratio = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.41f
                val safeHeight = (safeWidth * ratio).toInt().coerceIn(400, 2600)
                val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(AndroidColor.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(index, bitmap)
                bitmap
            }
        }
    }

    override fun close() {
        closed = true
        try {
            renderer.close()
        } catch (_: Exception) {
        }
        try {
            fd.close()
        } catch (_: Exception) {
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookReaderScreen(
    subject: Subject,
    chapters: List<Chapter>,
    isOnline: Boolean,
    isEditor: Boolean,
    annotations: List<BookAnnotation> = emptyList(),
    onAddHighlight: (
        pageNumber: Int,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        color: String,
        onCreated: (String?) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onAddComment: (
        pageNumber: Int,
        x: Double,
        y: Double,
        color: String,
        text: String,
        onCreated: (String?) -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateComment: (annotationId: String, text: String, color: String?) -> Unit = { _, _, _ -> },
    onDeleteAnnotation: (annotationId: String) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val storage = remember(context) { SubjectBookStorage(context) }
    val subjectName = localizedSubjectName(subject.id, subject.name)

    var state by remember(subject.id) { mutableStateOf<BookReaderState>(BookReaderState.Loading) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showGoToPageDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAnnotationTools by remember { mutableStateOf(false) }
    var annotationMode by remember { mutableStateOf(AnnotationMode.NONE) }
    var selectedColor by remember { mutableStateOf(BookAnnotation.COLOR_YELLOW) }
    var showAnnotationsSheet by remember { mutableStateOf(false) }
    var pendingNewComment by remember { mutableStateOf<Triple<Int, Double, Double>?>(null) }
    var editingComment by remember { mutableStateOf<BookAnnotation?>(null) }
    val undoHighlightIds = remember(subject.id) { mutableStateListOf<String>() }
    val annotationsByPage = remember(annotations) { annotations.groupBy { it.pageNumber.toInt() } }
    var pendingJumpPage by remember { mutableStateOf<Int?>(null) }
    var currentVisiblePage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(0) }

    val sortedChapters = remember(chapters) { chapters.sortedBy { it.number } }

    val bookErrorMessage: (BookError) -> String = { error ->
        when (error) {
            BookError.InvalidUrl -> context.getString(R.string.book_err_invalid_url)
            is BookError.HttpError -> context.getString(R.string.book_err_http, error.code)
            BookError.NotAPdf -> context.getString(R.string.book_err_not_pdf)
            BookError.DriveAccessDenied -> context.getString(R.string.book_err_drive_access)
            BookError.Offline -> context.getString(R.string.book_err_offline)
            is BookError.NetworkError -> context.getString(R.string.book_err_network)
            BookError.CorruptedOrProtected -> context.getString(R.string.book_err_corrupted)
            BookError.InvalidLocalFile -> context.getString(R.string.book_err_local_file)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            state = BookReaderState.Loading
            val displayName = withContext(Dispatchers.IO) { storage.resolveDisplayName(uri) }
            val result = storage.importLocalPdf(uri, subject.id, displayName)
            result.fold(
                onSuccess = { info ->
                    state = BookReaderState.Ready(info)
                    snackbarHostState.showSnackbar(context.getString(R.string.book_local_imported))
                },
                onFailure = { throwable ->
                    val err = (throwable as? BookOperationException)?.error ?: BookError.InvalidLocalFile
                    state = BookReaderState.Failed(
                        error = err,
                        canRetryDownload = subject.bookUrl.isNotBlank()
                    )
                }
            )
        }
    }

    fun startDownload(remoteUrl: String) {
        if (!isOnline) {
            state = BookReaderState.Failed(BookError.Offline, canRetryDownload = true)
            return
        }
        downloadJob?.cancel()
        state = BookReaderState.Downloading(downloadedBytes = 0L, totalBytes = -1L)
        downloadJob = scope.launch {
            val result = storage.downloadPdf(
                rawUrl = remoteUrl,
                subjectId = subject.id,
                onProgress = { downloaded, total ->
                    state = BookReaderState.Downloading(downloaded, total)
                }
            )
            result.fold(
                onSuccess = { info ->
                    state = BookReaderState.Ready(info)
                    snackbarHostState.showSnackbar(context.getString(R.string.book_downloaded_offline))
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) return@fold
                    val err = (throwable as? BookOperationException)?.error
                        ?: BookError.NetworkError(throwable.message.orEmpty())
                    state = BookReaderState.Failed(error = err, canRetryDownload = true)
                }
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            downloadJob?.cancel()
        }
    }

    LaunchedEffect(subject.id, subject.bookUrl, reloadKey) {
        val localInfo = withContext(Dispatchers.IO) { storage.getLocalBookInfo(subject.id) }
        if (localInfo != null) {
            state = BookReaderState.Ready(localInfo)
        } else if (storage.hasBundledAsset(subject.id)) {
            state = BookReaderState.Loading
            val bundledInfo = storage.ensureBundledAssetCopied(subject.id)
            if (bundledInfo != null) {
                state = BookReaderState.Ready(bundledInfo)
            } else if (subject.bookUrl.isNotBlank()) {
                val cachedSize = storage.getCachedRemoteSize(subject.id, subject.bookUrl)
                state = BookReaderState.NotDownloaded(subject.bookUrl, cachedSize)
            } else {
                state = BookReaderState.Failed(
                    error = BookError.InvalidLocalFile,
                    canRetryDownload = false
                )
            }
        } else if (subject.bookUrl.isNotBlank()) {
            val cachedSize = storage.getCachedRemoteSize(subject.id, subject.bookUrl)
            state = BookReaderState.NotDownloaded(subject.bookUrl, cachedSize)
            if (isOnline && cachedSize == null) {
                val probed = storage.probeRemoteFileSize(subject.bookUrl)
                if (probed != null && probed > 0L) {
                    storage.saveCachedRemoteSize(subject.id, subject.bookUrl, probed)
                    val cur = state
                    if (cur is BookReaderState.NotDownloaded && cur.remoteUrl == subject.bookUrl) {
                        state = cur.copy(sizeBytes = probed)
                    }
                }
            }
        } else {
            state = BookReaderState.Empty
        }
    }

    val readyInfo = (state as? BookReaderState.Ready)?.info
    val pageOffset = if (subject.bookPageOffset == 0L && readyInfo?.isBundled == true && subject.id == "english") {
        10
    } else {
        subject.bookPageOffset.toInt()
    }
    val displayTitle = when {
        subject.bookTitle.isNotBlank() && readyInfo?.isLocalOnly != true -> subject.bookTitle
        readyInfo != null && readyInfo.localTitle.isNotBlank() -> readyInfo.localTitle
        subject.bookTitle.isNotBlank() -> subject.bookTitle
        else -> stringResource(R.string.book_title_fallback, subjectName)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("book_reader_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (readyInfo != null && totalPages > 0) {
                            val badge = when {
                                readyInfo.isBundled -> stringResource(R.string.book_badge_bundled)
                                readyInfo.isLocalOnly -> stringResource(R.string.book_badge_local_phone)
                                else -> stringResource(R.string.book_badge_offline)
                            }
                            Text(
                                text = "$subjectName • $badge",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    if (readyInfo != null && totalPages > 0) {
                        IconButton(
                            onClick = {
                                showAnnotationTools = !showAnnotationTools
                                if (showAnnotationTools) {
                                    if (annotationMode == AnnotationMode.NONE) {
                                        annotationMode = AnnotationMode.HIGHLIGHT
                                    }
                                } else {
                                    annotationMode = AnnotationMode.NONE
                                }
                            },
                            modifier = Modifier.testTag("book_annotate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BorderColor,
                                contentDescription = stringResource(R.string.book_annotate_action),
                                tint = if (showAnnotationTools) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(
                            onClick = { showAnnotationsSheet = true },
                            modifier = Modifier.testTag("book_annotations_list_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Bookmarks,
                                    contentDescription = if (annotations.isNotEmpty()) {
                                        stringResource(R.string.book_annotations_count_badge, annotations.size)
                                    } else {
                                        stringResource(R.string.book_annotations_list_action)
                                    }
                                )
                            }
                        }
                        IconButton(
                            onClick = { showChaptersSheet = true },
                            modifier = Modifier.testTag("book_chapters_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FormatListBulleted,
                                contentDescription = stringResource(R.string.book_chapters_action)
                            )
                        }
                        IconButton(
                            onClick = { showGoToPageDialog = true },
                            modifier = Modifier.testTag("book_go_to_page_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FindInPage,
                                contentDescription = stringResource(R.string.book_go_to_page_action)
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("book_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.book_more_options)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.book_choose_from_phone)) },
                                leadingIcon = {
                                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                }
                            )
                            if (readyInfo?.isLocalOnly == true && subject.bookUrl.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.book_download_linked)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.CloudDownload, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        startDownload(subject.bookUrl)
                                    }
                                )
                            }
                            if (readyInfo != null && !readyInfo.isBundled) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.book_delete_copy),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("book_reader_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showAnnotationTools && readyInfo != null && totalPages > 0) {
                BookAnnotationToolbar(
                    mode = annotationMode,
                    selectedColor = selectedColor,
                    canUndo = undoHighlightIds.isNotEmpty(),
                    onSelectMode = { mode -> annotationMode = mode },
                    onSelectColor = { colorKey -> selectedColor = colorKey },
                    onUndo = {
                        val lastId = undoHighlightIds.removeLastOrNull()
                        if (lastId != null) {
                            onDeleteAnnotation(lastId)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.book_highlight_undone)
                                )
                            }
                        }
                    },
                    onDone = {
                        showAnnotationTools = false
                        annotationMode = AnnotationMode.NONE
                    }
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val current = state) {
                is BookReaderState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                is BookReaderState.Empty -> {
                    BookStatusCard(
                        icon = Icons.Filled.MenuBook,
                        title = stringResource(R.string.book_coming_soon),
                        body = if (isEditor) {
                            stringResource(R.string.book_coming_soon_editor_body, subjectName)
                        } else {
                            stringResource(R.string.book_coming_soon_body, subjectName)
                        },
                        primaryLabel = stringResource(R.string.book_choose_from_phone),
                        primaryIcon = Icons.Filled.FolderOpen,
                        primaryTag = "book_choose_local_button",
                        onPrimary = { pdfPicker.launch(arrayOf("application/pdf")) }
                    )
                }

                is BookReaderState.NotDownloaded -> {
                    val sizeLabel = current.sizeBytes?.let {
                        stringResource(R.string.book_file_size, BookLinkParser.formatFileSize(it))
                    } ?: stringResource(R.string.book_file_size_unknown)
                    val bodyText = if (isOnline) {
                        "$sizeLabel\n\n${stringResource(R.string.book_download_desc)}"
                    } else {
                        "$sizeLabel\n\n${stringResource(R.string.book_offline_before_download)}"
                    }
                    BookStatusCard(
                        icon = Icons.Filled.CloudDownload,
                        title = displayTitle,
                        body = bodyText,
                        primaryLabel = stringResource(R.string.book_download_button),
                        primaryIcon = Icons.Filled.CloudDownload,
                        primaryTag = "book_download_button",
                        primaryEnabled = isOnline,
                        onPrimary = { startDownload(current.remoteUrl) },
                        secondaryLabel = stringResource(R.string.book_choose_from_phone),
                        secondaryTag = "book_choose_local_button",
                        onSecondary = { pdfPicker.launch(arrayOf("application/pdf")) }
                    )
                }

                is BookReaderState.Downloading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 460.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = stringResource(R.string.book_downloading_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                if (current.totalBytes > 0L) {
                                    val fraction = (current.downloadedBytes.toFloat() / current.totalBytes.toFloat())
                                        .coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.book_downloading_progress,
                                            BookLinkParser.formatFileSize(current.downloadedBytes),
                                            BookLinkParser.formatFileSize(current.totalBytes),
                                            (fraction * 100f).toInt()
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.book_downloading_indeterminate,
                                            BookLinkParser.formatFileSize(current.downloadedBytes)
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        downloadJob?.cancel()
                                        downloadJob = null
                                        reloadKey++
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("book_cancel_download_button")
                                ) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            }
                        }
                    }
                }

                is BookReaderState.Failed -> {
                    BookStatusCard(
                        icon = Icons.Filled.ErrorOutline,
                        iconTint = MaterialTheme.colorScheme.error,
                        title = stringResource(R.string.book_err_title),
                        body = bookErrorMessage(current.error),
                        primaryLabel = if (current.canRetryDownload) {
                            stringResource(R.string.action_retry)
                        } else {
                            stringResource(R.string.book_choose_from_phone)
                        },
                        primaryIcon = if (current.canRetryDownload) {
                            Icons.Filled.CloudDownload
                        } else {
                            Icons.Filled.FolderOpen
                        },
                        primaryTag = "book_error_primary_button",
                        onPrimary = {
                            if (current.canRetryDownload && subject.bookUrl.isNotBlank()) {
                                startDownload(subject.bookUrl)
                            } else {
                                pdfPicker.launch(arrayOf("application/pdf"))
                            }
                        },
                        secondaryLabel = if (current.canRetryDownload) {
                            stringResource(R.string.book_choose_from_phone)
                        } else null,
                        secondaryTag = "book_choose_local_button",
                        onSecondary = if (current.canRetryDownload) {
                            { pdfPicker.launch(arrayOf("application/pdf")) }
                        } else null
                    )
                }

                is BookReaderState.Ready -> {
                    PdfDocumentViewer(
                        subjectId = subject.id,
                        info = current.info,
                        pageOffset = pageOffset,
                        storage = storage,
                        annotationMode = annotationMode,
                        selectedColor = selectedColor,
                        annotationsByPage = annotationsByPage,
                        jumpToPage = pendingJumpPage,
                        onJumpHandled = { pendingJumpPage = null },
                        onPageStateChanged = { visible, count ->
                            currentVisiblePage = visible
                            totalPages = count
                        },
                        onAddHighlight = { page, x, y, width, height, color ->
                            onAddHighlight(page, x, y, width, height, color) { createdId ->
                                if (!createdId.isNullOrBlank()) {
                                    undoHighlightIds.add(createdId)
                                }
                            }
                        },
                        onRequestAddComment = { page, nx, ny ->
                            pendingNewComment = Triple(page, nx, ny)
                        },
                        onClickComment = { comment ->
                            editingComment = comment
                        },
                        onEraseHighlight = { highlightId ->
                            undoHighlightIds.remove(highlightId)
                            onDeleteAnnotation(highlightId)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.book_highlight_deleted)
                                )
                            }
                        },
                        onOpenError = { err ->
                            state = BookReaderState.Failed(
                                error = err,
                                canRetryDownload = subject.bookUrl.isNotBlank()
                            )
                        }
                    )
                }
            }
            }
        }
    }

    if (showChaptersSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showChaptersSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = stringResource(R.string.book_chapters_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (pageOffset != 0) {
                    Text(
                        text = stringResource(R.string.book_chapters_offset_note, pageOffset),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (sortedChapters.isEmpty()) {
                    Text(
                        text = stringResource(R.string.book_chapters_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 420.dp)
                    ) {
                        items(items = sortedChapters, key = { it.id }) { chapter ->
                            val targetPdfPage = BookPageMapper.printedToPdfPage(
                                printedPage = chapter.firstPage.toInt(),
                                offset = pageOffset,
                                pageCount = totalPages.coerceAtLeast(1)
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable {
                                        showChaptersSheet = false
                                        pendingJumpPage = targetPdfPage
                                    }
                                    .testTag("book_chapter_item_${chapter.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(
                                                R.string.editor_chapter_unit_prefix,
                                                chapter.number.toInt(),
                                                chapter.title
                                            ),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.editor_chapter_page_range,
                                                chapter.firstPage.toInt(),
                                                chapter.lastPage.toInt()
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = stringResource(R.string.book_pdf_page_chip, targetPdfPage),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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

    if (showGoToPageDialog && totalPages > 0) {
        var pageInput by remember { mutableStateOf(currentVisiblePage.toString()) }
        var pageError by remember { mutableStateOf<String?>(null) }
        val invalidMsg = stringResource(R.string.book_go_to_page_error, totalPages)

        AlertDialog(
            onDismissRequest = { showGoToPageDialog = false },
            title = { Text(stringResource(R.string.book_go_to_page_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pageInput,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.all { it.isDigit() }) {
                                pageInput = input
                                pageError = null
                            }
                        },
                        label = {
                            Text(stringResource(R.string.book_go_to_page_label, totalPages))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("book_go_to_page_input")
                    )
                    if (pageOffset != 0) {
                        val previewPrinted = pageInput.toIntOrNull()?.let {
                            BookPageMapper.pdfToPrintedPage(it, pageOffset)
                        }
                        if (previewPrinted != null && previewPrinted >= 1) {
                            Text(
                                text = stringResource(R.string.book_printed_page_preview, previewPrinted),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (pageError != null) {
                        Text(
                            text = pageError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = pageInput.toIntOrNull()
                        if (target == null || target !in 1..totalPages) {
                            pageError = invalidMsg
                        } else {
                            showGoToPageDialog = false
                            pendingJumpPage = target
                        }
                    },
                    modifier = Modifier.testTag("book_go_to_page_confirm")
                ) {
                    Text(stringResource(R.string.book_go_to_page_go))
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoToPageDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.book_delete_confirm_title)) },
            text = { Text(stringResource(R.string.book_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        scope.launch {
                            withContext(Dispatchers.IO) { storage.deleteBookFile(subject.id) }
                            totalPages = 0
                            reloadKey++
                            snackbarHostState.showSnackbar(context.getString(R.string.book_deleted_message))
                        }
                    },
                    modifier = Modifier.testTag("book_delete_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.book_delete_copy),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showAnnotationsSheet) {
        BookAnnotationsSheet(
            annotations = annotations,
            pageOffset = pageOffset,
            onJumpToPage = { page ->
                showAnnotationsSheet = false
                pendingJumpPage = page.coerceIn(1, totalPages.coerceAtLeast(1))
            },
            onDeleteAnnotation = { annotationId ->
                undoHighlightIds.remove(annotationId)
                val target = annotations.firstOrNull { it.id == annotationId }
                onDeleteAnnotation(annotationId)
                scope.launch {
                    val resId = if (target?.isComment == true) {
                        R.string.book_comment_deleted
                    } else {
                        R.string.book_highlight_deleted
                    }
                    snackbarHostState.showSnackbar(context.getString(resId))
                }
            },
            onDismiss = { showAnnotationsSheet = false }
        )
    }

    pendingNewComment?.let { (page, nx, ny) ->
        AddOrEditCommentDialog(
            pageNumber = page,
            pageOffset = pageOffset,
            initialText = "",
            initialColor = selectedColor,
            isEditing = false,
            onDismiss = { pendingNewComment = null },
            onSave = { text, color ->
                pendingNewComment = null
                onAddComment(page, nx, ny, color, text) { _ ->
                    scope.launch {
                        snackbarHostState.showSnackbar(context.getString(R.string.book_comment_saved))
                    }
                }
            }
        )
    }

    editingComment?.let { comment ->
        AddOrEditCommentDialog(
            pageNumber = comment.pageNumber.toInt(),
            pageOffset = pageOffset,
            initialText = comment.text,
            initialColor = comment.color,
            isEditing = true,
            onDismiss = { editingComment = null },
            onSave = { text, color ->
                editingComment = null
                onUpdateComment(comment.id, text, color)
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.book_comment_saved))
                }
            },
            onDelete = {
                editingComment = null
                onDeleteAnnotation(comment.id)
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.book_comment_deleted))
                }
            }
        )
    }
}

@Composable
private fun BookStatusCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    primaryLabel: String,
    primaryIcon: androidx.compose.ui.graphics.vector.ImageVector,
    primaryTag: String,
    onPrimary: () -> Unit,
    primaryEnabled: Boolean = true,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    secondaryLabel: String? = null,
    secondaryTag: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onPrimary,
                    enabled = primaryEnabled,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(primaryTag)
                ) {
                    Icon(
                        imageVector = primaryIcon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(primaryLabel)
                }
                if (secondaryLabel != null && onSecondary != null) {
                    OutlinedButton(
                        onClick = onSecondary,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .then(
                                if (secondaryTag != null) Modifier.testTag(secondaryTag) else Modifier
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(secondaryLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfDocumentViewer(
    subjectId: String,
    info: LocalBookInfo,
    pageOffset: Int,
    storage: SubjectBookStorage,
    annotationMode: AnnotationMode,
    selectedColor: String,
    annotationsByPage: Map<Int, List<BookAnnotation>>,
    jumpToPage: Int?,
    onJumpHandled: () -> Unit,
    onPageStateChanged: (visiblePage: Int, pageCount: Int) -> Unit,
    onAddHighlight: (pageNumber: Int, x: Double, y: Double, width: Double, height: Double, color: String) -> Unit,
    onRequestAddComment: (pageNumber: Int, nx: Double, ny: Double) -> Unit,
    onClickComment: (BookAnnotation) -> Unit,
    onEraseHighlight: (String) -> Unit,
    onOpenError: (BookError) -> Unit
) {
    val sessionState = remember(info.file.absolutePath, info.sizeBytes) {
        try {
            PdfRendererSession(info.file) to null
        } catch (_: SecurityException) {
            null to BookError.CorruptedOrProtected
        } catch (_: Exception) {
            null to BookError.CorruptedOrProtected
        }
    }

    val session = sessionState.first
    val openError = sessionState.second

    if (session == null) {
        LaunchedEffect(openError) {
            onOpenError(openError ?: BookError.CorruptedOrProtected)
        }
        return
    }

    DisposableEffect(session) {
        onDispose {
            session.close()
        }
    }

    val pageCount = session.pageCount
    if (pageCount <= 0) {
        LaunchedEffect(Unit) {
            onOpenError(BookError.CorruptedOrProtected)
        }
        return
    }

    var defaultAspectRatio by remember(session) { mutableFloatStateOf(0.72f) }
    val pageAspectRatios = remember(session) { mutableStateMapOf<Int, Float>() }

    LaunchedEffect(session) {
        val firstRatio = session.readPageAspectRatio(0)
        defaultAspectRatio = firstRatio
        pageAspectRatios[0] = firstRatio
    }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (info.lastPage - 1).coerceIn(0, pageCount - 1)
    )

    val visiblePage by remember {
        derivedStateOf { (listState.firstVisibleItemIndex + 1).coerceIn(1, pageCount) }
    }

    LaunchedEffect(visiblePage, pageCount) {
        onPageStateChanged(visiblePage, pageCount)
    }

    LaunchedEffect(listState, subjectId, pageCount) {
        snapshotFlow { listState.firstVisibleItemIndex + 1 }
            .distinctUntilChanged()
            .collect { page ->
                if (page in 1..pageCount) {
                    storage.saveLastPage(subjectId, page)
                }
            }
    }

    LaunchedEffect(jumpToPage, pageCount) {
        if (jumpToPage != null) {
            val targetIndex = (jumpToPage - 1).coerceIn(0, pageCount - 1)
            listState.scrollToItem(targetIndex)
            storage.saveLastPage(subjectId, targetIndex + 1)
            onJumpHandled()
        }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        val viewportWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val viewportHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val renderWidthPx = (viewportWidthPx * 1.35f).toInt().coerceIn(720, 1440)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                scale = 2.2f
                            }
                        }
                    )
                }
                .pointerInput(viewportWidthPx, viewportHeightPx) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.count { it.pressed }
                            if (pointerCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                if (centroidSize > 0f || zoomChange != 1f) {
                                    val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                                    val maxX = ((newScale - 1f) * viewportWidthPx) / 2f
                                    val maxY = ((newScale - 1f) * viewportHeightPx) / 2f
                                    scale = newScale
                                    if (newScale <= 1.01f) {
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        offsetX = (offsetX + panChange.x).coerceIn(-maxX, maxX)
                                        offsetY = (offsetY + panChange.y).coerceIn(-maxY, maxY)
                                    }
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            } else if (scale > 1.01f && pointerCount == 1 && annotationMode != AnnotationMode.HIGHLIGHT) {
                                val panChange = event.calculatePan()
                                if (abs(panChange.x) > 0.5f || abs(panChange.y) > 0.5f) {
                                    val maxX = ((scale - 1f) * viewportWidthPx) / 2f
                                    val maxY = ((scale - 1f) * viewportHeightPx) / 2f
                                    offsetX = (offsetX + panChange.x).coerceIn(-maxX, maxX)
                                    offsetY = (offsetY + panChange.y).coerceIn(-maxY, maxY)
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            LazyColumn(
                state = listState,
                userScrollEnabled = scale <= 1.01f && annotationMode != AnnotationMode.HIGHLIGHT,
                contentPadding = PaddingValues(
                    start = 8.dp,
                    end = 8.dp,
                    top = 8.dp,
                    bottom = 76.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offsetX
                        translationY = offsetY
                    }
                    .testTag("pdf_pages_list")
            ) {
                items(
                    count = pageCount,
                    key = { index -> index }
                ) { pageIndex ->
                    val ratio = pageAspectRatios[pageIndex] ?: defaultAspectRatio
                    val pageNumber = pageIndex + 1
                    PdfPageItem(
                        session = session,
                        pageIndex = pageIndex,
                        aspectRatio = ratio,
                        targetWidthPx = renderWidthPx,
                        pageAnnotations = annotationsByPage[pageNumber].orEmpty(),
                        annotationMode = annotationMode,
                        selectedColor = selectedColor,
                        onAddHighlight = onAddHighlight,
                        onRequestAddComment = onRequestAddComment,
                        onClickComment = onClickComment,
                        onEraseHighlight = onEraseHighlight,
                        onAspectResolved = { resolved ->
                            pageAspectRatios[pageIndex] = resolved
                        }
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier.testTag("pdf_page_indicator")
                ) {
                    val printedPage = BookPageMapper.pdfToPrintedPage(visiblePage, pageOffset)
                    val label = if (pageOffset != 0 && printedPage >= 1) {
                        stringResource(
                            R.string.book_page_indicator_with_printed,
                            visiblePage,
                            pageCount,
                            printedPage
                        )
                    } else {
                        stringResource(R.string.book_page_indicator, visiblePage, pageCount)
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }

                if (scale > 1.05f) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondary,
                        tonalElevation = 4.dp,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable {
                                scale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            }
                            .testTag("pdf_reset_zoom_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ZoomOutMap,
                                contentDescription = stringResource(R.string.book_reset_zoom),
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = String.format("%.1fx", scale),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageItem(
    session: PdfRendererSession,
    pageIndex: Int,
    aspectRatio: Float,
    targetWidthPx: Int,
    pageAnnotations: List<BookAnnotation>,
    annotationMode: AnnotationMode,
    selectedColor: String,
    onAddHighlight: (pageNumber: Int, x: Double, y: Double, width: Double, height: Double, color: String) -> Unit,
    onRequestAddComment: (pageNumber: Int, nx: Double, ny: Double) -> Unit,
    onClickComment: (BookAnnotation) -> Unit,
    onEraseHighlight: (String) -> Unit,
    onAspectResolved: (Float) -> Unit
) {
    var bitmap by remember(session, pageIndex, targetWidthPx) { mutableStateOf<Bitmap?>(null) }
    var dragStart by remember(pageIndex, annotationMode) { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember(pageIndex, annotationMode) { mutableStateOf<Offset?>(null) }
    val pageNumber = pageIndex + 1

    LaunchedEffect(session, pageIndex, targetWidthPx) {
        val rendered = session.renderPage(pageIndex, targetWidthPx)
        if (rendered != null) {
            bitmap = rendered
            if (rendered.height > 0) {
                onAspectResolved(rendered.width.toFloat() / rendered.height.toFloat())
            }
        }
    }

    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio.coerceIn(0.45f, 1.8f))
    ) {
        val pageBitmap = bitmap
        if (pageBitmap != null && !pageBitmap.isRecycled) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val pageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val pageHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val highlights = remember(pageAnnotations) {
                    pageAnnotations.filter { it.isHighlight }
                }
                val comments = remember(pageAnnotations) {
                    pageAnnotations.filter { it.isComment }
                }

                // Layer 1: Rendered PDF page
                Image(
                    bitmap = pageBitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.book_page_content_desc, pageNumber),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                // Layer 2: Saved highlights + live drag preview
                Canvas(modifier = Modifier.fillMaxSize()) {
                    highlights.forEach { item ->
                        drawRect(
                            color = annotationHighlightColor(item.color),
                            topLeft = Offset(
                                x = (item.x * size.width).toFloat(),
                                y = (item.y * size.height).toFloat()
                            ),
                            size = Size(
                                width = (item.width * size.width).toFloat(),
                                height = (item.height * size.height).toFloat()
                            )
                        )
                    }
                    val start = dragStart
                    val current = dragCurrent
                    if (annotationMode == AnnotationMode.HIGHLIGHT && start != null && current != null) {
                        val left = minOf(start.x, current.x).coerceIn(0f, size.width)
                        val top = minOf(start.y, current.y).coerceIn(0f, size.height)
                        val right = maxOf(start.x, current.x).coerceIn(0f, size.width)
                        val bottom = maxOf(start.y, current.y).coerceIn(0f, size.height)
                        val rectSize = Size(right - left, bottom - top)
                        if (rectSize.width > 1f && rectSize.height > 1f) {
                            drawRect(
                                color = annotationHighlightColor(selectedColor),
                                topLeft = Offset(left, top),
                                size = rectSize
                            )
                            drawRect(
                                color = annotationSolidColor(selectedColor),
                                topLeft = Offset(left, top),
                                size = rectSize,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }

                // Layer 3: Touch overlay (highlight drag, erase tap, long-press comment pin)
                val gestureModifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (annotationMode == AnnotationMode.HIGHLIGHT) {
                            Modifier.pointerInput(pageNumber, selectedColor, pageWidthPx, pageHeightPx) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        dragStart = offset
                                        dragCurrent = offset
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        dragCurrent = change.position
                                    },
                                    onDragEnd = {
                                        val s = dragStart
                                        val e = dragCurrent
                                        dragStart = null
                                        dragCurrent = null
                                        if (s != null && e != null) {
                                            val rect = BookAnnotationGeometry.normalizedRect(
                                                startX = s.x,
                                                startY = s.y,
                                                endX = e.x,
                                                endY = e.y,
                                                containerWidth = pageWidthPx,
                                                containerHeight = pageHeightPx
                                            )
                                            if (rect != null) {
                                                onAddHighlight(
                                                    pageNumber,
                                                    rect.x,
                                                    rect.y,
                                                    rect.width,
                                                    rect.height,
                                                    selectedColor
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        dragStart = null
                                        dragCurrent = null
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
                    .pointerInput(annotationMode, pageNumber, highlights, pageWidthPx, pageHeightPx) {
                        detectTapGestures(
                            onLongPress = { offset ->
                                if (annotationMode != AnnotationMode.ERASE) {
                                    val point = BookAnnotationGeometry.normalizedPoint(
                                        px = offset.x,
                                        py = offset.y,
                                        containerWidth = pageWidthPx,
                                        containerHeight = pageHeightPx
                                    )
                                    if (point != null) {
                                        onRequestAddComment(pageNumber, point.first, point.second)
                                    }
                                }
                            },
                            onTap = { offset ->
                                if (annotationMode == AnnotationMode.ERASE) {
                                    val point = BookAnnotationGeometry.normalizedPoint(
                                        px = offset.x,
                                        py = offset.y,
                                        containerWidth = pageWidthPx,
                                        containerHeight = pageHeightPx
                                    )
                                    if (point != null) {
                                        val hit = highlights.lastOrNull { item ->
                                            BookAnnotationGeometry.hitTestHighlight(
                                                nx = point.first,
                                                ny = point.second,
                                                x = item.x,
                                                y = item.y,
                                                width = item.width,
                                                height = item.height
                                            )
                                        }
                                        if (hit != null) {
                                            onEraseHighlight(hit.id)
                                        }
                                    }
                                }
                            }
                        )
                    }
                Box(modifier = gestureModifier)

                // Layer 4: Comment pins locked to normalized page coordinates
                comments.forEach { comment ->
                    CommentPinMarker(
                        annotation = comment,
                        containerWidthPx = pageWidthPx,
                        containerHeightPx = pageHeightPx,
                        isEraseMode = annotationMode == AnnotationMode.ERASE,
                        onClick = {
                            if (annotationMode == AnnotationMode.ERASE) {
                                onEraseHighlight(comment.id)
                            } else {
                                onClickComment(comment)
                            }
                        }
                    )
                }
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
    HorizontalDivider(color = Color.Transparent, thickness = 0.dp)
}
