package com.example.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookAnnotation
import com.example.data.BookPageMapper
import kotlin.math.roundToInt

enum class AnnotationMode {
    NONE,
    HIGHLIGHT,
    ERASE
}

fun annotationHighlightColor(colorKey: String): Color = when (colorKey) {
    BookAnnotation.COLOR_GREEN -> Color(0xFF4ADE80).copy(alpha = 0.34f)
    BookAnnotation.COLOR_BLUE -> Color(0xFF60A5FA).copy(alpha = 0.34f)
    else -> Color(0xFFFDE047).copy(alpha = 0.38f)
}

fun annotationSolidColor(colorKey: String): Color = when (colorKey) {
    BookAnnotation.COLOR_GREEN -> Color(0xFF16A34A)
    BookAnnotation.COLOR_BLUE -> Color(0xFF2563EB)
    else -> Color(0xFFEAB308)
}

fun annotationInkOnSolid(colorKey: String): Color = when (colorKey) {
    BookAnnotation.COLOR_YELLOW -> Color(0xFF0F172A)
    else -> Color.White
}

@Composable
private fun annotationColorLabel(colorKey: String): String = when (colorKey) {
    BookAnnotation.COLOR_GREEN -> stringResource(R.string.book_color_green)
    BookAnnotation.COLOR_BLUE -> stringResource(R.string.book_color_blue)
    else -> stringResource(R.string.book_color_yellow)
}

