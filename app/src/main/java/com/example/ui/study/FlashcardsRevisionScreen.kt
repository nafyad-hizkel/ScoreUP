package com.example.ui.study

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ContentItem
import com.example.data.RevisionItem
import com.example.data.Subject
import com.example.ui.components.localizedSubjectName
import com.example.ui.theme.fontForText
import kotlinx.coroutines.launch

@Composable
fun FlashcardsScreen(
    subject: Subject,
    allContent: List<ContentItem>,
    onBack: () -> Unit,
    onCardResponse: (card: ContentItem, knewIt: Boolean) -> Unit,
    onSetCompleted: () -> Unit = {},
    onOpenRevise: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val subjectName = localizedSubjectName(subject.id, subject.name)
    val flashcards = remember(allContent) { allContent.filter { it.type == ContentItem.TYPE_FLASHCARD } }
    val isSample = flashcards.any { it.isSample }

    var index by remember(flashcards) { mutableIntStateOf(0) }
    var revealed by remember(index) { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.study_act_flashcards),
                subtitle = subjectName,
                isSample = isSample,
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("flashcards_screen")
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                if (flashcards.isEmpty()) {
                    item { ContentComingSoonCard() }
                    return@LazyColumn
                }

                if (index >= flashcards.size) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.extraLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.fc_all_done_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.fc_all_done_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedButton(
                                        onClick = { index = 0; revealed = false },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.fc_restart))
                                    }
                                    Button(
                                        onClick = onOpenRevise,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.revise_title))
                                    }
                                }
                            }
                        }
                    }
                    return@LazyColumn
                }

                val card = flashcards[index]
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.fc_progress, index + 1, flashcards.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { (index + 1).toFloat() / flashcards.size.toFloat() },
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(
                            containerColor = if (revealed) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            if (revealed) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp)
                            .clickable { revealed = !revealed }
                            .testTag("flashcard_surface")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (revealed) stringResource(R.string.fc_answer_label)
                                    else stringResource(R.string.fc_front_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            val shownText = if (revealed) card.body else card.title
                            Text(
                                text = shownText,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = fontForText(
                                        shownText,
                                        MaterialTheme.typography.headlineSmall.fontFamily!!
                                    )
                                ),
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = card.topic,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = fontForText(
                                        card.topic,
                                        MaterialTheme.typography.bodySmall.fontFamily!!
                                    )
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!revealed) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = stringResource(R.string.fc_tap_to_reveal),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (revealed) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val finishing = index + 1 >= flashcards.size
                                    onCardResponse(card, false)
                                    index++
                                    if (finishing) onSetCompleted()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("flashcard_review_again_button")
                            ) {
                                Text(stringResource(R.string.fc_review_again))
                            }
                            Button(
                                onClick = {
                                    val finishing = index + 1 >= flashcards.size
                                    onCardResponse(card, true)
                                    index++
                                    if (finishing) onSetCompleted()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("flashcard_knew_it_button")
                            ) {
                                Text(stringResource(R.string.fc_knew_it))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviseScreen(
    subject: Subject,
    allRevisionItems: List<RevisionItem>,
    onBack: () -> Unit,
    onAnswerItem: (RevisionItem, correct: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val clearedMsg = stringResource(R.string.revise_cleared_msg)
    val subjectName = localizedSubjectName(subject.id, subject.name)

    val subjectDue = remember(allRevisionItems, subject.id) {
        allRevisionItems.filter { it.subjectId == subject.id && it.due }
    }
    val topics = remember(subjectDue) {
        subjectDue.map { it.topic }.distinct().sorted()
    }
    var selectedTopic by remember { mutableStateOf<String?>(null) }

    val filteredDue = remember(subjectDue, selectedTopic) {
        if (selectedTopic == null || selectedTopic !in topics) subjectDue
        else subjectDue.filter { it.topic == selectedTopic }
    }

    var currentRevealed by remember(filteredDue.firstOrNull()?.id) { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.revise_title),
                subtitle = subjectName,
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("revise_screen")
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
                    .widthIn(max = 680.dp)
            ) {
                if (topics.size > 1) {
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedTopic == null,
                                onClick = { selectedTopic = null },
                                label = { Text(stringResource(R.string.revise_all_topics)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            topics.forEach { topic ->
                                FilterChip(
                                    selected = selectedTopic == topic,
                                    onClick = { selectedTopic = topic },
                                    label = {
                                        Text(
                                            text = topic,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = fontForText(
                                                    topic,
                                                    MaterialTheme.typography.labelMedium.fontFamily!!
                                                )
                                            )
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                if (filteredDue.isEmpty()) {
                    item {
                        ContentComingSoonCard(
                            title = stringResource(R.string.revise_empty_title),
                            message = stringResource(R.string.revise_empty_body)
                        )
                    }
                    return@LazyColumn
                }

                val active = filteredDue.first()
                item(key = active.id) {
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentRevealed = !currentRevealed }
                            .testTag("revise_item_card")
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (active.sourceType == ContentItem.TYPE_QUESTION) "Question" else "Flashcard",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        R.string.revise_streak_label,
                                        active.consecutiveCorrect.toInt()
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = active.title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = fontForText(
                                        active.title,
                                        MaterialTheme.typography.titleLarge.fontFamily!!
                                    )
                                ),
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = active.topic,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = fontForText(
                                        active.topic,
                                        MaterialTheme.typography.bodySmall.fontFamily!!
                                    )
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (!currentRevealed) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = stringResource(R.string.fc_tap_to_reveal),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        if (active.sourceType == ContentItem.TYPE_QUESTION &&
                                            !active.options.isNullOrEmpty() &&
                                            active.answerIndex != null
                                        ) {
                                            val ans = active.options.getOrNull(active.answerIndex.toInt())
                                            if (ans != null) {
                                                Text(
                                                    text = ans,
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontFamily = fontForText(
                                                            ans,
                                                            MaterialTheme.typography.titleMedium.fontFamily!!
                                                        )
                                                    ),
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                            }
                                        }
                                        if (active.body.isNotBlank()) {
                                            Text(
                                                text = active.body,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = fontForText(
                                                        active.body,
                                                        MaterialTheme.typography.bodyMedium.fontFamily!!
                                                    )
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (currentRevealed) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    currentRevealed = false
                                    onAnswerItem(active, false)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("revise_missed_button")
                            ) {
                                Text(stringResource(R.string.revise_missed_again))
                            }
                            Button(
                                onClick = {
                                    val willClear = active.consecutiveCorrect + 1L >= 2L
                                    currentRevealed = false
                                    onAnswerItem(active, true)
                                    if (willClear) {
                                        scope.launch { snackbarHostState.showSnackbar(clearedMsg) }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("revise_correct_button")
                            ) {
                                Text(stringResource(R.string.revise_got_it))
                            }
                        }
                    }
                }
            }
        }
    }
}
