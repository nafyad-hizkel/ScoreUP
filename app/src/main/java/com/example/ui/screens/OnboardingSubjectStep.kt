package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.StudentSubject
import com.example.data.Subject
import com.example.ui.components.localizedSubjectName
import com.example.ui.components.subjectIconFor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingSubjectStep(
    subject: Subject,
    subjectIndex: Int,
    totalSubjects: Int,
    isStudyingNow: Boolean,
    existing: StudentSubject?,
    isSaving: Boolean,
    onBack: () -> Unit,
    onSaveAndNext: (
        rating: Long,
        lastYearScore: Long?,
        lastYearNotTaken: Boolean,
        goalScore: Long,
        studyHoursPerWeek: Double
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    // Key local form fields by subject.id so each subject gets fresh, prefilled state.
    var rating by remember(subject.id, existing?.rating) {
        mutableLongStateOf(existing?.rating?.coerceIn(1L, 5L) ?: 3L)
    }
    var notTaken by remember(subject.id, existing?.lastYearNotTaken) {
        mutableStateOf(existing?.lastYearNotTaken ?: false)
    }
    var lastYearText by remember(subject.id, existing?.lastYearScore) {
        mutableStateOf(existing?.lastYearScore?.toString().orEmpty())
    }
    var goalText by remember(subject.id, existing?.goalScore) {
        mutableStateOf((existing?.goalScore ?: existing?.targetScore)?.toString().orEmpty())
    }
    var hoursText by remember(subject.id, existing?.studyHoursPerWeek) {
        mutableStateOf(
            existing?.studyHoursPerWeek?.let { value ->
                if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
            }.orEmpty()
        )
    }

    var lastYearError by remember(subject.id) { mutableStateOf(false) }
    var goalError by remember(subject.id) { mutableStateOf(false) }
    var hoursError by remember(subject.id) { mutableStateOf(false) }

    val subjectDisplayName = localizedSubjectName(subject.id, subject.name)
    val ratingOptions = listOf(
        1L to stringResource(R.string.onboarding_s3_rating_1),
        2L to stringResource(R.string.onboarding_s3_rating_2),
        3L to stringResource(R.string.onboarding_s3_rating_3),
        4L to stringResource(R.string.onboarding_s3_rating_4),
        5L to stringResource(R.string.onboarding_s3_rating_5)
    )

    fun validateAndContinue() {
        val parsedLastYear = if (notTaken) null else lastYearText.trim().toIntOrNull()
        val parsedGoal = goalText.trim().toIntOrNull()
        val parsedHours = hoursText.trim().replace(',', '.').toDoubleOrNull()

        lastYearError = !notTaken && (parsedLastYear == null || parsedLastYear !in 0..100)
        goalError = parsedGoal == null || parsedGoal !in 0..100
        hoursError = parsedHours == null || parsedHours.isNaN() || parsedHours < 0.0 || parsedHours > 60.0

        if (lastYearError || goalError || hoursError) return

        onSaveAndNext(
            rating,
            parsedLastYear?.toLong(),
            notTaken,
            parsedGoal!!.toLong(),
            parsedHours!!
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = stringResource(
                            R.string.onboarding_s3_counter,
                            subjectIndex + 1,
                            totalSubjects
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("onboarding_subject_counter")
                    )
                }
                Surface(
                    color = if (isStudyingNow) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (isStudyingNow) stringResource(R.string.onboarding_s3_badge_active)
                        else stringResource(R.string.onboarding_s3_badge_other),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isStudyingNow) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.onboarding_s3_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            // One compact card for this subject
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_subject_card_${subject.id}")
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = subjectIconFor(subject.icon),
                                contentDescription = subjectDisplayName,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = subjectDisplayName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.onboarding_s3_rating_label),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ratingOptions.forEach { (value, label) ->
                            FilterChip(
                                selected = rating == value,
                                onClick = { rating = value },
                                label = { Text(text = "$value · $label") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_rating_$value")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = if (notTaken) "" else lastYearText,
                            onValueChange = { input ->
                                if (input.length <= 3 && input.all { it.isDigit() }) {
                                    lastYearText = input
                                    lastYearError = false
                                }
                            },
                            enabled = !notTaken,
                            label = { Text(stringResource(R.string.onboarding_s3_last_year_label)) },
                            singleLine = true,
                            isError = lastYearError,
                            supportingText = if (lastYearError) {
                                { Text(stringResource(R.string.onboarding_s3_error_score)) }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_last_year_input")
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable {
                                notTaken = !notTaken
                                lastYearError = false
                            }
                            .testTag("onboarding_not_taken_checkbox")
                    ) {
                        Checkbox(
                            checked = notTaken,
                            onCheckedChange = {
                                notTaken = it
                                lastYearError = false
                            }
                        )
                        Text(
                            text = stringResource(R.string.onboarding_s3_not_taken),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = goalText,
                            onValueChange = { input ->
                                if (input.length <= 3 && input.all { it.isDigit() }) {
                                    goalText = input
                                    goalError = false
                                }
                            },
                            label = { Text(stringResource(R.string.onboarding_s3_goal_label)) },
                            singleLine = true,
                            isError = goalError,
                            supportingText = if (goalError) {
                                { Text(stringResource(R.string.onboarding_s3_error_score)) }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_goal_input")
                        )

                        OutlinedTextField(
                            value = hoursText,
                            onValueChange = { input ->
                                if (input.length <= 5 && input.all { it.isDigit() || it == '.' || it == ',' }) {
                                    hoursText = input
                                    hoursError = false
                                }
                            },
                            label = { Text(stringResource(R.string.onboarding_s3_hours_label)) },
                            singleLine = true,
                            isError = hoursError,
                            supportingText = if (hoursError) {
                                { Text(stringResource(R.string.onboarding_s3_error_hours)) }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_hours_input")
                        )
                    }
                }
            }
        }

        OnboardingNavFooter(
            showBack = true,
            isSaving = isSaving,
            nextLabel = stringResource(R.string.onboarding_next),
            onBack = onBack,
            onNext = ::validateAndContinue
        )
    }
}
