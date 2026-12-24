package com.example.ui.study

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.ContentItem
import com.example.data.ReadingSession
import com.example.data.StudentSubject
import com.example.data.StudyRepository
import com.example.data.Subject
import com.example.ui.components.formatConsentDate
import com.example.ui.components.localizedSubjectName
import com.example.ui.theme.fontForText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ObjectivesScreen(
    subject: Subject,
    record: StudentSubject?,
    allContent: List<ContentItem>,
    onBack: () -> Unit,
    onToggleObjective: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val subjectName = localizedSubjectName(subject.id, subject.name)
    val objectives = remember(allContent) { allContent.filter { it.type == ContentItem.TYPE_OBJECTIVE } }
    val completedSet = remember(record) { record?.completedObjectiveIds.orEmpty().toSet() }
    val doneCount = objectives.count { it.id in completedSet }
    val isSample = objectives.any { it.isSample }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.study_act_objectives),
                subtitle = subjectName,
                isSample = isSample,
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("objectives_screen")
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
                if (objectives.isEmpty()) {
                    item {
                        ContentComingSoonCard(
                            title = stringResource(R.string.study_coming_soon_title),
                            message = stringResource(R.string.obj_none)
                        )
                    }
                    return@LazyColumn
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.obj_progress, doneCount, objectives.size),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = {
                                    if (objectives.isEmpty()) 0f
                                    else doneCount.toFloat() / objectives.size.toFloat()
                                },
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }
                }

                items(items = objectives, key = { it.id }) { obj ->
                    val checked = obj.id in completedSet
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleObjective(obj.id) }
                            .testTag("objective_card_${obj.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleObjective(obj.id) },
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f).padding(top = 10.dp)) {
                                if (obj.title.isNotBlank()) {
                                    Text(
                                        text = obj.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = fontForText(
                                                obj.title,
                                                MaterialTheme.typography.titleSmall.fontFamily!!
                                            )
                                        ),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (obj.body.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = obj.body,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = fontForText(
                                                obj.body,
                                                MaterialTheme.typography.bodyMedium.fontFamily!!
                                            )
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                obj.pageLabel()?.let { pg ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${obj.chapter} • $pg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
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

@Composable
fun ReadingTimeScreen(
    subject: Subject,
    record: StudentSubject?,
    recentSessions: List<ReadingSession>,
    onBack: () -> Unit,
    onSaveSession: (durationSeconds: Long, onDone: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val subjectName = localizedSubjectName(subject.id, subject.name)

    var isRunning by remember { mutableStateOf(false) }
    var accumulatedMs by remember { mutableLongStateOf(0L) }
    var startedAtElapsedMs by remember { mutableLongStateOf(0L) }
    var displaySeconds by remember { mutableLongStateOf(0L) }

    fun pauseTimer() {
        if (!isRunning) return
        accumulatedMs += (SystemClock.elapsedRealtime() - startedAtElapsedMs).coerceAtLeast(0L)
        isRunning = false
        displaySeconds = accumulatedMs / 1000L
    }

    // Automatically pause the timer whenever the app goes into the background.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                pauseTimer()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            pauseTimer()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isRunning, startedAtElapsedMs, accumulatedMs) {
        while (isRunning) {
            val totalMs = accumulatedMs + (SystemClock.elapsedRealtime() - startedAtElapsedMs).coerceAtLeast(0L)
            displaySeconds = totalMs / 1000L
            delay(250L)
        }
    }

    val currentWeekKey = StudyRepository.currentWeekKey()
    val weeklyMinutes = if (record?.readingWeekKey == currentWeekKey) {
        record.weeklyReadingMinutes ?: 0.0
    } else {
        0.0
    }
    val plannedHours = record?.studyHoursPerWeek ?: 0.0
    val plannedMinutes = plannedHours * 60.0
    val savedTemplate = stringResource(R.string.reading_saved_msg)
    val subjectSessions = remember(recentSessions, subject.id) {
        recentSessions.filter { it.subjectId == subject.id }.take(10)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.study_act_reading),
                subtitle = subjectName,
                onBack = {
                    pauseTimer()
                    onBack()
                }
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("reading_time_screen")
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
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
                                .padding(24.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.reading_timer_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = formatTimer(displaySeconds),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("reading_timer_text")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.reading_paused_bg_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        if (isRunning) {
                                            pauseTimer()
                                        } else {
                                            startedAtElapsedMs = SystemClock.elapsedRealtime()
                                            isRunning = true
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("reading_start_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (isRunning) stringResource(R.string.reading_pause)
                                        else stringResource(R.string.reading_start)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        pauseTimer()
                                        val secToSave = displaySeconds
                                        if (secToSave >= 1L) {
                                            val formatted = formatTimer(secToSave)
                                            onSaveSession(secToSave) { ok ->
                                                if (ok) {
                                                    accumulatedMs = 0L
                                                    displaySeconds = 0L
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            String.format(Locale.US, savedTemplate, formatted)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    enabled = displaySeconds >= 1L,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("reading_stop_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.reading_stop_save))
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = stringResource(R.string.reading_weekly_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (plannedMinutes > 0.0) {
                                val pct = (weeklyMinutes / plannedMinutes).toFloat().coerceIn(0f, 1f)
                                Text(
                                    text = stringResource(
                                        R.string.reading_weekly_progress,
                                        weeklyMinutes,
                                        plannedMinutes,
                                        plannedHours
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { pct },
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.reading_no_goal),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.reading_recent_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (subjectSessions.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.reading_no_sessions),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(items = subjectSessions, key = { it.id }) { session ->
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = formatTimer(session.durationSeconds),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = formatConsentDate(session.createdAt) ?: session.weekKey,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudyTipsScreen(
    subject: Subject,
    allContent: List<ContentItem>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val subjectName = localizedSubjectName(subject.id, subject.name)
    val tips = remember(allContent) { allContent.filter { it.type == ContentItem.TYPE_TIP } }
    val isSample = tips.any { it.isSample }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.study_act_tips),
                subtitle = subjectName,
                isSample = isSample,
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("study_tips_screen")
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
                if (tips.isEmpty()) {
                    item {
                        ContentComingSoonCard(
                            title = stringResource(R.string.study_coming_soon_title),
                            message = stringResource(R.string.tips_none)
                        )
                    }
                    return@LazyColumn
                }

                items(items = tips, key = { it.id }) { tip ->
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lightbulb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (tip.title.isNotBlank()) {
                                    Text(
                                        text = tip.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = fontForText(
                                                tip.title,
                                                MaterialTheme.typography.titleMedium.fontFamily!!
                                            )
                                        ),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                if (tip.body.isNotBlank()) {
                                    Text(
                                        text = tip.body,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = fontForText(
                                                tip.body,
                                                MaterialTheme.typography.bodyLarge.fontFamily!!
                                            )
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

private fun formatTimer(totalSeconds: Long): String {
    val hrs = totalSeconds / 3600L
    val mins = (totalSeconds % 3600L) / 60L
    val secs = totalSeconds % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
