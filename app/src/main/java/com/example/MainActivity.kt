package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutWithCleanup
import com.example.data.AppPreferences
import com.example.data.ClassRepository
import com.example.data.FirestoreProvider
import com.example.data.NetworkMonitor
import com.example.data.RankingRepository
import com.example.data.ScoreUpRepository
import com.example.data.StudyRepository
import com.example.data.UiState
import com.example.security.AppLockManager
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.ConsentScreen
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ScoreUpTheme
import com.example.viewmodel.ClassViewModel
import com.example.viewmodel.RankingViewModel
import com.example.viewmodel.SessionViewModel
import com.example.viewmodel.StudyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appPreferences = remember { AppPreferences(applicationContext) }
            val prefs by appPreferences.state.collectAsStateWithLifecycle()
            ScoreUpTheme(
                themeMode = prefs.themeMode,
                accentChoice = prefs.accentChoice,
                textSizeScale = prefs.textSizeScale,
                highContrast = prefs.highContrast,
                reduceMotion = prefs.reduceMotion
            ) {
                ScoreUpApp(appPreferences = appPreferences)
            }
        }
    }
}

@Composable
private fun ScoreUpApp(appPreferences: AppPreferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val networkMonitor = remember(context) { NetworkMonitor(context) }
    val appLockManager = remember(context) { AppLockManager(context) }
    val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle(initialValue = true)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var splashResolved by remember { mutableStateOf(false) }
    var isUnlocked by remember { mutableStateOf(!appLockManager.isLockEnabled()) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Lock the app after 2 minutes in the background whenever local app lock is enabled.
    DisposableEffect(lifecycleOwner, appLockManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    appLockManager.markAppBackgrounded()
                }
                Lifecycle.Event.ON_START -> {
                    if (Firebase.auth.currentUser != null && appLockManager.shouldLockOnForeground()) {
                        isUnlocked = false
                    }
                    appLockManager.clearBackgroundTimer()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        var authCheckDone = currentUser != null
        if (!authCheckDone) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    authCheckDone = true
                },
                onUnauthenticated = {
                    authCheckDone = true
                }
            )
        }
        delay(650L)
        while (!authCheckDone) {
            delay(50L)
        }
        isUnlocked = currentUser == null || !appLockManager.isLockEnabled()
        splashResolved = true
    }

    if (!splashResolved) {
        SplashScreen()
        return
    }

    val user = currentUser
    if (user == null) {
        SignInScreen(
            isOnline = isOnline,
            onAuthSuccess = {
                isUnlocked = !appLockManager.isLockEnabled()
                currentUser = Firebase.auth.currentUser
            }
        )
        return
    }

    if (!isUnlocked && appLockManager.isLockEnabled()) {
        AppLockScreen(
            appLockManager = appLockManager,
            onUnlocked = { isUnlocked = true },
            onForgotPasswordConfirmed = {
                appLockManager.clearLock()
                signOutWithCleanup(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = {
                        isUnlocked = true
                        currentUser = null
                    }
                )
            }
        )
        return
    }

    val uid = user.uid
    key(uid) {
        AuthenticatedSession(
            currentUserId = uid,
            fallbackDisplayName = user.displayName ?: "",
            isOnline = isOnline,
            credentialManager = credentialManager,
            appLockManager = appLockManager,
            appPreferences = appPreferences,
            onSignOut = {
                signOutWithCleanup(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = {
                        isUnlocked = true
                        currentUser = null
                    }
                )
            }
        )
    }
}

