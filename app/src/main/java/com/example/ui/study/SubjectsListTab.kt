package com.example.ui.study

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.SampleContent
import com.example.data.StudentSubject
import com.example.data.StudyActivityTypes
import com.example.data.Subject
import com.example.data.SubjectCatalog
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.OfflineBanner
import com.example.ui.components.localizedSubjectName
import com.example.ui.components.subjectIconFor
import com.example.ui.components.subjectSoftColorFor
import com.example.ui.theme.fontForText
import kotlin.math.roundToInt

@Composable
fun SubjectsListTab(
    profile: UserProfile?,
    subjectsState: UiState<List<Subject>>,
    studentSubjectsState: UiState<List<StudentSubject>>,
    isOnline: Boolean,
    onOpenSubject: (Subject) -> Unit,
    onContinueLastStudied: (Subject, String?) -> Unit,
    onToggleActiveSubject: (subjectId: String, active: Boolean) -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    // Always display all 13 official Grade 10 subjects, enriched with any Firestore metadata.
    val allSubjects = remember(subjectsState) {
        val remote = (subjectsState as? UiState.Success)?.data.orEmpty().associateBy { it.id }
        SubjectCatalog.officialSubjects.map { fallback ->
            val r = remote[fallback.id]
            if (r != null && r.name.isNotBlank()) r else fallback
        }.sortedBy { it.order }
    }

    val studentSubjectMap = remember(studentSubjectsState) {
        (studentSubjectsState as? UiState.Success)?.data.orEmpty().associateBy { it.id }
    }

    val activeIds = remember(profile) { profile?.activeSubjectIds.orEmpty().toSet() }

    val filteredSubjects = remember(allSubjects, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allSubjects
        else allSubjects.filter { it.name.lowercase().contains(q) || it.id.lowercase().contains(q) }
    }

    val studyingNow = remember(filteredSubjects, activeIds) {
        filteredSubjects.filter { it.id in activeIds }
    }
    val otherSubjects = remember(filteredSubjects, activeIds) {
        filteredSubjects.filter { it.id !in activeIds }
    }

    val continueSubject = remember(allSubjects, profile, activeIds, studentSubjectMap) {
        val lastId = profile?.lastStudiedSubjectId
        if (!lastId.isNullOrBlank()) {
            allSubjects.firstOrNull { it.id == lastId }
        } else {
            val mostRecent = studentSubjectMap.values
                .filter { it.lastStudiedAt != null }
                .maxByOrNull { it.lastStudiedAt!!.seconds }
            mostRecent?.let { rec -> allSubjects.firstOrNull { it.id == rec.id } }
                ?: allSubjects.firstOrNull { it.id in activeIds }
                ?: allSubjects.firstOrNull()
        }
    }
    val continueActivity = profile?.lastStudiedActivity
        ?: continueSubject?.let { studentSubjectMap[it.id]?.lastActivityType }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .testTag("subjects_tab")
    ) {
        OfflineBanner(visible = !isOnline)

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            if (profile?.isEditor == true) {
                item(key = "editor_banner") {
                    EditorEntryCard(onClick = onOpenEditor)
                }
            }

            if (continueSubject != null && searchQuery.isBlank()) {
                item(key = "continue_card") {
                    ContinueLearningCard(
                        subject = continueSubject,
                        activityType = continueActivity,
                        onClick = { onContinueLastStudied(continueSubject, continueActivity) }
                    )
                }
            }

            item(key = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.subjects_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("subjects_search_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = stringResource(R.string.action_close)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subjects_search_input")
                )
            }

            if (filteredSubjects.isEmpty()) {
                item(key = "search_empty") {
                    Text(
                        text = stringResource(R.string.subjects_search_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                    )
                }
            } else {
                item(key = "header_studying") {
                    SectionHeader(
                        title = stringResource(R.string.subjects_section_studying),
                        count = studyingNow.size
                    )
                }
                if (studyingNow.isEmpty()) {
                    item(key = "empty_studying") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.subjects_section_empty_studying),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(items = studyingNow, key = { "active_${it.id}" }) { subject ->
                        BigSubjectRowCard(
                            subject = subject,
                            record = studentSubjectMap[subject.id],
                            isActive = true,
                            isSample = subject.id == SampleContent.SAMPLE_SUBJECT_ID,
                            onClick = { onOpenSubject(subject) },
                            onToggleActive = { onToggleActiveSubject(subject.id, false) }
                        )
                    }
                }

                item(key = "header_other") {
                    Spacer(modifier = Modifier.height(6.dp))
                    SectionHeader(
                        title = stringResource(R.string.subjects_section_other),
                        count = otherSubjects.size
                    )
                }
                items(items = otherSubjects, key = { "other_${it.id}" }) { subject ->
                    BigSubjectRowCard(
                        subject = subject,
                        record = studentSubjectMap[subject.id],
                        isActive = false,
                        isSample = subject.id == SampleContent.SAMPLE_SUBJECT_ID,
                        onClick = { onOpenSubject(subject) },
                        onToggleActive = { onToggleActiveSubject(subject.id, true) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun EditorEntryCard(onClick: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("editor_manager_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.subjects_editor_banner_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = stringResource(R.string.subjects_editor_banner_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
private fun ContinueLearningCard(
    subject: Subject,
    activityType: String?,
    onClick: () -> Unit
) {
    val name = localizedSubjectName(subject.id, subject.name)
    val activityLabel = when (activityType) {
        StudyActivityTypes.QUIZ -> stringResource(R.string.study_act_quiz)
        StudyActivityTypes.NOTES -> stringResource(R.string.study_act_notes)
        StudyActivityTypes.EXPLANATION -> stringResource(R.string.study_act_explanations)
        StudyActivityTypes.FLASHCARDS -> stringResource(R.string.study_act_flashcards)
        StudyActivityTypes.OBJECTIVES -> stringResource(R.string.study_act_objectives)
        StudyActivityTypes.READING -> stringResource(R.string.study_act_reading)
        StudyActivityTypes.TIPS -> stringResource(R.string.study_act_tips)
        StudyActivityTypes.REVISE -> stringResource(R.string.revise_title)
        else -> null
    }

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("continue_where_left_off_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(20.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f))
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
                Text(
                    text = stringResource(R.string.subjects_continue_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = fontForText(name, MaterialTheme.typography.titleLarge.fontFamily!!)
                    ),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (activityLabel != null) {
                    Text(
                        text = activityLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("continue_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.subjects_continue_action))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(50)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun BigSubjectRowCard(
    subject: Subject,
    record: StudentSubject?,
    isActive: Boolean,
    isSample: Boolean,
    onClick: () -> Unit,
    onToggleActive: () -> Unit
) {
    val displayName = localizedSubjectName(subject.id, subject.name)
    val quizAvg = record?.quizAverage?.roundToInt()
    val goalScore = record?.effectiveGoalScore
    val progressFraction = when {
        quizAvg != null && goalScore != null && goalScore > 0 -> {
            (quizAvg.toFloat() / goalScore.toFloat()).coerceIn(0f, 1f)
        }
        quizAvg != null -> (quizAvg / 100f).coerceIn(0f, 1f)
        record?.progressPercent != null -> (record.progressPercent.toFloat() / 100f).coerceIn(0f, 1f)
        else -> 0f
    }

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("subject_card_${subject.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (softBg, iconTint) = subjectSoftColorFor(subject.id)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(softBg)
                ) {
                    Icon(
                        imageVector = subjectIconFor(subject.icon),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = fontForText(
                                    displayName,
                                    MaterialTheme.typography.titleLarge.fontFamily!!
                                )
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2
                        )
                        if (isSample) {
                            Spacer(modifier = Modifier.width(8.dp))
                            SampleBadge()
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (quizAvg != null) {
                                stringResource(R.string.subjects_quiz_avg, quizAvg)
                            } else {
                                stringResource(R.string.subjects_quiz_none)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (goalScore != null) {
                                stringResource(R.string.subjects_goal_short, goalScore)
                            } else {
                                stringResource(R.string.subjects_goal_none)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { progressFraction },
                strokeCap = StrokeCap.Round,
                color = if (isActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${(progressFraction * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onToggleActive,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_active_${subject.id}")
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isActive) {
                            stringResource(R.string.subjects_move_to_other)
                        } else {
                            stringResource(R.string.subjects_move_to_studying)
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
