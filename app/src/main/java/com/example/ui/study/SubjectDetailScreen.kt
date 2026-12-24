package com.example.ui.study

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.BookLinkParser
import com.example.data.ContentItem
import com.example.data.StudentSubject
import com.example.data.StudyActivityTypes
import com.example.data.Subject
import com.example.data.SubjectBookStorage
import com.example.data.UiState
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.localizedSubjectName
import com.example.ui.components.subjectIconFor
import kotlin.math.roundToInt

private data class StudyActivityCardData(
    val type: String,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val count: Int? = null,
    val descText: String? = null
)

@Composable
fun SubjectDetailScreen(
    subject: Subject,
    record: StudentSubject?,
    contentState: UiState<List<ContentItem>>,
    dueRevisionCount: Int,
    isOnline: Boolean,
    onBack: () -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var bookRefreshKey by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                bookRefreshKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val bookStorage = remember(context) { SubjectBookStorage(context) }
    val localBookInfo = remember(subject.id, subject.bookUrl, bookRefreshKey) {
        bookStorage.getLocalBookInfo(subject.id)
    }
    val hasBundledBook = remember(subject.id) { bookStorage.hasBundledAsset(subject.id) }
    val bundledBookSize = remember(subject.id) {
        if (hasBundledBook) bookStorage.getBundledAssetSize(subject.id) else null
    }
    val bookDesc = when {
        localBookInfo != null && localBookInfo.isLocalOnly -> stringResource(
            R.string.study_act_book_desc_local,
            BookLinkParser.formatFileSize(localBookInfo.sizeBytes)
        )
        localBookInfo != null -> stringResource(
            R.string.study_act_book_desc_offline,
            BookLinkParser.formatFileSize(localBookInfo.sizeBytes)
        )
        hasBundledBook -> stringResource(
            R.string.study_act_book_desc_bundled,
            BookLinkParser.formatFileSize(bundledBookSize ?: 0L)
        )
        subject.bookUrl.isNotBlank() && subject.bookTitle.isNotBlank() -> stringResource(
            R.string.study_act_book_desc_titled_remote,
            subject.bookTitle
        )
        subject.bookUrl.isNotBlank() -> stringResource(R.string.study_act_book_desc_remote)
        else -> stringResource(R.string.book_coming_soon)
    }

    val displayName = localizedSubjectName(subject.id, subject.name)
    val contentItems = (contentState as? UiState.Success)?.data.orEmpty()
    val hasSample = contentItems.any { it.isSample }

    val activities = listOf(
        StudyActivityCardData(
            type = StudyActivityTypes.BOOK,
            titleRes = R.string.study_act_book,
            descRes = R.string.book_coming_soon,
            descText = bookDesc,
            icon = Icons.Filled.MenuBook,
            count = null
        ),
        StudyActivityCardData(
            type = StudyActivityTypes.QUIZ,
            titleRes = R.string.study_act_quiz,
            descRes = R.string.study_act_quiz_desc,
            icon = Icons.Filled.Quiz,
            count = contentItems.count { it.type == ContentItem.TYPE_QUESTION }
        ),
        StudyActivityCardData(
            type = StudyActivityTypes.NOTES,
            titleRes = R.string.study_act_notes,
            descRes = R.string.study_act_notes_desc,
            icon = Icons.Filled.Description,
            count = contentItems.count { it.type == ContentItem.TYPE_NOTE }
        ),
        StudyActivityCardData(
            type = StudyActivityTypes.EXPLANATION,
            titleRes = R.string.study_act_explanations,
            descRes = R.string.study_act_explanations_desc,
            icon = Icons.Filled.School,
            count = contentItems.count { it.type == ContentItem.TYPE_EXPLANATION }
        ),
        StudyActivityCardData(
            type = StudyActivityTypes.FLASHCARDS,
            titleRes = R.string.study_act_flashcards,
            descRes = R.string.study_act_flashcards_desc,
            icon = Icons.Filled.Style,
            count = contentItems.count { it.type == ContentItem.TYPE_FLASHCARD }
        ),
        StudyActivityCardData(
            type = StudyActivityTypes.OBJECTIVES,
            titleRes = R.string.study_act_objectives,
            descRes = R.string.study_act_objectives_desc,
            icon = Icons.Filled.CheckBox,
            count = contentItems.count { it.type == ContentItem.TYPE_OBJECTIVE }
        ),
        StudyActivityCardData(
            type = StudyActivityTypes.READING,
            titleRes = R.string.study_act_reading,
            descRes = R.string.study_act_reading_desc,
            icon = Icons.Filled.Timer,
            count = null
        ),
        StudyActivityCardData(
            type = StudyActivityTypes.TIPS,
            titleRes = R.string.study_act_tips,
            descRes = R.string.study_act_tips_desc,
            icon = Icons.Filled.Lightbulb,
            count = contentItems.count { it.type == ContentItem.TYPE_TIP }
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StudyTopBar(
                title = displayName,
                isSample = hasSample,
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("subject_detail_screen")
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OfflineBanner(visible = !isOnline)

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = subjectIconFor(subject.icon),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    val quizAvg = record?.quizAverage?.roundToInt()
                                    val goal = record?.effectiveGoalScore
                                    Text(
                                        text = if (quizAvg != null) {
                                            stringResource(R.string.subjects_quiz_avg, quizAvg)
                                        } else {
                                            stringResource(R.string.subjects_quiz_none)
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = if (goal != null) {
                                            stringResource(R.string.subjects_goal_short, goal)
                                        } else {
                                            stringResource(R.string.subjects_goal_none)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { onOpenActivity(StudyActivityTypes.REVISE) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("open_revise_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Autorenew,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (dueRevisionCount > 0) {
                                        stringResource(R.string.study_revise_button, dueRevisionCount)
                                    } else {
                                        stringResource(R.string.study_revise_button_empty)
                                    }
                                )
                            }
                        }
                    }
                }

                if (hasSample) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.study_sample_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                when (contentState) {
                    is UiState.Loading -> item { LoadingStateCard() }
                    is UiState.Error -> item {
                        ContentComingSoonCard(
                            title = stringResource(R.string.state_error_generic),
                            message = contentState.message
                        )
                    }
                    is UiState.Success -> {
                        if (contentItems.isEmpty()) {
                            item { ContentComingSoonCard() }
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.study_what_to_do),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(items = activities, key = { it.type }) { item ->
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenActivity(item.type) }
                            .testTag("activity_card_${item.type}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 18.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(item.titleRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.descText ?: stringResource(item.descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.count != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.padding(end = 4.dp)
                                ) {
                                    Text(
                                        text = item.count.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
