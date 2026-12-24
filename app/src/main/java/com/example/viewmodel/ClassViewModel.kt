package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClassCodePreview
import com.example.data.ClassMembership
import com.example.data.ClassRepository
import com.example.data.UiState
import com.example.data.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ClassActionState {
    data object Idle : ClassActionState
    data object Working : ClassActionState
    data class PreviewReady(val preview: ClassCodePreview) : ClassActionState
    data class Done(val key: String) : ClassActionState
    data class Error(val key: String) : ClassActionState
}

class ClassViewModel(
    private val repository: ClassRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _membershipsState = MutableStateFlow<UiState<List<ClassMembership>>>(UiState.Loading)
    val membershipsState: StateFlow<UiState<List<ClassMembership>>> = _membershipsState.asStateFlow()

    private val _actionState = MutableStateFlow<ClassActionState>(ClassActionState.Idle)
    val actionState: StateFlow<ClassActionState> = _actionState.asStateFlow()

    private var lastSyncedSignature: String? = null

    init {
        viewModelScope.launch {
            try {
                repository.observeMyMemberships(currentUserId).collect { list ->
                    _membershipsState.value = UiState.Success(list)
                }
            } catch (e: Exception) {
                _membershipsState.value = UiState.Error(e.message ?: "Failed to load classes.")
            }
        }
    }

    fun lookupClass(rawCode: String) {
        _actionState.value = ClassActionState.Working
        viewModelScope.launch {
            val result = repository.lookupClassByCode(rawCode)
            result.fold(
                onSuccess = { preview ->
                    _actionState.value = if (preview == null) {
                        ClassActionState.Error("not_found")
                    } else {
                        ClassActionState.PreviewReady(preview)
                    }
                },
                onFailure = { err ->
                    val key = if (err.message == "INVALID_CODE") "invalid_code" else "lookup_failed"
                    _actionState.value = ClassActionState.Error(key)
                }
            )
        }
    }

    fun confirmJoin(preview: ClassCodePreview, profile: UserProfile) {
        val current = (_membershipsState.value as? UiState.Success)?.data.orEmpty()
        _actionState.value = ClassActionState.Working
        viewModelScope.launch {
            val result = repository.joinClass(preview, profile, current)
            _actionState.value = result.fold(
                onSuccess = {
                    lastSyncedSignature = null
                    ClassActionState.Done("joined")
                },
                onFailure = { err ->
                    val key = if (err.message == "ALREADY_JOINED") "already_joined" else "join_failed"
                    ClassActionState.Error(key)
                }
            )
        }
    }

    fun leaveClass(membership: ClassMembership, profile: UserProfile) {
        val current = (_membershipsState.value as? UiState.Success)?.data.orEmpty()
        _actionState.value = ClassActionState.Working
        viewModelScope.launch {
            val result = repository.leaveClass(membership, profile, current)
            _actionState.value = result.fold(
                onSuccess = {
                    lastSyncedSignature = null
                    ClassActionState.Done("left")
                },
                onFailure = {
                    ClassActionState.Error("leave_failed")
                }
            )
        }
    }

    fun syncSummaryIfNeeded(profile: UserProfile, memberships: List<ClassMembership>) {
        if (memberships.isEmpty()) {
            lastSyncedSignature = null
            return
        }
        val sig = buildString {
            append(profile.name)
            append('|')
            append(profile.grade)
            append('|')
            append(profile.activeSubjectIds.sorted().joinToString(","))
            append('|')
            append(memberships.map { it.classId }.sorted().joinToString(","))
            append('|')
            append(memberships.flatMap { it.teacherIds }.distinct().sorted().joinToString(","))
        }
        if (sig == lastSyncedSignature) return
        lastSyncedSignature = sig
        viewModelScope.launch {
            repository.syncTeacherSummary(profile, memberships).onFailure {
                lastSyncedSignature = null
            }
        }
    }

    fun clearActionState() {
        _actionState.value = ClassActionState.Idle
    }
}
