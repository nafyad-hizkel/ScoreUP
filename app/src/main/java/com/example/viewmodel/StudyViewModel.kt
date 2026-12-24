package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AchievementRecord
import com.example.data.BookAnnotation
import com.example.data.Chapter
import com.example.data.ContentItem
import com.example.data.QuizAttempt
import com.example.data.ReadingSession
import com.example.data.RevisionItem
import com.example.data.SampleContent
import com.example.data.StudentSubject
import com.example.data.StudyEvent
import com.example.data.StudyRepository
import com.example.data.Subject
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface StudyActionState {
    data object Idle : StudyActionState
    data object Working : StudyActionState
    data class Success(val message: String) : StudyActionState
    data class Error(val message: String) : StudyActionState
}

class StudyViewModel(
    private val repository: StudyRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedSubjectId = MutableStateFlow<String?>(null)
    private val _subjectContentState = MutableStateFlow<UiState<List<ContentItem>>>(UiState.Success(emptyList()))
    val subjectContentState: StateFlow<UiState<List<ContentItem>>> = _subjectContentState.asStateFlow()

    private val _subjectChaptersState = MutableStateFlow<UiState<List<Chapter>>>(UiState.Success(emptyList()))
    val subjectChaptersState: StateFlow<UiState<List<Chapter>>> = _subjectChaptersState.asStateFlow()

    private val _editorContentState = MutableStateFlow<UiState<List<ContentItem>>>(UiState.Success(emptyList()))
    val editorContentState: StateFlow<UiState<List<ContentItem>>> = _editorContentState.asStateFlow()

    private val _editorChaptersState = MutableStateFlow<UiState<List<Chapter>>>(UiState.Success(emptyList()))
    val editorChaptersState: StateFlow<UiState<List<Chapter>>> = _editorChaptersState.asStateFlow()

    private val _bookAnnotationsState = MutableStateFlow<List<BookAnnotation>>(emptyList())
    val bookAnnotationsState: StateFlow<List<BookAnnotation>> = _bookAnnotationsState.asStateFlow()

    private val _actionState = MutableStateFlow<StudyActionState>(StudyActionState.Idle)
    val actionState: StateFlow<StudyActionState> = _actionState.asStateFlow()

    private var studentContentJob: Job? = null
    private var studentChaptersJob: Job? = null
    private var editorContentJob: Job? = null
    private var editorChaptersJob: Job? = null
    private var bookAnnotationsJob: Job? = null
    private var bookAnnotationsSubjectId: String? = null

    val quizAttemptsState: StateFlow<UiState<List<QuizAttempt>>> =
        repository.observeQuizAttempts(currentUserId)
            .map<List<QuizAttempt>, UiState<List<QuizAttempt>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing quiz attempts", error)
                emit(UiState.Error(error.message ?: "Failed to load quiz attempts"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val revisionItemsState: StateFlow<UiState<List<RevisionItem>>> =
        repository.observeRevisionItems(currentUserId)
            .map<List<RevisionItem>, UiState<List<RevisionItem>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing revision items", error)
                emit(UiState.Error(error.message ?: "Failed to load revision items"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val readingSessionsState: StateFlow<UiState<List<ReadingSession>>> =
        repository.observeReadingSessions(currentUserId)
            .map<List<ReadingSession>, UiState<List<ReadingSession>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing reading sessions", error)
                emit(UiState.Error(error.message ?: "Failed to load reading sessions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val studyEventsState: StateFlow<UiState<List<StudyEvent>>> =
        repository.observeStudyEvents(currentUserId)
            .map<List<StudyEvent>, UiState<List<StudyEvent>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing study events", error)
                emit(UiState.Error(error.message ?: "Failed to load study events"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val achievementsState: StateFlow<UiState<List<AchievementRecord>>> =
        repository.observeAchievements(currentUserId)
            .map<List<AchievementRecord>, UiState<List<AchievementRecord>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing achievements", error)
                emit(UiState.Error(error.message ?: "Failed to load achievements"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    /**
     * Loads reviewed-only content for a student opening a subject.
     * For Mathematics only, falls back to the clearly labelled "Sample" chapter if no Firestore
     * reviewed items exist yet. All other 12 subjects stay empty ("Content coming soon").
     */
    fun loadSubjectContentForStudent(subjectId: String, forceRestart: Boolean = false) {
        if (!forceRestart && _selectedSubjectId.value == subjectId &&
            studentContentJob?.isActive == true && studentChaptersJob?.isActive == true
        ) {
            return
        }
        _selectedSubjectId.value = subjectId
        studentContentJob?.cancel()
        studentChaptersJob?.cancel()
        _subjectContentState.value = UiState.Loading
        _subjectChaptersState.value = UiState.Loading
        studentContentJob = viewModelScope.launch {
            repository.observeSubjectContent(subjectId, includeUnreviewed = false)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.w(TAG, "Error loading subject content for $subjectId", error)
                    val fallback = SampleContent.forSubject(subjectId)
                    if (fallback.isNotEmpty()) {
                        emit(fallback)
                    } else {
                        _subjectContentState.value = UiState.Error(
                            error.message ?: "Could not load subject content"
                        )
                    }
                }
                .collect { remoteItems ->
                    val merged = if (remoteItems.isNotEmpty()) {
                        remoteItems
                    } else {
                        SampleContent.forSubject(subjectId)
                    }
                    _subjectContentState.value = UiState.Success(merged)
                }
        }
        studentChaptersJob = viewModelScope.launch {
            repository.observeChapters(subjectId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.w(TAG, "Error loading chapters for $subjectId", error)
                    _subjectChaptersState.value = UiState.Error(
                        error.message ?: "Could not load chapters"
                    )
                }
                .collect { chapters ->
                    _subjectChaptersState.value = UiState.Success(chapters)
                }
        }
    }

    fun loadEditorContent(subjectId: String) {
        editorContentJob?.cancel()
        editorChaptersJob?.cancel()
        _editorContentState.value = UiState.Loading
        _editorChaptersState.value = UiState.Loading
        editorContentJob = viewModelScope.launch {
            repository.observeSubjectContent(subjectId, includeUnreviewed = true)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.w(TAG, "Error loading editor content for $subjectId", error)
                    _editorContentState.value = UiState.Error(
                        error.message ?: "Could not load content items"
                    )
                }
                .collect { items ->
                    _editorContentState.value = UiState.Success(items)
                }
        }
        editorChaptersJob = viewModelScope.launch {
            repository.observeChapters(subjectId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.w(TAG, "Error loading editor chapters for $subjectId", error)
                    _editorChaptersState.value = UiState.Error(
                        error.message ?: "Could not load chapters"
                    )
                }
                .collect { chapters ->
                    _editorChaptersState.value = UiState.Success(chapters)
                }
        }
    }

    fun setSubjectActive(
        subjectId: String,
        active: Boolean,
        currentActiveIds: List<String>
    ) {
        viewModelScope.launch {
            repository.setSubjectActive(subjectId, active, currentActiveIds)
        }
    }

    fun markLastStudied(
        subjectId: String,
        subjectName: String,
        activityType: String,
        docExists: Boolean
    ) {
        viewModelScope.launch {
            repository.markLastStudied(subjectId, subjectName, activityType, docExists)
        }
    }

    fun saveQuizAttempt(
        subjectId: String,
        subjectName: String,
        score: Int,
        totalQuestions: Int,
        difficulty: String,
        topics: List<String>,
        missedQuestions: List<ContentItem>,
        existingSubject: StudentSubject?,
        onSaved: (Boolean) -> Unit = {}
    ) {
        val currentRevision = (revisionItemsState.value as? UiState.Success)?.data.orEmpty()
            .associateBy { it.id }
        viewModelScope.launch {
            val result = repository.saveQuizAttempt(
                subjectId = subjectId,
                subjectName = subjectName,
                score = score,
                totalQuestions = totalQuestions,
                difficulty = difficulty,
                topics = topics,
                missedQuestions = missedQuestions,
                existingSubject = existingSubject,
                existingRevisionMap = currentRevision
            )
            onSaved(result.isSuccess)
        }
    }

    fun toggleNoteBookmark(
        subjectId: String,
        subjectName: String,
        noteId: String,
        existingSubject: StudentSubject?
    ) {
        val bookmarks = existingSubject?.bookmarkedNoteIds.orEmpty().toMutableList()
        if (noteId in bookmarks) bookmarks.remove(noteId) else bookmarks.add(noteId)
        val reads = existingSubject?.readNoteIds.orEmpty()
        viewModelScope.launch {
            repository.saveNoteLists(subjectId, subjectName, bookmarks, reads, existingSubject != null)
        }
    }

    fun toggleNoteRead(
        subjectId: String,
        subjectName: String,
        noteId: String,
        existingSubject: StudentSubject?
    ) {
        val reads = existingSubject?.readNoteIds.orEmpty().toMutableList()
        val markedRead = if (noteId in reads) {
            reads.remove(noteId)
            false
        } else {
            reads.add(noteId)
            true
        }
        val bookmarks = existingSubject?.bookmarkedNoteIds.orEmpty()
        viewModelScope.launch {
            repository.saveNoteLists(subjectId, subjectName, bookmarks, reads, existingSubject != null)
            if (markedRead) {
                repository.recordStudyEvent(subjectId, StudyEvent.TYPE_NOTE_READ)
            }
        }
    }

    fun saveLastExplained(
        subjectId: String,
        subjectName: String,
        topic: String,
        level: String,
        existingSubject: StudentSubject?
    ) {
        viewModelScope.launch {
            repository.saveLastExplained(subjectId, subjectName, topic, level, existingSubject != null)
        }
    }

    fun toggleObjective(
        subjectId: String,
        subjectName: String,
        objectiveId: String,
        existingSubject: StudentSubject?,
        chapterObjectiveIds: List<String> = emptyList()
    ) {
        val completed = existingSubject?.completedObjectiveIds.orEmpty().toMutableList()
        val added = if (objectiveId in completed) {
            completed.remove(objectiveId)
            false
        } else {
            completed.add(objectiveId)
            true
        }
        val completedSet = completed.toSet()
        val chapterNowDone = added && chapterObjectiveIds.isNotEmpty() &&
            chapterObjectiveIds.all { it in completedSet }
        viewModelScope.launch {
            repository.saveObjectives(subjectId, subjectName, completed, existingSubject != null)
            if (chapterNowDone) {
                repository.recordStudyEvent(subjectId, StudyEvent.TYPE_OBJECTIVES_CHAPTER)
            }
        }
    }

    fun recordFlashcardSetCompleted(subjectId: String) {
        viewModelScope.launch {
            repository.recordStudyEvent(subjectId, StudyEvent.TYPE_FLASHCARD_SET)
        }
    }

    fun persistEarnedAchievements(codes: List<String>) {
        if (codes.isEmpty()) return
        viewModelScope.launch {
            repository.persistEarnedAchievements(codes)
        }
    }

    fun recordFlashcardResponse(
        subjectId: String,
        subjectName: String,
        card: ContentItem,
        knewIt: Boolean,
        existingSubject: StudentSubject?
    ) {
        val currentRevision = (revisionItemsState.value as? UiState.Success)?.data.orEmpty()
            .associateBy { it.id }
        viewModelScope.launch {
            repository.recordFlashcardResponse(
                subjectId = subjectId,
                subjectName = subjectName,
                card = card,
                knewIt = knewIt,
                existingSubject = existingSubject,
                existingRevisionMap = currentRevision
            )
        }
    }

    fun answerRevisionItem(item: RevisionItem, correct: Boolean) {
        viewModelScope.launch {
            repository.answerRevisionItem(item, correct)
        }
    }

    fun saveReadingSession(
        subjectId: String,
        subjectName: String,
        durationSeconds: Long,
        existingSubject: StudentSubject?,
        onSaved: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveReadingSession(
                subjectId = subjectId,
                subjectName = subjectName,
                durationSeconds = durationSeconds,
                existingSubject = existingSubject
            )
            onSaved(result.isSuccess)
        }
    }

    // --- EDITOR ACTIONS ---

    fun importContentItems(subjectId: String, items: List<ContentItem>, onDone: (Int?) -> Unit) {
        if (_actionState.value is StudyActionState.Working) return
        viewModelScope.launch {
            _actionState.value = StudyActionState.Working
            val result = repository.importContentItems(subjectId, items)
            if (result.isSuccess) {
                val count = result.getOrNull() ?: 0
                _actionState.value = StudyActionState.Success("Imported $count items for review.")
                onDone(count)
            } else {
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not import items."
                )
                onDone(null)
            }
        }
    }

    fun setContentReviewed(subjectId: String, contentId: String, reviewed: Boolean) {
        viewModelScope.launch {
            val result = repository.setContentReviewed(subjectId, contentId, reviewed)
            if (result.isFailure) {
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not update review status."
                )
            }
        }
    }

    fun markAllPendingReviewed(subjectId: String, pendingIds: List<String>) {
        if (pendingIds.isEmpty()) return
        viewModelScope.launch {
            _actionState.value = StudyActionState.Working
            val result = repository.markAllPendingReviewed(subjectId, pendingIds)
            _actionState.value = if (result.isSuccess) {
                StudyActionState.Success("Marked ${pendingIds.size} items as reviewed.")
            } else {
                StudyActionState.Error(result.exceptionOrNull()?.message ?: "Could not review all items.")
            }
        }
    }

    fun deleteContentItem(subjectId: String, contentId: String) {
        viewModelScope.launch {
            val result = repository.deleteContentItem(subjectId, contentId)
            if (result.isFailure) {
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not delete item."
                )
            }
        }
    }

    fun saveChapter(
        subjectId: String,
        chapterId: String,
        number: Long,
        title: String,
        firstPage: Long,
        lastPage: Long,
        topics: List<String>,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (_actionState.value is StudyActionState.Working) return
        viewModelScope.launch {
            _actionState.value = StudyActionState.Working
            val result = repository.saveChapter(
                subjectId = subjectId,
                chapterId = chapterId,
                number = number,
                title = title,
                firstPage = firstPage,
                lastPage = lastPage,
                topics = topics
            )
            if (result.isSuccess) {
                _actionState.value = StudyActionState.Success("Chapter saved.")
                onDone(true)
            } else {
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not save chapter."
                )
                onDone(false)
            }
        }
    }

    fun deleteChapter(subjectId: String, chapterId: String) {
        if (_actionState.value is StudyActionState.Working) return
        viewModelScope.launch {
            _actionState.value = StudyActionState.Working
            val result = repository.deleteChapter(subjectId, chapterId)
            _actionState.value = if (result.isSuccess) {
                StudyActionState.Success("Chapter deleted.")
            } else {
                StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not delete chapter."
                )
            }
        }
    }

    fun saveSubjectBook(
        subject: Subject,
        bookTitle: String,
        bookUrl: String,
        bookPageOffset: Long,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (_actionState.value is StudyActionState.Working) return
        viewModelScope.launch {
            _actionState.value = StudyActionState.Working
            val result = repository.saveSubjectBook(
                subject = subject,
                bookTitle = bookTitle,
                bookUrl = bookUrl,
                bookPageOffset = bookPageOffset
            )
            if (result.isSuccess) {
                val msg = if (bookUrl.trim().isEmpty()) "Book link removed." else "Book details saved."
                _actionState.value = StudyActionState.Success(msg)
                onDone(true)
            } else {
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not save book details."
                )
                onDone(false)
            }
        }
    }

    fun loadEnglishChaptersOnce() {
        if (_actionState.value is StudyActionState.Working) return
        viewModelScope.launch {
            _actionState.value = StudyActionState.Working
            val result = repository.loadEnglishChaptersOnce()
            if (result.isSuccess) {
                val summary = result.getOrNull()
                val message = if (summary == null || (summary.added == 0 && summary.removedSamples == 0)) {
                    "All 10 English chapters are already loaded."
                } else {
                    "Loaded ${summary.added} English chapter(s) (removed ${summary.removedSamples} sample chapter(s))."
                }
                _actionState.value = StudyActionState.Success(message)
            } else {
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not load English chapters."
                )
            }
        }
    }

    fun loadBookAnnotations(subjectId: String, forceRestart: Boolean = false) {
        if (!forceRestart && bookAnnotationsSubjectId == subjectId && bookAnnotationsJob?.isActive == true) {
            return
        }
        bookAnnotationsSubjectId = subjectId
        bookAnnotationsJob?.cancel()
        _bookAnnotationsState.value = emptyList()
        bookAnnotationsJob = viewModelScope.launch {
            repository.observeBookAnnotations(currentUserId, subjectId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing book annotations for $subjectId", error)
                }
                .collect { annotations ->
                    _bookAnnotationsState.value = annotations
                }
        }
    }

    fun addHighlight(
        subjectId: String,
        pageNumber: Int,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        color: String,
        onCreated: (String?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.addBookAnnotation(
                userId = currentUserId,
                subjectId = subjectId,
                type = BookAnnotation.TYPE_HIGHLIGHT,
                pageNumber = pageNumber.toLong(),
                x = x,
                y = y,
                width = width,
                height = height,
                color = color,
                text = ""
            )
            if (result.isSuccess) {
                onCreated(result.getOrNull())
            } else {
                Log.w(TAG, "Failed to save highlight", result.exceptionOrNull())
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not save highlight."
                )
                onCreated(null)
            }
        }
    }

    fun addComment(
        subjectId: String,
        pageNumber: Int,
        x: Double,
        y: Double,
        color: String,
        text: String,
        onCreated: (String?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.addBookAnnotation(
                userId = currentUserId,
                subjectId = subjectId,
                type = BookAnnotation.TYPE_COMMENT,
                pageNumber = pageNumber.toLong(),
                x = x,
                y = y,
                width = 0.0,
                height = 0.0,
                color = color,
                text = text
            )
            if (result.isSuccess) {
                onCreated(result.getOrNull())
            } else {
                Log.w(TAG, "Failed to save comment", result.exceptionOrNull())
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not save comment."
                )
                onCreated(null)
            }
        }
    }

    fun updateComment(annotationId: String, text: String, color: String? = null) {
        viewModelScope.launch {
            val result = repository.updateBookAnnotationComment(
                userId = currentUserId,
                annotationId = annotationId,
                text = text,
                color = color
            )
            if (result.isFailure) {
                Log.w(TAG, "Failed to update comment", result.exceptionOrNull())
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not update comment."
                )
            }
        }
    }

    fun deleteAnnotation(annotationId: String) {
        viewModelScope.launch {
            val result = repository.deleteBookAnnotation(
                userId = currentUserId,
                annotationId = annotationId
            )
            if (result.isFailure) {
                Log.w(TAG, "Failed to delete annotation", result.exceptionOrNull())
                _actionState.value = StudyActionState.Error(
                    result.exceptionOrNull()?.message ?: "Could not delete annotation."
                )
            }
        }
    }

    fun clearActionState() {
        _actionState.value = StudyActionState.Idle
    }

    private companion object {
        const val TAG = "StudyViewModel"
    }
}
