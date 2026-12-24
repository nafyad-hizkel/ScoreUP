package com.example.ui.study

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Chapter
import com.example.data.ContentItem
import com.example.data.EnglishChaptersSeed
import com.example.data.Subject
import com.example.ui.components.localizedSubjectName
import com.example.ui.theme.fontForText
import kotlin.math.roundToInt

private enum class QuizPhase { SETUP, PLAYING, SUMMARY }

@Composable
fun QuizScreen(
    subject: Subject,
    allContent: List<ContentItem>,
    onBack: () -> Unit,
    onQuizCompleted: (
        score: Int,
        totalQuestions: Int,
        difficulty: String,
        topics: List<String>,
        missedQuestions: List<ContentItem>
    ) -> Unit,
    chapters: List<Chapter> = emptyList(),
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val subjectName = localizedSubjectName(subject.id, subject.name)
    val questionBank = remember(allContent) {
        allContent.filter {
            it.type == ContentItem.TYPE_QUESTION &&
                !it.options.isNullOrEmpty() &&
                it.answerIndex != null
        }
    }
    val availableChapters = remember(chapters, questionBank) {
        (chapters.sortedBy { it.number }.map { EnglishChaptersSeed.displayLabel(it) } +
            questionBank.map { it.chapter }).distinct()
    }
    val isSample = questionBank.any { it.isSample }

    var phase by remember { mutableStateOf(QuizPhase.SETUP) }
    var desiredCount by remember { mutableIntStateOf(5) }
    var difficulty by remember { mutableStateOf("mixed") }
    var usePageRange by remember { mutableStateOf(false) }
    var selectedChapters by remember { mutableStateOf<Set<String>>(emptySet()) }
    var fromPageText by remember { mutableStateOf("") }
    var toPageText by remember { mutableStateOf("") }

    val matchingQuestions = remember(questionBank, difficulty, usePageRange, selectedChapters, fromPageText, toPageText) {
        val fromPage = if (usePageRange) fromPageText.toIntOrNull() else null
        val toPage = if (usePageRange) toPageText.toIntOrNull() else null
        questionBank.filter { item ->
            val diffMatches = difficulty == "mixed" || item.difficulty.equals(difficulty, ignoreCase = true)
            val portionMatches = if (usePageRange) {
                item.matchesChapterOrPages(emptySet(), fromPage, toPage)
            } else {
                item.matchesChapterOrPages(selectedChapters, null, null)
            }
            diffMatches && portionMatches
        }
    }

    var quizQuestions by remember { mutableStateOf<List<ContentItem>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedOptionIndex by remember { mutableStateOf<Int?>(null) }
    var answeredCurrent by remember { mutableStateOf(false) }
    var correctCount by remember { mutableIntStateOf(0) }
    val missedQuestions = remember { mutableStateListOf<ContentItem>() }
    var attemptSaved by remember { mutableStateOf(false) }

    fun startQuiz(source: List<ContentItem>) {
        val picked = source.shuffled().take(desiredCount)
        if (picked.isEmpty()) return
        quizQuestions = picked
        currentIndex = 0
        selectedOptionIndex = null
        answeredCurrent = false
        correctCount = 0
        missedQuestions.clear()
        attemptSaved = false
        phase = QuizPhase.PLAYING
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.study_act_quiz),
                subtitle = subjectName,
                isSample = isSample,
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("quiz_screen")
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
                    .widthIn(max = 700.dp)
            ) {
                if (questionBank.isEmpty() && chapters.isEmpty()) {
                    item { ContentComingSoonCard() }
                    return@LazyColumn
                }

                when (phase) {
                    QuizPhase.SETUP -> {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = stringResource(R.string.quiz_count_label),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(5, 10, 20).forEach { count ->
                                            FilterChip(
                                                selected = desiredCount == count,
                                                onClick = { desiredCount = count },
                                                label = { Text("$count") },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("quiz_count_$count")
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = stringResource(R.string.quiz_difficulty_label),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            "easy" to R.string.quiz_diff_easy,
                                            "medium" to R.string.quiz_diff_medium,
                                            "hard" to R.string.quiz_diff_hard,
                                            "mixed" to R.string.quiz_diff_mixed
                                        ).forEach { (key, labelRes) ->
                                            FilterChip(
                                                selected = difficulty == key,
                                                onClick = { difficulty = key },
                                                label = { Text(stringResource(labelRes)) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("quiz_diff_$key")
                                            )
                                        }
                                    }
                                }
                            }
                        }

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
                            val available = matchingQuestions.size
                            Surface(
                                color = if (available == 0) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else if (available < desiredCount) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = when {
                                        available == 0 -> stringResource(R.string.quiz_none_available)
                                        available < desiredCount -> stringResource(
                                            R.string.quiz_not_enough_msg,
                                            available,
                                            desiredCount
                                        )
                                        else -> stringResource(R.string.quiz_available_count, available)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        available == 0 -> MaterialTheme.colorScheme.onErrorContainer
                                        available < desiredCount -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        item {
                            val available = matchingQuestions.size
                            Button(
                                onClick = { startQuiz(matchingQuestions) },
                                enabled = available > 0,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("quiz_start_button")
                            ) {
                                Text(
                                    text = if (available in 1 until desiredCount) {
                                        stringResource(R.string.quiz_start_with_available, available)
                                    } else {
                                        stringResource(R.string.quiz_start_button)
                                    }
                                )
                            }
                        }
                    }

                    QuizPhase.PLAYING -> {
                        val question = quizQuestions.getOrNull(currentIndex) ?: return@LazyColumn
                        val options = question.options.orEmpty()
                        val correctIdx = (question.answerIndex ?: 0L).toInt()

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(
                                        R.string.quiz_progress_label,
                                        currentIndex + 1,
                                        quizQuestions.size
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                LinearProgressIndicator(
                                    progress = { (currentIndex + 1).toFloat() / quizQuestions.size.toFloat() },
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
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        question.difficulty?.let { diff ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = diff.replaceFirstChar { it.uppercase() },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        question.pageLabel()?.let { pg ->
                                            Text(
                                                text = pg,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = question.title,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = fontForText(
                                                question.title,
                                                MaterialTheme.typography.titleLarge.fontFamily!!
                                            )
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        options.forEachIndexed { idx, optText ->
                            item(key = "opt_${currentIndex}_$idx") {
                                val isSelected = selectedOptionIndex == idx
                                val isCorrectOpt = idx == correctIdx
                                val bgColor = when {
                                    answeredCurrent && isCorrectOpt -> MaterialTheme.colorScheme.primaryContainer
                                    answeredCurrent && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.errorContainer
                                    isSelected -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val borderColor = when {
                                    answeredCurrent && isCorrectOpt -> MaterialTheme.colorScheme.primary
                                    answeredCurrent && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.error
                                    isSelected -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                                Surface(
                                    color = bgColor,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.5.dp, borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clickable(enabled = !answeredCurrent) {
                                            selectedOptionIndex = idx
                                        }
                                        .testTag("quiz_option_$idx")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(borderColor.copy(alpha = 0.2f))
                                        ) {
                                            Text(
                                                text = ('A' + idx).toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = optText,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontFamily = fontForText(
                                                    optText,
                                                    MaterialTheme.typography.bodyLarge.fontFamily!!
                                                )
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (answeredCurrent && isCorrectOpt) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        } else if (answeredCurrent && isSelected && !isCorrectOpt) {
                                            Icon(
                                                imageVector = Icons.Filled.Cancel,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (answeredCurrent) {
                            item {
                                val wasRight = selectedOptionIndex == correctIdx
                                Card(
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (wasRight) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = if (wasRight) {
                                                stringResource(R.string.quiz_correct_badge)
                                            } else {
                                                stringResource(R.string.quiz_incorrect_badge)
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (question.body.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = stringResource(R.string.quiz_explanation_label),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            Text(
                                                text = question.body,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = fontForText(
                                                        question.body,
                                                        MaterialTheme.typography.bodyMedium.fontFamily!!
                                                    )
                                                )
                                            )
                                        }
                                        question.pageLabel()?.let { pg ->
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "${question.chapter} • $pg",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            if (!answeredCurrent) {
                                Button(
                                    onClick = {
                                        val picked = selectedOptionIndex ?: return@Button
                                        answeredCurrent = true
                                        if (picked == correctIdx) {
                                            correctCount++
                                        } else {
                                            missedQuestions.add(question)
                                        }
                                    },
                                    enabled = selectedOptionIndex != null,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("quiz_check_button")
                                ) {
                                    Text(stringResource(R.string.quiz_check_answer))
                                }
                            } else {
                                val isLast = currentIndex >= quizQuestions.lastIndex
                                Button(
                                    onClick = {
                                        if (isLast) {
                                            phase = QuizPhase.SUMMARY
                                            if (!attemptSaved) {
                                                attemptSaved = true
                                                onQuizCompleted(
                                                    correctCount,
                                                    quizQuestions.size,
                                                    difficulty,
                                                    quizQuestions.map { it.topic }.distinct(),
                                                    missedQuestions.toList()
                                                )
                                            }
                                        } else {
                                            currentIndex++
                                            selectedOptionIndex = null
                                            answeredCurrent = false
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("quiz_next_button")
                                ) {
                                    Text(
                                        text = if (isLast) {
                                            stringResource(R.string.quiz_finish_button)
                                        } else {
                                            stringResource(R.string.quiz_next_question)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    QuizPhase.SUMMARY -> {
                        val total = quizQuestions.size.coerceAtLeast(1)
                        val pct = ((correctCount.toFloat() / total.toFloat()) * 100f).roundToInt()
                        item {
                            Card(
                                shape = MaterialTheme.shapes.extraLarge,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quiz_summary_card")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.quiz_result_title),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.quiz_result_score, correctCount, total, pct),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.quiz_result_saved),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (missedQuestions.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.quiz_result_missed_added,
                                                missedQuestions.size
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = { startQuiz(quizQuestions) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("quiz_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.quiz_retry_button))
                                }
                                Button(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("quiz_done_button")
                                ) {
                                    Text(stringResource(R.string.quiz_done_button))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
