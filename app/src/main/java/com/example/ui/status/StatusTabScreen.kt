package com.example.ui.status

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AchievementStatus
import com.example.data.ActionSeverity
import com.example.data.NextActionRecommendation
import com.example.data.OverallStatusSummary
import com.example.data.SubjectStatusLabel
import com.example.data.SubjectStatusSummary
import com.example.data.UiState
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.localizedSubjectName
import com.example.ui.components.subjectIconFor
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatusTabScreen(
    isLoading: Boolean,
    hasError: Boolean,
    isOnline: Boolean,
    summary: OverallStatusSummary?,
    onRetry: () -> Unit,
    onEditAnswers: () -> Unit,
    onOpenSubjectStatus: (SubjectStatusSummary) -> Unit,
    onExecuteAction: (subjectId: String, activityType: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .testTag("status_tab")
    ) {
        OfflineBanner(visible = !isOnline)

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.status_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.status_subtitle_real),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onEditAnswers,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("status_edit_answers_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.status_edit_short))
                    }
                }
            }

            if (isLoading && summary == null) {
                item { LoadingStateCard() }
                return@LazyColumn
            }
            if (hasError && summary == null) {
                item {
                    ErrorStateCard(
                        title = stringResource(R.string.profile_error_loading),
                        message = stringResource(R.string.state_error_generic),
                        onRetry = onRetry
                    )
                }
                return@LazyColumn
            }
            if (summary == null) return@LazyColumn

            // OVERVIEW KPI GRID (2 x 2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        KpiMetricCard(
                            icon = Icons.Filled.TrendingUp,
                            label = stringResource(R.string.status_kpi_quiz_avg),
                            value = summary.overallQuizAverage?.let { "${it.roundToInt()}%" } ?: "—",
                            caption = if (summary.overallQuizAverage == null) {
                                stringResource(R.string.status_kpi_no_quizzes)
                            } else {
                                stringResource(R.string.status_kpi_from_attempts, summary.quizzesCompleted)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            icon = Icons.Filled.Schedule,
                            label = stringResource(R.string.status_kpi_weekly_study),
                            value = if (summary.plannedWeeklyMinutes > 0.0) {
                                "${summary.weeklyReadingMinutes.roundToInt()} / ${summary.plannedWeeklyMinutes.roundToInt()}m"
                            } else {
                                "${summary.weeklyReadingMinutes.roundToInt()}m"
                            },
                            caption = if (summary.plannedWeeklyMinutes > 0.0) {
                                stringResource(R.string.status_kpi_vs_plan)
                            } else {
                                stringResource(R.string.status_kpi_no_plan)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        KpiMetricCard(
                            icon = Icons.Filled.Quiz,
                            label = stringResource(R.string.status_kpi_quizzes_done),
                            value = summary.quizzesCompleted.toString(),
                            caption = if (summary.quizzesCompleted == 0) {
                                stringResource(R.string.status_kpi_start_first_quiz)
                            } else {
                                stringResource(R.string.status_kpi_saved_attempts)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            icon = Icons.Filled.LocalFireDepartment,
                            label = stringResource(R.string.status_kpi_streak),
                            value = stringResource(R.string.status_streak_days, summary.streak.currentStreakDays),
                            caption = if (summary.streak.restDayUsedThisWeek) {
                                stringResource(R.string.status_rest_day_used)
                            } else {
                                stringResource(R.string.status_rest_day_available)
                            },
                            highlight = summary.streak.currentStreakDays > 0,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Friendly explanation of how streaks work (no guilt or threats)
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.status_streak_rule_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // 13-SUBJECT COMPARISON BAR CHART
            item {
                SubjectsComparisonBarChart(
                    summaries = summary.subjectSummaries,
                    onSelectSubject = onOpenSubjectStatus
                )
            }

            // QUIZ SCORE TREND LINE CHART
            item {
                QuizTrendLineChart(
                    attempts = summary.scoreTimeline,
                    title = stringResource(R.string.status_line_chart_title),
                    emptyMessage = stringResource(R.string.status_line_chart_empty)
                )
            }

            // STRONGEST & WEAKEST SUBJECTS (strictly from real quiz averages)
            item {
                StrongestWeakestCard(
                    strongest = summary.strongestSubjects,
                    weakest = summary.weakestSubjects,
                    onSelectSubject = onOpenSubjectStatus
                )
            }

            // WHAT TO DO NEXT (max 3 rule-explained actions)
            if (summary.nextActions.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.status_next_actions_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(items = summary.nextActions, key = { it.id }) { action ->
                    NextActionCard(
                        action = action,
                        onAction = { onExecuteAction(action.subjectId, action.activityType) }
                    )
                }
            }

            // ACHIEVEMENTS (permanent, never taken away)
            item {
                Text(
                    text = stringResource(R.string.status_achievements_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(items = summary.achievements, key = { it.code }) { badge ->
                AchievementCard(badge = badge)
            }

            // ALL 13 SUBJECTS BREAKDOWN LIST (tap any subject)
            item {
                Text(
                    text = stringResource(R.string.status_all_subjects_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = stringResource(R.string.status_all_subjects_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(items = summary.subjectSummaries, key = { "subj_${it.subject.id}" }) { item ->
                SubjectStatusRowCard(
                    summary = item,
                    onClick = { onOpenSubjectStatus(item) }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun KpiMetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    caption: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlight) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun StrongestWeakestCard(
    strongest: List<SubjectStatusSummary>,
    weakest: List<SubjectStatusSummary>,
    onSelectSubject: (SubjectStatusSummary) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.status_strongest_weakest_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (strongest.isEmpty() && weakest.isEmpty()) {
                Text(
                    text = stringResource(R.string.status_strongest_weakest_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.status_strongest_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        strongest.forEach { s ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSubject(s) }
                            ) {
                                Text(
                                    text = "${localizedSubjectName(s.subject.id, s.subject.name)} • ${s.quizAverage?.roundToInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.status_weakest_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        weakest.forEach { s ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSubject(s) }
                            ) {
                                Text(
                                    text = "${localizedSubjectName(s.subject.id, s.subject.name)} • ${s.quizAverage?.roundToInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp)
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
private fun NextActionCard(
    action: NextActionRecommendation,
    onAction: () -> Unit
) {
    val (bgColor, icon) = when (action.severity) {
        ActionSeverity.ATTENTION -> MaterialTheme.colorScheme.secondaryContainer to Icons.Filled.WarningAmber
        ActionSeverity.ENCOURAGE -> MaterialTheme.colorScheme.primaryContainer to Icons.Filled.Schedule
        ActionSeverity.INFO -> MaterialTheme.colorScheme.surfaceContainerLow to Icons.Filled.Info
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = bgColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("next_action_card_${action.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = action.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = action.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("next_action_button_${action.id}")
            ) {
                Text(action.buttonLabel)
            }
        }
    }
}

@Composable
private fun AchievementCard(badge: AchievementStatus) {
    val dateFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    val earnedDate = badge.earnedAt?.let { dateFmt.format(it.toDate()) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (badge.earned) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (badge.earned) 1.dp else 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        if (badge.earned) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
            ) {
                Icon(
                    imageVector = if (badge.earned) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = if (badge.earned) MaterialTheme.colorScheme.onSecondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badge.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = badge.howToEarn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (badge.earned) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (earnedDate != null) {
                            stringResource(R.string.status_badge_earned_on, earnedDate)
                        } else {
                            stringResource(R.string.status_badge_earned)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectStatusRowCard(
    summary: SubjectStatusSummary,
    onClick: () -> Unit
) {
    val name = localizedSubjectName(summary.subject.id, summary.subject.name)
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("status_subject_row_${summary.subject.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = subjectIconFor(summary.subject.icon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val avgText = summary.quizAverage?.let { "${it.roundToInt()}%" } ?: "—"
                    val goalText = summary.goalScore?.let { "$it%" } ?: "—"
                    Text(
                        text = stringResource(R.string.status_row_meta, avgText, goalText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusLabelBadge(label = summary.statusLabel)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (summary.quizAverage != null && summary.goalScore != null && summary.goalScore > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (summary.quizAverage / summary.goalScore.toDouble()).toFloat().coerceIn(0f, 1f) },
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
            }
        }
    }
}

@Composable
fun StatusLabelBadge(
    label: SubjectStatusLabel,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon, textRes) = when (label) {
        SubjectStatusLabel.ON_TRACK -> Quad(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Filled.CheckCircle,
            R.string.status_label_on_track
        )
        SubjectStatusLabel.NEEDS_ATTENTION -> Quad(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Filled.PriorityHigh,
            R.string.status_label_needs_attention
        )
        SubjectStatusLabel.NOT_ENOUGH_DATA -> Quad(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Filled.HelpOutline,
            R.string.status_label_not_enough
        )
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
