package com.example.ui.status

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.StudyActivityTypes
import com.example.data.SubjectStatusSummary
import com.example.ui.components.localizedSubjectName
import com.example.ui.study.StudyTopBar
import kotlin.math.roundToInt

@Composable
fun SubjectStatusDetailScreen(
    summary: SubjectStatusSummary,
    onBack: () -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val name = localizedSubjectName(summary.subject.id, summary.subject.name)
    val ratingText = when (summary.rating) {
        1 -> "1/5 • Struggling"
        2 -> "2/5 • Weak"
        3 -> "3/5 • Okay"
        4 -> "4/5 • Good"
        5 -> "5/5 • Very good"
        else -> stringResource(R.string.status_not_set)
    }
    val lastYearText = when {
        summary.lastYearNotTaken -> stringResource(R.string.onboarding_s3_not_taken)
        summary.lastYearScore != null -> "${summary.lastYearScore} / 100"
        else -> stringResource(R.string.status_not_set)
    }
    val avgText = summary.quizAverage?.let { "${it.roundToInt()}% (${summary.quizCount})" }
        ?: stringResource(R.string.status_no_quizzes_yet)
    val goalText = summary.goalScore?.let { "$it / 100" } ?: stringResource(R.string.status_not_set)
    val gapText = when {
        summary.gapToGoal == null -> "—"
        summary.gapToGoal > 0.5 -> "+${summary.gapToGoal.roundToInt()} pts above goal"
        summary.gapToGoal < -0.5 -> "${(-summary.gapToGoal).roundToInt()} pts below goal"
        else -> "Right on goal"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StudyTopBar(
                title = name,
                subtitle = stringResource(R.string.status_title),
                onBack = onBack
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("subject_status_detail_screen")
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp)
            ) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.status_subject_snapshot),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusLabelBadge(label = summary.statusLabel)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            DetailRow(stringResource(R.string.status_field_rating), ratingText)
                            DetailRow(stringResource(R.string.status_field_last_year), lastYearText)
                            DetailRow(stringResource(R.string.status_field_current_avg), avgText)
                            DetailRow(stringResource(R.string.status_field_goal), goalText)
                            DetailRow(stringResource(R.string.status_field_gap), gapText)
                            DetailRow(
                                stringResource(R.string.status_field_objectives),
                                summary.objectivesCompleted.toString()
                            )
                        }
                    }
                }

                item {
                    QuizTrendLineChart(
                        attempts = summary.chronologicalAttempts,
                        title = stringResource(R.string.status_subject_trend_title),
                        emptyMessage = stringResource(R.string.status_subject_trend_empty)
                    )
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
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (summary.plannedWeeklyMinutes > 0.0) {
                                val pct = (summary.weeklyReadingMinutes / summary.plannedWeeklyMinutes).toFloat().coerceIn(0f, 1f)
                                Text(
                                    text = "${summary.weeklyReadingMinutes.roundToInt()} min of ${summary.plannedWeeklyMinutes.roundToInt()} min planned this week",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { pct },
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            } else {
                                Text(
                                    text = "${summary.weeklyReadingMinutes.roundToInt()} min this week (no weekly plan set)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.status_total_reading_mins, summary.totalReadingMinutes.roundToInt()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                text = stringResource(R.string.status_missed_topics_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (summary.mostMissedTopics.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.status_missed_topics_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                summary.mostMissedTopics.take(5).forEach { entry ->
                                    DetailRow(
                                        label = entry.topic,
                                        value = "${entry.missedCount} missed"
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onOpenActivity(StudyActivityTypes.QUIZ) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                        ) {
                            Text(stringResource(R.string.study_act_quiz))
                        }
                        OutlinedButton(
                            onClick = { onOpenActivity(StudyActivityTypes.NOTES) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                        ) {
                            Text(stringResource(R.string.study_act_notes))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