@Composable
fun BookAnnotationToolbar(
    mode: AnnotationMode,
    selectedColor: String,
    canUndo: Boolean,
    onSelectMode: (AnnotationMode) -> Unit,
    onSelectColor: (String) -> Unit,
    onUndo: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hintText = when (mode) {
        AnnotationMode.HIGHLIGHT -> stringResource(R.string.book_highlight_hint)
        AnnotationMode.ERASE -> stringResource(R.string.book_erase_hint)
        AnnotationMode.NONE -> stringResource(R.string.book_normal_hint)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("book_annotation_toolbar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                FilterChip(
                    selected = mode == AnnotationMode.HIGHLIGHT,
                    onClick = {
                        onSelectMode(
                            if (mode == AnnotationMode.HIGHLIGHT) AnnotationMode.NONE
                            else AnnotationMode.HIGHLIGHT
                        )
                    },
                    label = { Text(stringResource(R.string.book_highlight_mode)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.BorderColor,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("book_mode_highlight")
                )

                BookAnnotation.ALL_COLORS.forEach { colorKey ->
                    val swatchLabel = annotationColorLabel(colorKey)
                    val isSelected = selectedColor == colorKey
                    val solidColor = annotationSolidColor(colorKey)
                    val checkColor = annotationInkOnSolid(colorKey)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                onSelectColor(colorKey)
                                if (mode == AnnotationMode.ERASE) {
                                    onSelectMode(AnnotationMode.HIGHLIGHT)
                                }
                            }
                            .semantics { contentDescription = swatchLabel }
                            .testTag("book_color_$colorKey")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (isSelected) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(solidColor)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape
                                )
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = checkColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                FilterChip(
                    selected = mode == AnnotationMode.ERASE,
                    onClick = {
                        onSelectMode(
                            if (mode == AnnotationMode.ERASE) AnnotationMode.NONE
                            else AnnotationMode.ERASE
                        )
                    },
                    label = { Text(stringResource(R.string.book_erase_mode)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("book_mode_erase")
                )

                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("book_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.book_undo_action)
                    )
                }

                TextButton(
                    onClick = onDone,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("book_annotate_done")
                ) {
                    Text(stringResource(R.string.book_done_action))
                }
            }

            Text(
                text = hintText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
fun CommentPinMarker(
    annotation: BookAnnotation,
    containerWidthPx: Float,
    containerHeightPx: Float,
    isEraseMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val touchSizePx = with(density) { 48.dp.toPx() }
    val halfTouchPx = touchSizePx / 2f
    val pinX = (annotation.x.toFloat().coerceIn(0f, 1f) * containerWidthPx - halfTouchPx).roundToInt()
    val pinY = (annotation.y.toFloat().coerceIn(0f, 1f) * containerHeightPx - halfTouchPx).roundToInt()

    val solidColor = if (isEraseMode) {
        MaterialTheme.colorScheme.error
    } else {
        annotationSolidColor(annotation.color)
    }
    val iconTint = if (isEraseMode) {
        MaterialTheme.colorScheme.onError
    } else {
        annotationInkOnSolid(annotation.color)
    }
    val cd = stringResource(
        R.string.book_comment_pin_cd,
        annotation.pageNumber.toInt(),
        annotation.text.take(80)
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .offset { IntOffset(pinX, pinY) }
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = cd }
            .testTag("book_comment_pin_${annotation.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .shadow(elevation = 3.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(solidColor)
                .border(width = 1.5.dp, color = Color.White, shape = CircleShape)
        ) {
            Icon(
                imageVector = if (isEraseMode) Icons.Filled.Delete else Icons.Filled.ChatBubble,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun AddOrEditCommentDialog(
    pageNumber: Int,
    pageOffset: Int,
    initialText: String,
    initialColor: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (text: String, color: String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    var color by remember(initialColor) { mutableStateOf(initialColor) }
    var showEmptyError by remember { mutableStateOf(false) }

    val printedPage = if (pageOffset != 0) BookPageMapper.pdfToPrintedPage(pageNumber, pageOffset) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) {
                    stringResource(R.string.book_comment_edit_title)
                } else {
                    stringResource(R.string.book_comment_add_title)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (printedPage != null && printedPage >= 1) {
                        stringResource(R.string.book_annotations_page_printed_label, pageNumber, printedPage)
                    } else {
                        stringResource(R.string.book_comment_page_label, pageNumber)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BookAnnotation.ALL_COLORS.forEach { colorKey ->
                        val isSelected = color == colorKey
                        val label = annotationColorLabel(colorKey)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { color = colorKey }
                                .semantics { contentDescription = label }
                                .testTag("book_comment_color_$colorKey")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(if (isSelected) 30.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(annotationSolidColor(colorKey))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = CircleShape
                                    )
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = annotationInkOnSolid(colorKey),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { updated ->
                        if (updated.length <= BookAnnotation.MAX_COMMENT_LENGTH) {
                            text = updated
                            if (updated.isNotBlank()) showEmptyError = false
                        }
                    },
                    label = { Text(stringResource(R.string.book_comment_label)) },
                    supportingText = {
                        Text(
                            text = if (showEmptyError) {
                                stringResource(R.string.book_comment_empty_error)
                            } else {
                                "${text.length} / ${BookAnnotation.MAX_COMMENT_LENGTH}"
                            },
                            color = if (showEmptyError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    },
                    isError = showEmptyError,
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_comment_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = text.trim()
                    if (trimmed.isEmpty()) {
                        showEmptyError = true
                    } else {
                        onSave(trimmed, color)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("book_comment_save_button")
            ) {
                Text(stringResource(R.string.book_comment_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isEditing && onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("book_comment_delete_button")
                    ) {
                        Text(
                            text = stringResource(R.string.book_comment_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookAnnotationsSheet(
    annotations: List<BookAnnotation>,
    pageOffset: Int,
    onJumpToPage: (Int) -> Unit,
    onDeleteAnnotation: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .testTag("book_annotations_sheet")
        ) {
            Text(
                text = stringResource(R.string.book_annotations_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (annotations.isEmpty()) {
                Text(
                    text = stringResource(R.string.book_annotations_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 460.dp)
                ) {
                    items(items = annotations, key = { it.id }) { item ->
                        val pdfPage = item.pageNumber.toInt()
                        val printedPage = if (pageOffset != 0) {
                            BookPageMapper.pdfToPrintedPage(pdfPage, pageOffset)
                        } else null
                        val pageLabel = if (printedPage != null && printedPage >= 1) {
                            stringResource(R.string.book_annotations_page_printed_label, pdfPage, printedPage)
                        } else {
                            stringResource(R.string.book_annotations_page_label, pdfPage)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable {
                                    onDismiss()
                                    onJumpToPage(pdfPage)
                                }
                                .testTag("book_annotation_item_${item.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(annotationSolidColor(item.color))
                                ) {
                                    Icon(
                                        imageVector = if (item.isComment) {
                                            Icons.Filled.ChatBubble
                                        } else {
                                            Icons.Filled.FormatPaint
                                        },
                                        contentDescription = null,
                                        tint = annotationInkOnSolid(item.color),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (item.isComment) {
                                                stringResource(R.string.book_annotations_comment_label)
                                            } else {
                                                stringResource(R.string.book_annotations_highlight_label)
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = pageLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (item.isComment && item.text.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteAnnotation(item.id) },
                                    modifier = Modifier.testTag("book_annotation_delete_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.book_annotations_delete_cd),
                                        tint = MaterialTheme.colorScheme.error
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