@Composable
private fun AuthenticatedSession(
    currentUserId: String,
    fallbackDisplayName: String,
    isOnline: Boolean,
    credentialManager: CredentialManager,
    appLockManager: AppLockManager,
    appPreferences: AppPreferences,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: SessionViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreProvider.getInstance(app)
                SessionViewModel(
                    repository = ScoreUpRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )
    val studyViewModel: StudyViewModel = viewModel(
        key = "study_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreProvider.getInstance(app)
                StudyViewModel(
                    repository = StudyRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )
    val rankingViewModel: RankingViewModel = viewModel(
        key = "ranking_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreProvider.getInstance(app)
                RankingViewModel(
                    repository = RankingRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )
    val classViewModel: ClassViewModel = viewModel(
        key = "class_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreProvider.getInstance(app)
                ClassViewModel(
                    repository = ClassRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val subjectsState by viewModel.subjectsState.collectAsStateWithLifecycle()
    val studentSubjectsState by viewModel.studentSubjectsState.collectAsStateWithLifecycle()
    val consentSaveState by viewModel.consentSaveState.collectAsStateWithLifecycle()
    val onboardingSaveState by viewModel.onboardingSaveState.collectAsStateWithLifecycle()
    val deleteAccountState by viewModel.deleteAccountState.collectAsStateWithLifecycle()
    val profileEnsureError by viewModel.profileEnsureError.collectAsStateWithLifecycle()
    val isRefreshingSubjects by viewModel.isRefreshingSubjects.collectAsStateWithLifecycle()

    when (val state = profileState) {
        is UiState.Loading -> {
            if (profileEnsureError) {
                ProfileLoadErrorScreen(
                    isOnline = isOnline,
                    onRetry = viewModel::ensureProfile,
                    onSignOut = onSignOut
                )
            } else {
                SplashScreen()
            }
        }

        is UiState.Error -> {
            ProfileLoadErrorScreen(
                isOnline = isOnline,
                onRetry = viewModel::ensureProfile,
                onSignOut = onSignOut
            )
        }

        is UiState.Success -> {
            val profile = state.data
            val requiredConsentVersion = stringResource(R.string.consent_version)
            if (profile == null) {
                if (profileEnsureError) {
                    ProfileLoadErrorScreen(
                        isOnline = isOnline,
                        onRetry = viewModel::ensureProfile,
                        onSignOut = onSignOut
                    )
                } else {
                    SplashScreen()
                }
            } else if (!profile.hasAcceptedConsent || profile.consentVersion != requiredConsentVersion) {
                val isPolicyUpdate = profile.hasAcceptedConsent && profile.onboardingComplete
                ConsentScreen(
                    studentName = profile.name.ifBlank { fallbackDisplayName },
                    isOnline = isOnline,
                    consentSaveState = consentSaveState,
                    isPolicyUpdate = isPolicyUpdate,
                    onAccept = { version ->
                        viewModel.acceptConsent(
                            consentVersion = version,
                            preserveOnboarding = profile.onboardingComplete,
                            existingStep = profile.onboardingStep,
                            existingSubjectIndex = profile.onboardingSubjectIndex
                        )
                    },
                    onSignOut = onSignOut
                )
            } else if (!profile.onboardingComplete) {
                val studentSubjects = (studentSubjectsState as? UiState.Success)?.data.orEmpty()
                val availableSubjects = (subjectsState as? UiState.Success)?.data.orEmpty()
                OnboardingScreen(
                    profile = profile.copy(name = profile.name.ifBlank { fallbackDisplayName }),
                    studentSubjects = studentSubjects,
                    availableSubjects = availableSubjects,
                    isOnline = isOnline,
                    saveState = onboardingSaveState,
                    appLockManager = appLockManager,
                    isEditMode = false,
                    onSaveStatus = viewModel::saveOnboardingStatus,
                    onSaveActiveSubjects = viewModel::saveActiveSubjects,
                    onSaveSubjectAssessment = viewModel::saveSubjectAssessment,
                    onSaveAdditionalNote = viewModel::saveAdditionalNote,
                    onUpdateStep = { step, subjectIndex ->
                        viewModel.updateOnboardingStep(step, subjectIndex)
                    },
                    onCompleteOnboarding = {
                        viewModel.completeOnboarding()
                    },
                    onClearError = viewModel::clearOnboardingError
                )
            } else {
                MainShellScreen(
                    currentUserId = currentUserId,
                    profileState = profileState,
                    subjectsState = subjectsState,
                    studentSubjectsState = studentSubjectsState,
                    studyViewModel = studyViewModel,
                    rankingViewModel = rankingViewModel,
                    classViewModel = classViewModel,
                    appPreferences = appPreferences,
                    isOnline = isOnline,
                    isRefreshingSubjects = isRefreshingSubjects,
                    onboardingSaveState = onboardingSaveState,
                    deleteAccountState = deleteAccountState,
                    appLockManager = appLockManager,
                    onRefreshSubjects = viewModel::refreshSubjects,
                    onRetryProfile = viewModel::ensureProfile,
                    onSaveStatus = viewModel::saveOnboardingStatus,
                    onSaveActiveSubjects = viewModel::saveActiveSubjects,
                    onSaveSubjectAssessment = viewModel::saveSubjectAssessment,
                    onSaveAdditionalNote = viewModel::saveAdditionalNote,
                    onClearOnboardingError = viewModel::clearOnboardingError,
                    onSignOut = onSignOut,
                    onDeleteAccountConfirmed = {
                        viewModel.deleteAccount(
                            context = context,
                            credentialManager = credentialManager,
                            appLockManager = appLockManager,
                            isOnline = isOnline
                        )
                    },
                    onClearDeleteError = viewModel::clearDeleteError
                )
            }
        }
    }
}

@Composable
private fun ProfileLoadErrorScreen(
    isOnline: Boolean,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp)
        ) {
            OfflineBanner(visible = !isOnline)
            Spacer(modifier = Modifier.height(12.dp))
            ErrorStateCard(
                title = stringResource(R.string.profile_error_loading),
                message = stringResource(R.string.state_error_generic),
                onRetry = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(
                onClick = onSignOut,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = stringResource(R.string.action_sign_out))
            }
        }
    }
}
