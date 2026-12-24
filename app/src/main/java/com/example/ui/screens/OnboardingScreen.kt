package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.StudentSubject
import com.example.data.Subject
import com.example.data.SubjectCatalog
import com.example.data.UserProfile
import com.example.data.computeStrengthSummary
import com.example.security.AppLockManager
import com.example.security.BiometricAvailability
import com.example.security.checkBiometricAvailability
import com.example.security.showBiometricPrompt
import com.example.ui.components.OfflineBanner
import com.example.ui.components.localizedSubjectName
import com.example.ui.components.subjectIconFor
import com.example.viewmodel.OnboardingSaveState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    profile: UserProfile,
    studentSubjects: List<StudentSubject>,
    availableSubjects: List<Subject>,
    isOnline: Boolean,
    saveState: OnboardingSaveState,
    appLockManager: AppLockManager,
    isEditMode: Boolean,
    onSaveStatus: (grade: Long, note: String, nextStep: Long, persistStep: Boolean, onDone: () -> Unit) -> Unit,
    onSaveActiveSubjects: (ids: List<String>, nextStep: Long, persistStep: Boolean, onDone: () -> Unit) -> Unit,
    onSaveSubjectAssessment: (
        subjectId: String,
        subjectName: String,
        rating: Long,
        lastYearScore: Long?,
        lastYearNotTaken: Boolean,
        goalScore: Long,
        studyHoursPerWeek: Double,
        nextStep: Long,
        nextSubjectIndex: Long,
        persistProgress: Boolean,
        documentExists: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onSaveAdditionalNote: (note: String, nextStep: Long, persistStep: Boolean, onDone: () -> Unit) -> Unit,
    onUpdateStep: (step: Long, subjectIndex: Long?) -> Unit,
    onCompleteOnboarding: () -> Unit,
    onClearError: () -> Unit,
    onExitEditMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val totalSteps = if (isEditMode) 5 else UserProfile.TOTAL_ONBOARDING_STEPS
    val orderedSubjects = remember(availableSubjects) {
        if (availableSubjects.size >= 13) availableSubjects.sortedBy { it.order }
        else SubjectCatalog.officialSubjects
    }
    val subjectMap = remember(studentSubjects) { studentSubjects.associateBy { it.id } }

    var currentStep by rememberSaveable(isEditMode) {
        mutableIntStateOf(
            if (isEditMode) 1 else profile.onboardingStep.toInt().coerceIn(1, 6)
        )
    }
    var currentSubjectIndex by rememberSaveable(isEditMode) {
        mutableIntStateOf(
            if (isEditMode) 0 else profile.onboardingSubjectIndex.toInt().coerceIn(0, orderedSubjects.lastIndex)
        )
    }

    // Step 1 state
    var selectedGrade by rememberSaveable { mutableLongStateOf(profile.grade.takeIf { it in 9L..12L } ?: 10L) }
    var statusNote by rememberSaveable { mutableStateOf(profile.currentStatusNote.orEmpty()) }
    var statusNoteError by remember { mutableStateOf(false) }

    // Step 2 state
    var selectedSubjectIds by rememberSaveable {
        mutableStateOf(ArrayList(profile.activeSubjectIds))
    }
    var subjectsError by remember { mutableStateOf(false) }

    // Step 4 state
    var additionalNote by rememberSaveable { mutableStateOf(profile.additionalNote.orEmpty()) }

    val progressFraction by animateFloatAsState(
        targetValue = when {
            currentStep == 3 -> (2f + (currentSubjectIndex + 1).toFloat() / orderedSubjects.size.toFloat()) / totalSteps.toFloat()
            else -> currentStep.toFloat() / totalSteps.toFloat()
        }.coerceIn(0f, 1f),
        label = "onboarding_progress"
    )

    val isSaving = saveState is OnboardingSaveState.Saving
    val firstName = profile.name.trim().substringBefore(" ").ifBlank {
        stringResource(R.string.role_student)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Column {
                            Text(
                                text = if (isEditMode) {
                                    stringResource(R.string.onboarding_edit_title)
                                } else {
                                    stringResource(R.string.app_name)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step_label, currentStep, totalSteps),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    },
                    navigationIcon = {
                        if (isEditMode) {
                            IconButton(
                                onClick = onExitEditMode,
                                modifier = Modifier.testTag("onboarding_close_edit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_close)
                                )
                            }
                        }
                    }
                )
                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .testTag("onboarding_progress_bar")
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("onboarding_screen")
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OfflineBanner(visible = !isOnline)

            AnimatedVisibility(visible = saveState is OnboardingSaveState.Error) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_save_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            when (currentStep) {
                1 -> OnboardingStatusStep(
                    selectedGrade = selectedGrade,
                    statusNote = statusNote,
                    noteError = statusNoteError,
                    isSaving = isSaving,
                    onGradeSelected = { selectedGrade = it },
                    onNoteChange = {
                        if (it.length <= 400) {
                            statusNote = it
                            statusNoteError = false
                            onClearError()
                        }
                    },
                    onNext = {
                        if (statusNote.trim().length < 3) {
                            statusNoteError = true
                            return@OnboardingStatusStep
                        }
                        onSaveStatus(selectedGrade, statusNote, 2L, !isEditMode) {
                            currentStep = 2
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )

                2 -> OnboardingActiveSubjectsStep(
                    subjects = orderedSubjects,
                    selectedIds = selectedSubjectIds,
                    showError = subjectsError,
                    isSaving = isSaving,
                    onToggleSubject = { id ->
                        val next = ArrayList(selectedSubjectIds)
                        if (next.contains(id)) next.remove(id) else next.add(id)
                        selectedSubjectIds = next
                        subjectsError = false
                        onClearError()
                    },
                    onSelectAll = {
                        selectedSubjectIds = ArrayList(orderedSubjects.map { it.id })
                        subjectsError = false
                    },
                    onClearAll = {
                        selectedSubjectIds = arrayListOf()
                    },
                    onBack = {
                        if (!isEditMode) onUpdateStep(1L, null)
                        currentStep = 1
                    },
                    onNext = {
                        if (selectedSubjectIds.isEmpty()) {
                            subjectsError = true
                            return@OnboardingActiveSubjectsStep
                        }
                        onSaveActiveSubjects(selectedSubjectIds, 3L, !isEditMode) {
                            currentStep = 3
                            currentSubjectIndex = currentSubjectIndex.coerceIn(0, orderedSubjects.lastIndex)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )

                3 -> {
                    val safeIdx = currentSubjectIndex.coerceIn(0, orderedSubjects.lastIndex)
                    val subject = orderedSubjects[safeIdx]
                    val existingRecord = subjectMap[subject.id]
                    val isStudyingNow = selectedSubjectIds.contains(subject.id)
                    OnboardingSubjectStep(
                        subject = subject,
                        subjectIndex = safeIdx,
                        totalSubjects = orderedSubjects.size,
                        isStudyingNow = isStudyingNow,
                        existing = existingRecord,
                        isSaving = isSaving,
                        onBack = {
                            if (safeIdx > 0) {
                                val prev = safeIdx - 1
                                currentSubjectIndex = prev
                                if (!isEditMode) onUpdateStep(3L, prev.toLong())
                            } else {
                                currentStep = 2
                                if (!isEditMode) onUpdateStep(2L, 0L)
                            }
                        },
                        onSaveAndNext = { rating, lastYearScore, notTaken, goalScore, hours ->
                            val isLast = safeIdx >= orderedSubjects.lastIndex
                            val nextStep = if (isLast) 4L else 3L
                            val nextIndex = if (isLast) orderedSubjects.lastIndex.toLong() else (safeIdx + 1).toLong()
                            onSaveSubjectAssessment(
                                subject.id,
                                subject.name,
                                rating,
                                lastYearScore,
                                notTaken,
                                goalScore,
                                hours,
                                nextStep,
                                nextIndex,
                                !isEditMode,
                                existingRecord != null
                            ) {
                                if (isLast) {
                                    currentStep = 4
                                } else {
                                    currentSubjectIndex = safeIdx + 1
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                    )
                }

                4 -> OnboardingAdditionalNoteStep(
                    note = additionalNote,
                    isSaving = isSaving,
                    onNoteChange = {
                        if (it.length <= 600) {
                            additionalNote = it
                            onClearError()
                        }
                    },
                    onBack = {
                        val lastIdx = orderedSubjects.lastIndex
                        currentSubjectIndex = lastIdx
                        currentStep = 3
                        if (!isEditMode) onUpdateStep(3L, lastIdx.toLong())
                    },
                    onNext = {
                        onSaveAdditionalNote(additionalNote, 5L, !isEditMode) {
                            currentStep = 5
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )

                5 -> OnboardingSummaryStep(
                    firstName = firstName,
                    subjects = orderedSubjects,
                    assessments = subjectMap,
                    isEditMode = isEditMode,
                    isSaving = isSaving,
                    onBack = {
                        currentStep = 4
                        if (!isEditMode) onUpdateStep(4L, null)
                    },
                    onNext = {
                        if (isEditMode) {
                            onExitEditMode()
                        } else {
                            onUpdateStep(6L, null)
                            currentStep = 6
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )

                else -> OnboardingAppLockStep(
                    appLockManager = appLockManager,
                    isSaving = isSaving,
                    onBack = {
                        currentStep = 5
                        onUpdateStep(5L, null)
                    },
                    onFinish = onCompleteOnboarding,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingStatusStep(
    selectedGrade: Long,
    statusNote: String,
    noteError: Boolean,
    isSaving: Boolean,
    onGradeSelected: (Long) -> Unit,
    onNoteChange: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.onboarding_s1_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.onboarding_s1_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.onboarding_s1_grade_label),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(9L, 10L, 11L, 12L).forEach { grade ->
                    FilterChip(
                        selected = selectedGrade == grade,
                        onClick = { onGradeSelected(grade) },
                        label = { Text(text = stringResource(R.string.grade_label, grade.toInt())) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_grade_$grade")
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = statusNote,
                onValueChange = onNoteChange,
                label = { Text(text = stringResource(R.string.onboarding_s1_note_label)) },
                placeholder = { Text(text = stringResource(R.string.onboarding_s1_note_hint)) },
                isError = noteError,
                supportingText = {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (noteError) stringResource(R.string.onboarding_s1_note_error) else ""
                        )
                        Text(
                            text = stringResource(R.string.onboarding_s1_char_count, statusNote.length)
                        )
                    }
                },
                minLines = 4,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_status_note_input")
            )
        }

        OnboardingNavFooter(
            showBack = false,
            isSaving = isSaving,
            nextLabel = stringResource(R.string.onboarding_next),
            onBack = {},
            onNext = onNext
        )
    }
}

@Composable
private fun OnboardingActiveSubjectsStep(
    subjects: List<Subject>,
    selectedIds: List<String>,
    showError: Boolean,
    isSaving: Boolean,
    onToggleSubject: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                Text(
                    text = stringResource(R.string.onboarding_s2_title),
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.onboarding_s2_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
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
                            text = stringResource(R.string.onboarding_s2_selected_count, selectedIds.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Row {
                        TextButton(
                            onClick = onSelectAll,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.onboarding_s2_select_all))
                        }
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.onboarding_s2_clear))
                        }
                    }
                }
                if (showError) {
                    Text(
                        text = stringResource(R.string.onboarding_s2_error_min),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            items(subjects, key = { it.id }) { subject ->
                val checked = selectedIds.contains(subject.id)
                val label = localizedSubjectName(subject.id, subject.name)
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = if (checked) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (checked) 2.dp else 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable { onToggleSubject(subject.id) }
                        .testTag("onboarding_subject_toggle_${subject.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        ) {
                            Icon(
                                imageVector = subjectIconFor(subject.icon),
                                contentDescription = null,
                                tint = if (checked) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (checked) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleSubject(subject.id) }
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
            onNext = onNext
        )
    }
}

@Composable
private fun OnboardingAdditionalNoteStep(
    note: String,
    isSaving: Boolean,
    onNoteChange: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text(
                text = stringResource(R.string.onboarding_s4_title),
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_s4_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(22.dp))
            OutlinedTextField(
                value = note,
                onValueChange = onNoteChange,
                label = { Text(text = stringResource(R.string.onboarding_s4_note_label)) },
                placeholder = { Text(text = stringResource(R.string.onboarding_s4_note_hint)) },
                supportingText = {
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = stringResource(R.string.onboarding_s4_char_count, note.length))
                    }
                },
                minLines = 5,
                maxLines = 8,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_additional_note_input")
            )
        }

        OnboardingNavFooter(
            showBack = true,
            isSaving = isSaving,
            nextLabel = stringResource(R.string.onboarding_next),
            onBack = onBack,
            onNext = onNext
        )
    }
}

@Composable
private fun OnboardingSummaryStep(
    firstName: String,
    subjects: List<Subject>,
    assessments: Map<String, StudentSubject>,
    isEditMode: Boolean,
    isSaving: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = remember(subjects, assessments) { computeStrengthSummary(subjects, assessments) }
    val strong1 = summary.strongest.getOrNull(0)?.let { localizedSubjectName(it.id, it.name) } ?: "-"
    val strong2 = summary.strongest.getOrNull(1)?.let { localizedSubjectName(it.id, it.name) } ?: "-"
    val weak1 = summary.weakest.getOrNull(0)?.let { localizedSubjectName(it.id, it.name) } ?: "-"
    val weak2 = summary.weakest.getOrNull(1)?.let { localizedSubjectName(it.id, it.name) } ?: "-"

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Filled.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.onboarding_s5_title, firstName),
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.onboarding_s5_message, strong1, strong2, weak1, weak2),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            SummarySubjectGroupCard(
                title = stringResource(R.string.onboarding_s5_strongest_title),
                subjects = summary.strongest,
                isStrong = true
            )
            Spacer(modifier = Modifier.height(12.dp))
            SummarySubjectGroupCard(
                title = stringResource(R.string.onboarding_s5_weakest_title),
                subjects = summary.weakest,
                isStrong = false
            )
        }

        OnboardingNavFooter(
            showBack = true,
            isSaving = isSaving,
            nextLabel = if (isEditMode) stringResource(R.string.onboarding_done) else stringResource(R.string.onboarding_next),
            onBack = onBack,
            onNext = onNext
        )
    }
}

@Composable
private fun SummarySubjectGroupCard(
    title: String,
    subjects: List<Subject>,
    isStrong: Boolean
) {
    val containerColor = if (isStrong) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (isStrong) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                subjects.forEach { subject ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = subjectIconFor(subject.icon),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = localizedSubjectName(subject.id, subject.name),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingAppLockStep(
    appLockManager: AppLockManager,
    isSaving: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bioAvailability = remember(context) { checkBiometricAvailability(context) }

    var showPasswordForm by rememberSaveable { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var lockConfigured by rememberSaveable { mutableStateOf(appLockManager.isLockEnabled()) }
    var bioConfigured by rememberSaveable { mutableStateOf(appLockManager.isBiometricEnabled()) }

    val minLenError = stringResource(R.string.lock_error_min_length)
    val mismatchError = stringResource(R.string.lock_error_mismatch)
    val saveError = stringResource(R.string.lock_error_save)
    val bioTitle = stringResource(R.string.lock_bio_prompt_title)
    val bioSubtitle = stringResource(R.string.lock_bio_enable_subtitle)
    val bioNegative = stringResource(R.string.action_cancel)

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        if (lockConfigured) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    )
            ) {
                Icon(
                    imageVector = if (lockConfigured) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = if (lockConfigured) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (!lockConfigured) {
                Text(
                    text = stringResource(R.string.onboarding_s6_title),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.onboarding_s6_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))

                if (showPasswordForm) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            OutlinedTextField(
                                value = password,
                                onValueChange = {
                                    password = it
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.lock_new_password_label)) },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) stringResource(R.string.lock_hide_password)
                                            else stringResource(R.string.lock_show_password)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_lock_password_input")
                            )
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.lock_confirm_password_label)) },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_lock_confirm_input")
                            )
                            if (formError != null) {
                                Text(
                                    text = formError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Button(
                                onClick = {
                                    when {
                                        password.length < AppLockManager.MIN_PASSWORD_LENGTH -> formError = minLenError
                                        password != confirmPassword -> formError = mismatchError
                                        appLockManager.setPassword(password) -> {
                                            password = ""
                                            confirmPassword = ""
                                            lockConfigured = true
                                        }
                                        else -> formError = saveError
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("onboarding_lock_save_button")
                            ) {
                                Text(text = stringResource(R.string.settings_save_password))
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = { showPasswordForm = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("onboarding_set_password_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.onboarding_s6_set_password))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onFinish,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("onboarding_skip_lock_button")
                    ) {
                        Text(text = stringResource(R.string.onboarding_skip))
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_s6_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Text(
                    text = if (bioConfigured) stringResource(R.string.onboarding_s6_lock_ready_bio)
                    else stringResource(R.string.onboarding_s6_lock_ready),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (bioAvailability == BiometricAvailability.AVAILABLE && !bioConfigured) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.onboarding_s6_fingerprint_title),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.onboarding_s6_fingerprint_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    appLockManager.setSuppressNextBackgroundLock(true)
                                    showBiometricPrompt(
                                        context = context,
                                        title = bioTitle,
                                        subtitle = bioSubtitle,
                                        negativeButtonText = bioNegative,
                                        onSuccess = {
                                            appLockManager.setBiometricEnabled(true)
                                            bioConfigured = true
                                        },
                                        onError = {
                                            appLockManager.setSuppressNextBackgroundLock(false)
                                        }
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("onboarding_enable_fingerprint_button")
                            ) {
                                Text(text = stringResource(R.string.onboarding_s6_enable_fingerprint))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Button(
                    onClick = onFinish,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("onboarding_enter_app_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(text = stringResource(R.string.onboarding_s6_enter_app))
                    }
                }
            }
        }

        if (!lockConfigured) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.Start,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    TextButton(
                        onClick = {
                            if (showPasswordForm) showPasswordForm = false else onBack()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.onboarding_back))
                    }
                }
            }
        }
    }
}

@Composable
fun OnboardingNavFooter(
    showBack: Boolean,
    isSaving: Boolean,
    nextLabel: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (showBack) {
                OutlinedButton(
                    onClick = onBack,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("onboarding_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.onboarding_back))
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }

            Button(
                onClick = onNext,
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(50.dp)
                    .widthIn(min = 140.dp)
                    .testTag("onboarding_next_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.onboarding_saving))
                } else {
                    Text(text = nextLabel)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
