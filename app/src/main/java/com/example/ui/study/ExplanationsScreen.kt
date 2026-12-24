package com.example.ui.study

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.R
import com.example.data.Chapter
import com.example.data.ContentItem
import com.example.data.StudentSubject
import com.example.data.Subject
import com.example.ui.components.localizedSubjectName
import com.example.ui.theme.fontForText
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExplanationsScreen(
    subject: Subject,
    record: StudentSubject?,
    allContent: List<ContentItem>,
    onBack: () -> Unit,
    onSaveLastExplained: (topic: String, level: String) -> Unit,
    defaultTtsSpeed: Float = 1.0f,
    chapters: List<Chapter> = emptyList(),
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val tts = rememberStudyTtsController(context, initialSpeed = defaultTtsSpeed)
    val noAppMsg = stringResource(R.string.exp_video_no_app)

    val subjectName = localizedSubjectName(subject.id, subject.name)
    val explanations = remember(allContent) { allContent.filter { it.type == ContentItem.TYPE_EXPLANATION } }
    val videos = remember(allContent) {
        allContent.filter {
            it.type == ContentItem.TYPE_VIDEO &&
                !it.url.isNullOrBlank() &&
                (it.url.startsWith("https://") || it.url.startsWith("http://"))
        }
    }
    val topics = remember(chapters, explanations) {
        (chapters.sortedBy { it.number }.flatMap { it.topics } +
            explanations.map { it.topic }).distinct()
    }
    val isSample = explanations.any { it.isSample }

    var selectedTopic by remember(topics) { mutableStateOf<String?>(null) }
    var selectedLevel by remember { mutableStateOf("medium") }

    val lastTopic = record?.lastExplainedTopic?.takeIf { it in topics }
    val lastLevel = record?.lastExplainedLevel?.takeIf { it in ContentItem.ALL_LEVELS } ?: "medium"

    val matchingExplanation = remember(explanations, selectedTopic, selectedLevel) {
        if (selectedTopic == null) null
        else explanations.firstOrNull {
            it.topic == selectedTopic && it.level.equals(selectedLevel, ignoreCase = true)
        }
    }
    val availableLevelsForTopic = remember(explanations, selectedTopic) {
        if (selectedTopic == null) emptyList()
        else explanations.filter { it.topic == selectedTopic }.mapNotNull { it.level?.lowercase() }.distinct()
    }
    val topicVideos = remember(videos, selectedTopic) {
        if (selectedTopic == null) emptyList()
        else videos.filter { it.topic.equals(selectedTopic, ignoreCase = true) }
    }

    LaunchedEffect(selectedTopic, selectedLevel, matchingExplanation) {
        tts.stop()
        val topic = selectedTopic
        if (topic != null && matchingExplanation != null) {
            tts.prepareFor(subject.id, matchingExplanation.body)
            onSaveLastExplained(topic, selectedLevel)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudyTopBar(
                title = stringResource(R.string.study_act_explanations),
                subtitle = subjectName,
                isSample = isSample,
                onBack = {
                    tts.stop()
                    onBack()
                }
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("explanations_screen")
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
                if (topics.isEmpty()) {
                    item {
                        ContentComingSoonCard(
                            title = stringResource(R.string.study_coming_soon_title),
                            message = stringResource(R.string.exp_no_topics)
                        )
                    }
                    return@LazyColumn
                }

                if (lastTopic != null && selectedTopic == null) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedTopic = lastTopic
                                    selectedLevel = lastLevel
                                }
                                .testTag("exp_continue_last_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.exp_continue_title),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "$lastTopic • ${lastLevel.replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = fontForText(
                                                lastTopic,
                                                MaterialTheme.typography.titleSmall.fontFamily!!
                                            )
                                        ),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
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
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.exp_topic_label),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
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

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.exp_level_label),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "light" to R.string.exp_level_light,
                                    "medium" to R.string.exp_level_medium,
                                    "detailed" to R.string.exp_level_detailed
                                ).forEach { (key, labelRes) ->
                                    FilterChip(
                                        selected = selectedLevel == key,
                                        onClick = { selectedLevel = key },
                                        label = { Text(stringResource(labelRes)) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("exp_level_$key")
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedTopic != null && matchingExplanation == null) {
                    item {
                        val availLabel = availableLevelsForTopic.joinToString(", ") {
                            it.replaceFirstChar { ch -> ch.uppercase() }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (availableLevelsForTopic.isEmpty()) {
                                    stringResource(R.string.exp_no_reviewed_for_topic)
                                } else {
                                    stringResource(
                                        R.string.exp_level_missing,
                                        selectedLevel,
                                        availLabel
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (matchingExplanation != null) {
                    // Read-aloud TTS Card
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (tts.voiceStatus == TtsVoiceStatus.AVAILABLE) {
                                            Icons.Filled.VolumeUp
                                        } else {
                                            Icons.Filled.VolumeOff
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.exp_tts_title),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                when (tts.voiceStatus) {
                                    TtsVoiceStatus.MISSING_VOICE -> {
                                        Text(
                                            text = stringResource(
                                                R.string.exp_tts_voice_missing,
                                                tts.activeLanguageLabel
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    TtsVoiceStatus.UNAVAILABLE -> {
                                        Text(
                                            text = stringResource(R.string.exp_tts_unavailable),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    else -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    if (tts.isPlaying) {
                                                        tts.pause()
                                                    } else {
                                                        tts.play(
                                                            "${matchingExplanation.title}. ${matchingExplanation.body}",
                                                            subject.id
                                                        )
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("tts_play_pause_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (tts.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    if (tts.isPlaying) stringResource(R.string.exp_tts_pause)
                                                    else stringResource(R.string.exp_tts_play)
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { tts.stop() },
                                                enabled = tts.isPlaying || tts.isPaused,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("tts_stop_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Stop,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(stringResource(R.string.exp_tts_stop))
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = stringResource(R.string.exp_tts_speed),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                                                FilterChip(
                                                    selected = tts.speechRate == speed,
                                                    onClick = { tts.updateSpeed(speed) },
                                                    label = { Text("${speed}x") },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Explanation Body Card
                    item {
                        Card(
                            shape = MaterialTheme.shapes.extraLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                matchingExplanation.pageLabel()?.let { pg ->
                                    Text(
                                        text = "${matchingExplanation.chapter} • $pg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                if (matchingExplanation.title.isNotBlank()) {
                                    Text(
                                        text = matchingExplanation.title,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = fontForText(
                                                matchingExplanation.title,
                                                MaterialTheme.typography.headlineSmall.fontFamily!!
                                            )
                                        ),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                }
                                Text(
                                    text = matchingExplanation.body,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = fontForText(
                                            matchingExplanation.body,
                                            MaterialTheme.typography.bodyLarge.fontFamily!!
                                        )
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Editor-provided YouTube videos only (never invent links)
                    if (topicVideos.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.exp_videos_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(items = topicVideos, key = { it.id }) { video ->
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val intent = Intent(Intent.ACTION_VIEW, video.url!!.toUri())
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            scope.launch { snackbarHostState.showSnackbar(noAppMsg) }
                                        }
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = video.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = fontForText(
                                                    video.title,
                                                    MaterialTheme.typography.titleSmall.fontFamily!!
                                                )
                                            )
                                        )
                                        if (!video.source.isNullOrBlank()) {
                                            Text(
                                                text = stringResource(R.string.exp_video_source, video.source),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = video.url.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringResource(R.string.exp_video_open),
                                        tint = MaterialTheme.colorScheme.primary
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
