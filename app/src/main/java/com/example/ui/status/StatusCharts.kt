package com.example.ui.status

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuizAttempt
import com.example.data.SubjectStatusSummary
import com.example.ui.components.localizedSubjectName
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Phone-friendly horizontally scrollable grouped bar chart showing all 13 subjects:
 * Last year's score, Current quiz average, and Goal score.
 * Empty slots mean no real value has been recorded yet — never invents data.
 */
@Composable
fun SubjectsComparisonBarChart(
    summaries: List<SubjectStatusSummary>,
    onSelectSubject: (SubjectStatusSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val lastYearColor = MaterialTheme.colorScheme.outline
    val quizAvgColor = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("subjects_bar_chart_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.status_bar_chart_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.status_bar_chart_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Legend (uses colour + distinct text labels)
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = lastYearColor, label = stringResource(R.string.status_legend_last_year))
                LegendChip(color = quizAvgColor, label = stringResource(R.string.status_legend_quiz_avg))
                LegendChip(color = goalColor, label = stringResource(R.string.status_legend_goal))
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                // Fixed Y-axis scale (100, 50, 0)
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .height(152.dp)
                        .padding(end = 6.dp)
                ) {
                    Text("100", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("50", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // Horizontally scrollable bars for all 13 subjects (crisp & readable on small phones)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    summaries.forEach { summary ->
                        val shortName = shortSubjectLabel(
                            localizedSubjectName(summary.subject.id, summary.subject.name)
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectSubject(summary) }
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                                .testTag("bar_chart_item_${summary.subject.id}")
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp)
                            ) {
                                val h = size.height
                                val w = size.width
                                // Gridlines at 0, 50, 100
                                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                drawLine(gridColor, Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f, pathEffect = dash)
                                drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1f, pathEffect = dash)
                                drawLine(gridColor, Offset(0f, h), Offset(w, h), strokeWidth = 1.5f)

                                val barGap = 4.dp.toPx()
                                val barWidth = (w - barGap * 4f) / 3f
                                val values = listOf(
                                    summary.lastYearScore?.toFloat() to lastYearColor,
                                    summary.quizAverage?.toFloat() to quizAvgColor,
                                    summary.goalScore?.toFloat() to goalColor
                                )

                                values.forEachIndexed { idx, (value, color) ->
                                    val x = barGap + idx * (barWidth + barGap)
                                    if (value != null && value >= 0f) {
                                        val clamped = value.coerceIn(0f, 100f)
                                        val barH = (clamped / 100f) * (h - 6f)
                                        val safeH = maxOf(barH, 3f)
                                        drawRoundRect(
                                            color = color,
                                            topLeft = Offset(x, h - safeH),
                                            size = Size(barWidth, safeH),
                                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                        )
                                    } else {
                                        // Subtle baseline tick indicating "no data recorded"
                                        drawLine(
                                            color = gridColor,
                                            start = Offset(x, h - 2f),
                                            end = Offset(x + barWidth, h - 2f),
                                            strokeWidth = 2f
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = shortName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.height(30.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Line chart of quiz percentages chronologically over time.
 * Shows honest empty state when 0 quizzes exist, and a clear note for 1 quiz.
 */
@Composable
fun QuizTrendLineChart(
    attempts: List<QuizAttempt>,
    title: String,
    emptyMessage: String,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val dotColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quiz_trend_chart_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (attempts.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(16.dp)
                ) {
                    Text(
                        text = emptyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val sorted = attempts.sortedBy { it.createdAt?.seconds ?: 0L }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .height(132.dp)
                            .padding(end = 8.dp)
                    ) {
                        Text("100%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("50%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("0%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(132.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        drawLine(gridColor, Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f, pathEffect = dash)
                        drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1f, pathEffect = dash)
                        drawLine(gridColor, Offset(0f, h), Offset(w, h), strokeWidth = 1.5f)

                        val padX = 12.dp.toPx()
                        val usableW = (w - padX * 2f).coerceAtLeast(1f)

                        val points = sorted.mapIndexed { idx, att ->
                            val x = if (sorted.size == 1) w / 2f
                            else padX + (idx.toFloat() / (sorted.size - 1).toFloat()) * usableW
                            val y = h - ((att.percentage.toFloat().coerceIn(0f, 100f) / 100f) * (h - 10f)) - 5f
                            Offset(x, y)
                        }

                        if (points.size >= 2) {
                            val path = Path().apply {
                                moveTo(points.first().x, points.first().y)
                                for (pt in points.drop(1)) {
                                    lineTo(pt.x, pt.y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = lineColor,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        points.forEach { pt ->
                            drawCircle(color = dotColor, radius = 5.5.dp.toPx(), center = pt)
                            drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = pt)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val dateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
                val firstLabel = sorted.first().createdAt?.let { dateFmt.format(it.toDate()) } ?: "#1"
                val lastLabel = sorted.last().createdAt?.let { dateFmt.format(it.toDate()) } ?: "#${sorted.size}"
                val latestPct = sorted.last().percentage.roundToInt()
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (sorted.size == 1) {
                            stringResource(R.string.status_line_single_point, latestPct, firstLabel)
                        } else {
                            firstLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (sorted.size > 1) {
                        Text(
                            text = "$lastLabel • $latestPct%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun shortSubjectLabel(name: String): String {
    return when {
        name.equals("Information Technology", ignoreCase = true) -> "IT"
        name.equals("Afaan Oromoo", ignoreCase = true) -> "Oromoo"
        name.equals("Mathematics", ignoreCase = true) -> "Math"
        name.equals("Geography", ignoreCase = true) -> "Geog."
        name.equals("Chemistry", ignoreCase = true) -> "Chem."
        name.equals("Economics", ignoreCase = true) -> "Econ."
        name.equals("Citizenship", ignoreCase = true) -> "Citizen."
        else -> name
    }
}
