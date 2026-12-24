package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AccentChoice
import com.example.data.AppPreferences
import com.example.data.ClassMembership
import com.example.data.StudentSubject
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.notifications.StudyReminderScheduler
import com.example.security.AppLockManager
import com.example.security.BiometricAvailability
import com.example.security.checkBiometricAvailability
import com.example.security.showBiometricPrompt
import com.example.ui.theme.AccentAmberLight
import com.example.ui.theme.AccentIndigoLight
import com.example.ui.theme.AccentTealLight
import com.example.viewmodel.ClassActionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile?,
    studentSubjects: List<StudentSubject>,
    appPreferences: AppPreferences,
    appLockManager: AppLockManager,
    membershipsState: UiState<List<ClassMembership>>,
    classActionState: ClassActionState,
    onBack: () -> Unit,
    onEditOnboarding: () -> Unit,
    onToggleFriends: (Boolean) -> Unit,
    onLookupClass: (String) -> Unit,
    onConfirmJoinClass: (com.example.data.ClassCodePreview) -> Unit,
    onLeaveClass: (ClassMembership) -> Unit,
    onClearClassAction: () -> Unit,
    onOpenAbout: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs by appPreferences.state.collectAsStateWithLifecycle()
    val lockStatus by appLockManager.status.collectAsStateWithLifecycle()
    val bioAvailability = remember(context) { checkBiometricAvailability(context) }

    var showSetPasswordDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showDisableLockDialog by remember { mutableStateOf(false) }
    var showReminderRationale by remember { mutableStateOf(false) }
    var leaveTarget by remember { mutableStateOf<ClassMembership?>(null) }
    var classCodeInput by remember { mutableStateOf("") }
    var cacheSizeMb by remember { mutableStateOf(0.0) }

    LaunchedEffect(Unit) {
        cacheSizeMb = withContext(Dispatchers.IO) {
            val totalBytes = folderSizeBytes(context.cacheDir) + folderSizeBytes(context.filesDir)
            totalBytes / (1024.0 * 1024.0)
        }
    }

    val savedMsg = stringResource(R.string.settings_password_saved)
    val changedMsg = stringResource(R.string.settings_password_changed)
    val disabledMsg = stringResource(R.string.settings_lock_disabled)
    val reminderSavedMsg = stringResource(R.string.settings_reminder_saved)
    val reminderOffMsg = stringResource(R.string.settings_reminder_off)
    val reminderDeniedMsg = stringResource(R.string.settings_reminder_permission_denied)
    val bioTitle = stringResource(R.string.lock_bio_prompt_title)
    val bioSubtitle = stringResource(R.string.lock_bio_enable_subtitle)
    val cancelText = stringResource(R.string.action_cancel)
    val classJoinedMsg = stringResource(R.string.settings_class_joined)
    val classLeftMsg = stringResource(R.string.settings_class_left)
    val classErrInvalid = stringResource(R.string.settings_class_err_invalid)
    val classErrNotFound = stringResource(R.string.settings_class_err_not_found)
    val classErrAlready = stringResource(R.string.settings_class_err_already)
    val classErrFailed = stringResource(R.string.settings_class_err_failed)
    val noEmailAppMsg = stringResource(R.string.about_email_no_app)
    val contactEmail = stringResource(R.string.contact_email)
    val helpSubject = stringResource(R.string.settings_help_subject)

    fun enableReminderAndSchedule() {
        appPreferences.setReminder(true, prefs.reminderHour, prefs.reminderMinute, prefs.reminderDays)
        StudyReminderScheduler.schedule(context, prefs.reminderHour, prefs.reminderMinute)
        scope.launch { snackbarHostState.showSnackbar(reminderSavedMsg) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            enableReminderAndSchedule()
        } else {
            appPreferences.setReminder(false, prefs.reminderHour, prefs.reminderMinute, prefs.reminderDays)
            StudyReminderScheduler.cancel(context)
            scope.launch { snackbarHostState.showSnackbar(reminderDeniedMsg) }
        }
    }

    LaunchedEffect(classActionState) {
        when (val st = classActionState) {
            is ClassActionState.Done -> {
                classCodeInput = ""
                val msg = if (st.key == "joined") classJoinedMsg else classLeftMsg
                snackbarHostState.showSnackbar(msg)
                onClearClassAction()
            }
            is ClassActionState.Error -> {
                val msg = when (st.key) {
                    "invalid_code" -> classErrInvalid
                    "not_found" -> classErrNotFound
                    "already_joined" -> classErrAlready
                    else -> classErrFailed
                }
                snackbarHostState.showSnackbar(msg)
                onClearClassAction()
            }
            else -> Unit
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(text = stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen")
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                // 1. PROFILE
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_profile))
                    SettingsCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = profile?.name?.ifBlank { stringResource(R.string.role_student) }
                                    ?: stringResource(R.string.role_student),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            val goalsCount = studentSubjects.count { it.effectiveGoalScore != null }
                            val activeCount = profile?.activeSubjectIds?.size ?: 0
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    R.string.status_card_account_meta,
                                    stringResource(R.string.grade_label, (profile?.grade ?: 10L).toInt()),
                                    stringResource(R.string.settings_profile_goals_summary, activeCount, goalsCount)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        SettingsNavRow(
                            icon = Icons.Filled.EditNote,
                            title = stringResource(R.string.settings_edit_onboarding),
                            subtitle = stringResource(R.string.settings_edit_onboarding_desc),
                            onClick = onEditOnboarding,
                            testTag = "settings_edit_onboarding_row"
                        )
                    }
                }

                // 2. APPEARANCE
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_appearance))
                    SettingsCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_theme_label),
                                style = MaterialTheme.typography.titleSmall
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ThemeMode.FOLLOW_PHONE to R.string.settings_theme_system,
                                    ThemeMode.LIGHT to R.string.settings_theme_light,
                                    ThemeMode.DARK to R.string.settings_theme_dark
                                ).forEach { (mode, labelRes) ->
                                    FilterChip(
                                        selected = prefs.themeMode == mode,
                                        onClick = { appPreferences.setThemeMode(mode) },
                                        label = { Text(stringResource(labelRes)) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("theme_${mode.name.lowercase(Locale.ROOT)}")
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = stringResource(R.string.settings_accent_label),
                                style = MaterialTheme.typography.titleSmall
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Triple(AccentChoice.AMBER, R.string.settings_accent_amber, AccentAmberLight),
                                    Triple(AccentChoice.TEAL, R.string.settings_accent_teal, AccentTealLight),
                                    Triple(AccentChoice.INDIGO, R.string.settings_accent_indigo, AccentIndigoLight)
                                ).forEach { (accent, labelRes, swatch) ->
                                    FilterChip(
                                        selected = prefs.accentChoice == accent,
                                        onClick = { appPreferences.setAccentChoice(accent) },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch)
                                            )
                                        },
                                        label = { Text(stringResource(labelRes)) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("accent_${accent.name.lowercase(Locale.ROOT)}")
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. ACCESSIBILITY
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_accessibility))
                    SettingsCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.settings_text_size_label,
                                    (prefs.textSizeScale * 100f).roundToInt()
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Slider(
                                value = prefs.textSizeScale,
                                onValueChange = { appPreferences.setTextSizeScale(it) },
                                valueRange = 0.9f..1.35f,
                                steps = 8
                            )
                            Text(
                                text = stringResource(R.string.settings_text_size_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = stringResource(R.string.settings_tts_speed_label, prefs.ttsSpeed),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Slider(
                                value = prefs.ttsSpeed,
                                onValueChange = { appPreferences.setTtsSpeed(it) },
                                valueRange = 0.5f..2.0f,
                                steps = 5
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_high_contrast_title),
                            subtitle = stringResource(R.string.settings_high_contrast_desc),
                            checked = prefs.highContrast,
                            onCheckedChange = appPreferences::setHighContrast,
                            testTag = "settings_high_contrast_switch"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_reduce_motion_title),
                            subtitle = stringResource(R.string.settings_reduce_motion_desc),
                            checked = prefs.reduceMotion,
                            onCheckedChange = appPreferences::setReduceMotion,
                            testTag = "settings_reduce_motion_switch"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_quiz_timer_title),
                            subtitle = stringResource(R.string.settings_quiz_timer_desc),
                            checked = prefs.quizTimerEnabled,
                            onCheckedChange = appPreferences::setQuizTimerEnabled,
                            testTag = "settings_quiz_timer_switch"
                        )
                    }
                }

                // 4. STUDY & REMINDER
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_study_prefs))
                    SettingsCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_daily_goal_label, prefs.dailyGoalMinutes),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Slider(
                                value = prefs.dailyGoalMinutes.toFloat(),
                                onValueChange = { appPreferences.setDailyGoalMinutes(it.roundToInt()) },
                                valueRange = 10f..180f,
                                steps = 16
                            )
                            Text(
                                text = stringResource(R.string.settings_timer_length_label, prefs.timerLengthMinutes),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Slider(
                                value = prefs.timerLengthMinutes.toFloat(),
                                onValueChange = { appPreferences.setTimerLengthMinutes(it.roundToInt()) },
                                valueRange = 5f..90f,
                                steps = 16
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        val timeText = String.format(Locale.US, "%02d:%02d", prefs.reminderHour, prefs.reminderMinute)
                        SettingsSwitchRow(
                            icon = Icons.Filled.Notifications,
                            title = stringResource(R.string.settings_reminder_title),
                            subtitle = if (prefs.reminderEnabled) {
                                stringResource(R.string.settings_reminder_desc_on, timeText)
                            } else {
                                stringResource(R.string.settings_reminder_desc_off)
                            },
                            checked = prefs.reminderEnabled,
                            onCheckedChange = { enable ->
                                if (!enable) {
                                    appPreferences.setReminder(false, prefs.reminderHour, prefs.reminderMinute, prefs.reminderDays)
                                    StudyReminderScheduler.cancel(context)
                                    scope.launch { snackbarHostState.showSnackbar(reminderOffMsg) }
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    showReminderRationale = true
                                } else {
                                    enableReminderAndSchedule()
                                }
                            },
                            testTag = "settings_reminder_switch"
                        )
                        if (prefs.reminderEnabled) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${stringResource(R.string.settings_reminder_time_label)}: $timeText",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            TimePickerDialog(
                                                context,
                                                { _, hour, minute ->
                                                    appPreferences.setReminder(true, hour, minute, prefs.reminderDays)
                                                    StudyReminderScheduler.schedule(context, hour, minute)
                                                    scope.launch { snackbarHostState.showSnackbar(reminderSavedMsg) }
                                                },
                                                prefs.reminderHour,
                                                prefs.reminderMinute,
                                                true
                                            ).show()
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.settings_reminder_pick_time))
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.settings_reminder_days_label),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        Calendar.MONDAY to R.string.day_mon,
                                        Calendar.TUESDAY to R.string.day_tue,
                                        Calendar.WEDNESDAY to R.string.day_wed,
                                        Calendar.THURSDAY to R.string.day_thu,
                                        Calendar.FRIDAY to R.string.day_fri,
                                        Calendar.SATURDAY to R.string.day_sat,
                                        Calendar.SUNDAY to R.string.day_sun
                                    ).forEach { (dayConst, labelRes) ->
                                        val selected = dayConst in prefs.reminderDays
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                val updated = if (selected && prefs.reminderDays.size > 1) {
                                                    prefs.reminderDays - dayConst
                                                } else {
                                                    prefs.reminderDays + dayConst
                                                }
                                                appPreferences.setReminder(true, prefs.reminderHour, prefs.reminderMinute, updated)
                                            },
                                            label = { Text(stringResource(labelRes)) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. TEACHER & CLASSES
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_teacher))
                    SettingsCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_teacher_privacy_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = classCodeInput,
                                    onValueChange = { classCodeInput = it.uppercase(Locale.ROOT).take(8) },
                                    label = { Text(stringResource(R.string.settings_class_code_label)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_class_code_input")
                                )
                                Button(
                                    onClick = { onLookupClass(classCodeInput) },
                                    enabled = classActionState !is ClassActionState.Working,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_class_lookup_button")
                                ) {
                                    if (classActionState is ClassActionState.Working) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(stringResource(R.string.settings_class_lookup_button))
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            when (membershipsState) {
                                is UiState.Loading -> Text(
                                    text = stringResource(R.string.state_loading),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                is UiState.Error -> Text(
                                    text = stringResource(R.string.state_error_generic),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                is UiState.Success -> {
                                    if (membershipsState.data.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.settings_class_empty),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        membershipsState.data.forEach { membership ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.School,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = membership.className,
                                                            style = MaterialTheme.typography.titleSmall
                                                        )
                                                        Text(
                                                            text = stringResource(
                                                                R.string.settings_class_teacher_label,
                                                                membership.teacherName,
                                                                membership.grade.toInt()
                                                            ),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    TextButton(
                                                        onClick = { leaveTarget = membership },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.settings_class_leave),
                                                            color = MaterialTheme.colorScheme.error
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
                }

                // 6. LANGUAGE
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_language))
                    SettingsCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_language_en),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.settings_language_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 7. PRIVACY & SECURITY
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_privacy))
                    SettingsCard {
                        SettingsSwitchRow(
                            icon = Icons.Filled.People,
                            title = stringResource(R.string.friends_toggle_title),
                            subtitle = if (profile?.friendsEnabled == true) {
                                stringResource(R.string.friends_toggle_desc_on)
                            } else {
                                stringResource(R.string.friends_toggle_desc_off)
                            },
                            checked = profile?.friendsEnabled == true,
                            onCheckedChange = onToggleFriends,
                            testTag = "settings_friends_switch"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_privacy_what_friends),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.settings_privacy_what_teachers),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsSwitchRow(
                            icon = Icons.Filled.Lock,
                            title = stringResource(R.string.settings_lock_toggle_title),
                            subtitle = if (lockStatus.isEnabled) {
                                stringResource(R.string.settings_lock_toggle_desc_on)
                            } else {
                                stringResource(R.string.settings_lock_toggle_desc_off)
                            },
                            checked = lockStatus.isEnabled,
                            onCheckedChange = { wantOn ->
                                if (wantOn) showSetPasswordDialog = true
                                else showDisableLockDialog = true
                            },
                            testTag = "settings_lock_switch"
                        )
                        if (lockStatus.isEnabled) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsSwitchRow(
                                icon = Icons.Filled.Fingerprint,
                                title = stringResource(R.string.settings_bio_toggle_title),
                                subtitle = when (bioAvailability) {
                                    BiometricAvailability.AVAILABLE -> stringResource(R.string.settings_bio_toggle_desc)
                                    BiometricAvailability.NONE_ENROLLED -> stringResource(R.string.settings_bio_none_enrolled)
                                    BiometricAvailability.UNAVAILABLE -> stringResource(R.string.settings_bio_unavailable)
                                },
                                checked = lockStatus.isBiometricEnabled,
                                enabled = bioAvailability == BiometricAvailability.AVAILABLE,
                                onCheckedChange = { enable ->
                                    if (!enable) {
                                        appLockManager.setBiometricEnabled(false)
                                    } else {
                                        appLockManager.setSuppressNextBackgroundLock(true)
                                        showBiometricPrompt(
                                            context = context,
                                            title = bioTitle,
                                            subtitle = bioSubtitle,
                                            negativeButtonText = cancelText,
                                            onSuccess = { appLockManager.setBiometricEnabled(true) },
                                            onError = { appLockManager.setSuppressNextBackgroundLock(false) }
                                        )
                                    }
                                },
                                testTag = "settings_bio_switch"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsNavRow(
                                icon = Icons.Filled.Password,
                                title = stringResource(R.string.settings_change_password),
                                subtitle = null,
                                onClick = { showChangePasswordDialog = true },
                                testTag = "settings_change_password_row"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(14.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_security_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 8. OFFLINE CONTENT & STORAGE
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_storage))
                    SettingsCard {
                        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(16.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_storage_summary, cacheSizeMb),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.settings_storage_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 9. HELP, ABOUT, SIGN OUT & DELETE ACCOUNT
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_help))
                    SettingsCard {
                        SettingsNavRow(
                            icon = Icons.Filled.HelpOutline,
                            title = stringResource(R.string.settings_help_title),
                            subtitle = stringResource(R.string.settings_help_body),
                            onClick = {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = "mailto:$contactEmail".toUri()
                                    putExtra(Intent.EXTRA_SUBJECT, helpSubject)
                                }
                                runCatching { context.startActivity(intent) }.onFailure {
                                    scope.launch { snackbarHostState.showSnackbar(noEmailAppMsg) }
                                }
                            },
                            testTag = "settings_help_row"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavRow(
                            icon = Icons.Filled.Info,
                            title = stringResource(R.string.settings_about_row),
                            subtitle = stringResource(R.string.settings_about_row_desc),
                            onClick = onOpenAbout,
                            testTag = "settings_about_row"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavRow(
                            icon = Icons.AutoMirrored.Filled.ExitToApp,
                            title = stringResource(R.string.action_sign_out),
                            subtitle = null,
                            onClick = onSignOut,
                            testTag = "settings_sign_out_row"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavRow(
                            icon = Icons.Filled.DeleteForever,
                            title = stringResource(R.string.action_delete_account),
                            subtitle = null,
                            tint = MaterialTheme.colorScheme.error,
                            onClick = onDeleteAccount,
                            testTag = "settings_delete_account_row"
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showSetPasswordDialog) {
        PasswordSetupDialog(
            title = stringResource(R.string.settings_set_password_title),
            requireCurrentPassword = false,
            appLockManager = appLockManager,
            onDismiss = { showSetPasswordDialog = false },
            onSaved = {
                showSetPasswordDialog = false
                scope.launch { snackbarHostState.showSnackbar(savedMsg) }
            }
        )
    }
    if (showChangePasswordDialog) {
        PasswordSetupDialog(
            title = stringResource(R.string.settings_change_password),
            requireCurrentPassword = true,
            appLockManager = appLockManager,
            onDismiss = { showChangePasswordDialog = false },
            onSaved = {
                showChangePasswordDialog = false
                scope.launch { snackbarHostState.showSnackbar(changedMsg) }
            }
        )
    }
    if (showDisableLockDialog) {
        DisableLockDialog(
            appLockManager = appLockManager,
            onDismiss = { showDisableLockDialog = false },
            onDisabled = {
                showDisableLockDialog = false
                scope.launch { snackbarHostState.showSnackbar(disabledMsg) }
            }
        )
    }
    if (showReminderRationale) {
        ReminderPermissionRationaleDialog(
            onConfirm = {
                showReminderRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    enableReminderAndSchedule()
                }
            },
            onDismiss = { showReminderRationale = false }
        )
    }
    val previewState = classActionState as? ClassActionState.PreviewReady
    if (previewState != null && profile != null) {
        ClassJoinPreviewDialog(
            preview = previewState.preview,
            onConfirm = { onConfirmJoinClass(previewState.preview) },
            onDismiss = onClearClassAction
        )
    }
    leaveTarget?.let { membership ->
        LeaveClassConfirmDialog(
            membership = membership,
            onConfirm = {
                leaveTarget = null
                if (profile != null) onLeaveClass(membership)
            },
            onDismiss = { leaveTarget = null }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface)
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun folderSizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    val children = dir.listFiles() ?: return dir.length()
    var sum = 0L
    for (child in children) {
        sum += if (child.isDirectory) folderSizeBytes(child) else child.length()
    }
    return sum
}
