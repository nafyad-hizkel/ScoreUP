package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.reauthenticateWithGoogle
import com.example.data.ScoreUpRepository
import com.example.data.StudentSubject
import com.example.data.Subject
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.security.AppLockManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface ConsentSaveState {
    data object Idle : ConsentSaveState
    data object Saving : ConsentSaveState
    data object Error : ConsentSaveState
}

sealed interface OnboardingSaveState {
    data object Idle : OnboardingSaveState
    data object Saving : OnboardingSaveState
    data object Error : OnboardingSaveState
}

sealed interface DeleteAccountState {
    data object Idle : DeleteAccountState
    data object Deleting : DeleteAccountState
    data object ErrorOffline : DeleteAccountState
    data object ErrorRecentLogin : DeleteAccountState
    data object ErrorGeneric : DeleteAccountState
}

class SessionViewModel(
    private val repository: ScoreUpRepository,
    private val currentUserId: String
) : ViewModel() {

    private val auth = Firebase.auth

    private val _consentSaveState = MutableStateFlow<ConsentSaveState>(ConsentSaveState.Idle)
    val consentSaveState: StateFlow<ConsentSaveState> = _consentSaveState.asStateFlow()

    private val _onboardingSaveState = MutableStateFlow<OnboardingSaveState>(OnboardingSaveState.Idle)
    val onboardingSaveState: StateFlow<OnboardingSaveState> = _onboardingSaveState.asStateFlow()

    private val _deleteAccountState = MutableStateFlow<DeleteAccountState>(DeleteAccountState.Idle)
    val deleteAccountState: StateFlow<DeleteAccountState> = _deleteAccountState.asStateFlow()

    private val _profileEnsureError = MutableStateFlow(false)
    val profileEnsureError: StateFlow<Boolean> = _profileEnsureError.asStateFlow()

    private val _isRefreshingSubjects = MutableStateFlow(false)
    val isRefreshingSubjects: StateFlow<Boolean> = _isRefreshingSubjects.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val subjectsState: StateFlow<UiState<List<Subject>>> =
        repository.observeSubjects()
            .map<List<Subject>, UiState<List<Subject>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing subjects", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load subjects"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val studentSubjectsState: StateFlow<UiState<List<StudentSubject>>> =
        repository.observeStudentSubjects(currentUserId)
            .map<List<StudentSubject>, UiState<List<StudentSubject>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing student subjects", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load student progress"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        ensureProfile()
    }

    fun ensureProfile() {
        val user = auth.currentUser ?: return
        if (user.uid != currentUserId) return
        viewModelScope.launch {
            _profileEnsureError.value = false
            val result = repository.ensureUserProfile(user)
            if (result.isFailure) {
                _profileEnsureError.value = true
            }
        }
    }

    fun acceptConsent(
        consentVersion: String,
        preserveOnboarding: Boolean = false,
        existingStep: Long = 1L,
        existingSubjectIndex: Long = 0L
    ) {
        if (_consentSaveState.value is ConsentSaveState.Saving) return
        viewModelScope.launch {
            _consentSaveState.value = ConsentSaveState.Saving
            val result = repository.acceptConsent(
                consentVersion = consentVersion,
                preserveOnboarding = preserveOnboarding,
                existingStep = existingStep,
                existingSubjectIndex = existingSubjectIndex
            )
            _consentSaveState.value = if (result.isSuccess) {
                ConsentSaveState.Idle
            } else {
                ConsentSaveState.Error
            }
        }
    }

    fun saveOnboardingStatus(
        grade: Long,
        statusNote: String,
        nextStep: Long,
        persistStep: Boolean,
        onSaved: () -> Unit
    ) {
        if (_onboardingSaveState.value is OnboardingSaveState.Saving) return
        viewModelScope.launch {
            _onboardingSaveState.value = OnboardingSaveState.Saving
            val result = repository.saveOnboardingStatus(grade, statusNote, nextStep, persistStep)
            if (result.isSuccess) {
                _onboardingSaveState.value = OnboardingSaveState.Idle
                onSaved()
            } else {
                _onboardingSaveState.value = OnboardingSaveState.Error
            }
        }
    }

    fun saveActiveSubjects(
        subjectIds: List<String>,
        nextStep: Long,
        persistStep: Boolean,
        onSaved: () -> Unit
    ) {
        if (_onboardingSaveState.value is OnboardingSaveState.Saving) return
        viewModelScope.launch {
            _onboardingSaveState.value = OnboardingSaveState.Saving
            val result = repository.saveActiveSubjects(subjectIds, nextStep, persistStep)
            if (result.isSuccess) {
                _onboardingSaveState.value = OnboardingSaveState.Idle
                onSaved()
            } else {
                _onboardingSaveState.value = OnboardingSaveState.Error
            }
        }
    }

    fun saveSubjectAssessment(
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
        onSaved: () -> Unit
    ) {
        if (_onboardingSaveState.value is OnboardingSaveState.Saving) return
        viewModelScope.launch {
            _onboardingSaveState.value = OnboardingSaveState.Saving
            val result = repository.saveSubjectAssessment(
                subjectId = subjectId,
                subjectName = subjectName,
                rating = rating,
                lastYearScore = lastYearScore,
                lastYearNotTaken = lastYearNotTaken,
                goalScore = goalScore,
                studyHoursPerWeek = studyHoursPerWeek,
                nextStep = nextStep,
                nextSubjectIndex = nextSubjectIndex,
                persistProgress = persistProgress,
                documentExists = documentExists
            )
            if (result.isSuccess) {
                _onboardingSaveState.value = OnboardingSaveState.Idle
                onSaved()
            } else {
                _onboardingSaveState.value = OnboardingSaveState.Error
            }
        }
    }

    fun saveAdditionalNote(
        note: String,
        nextStep: Long,
        persistStep: Boolean,
        onSaved: () -> Unit
    ) {
        if (_onboardingSaveState.value is OnboardingSaveState.Saving) return
        viewModelScope.launch {
            _onboardingSaveState.value = OnboardingSaveState.Saving
            val result = repository.saveAdditionalNote(note, nextStep, persistStep)
            if (result.isSuccess) {
                _onboardingSaveState.value = OnboardingSaveState.Idle
                onSaved()
            } else {
                _onboardingSaveState.value = OnboardingSaveState.Error
            }
        }
    }

    fun updateOnboardingStep(step: Long, subjectIndex: Long? = null, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateOnboardingStep(step, subjectIndex)
            onSaved()
        }
    }

    fun completeOnboarding(onCompleted: () -> Unit = {}) {
        if (_onboardingSaveState.value is OnboardingSaveState.Saving) return
        viewModelScope.launch {
            _onboardingSaveState.value = OnboardingSaveState.Saving
            val result = repository.completeOnboarding()
            if (result.isSuccess) {
                _onboardingSaveState.value = OnboardingSaveState.Idle
                onCompleted()
            } else {
                _onboardingSaveState.value = OnboardingSaveState.Error
            }
        }
    }

    fun clearOnboardingError() {
        _onboardingSaveState.value = OnboardingSaveState.Idle
    }

    fun refreshSubjects() {
        if (_isRefreshingSubjects.value) return
        viewModelScope.launch {
            _isRefreshingSubjects.value = true
            repository.refreshSubjectsFromServer()
            _isRefreshingSubjects.value = false
        }
    }

    fun clearDeleteError() {
        _deleteAccountState.value = DeleteAccountState.Idle
    }

    fun deleteAccount(
        context: Context,
        credentialManager: CredentialManager,
        appLockManager: AppLockManager,
        isOnline: Boolean
    ) {
        if (_deleteAccountState.value is DeleteAccountState.Deleting) return
        if (!isOnline) {
            _deleteAccountState.value = DeleteAccountState.ErrorOffline
            return
        }
        val user = auth.currentUser ?: return
        if (user.uid != currentUserId) return

        viewModelScope.launch {
            _deleteAccountState.value = DeleteAccountState.Deleting

            val lastSignIn = user.metadata?.lastSignInTimestamp ?: 0L
            val ageMillis = System.currentTimeMillis() - lastSignIn
            if (lastSignIn == 0L || ageMillis > RECENT_LOGIN_WINDOW_MS) {
                val reauth = reauthenticateWithGoogle(context, credentialManager, auth)
                if (reauth.isFailure) {
                    _deleteAccountState.value = DeleteAccountState.ErrorRecentLogin
                    return@launch
                }
            }

            withContext(NonCancellable) {
                val dataDeleteResult = repository.deleteAllUserData(currentUserId)
                if (dataDeleteResult.isFailure) {
                    _deleteAccountState.value = DeleteAccountState.ErrorGeneric
                    return@withContext
                }
                try {
                    user.delete().await()
                    appLockManager.clearLock()
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to clear credentials after delete: ${e.message}")
                    }
                    _deleteAccountState.value = DeleteAccountState.Idle
                } catch (_: FirebaseAuthRecentLoginRequiredException) {
                    _deleteAccountState.value = DeleteAccountState.ErrorRecentLogin
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to delete Firebase Auth account", e)
                    _deleteAccountState.value = DeleteAccountState.ErrorGeneric
                }
            }
        }
    }

    private companion object {
        const val TAG = "SessionViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val RECENT_LOGIN_WINDOW_MS = 4 * 60 * 1000L
    }
}
