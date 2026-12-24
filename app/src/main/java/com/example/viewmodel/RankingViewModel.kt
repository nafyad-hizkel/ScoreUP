package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FriendProfile
import com.example.data.FriendRequestResult
import com.example.data.Friendship
import com.example.data.QualifyingScoreSummary
import com.example.data.QuizAttempt
import com.example.data.RankPosition
import com.example.data.RankingCalculator
import com.example.data.RankingRecord
import com.example.data.RankingRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FriendActionState {
    data object Idle : FriendActionState
    data object Working : FriendActionState
    data class RequestOutcome(val result: FriendRequestResult) : FriendActionState
    data class Done(val key: String) : FriendActionState
    data object Error : FriendActionState
}

class RankingViewModel(
    private val repository: RankingRepository,
    private val currentUserId: String
) : ViewModel() {

    val rankingsState: StateFlow<UiState<List<RankingRecord>>> =
        repository.observeAnonymousRankings()
            .map<List<RankingRecord>, UiState<List<RankingRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing rankings", firestoreError ?: error)
                emit(UiState.Error((firestoreError ?: error).message ?: "Could not load rankings"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val friendshipsState: StateFlow<UiState<List<Friendship>>> =
        repository.observeFriendships(currentUserId)
            .map<List<Friendship>, UiState<List<Friendship>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing friendships", firestoreError ?: error)
                emit(UiState.Error((firestoreError ?: error).message ?: "Could not load friends"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _friendProfiles = MutableStateFlow<Map<String, FriendProfile>>(emptyMap())
    val friendProfiles: StateFlow<Map<String, FriendProfile>> = _friendProfiles.asStateFlow()

    private val _actionState = MutableStateFlow<FriendActionState>(FriendActionState.Idle)
    val actionState: StateFlow<FriendActionState> = _actionState.asStateFlow()

    private var lastSyncedSignature: String? = null
    private var lastFriendProfileSignature: String? = null

    fun syncRankIfNeeded(
        profile: UserProfile?,
        attempts: List<QuizAttempt>,
        existingRecords: List<RankingRecord>
    ) {
        if (profile == null) return
        val qualifying = RankingCalculator.computeQualifyingScores(attempts)
        if (qualifying.overallScore == null) return

        val sig = "${profile.rankRecordId}|${profile.grade}|${qualifying.overallScore}|${qualifying.subjectBest.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }}"
        if (sig == lastSyncedSignature) return
        lastSyncedSignature = sig

        viewModelScope.launch {
            val result = repository.syncOwnRankingRecord(profile, qualifying, existingRecords)
            if (result.isFailure) {
                lastSyncedSignature = null
            }
        }
    }

    fun syncFriendProfileIfNeeded(
        profile: UserProfile?,
        qualifying: QualifyingScoreSummary,
        overallPosition: RankPosition?
    ) {
        if (profile == null || !profile.friendsEnabled) return
        val sig = "${profile.name}|${qualifying.overallScore}|${overallPosition?.position}|${overallPosition?.total}|${qualifying.subjectBest.size}"
        if (sig == lastFriendProfileSignature) return
        lastFriendProfileSignature = sig

        viewModelScope.launch {
            val result = repository.syncFriendProfile(profile, qualifying, overallPosition)
            if (result.isFailure) {
                lastFriendProfileSignature = null
            }
        }
    }

    fun refreshFriendProfiles(acceptedFriendUids: List<String>) {
        viewModelScope.launch {
            _friendProfiles.value = repository.fetchFriendProfiles(acceptedFriendUids)
        }
    }

    fun toggleFriendsEnabled(
        profile: UserProfile,
        enabled: Boolean,
        qualifying: QualifyingScoreSummary,
        overallPosition: RankPosition?
    ) {
        if (_actionState.value is FriendActionState.Working) return
        viewModelScope.launch {
            _actionState.value = FriendActionState.Working
            val res = repository.setFriendsEnabled(profile, enabled, qualifying, overallPosition)
            _actionState.value = if (res.isSuccess) {
                FriendActionState.Done(if (enabled) "friends_on" else "friends_off")
            } else {
                FriendActionState.Error
            }
        }
    }

    fun regenerateCode(profile: UserProfile) {
        if (_actionState.value is FriendActionState.Working) return
        viewModelScope.launch {
            _actionState.value = FriendActionState.Working
            val res = repository.regenerateFriendCode(profile)
            _actionState.value = if (res.isSuccess) {
                FriendActionState.Done("code_updated")
            } else {
                FriendActionState.Error
            }
        }
    }

    fun sendFriendRequest(rawCode: String, existingFriendships: List<Friendship>) {
        if (_actionState.value is FriendActionState.Working) return
        viewModelScope.launch {
            _actionState.value = FriendActionState.Working
            val outcome = repository.sendFriendRequestByCode(rawCode, existingFriendships)
            _actionState.value = FriendActionState.RequestOutcome(outcome)
        }
    }

    fun acceptRequest(pairId: String) {
        if (_actionState.value is FriendActionState.Working) return
        viewModelScope.launch {
            _actionState.value = FriendActionState.Working
            val res = repository.acceptFriendRequest(pairId)
            _actionState.value = if (res.isSuccess) FriendActionState.Done("accepted") else FriendActionState.Error
        }
    }

    fun removeFriend(pairId: String) {
        if (_actionState.value is FriendActionState.Working) return
        viewModelScope.launch {
            _actionState.value = FriendActionState.Working
            val res = repository.removeFriendship(pairId)
            _actionState.value = if (res.isSuccess) FriendActionState.Done("removed") else FriendActionState.Error
        }
    }

    fun blockFriend(pairId: String) {
        if (_actionState.value is FriendActionState.Working) return
        viewModelScope.launch {
            _actionState.value = FriendActionState.Working
            val res = repository.blockFriend(pairId)
            _actionState.value = if (res.isSuccess) FriendActionState.Done("blocked") else FriendActionState.Error
        }
    }

    fun clearActionState() {
        _actionState.value = FriendActionState.Idle
    }

    private companion object {
        const val TAG = "RankingViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
