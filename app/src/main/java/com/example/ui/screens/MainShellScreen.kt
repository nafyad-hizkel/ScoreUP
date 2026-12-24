package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppPreferences
import com.example.data.RankingCalculator
import com.example.data.StatusAnalytics
import com.example.data.StudentSubject
import com.example.data.StudyActivityTypes
import com.example.data.Subject
import com.example.data.SubjectCatalog
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.security.AppLockManager
import com.example.ui.about.AboutTabScreen
import com.example.ui.components.StudentAvatar
import com.example.ui.ranking.RankingTabScreen
import com.example.ui.status.StatusTabScreen
import com.example.ui.status.SubjectStatusDetailScreen
import com.example.ui.study.BookReaderScreen
import com.example.ui.study.EditorContentScreen
import com.example.ui.study.ExplanationsScreen
import com.example.ui.study.FlashcardsScreen
import com.example.ui.study.NotesScreen
import com.example.ui.study.ObjectivesScreen
import com.example.ui.study.QuizScreen
import com.example.ui.study.ReadingTimeScreen
import com.example.ui.study.ReviseScreen
import com.example.ui.study.StudyTipsScreen
import com.example.ui.study.SubjectDetailScreen
import com.example.ui.study.SubjectsListTab
import com.example.viewmodel.ClassViewModel
import com.example.viewmodel.DeleteAccountState
import com.example.viewmodel.FriendActionState
import com.example.viewmodel.OnboardingSaveState
import com.example.viewmodel.RankingViewModel
import com.example.viewmodel.StudyViewModel
import kotlinx.coroutines.launch

object ScoreUpRoutes {
    const val SUBJECTS = "subjects"
    const val STATUS = "status"
    const val RANKING = "ranking"
    const val ABOUT = "about"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainDestinations = listOf(
    NavDestination(
        route = ScoreUpRoutes.SUBJECTS,
        labelRes = R.string.nav_subjects,
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_subjects"
    ),
    NavDestination(
        route = ScoreUpRoutes.STATUS,
        labelRes = R.string.nav_status,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_status"
    ),
    NavDestination(
        route = ScoreUpRoutes.RANKING,
        labelRes = R.string.nav_ranking,
        selectedIcon = Icons.Filled.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents,
        testTag = "nav_ranking"
    ),
    NavDestination(
        route = ScoreUpRoutes.ABOUT,
        labelRes = R.string.nav_about,
        selectedIcon = Icons.Filled.Info,
        unselectedIcon = Icons.Outlined.Info,
        testTag = "nav_about"
    )
)

private enum class LegalSheetType { PRIVACY, TERMS, LICENSES }
private enum class OverlayScreen { NONE, SETTINGS, EDIT_ONBOARDING, EDITOR }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShellScreen(
    currentUserId: String,
    profileState: UiState<UserProfile?>,
    subjectsState: UiState<List<Subject>>,
    studentSubjectsState: UiState<List<StudentSubject>>,
    studyViewModel: StudyViewModel,
    rankingViewModel: RankingViewModel,
    classViewModel: ClassViewModel,
    appPreferences: AppPreferences,
    isOnline: Boolean,
    isRefreshingSubjects: Boolean,
    onboardingSaveState: OnboardingSaveState,
    deleteAccountState: DeleteAccountState,
    appLockManager: AppLockManager,
    onRefreshSubjects: () -> Unit,
    onRetryProfile: () -> Unit,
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
    onClearOnboardingError: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccountConfirmed: () -> Unit,
    onClearDeleteError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ScoreUpRoutes.SUBJECTS

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showProfileMenu by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var legalSheet by remember { mutableStateOf<LegalSheetType?>(null) }
    var overlay by remember { mutableStateOf(OverlayScreen.NONE) }
    var activeSubject by remember { mutableStateOf<Subject?>(null) }
    var activeActivity by remember { mutableStateOf<String?>(null) }
    var activeStatusSubjectId by remember { mutableStateOf<String?>(null) }

    val subjectContentState by studyViewModel.subjectContentState.collectAsStateWithLifecycle()
    val editorContentState by studyViewModel.editorContentState.collectAsStateWithLifecycle()
    val subjectChaptersState by studyViewModel.subjectChaptersState.collectAsStateWithLifecycle()
    val editorChaptersState by studyViewModel.editorChaptersState.collectAsStateWithLifecycle()
    val quizAttemptsState by studyViewModel.quizAttemptsState.collectAsStateWithLifecycle()
    val revisionItemsState by studyViewModel.revisionItemsState.collectAsStateWithLifecycle()
    val readingSessionsState by studyViewModel.readingSessionsState.collectAsStateWithLifecycle()
    val studyEventsState by studyViewModel.studyEventsState.collectAsStateWithLifecycle()
    val achievementsState by studyViewModel.achievementsState.collectAsStateWithLifecycle()
    val bookAnnotations by studyViewModel.bookAnnotationsState.collectAsStateWithLifecycle()
    val studyActionState by studyViewModel.actionState.collectAsStateWithLifecycle()
    val rankingsState by rankingViewModel.rankingsState.collectAsStateWithLifecycle()
    val friendshipsState by rankingViewModel.friendshipsState.collectAsStateWithLifecycle()
    val friendProfiles by rankingViewModel.friendProfiles.collectAsStateWithLifecycle()
    val friendActionState by rankingViewModel.actionState.collectAsStateWithLifecycle()
    val membershipsState by classViewModel.membershipsState.collectAsStateWithLifecycle()
    val classActionState by classViewModel.actionState.collectAsStateWithLifecycle()
    val appPrefs by appPreferences.state.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val myMemberships = (membershipsState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(profile?.name, profile?.grade, profile?.activeSubjectIds, myMemberships) {
        if (profile != null && myMemberships.isNotEmpty()) {
            classViewModel.syncSummaryIfNeeded(profile, myMemberships)
        }
    }
    val allQuizAttempts = (quizAttemptsState as? UiState.Success)?.data.orEmpty()
    val qualifyingScores = remember(allQuizAttempts) {
        RankingCalculator.computeQualifyingScores(allQuizAttempts)
    }
    val allRankRecords = (rankingsState as? UiState.Success)?.data.orEmpty()
    val myOverallPosition = remember(profile?.rankRecordId, qualifyingScores.overallScore, allRankRecords) {
        RankingCalculator.computeOverallPosition(
            myRankRecordId = profile?.rankRecordId,
            myScore = qualifyingScores.overallScore,
            allRecords = allRankRecords
        )
    }

    LaunchedEffect(profile?.rankRecordId, profile?.grade, allQuizAttempts, allRankRecords.size) {
        if (profile != null && rankingsState is UiState.Success) {
            rankingViewModel.syncRankIfNeeded(profile, allQuizAttempts, allRankRecords)
        }
    }
    LaunchedEffect(profile?.friendsEnabled, profile?.name, qualifyingScores.overallScore, myOverallPosition?.position, myOverallPosition?.total) {
        if (profile?.friendsEnabled == true) {
            rankingViewModel.syncFriendProfileIfNeeded(profile, qualifyingScores, myOverallPosition)
        }
    }
    val acceptedFriendUids = remember(friendshipsState, currentUserId) {
        (friendshipsState as? UiState.Success)?.data.orEmpty()
            .filter { it.status == com.example.data.Friendship.STATUS_ACCEPTED }
            .map { it.otherUserId(currentUserId) }
            .distinct()
    }
    LaunchedEffect(acceptedFriendUids, profile?.friendsEnabled) {
        rankingViewModel.refreshFriendProfiles(acceptedFriendUids)
    }

    val friendMsgOn = stringResource(R.string.friends_msg_on)
    val friendMsgOff = stringResource(R.string.friends_msg_off)
    val friendMsgCode = stringResource(R.string.friends_msg_code_updated)
    val friendMsgAccepted = stringResource(R.string.friends_msg_accepted)
    val friendMsgRemoved = stringResource(R.string.friends_msg_removed)
    val friendMsgBlocked = stringResource(R.string.friends_msg_blocked)
    val friendMsgErr = stringResource(R.string.state_error_generic)

    LaunchedEffect(friendActionState) {
        when (val st = friendActionState) {
            is FriendActionState.Done -> {
                val msg = when (st.key) {
                    "friends_on" -> friendMsgOn
                    "friends_off" -> friendMsgOff
                    "code_updated" -> friendMsgCode
                    "accepted" -> friendMsgAccepted
                    "removed" -> friendMsgRemoved
                    "blocked" -> friendMsgBlocked
                    else -> null
                }
                if (msg != null) snackbarHostState.showSnackbar(msg)
                rankingViewModel.clearActionState()
            }
            FriendActionState.Error -> {
                snackbarHostState.showSnackbar(friendMsgErr)
                rankingViewModel.clearActionState()
            }
            else -> Unit
        }
    }
    val allOfficialSubjects = remember(subjectsState) {
        val remote = (subjectsState as? UiState.Success)?.data.orEmpty().associateBy { it.id }
        SubjectCatalog.officialSubjects.map { fallback ->
            val r = remote[fallback.id]
            if (r != null && r.name.isNotBlank()) r else fallback
        }.sortedBy { it.order }
    }
    val statusSummary = remember(
        profile,
        allOfficialSubjects,
        studentSubjectsState,
        quizAttemptsState,
        readingSessionsState,
        revisionItemsState,
        studyEventsState,
        achievementsState
    ) {
        StatusAnalytics.computeOverallStatus(
            profile = profile,
            subjects = allOfficialSubjects,
            studentSubjects = (studentSubjectsState as? UiState.Success)?.data.orEmpty(),
            quizAttempts = (quizAttemptsState as? UiState.Success)?.data.orEmpty(),
            readingSessions = (readingSessionsState as? UiState.Success)?.data.orEmpty(),
            revisionItems = (revisionItemsState as? UiState.Success)?.data.orEmpty(),
            studyEvents = (studyEventsState as? UiState.Success)?.data.orEmpty(),
            persistedAchievements = (achievementsState as? UiState.Success)?.data.orEmpty()
        )
    }

    LaunchedEffect(statusSummary.newlyEarnedCodes) {
        if (statusSummary.newlyEarnedCodes.isNotEmpty()) {
            studyViewModel.persistEarnedAchievements(statusSummary.newlyEarnedCodes)
        }
    }
    val deleteOfflineMsg = stringResource(R.string.delete_error_offline)
    val deleteRecentLoginMsg = stringResource(R.string.delete_error_recent_login)
    val deleteFailedMsg = stringResource(R.string.delete_error_failed)

    LaunchedEffect(deleteAccountState) {
        when (deleteAccountState) {
            DeleteAccountState.ErrorOffline -> {
                showDeleteDialog = false
                snackbarHostState.showSnackbar(deleteOfflineMsg)
                onClearDeleteError()
            }
            DeleteAccountState.ErrorRecentLogin -> {
                showDeleteDialog = false
                snackbarHostState.showSnackbar(deleteRecentLoginMsg)
                onClearDeleteError()
            }
            DeleteAccountState.ErrorGeneric -> {
                showDeleteDialog = false
                snackbarHostState.showSnackbar(deleteFailedMsg)
                onClearDeleteError()
            }
            else -> Unit
        }
    }

    if (overlay == OverlayScreen.SETTINGS) {
        SettingsScreen(
            profile = profile,
            studentSubjects = (studentSubjectsState as? UiState.Success)?.data.orEmpty(),
            appPreferences = appPreferences,
            appLockManager = appLockManager,
            membershipsState = membershipsState,
            classActionState = classActionState,
            onBack = { overlay = OverlayScreen.NONE },
            onEditOnboarding = {
                if (profile != null) overlay = OverlayScreen.EDIT_ONBOARDING
            },
            onToggleFriends = { enabled ->
                if (profile != null) {
                    rankingViewModel.toggleFriendsEnabled(profile, enabled, qualifyingScores, myOverallPosition)
                }
            },
            onLookupClass = classViewModel::lookupClass,
            onConfirmJoinClass = { preview ->
                if (profile != null) classViewModel.confirmJoin(preview, profile)
            },
            onLeaveClass = { membership ->
                if (profile != null) classViewModel.leaveClass(membership, profile)
            },
            onClearClassAction = classViewModel::clearActionState,
            onOpenAbout = {
                overlay = OverlayScreen.NONE
                navController.navigate(ScoreUpRoutes.ABOUT) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            onSignOut = onSignOut,
            onDeleteAccount = {
                overlay = OverlayScreen.NONE
                showDeleteDialog = true
            }
        )
        return
    }

    if (overlay == OverlayScreen.EDIT_ONBOARDING && profile != null) {
        BackHandler { overlay = OverlayScreen.NONE }
        val studentSubjects = (studentSubjectsState as? UiState.Success)?.data.orEmpty()
        val availableSubjects = (subjectsState as? UiState.Success)?.data.orEmpty()
        OnboardingScreen(
            profile = profile,
            studentSubjects = studentSubjects,
            availableSubjects = availableSubjects,
            isOnline = isOnline,
            saveState = onboardingSaveState,
            appLockManager = appLockManager,
            isEditMode = true,
            onSaveStatus = onSaveStatus,
            onSaveActiveSubjects = onSaveActiveSubjects,
            onSaveSubjectAssessment = onSaveSubjectAssessment,
            onSaveAdditionalNote = onSaveAdditionalNote,
            onUpdateStep = { _, _ -> },
            onCompleteOnboarding = { overlay = OverlayScreen.NONE },
            onClearError = onClearOnboardingError,
            onExitEditMode = { overlay = OverlayScreen.NONE }
        )
        return
    }

    if (overlay == OverlayScreen.EDITOR) {
        EditorContentScreen(
            isEditor = profile?.isEditor == true,
            editorContentState = editorContentState,
            editorChaptersState = editorChaptersState,
            actionState = studyActionState,
            onBack = { overlay = OverlayScreen.NONE },
            onSelectSubject = studyViewModel::loadEditorContent,
            onImportItems = studyViewModel::importContentItems,
            onSetReviewed = studyViewModel::setContentReviewed,
            onMarkAllPendingReviewed = studyViewModel::markAllPendingReviewed,
            onDeleteItem = studyViewModel::deleteContentItem,
            onLoadEnglishChaptersOnce = studyViewModel::loadEnglishChaptersOnce,
            onSaveChapter = studyViewModel::saveChapter,
            onDeleteChapter = studyViewModel::deleteChapter,
            onClearActionState = studyViewModel::clearActionState,
            subjects = allOfficialSubjects,
            onSaveSubjectBook = studyViewModel::saveSubjectBook
        )
        return
    }

    val openSubject = activeSubject?.let { cur ->
        allOfficialSubjects.firstOrNull { it.id == cur.id } ?: cur
    }
    if (openSubject != null) {
        val studentRecord = (studentSubjectsState as? UiState.Success)?.data
            ?.firstOrNull { it.id == openSubject.id }
        val loadedItems = (subjectContentState as? UiState.Success)?.data.orEmpty()
        val loadedChapters = (subjectChaptersState as? UiState.Success)?.data.orEmpty()
        val revisionItems = (revisionItemsState as? UiState.Success)?.data.orEmpty()
        val readingSessions = (readingSessionsState as? UiState.Success)?.data.orEmpty()
        val dueCountForSubject = revisionItems.count { it.subjectId == openSubject.id && it.due }

        LaunchedEffect(openSubject.id, activeActivity) {
            if (activeActivity == StudyActivityTypes.BOOK) {
                studyViewModel.loadBookAnnotations(openSubject.id)
            }
        }

        when (activeActivity) {
            StudyActivityTypes.BOOK -> BookReaderScreen(
                subject = openSubject,
                chapters = loadedChapters,
                isOnline = isOnline,
                isEditor = profile?.isEditor == true,
                annotations = bookAnnotations,
                onAddHighlight = { page, x, y, width, height, color, onCreated ->
                    studyViewModel.addHighlight(
                        subjectId = openSubject.id,
                        pageNumber = page,
                        x = x,
                        y = y,
                        width = width,
                        height = height,
                        color = color,
                        onCreated = onCreated
                    )
                },
                onAddComment = { page, x, y, color, text, onCreated ->
                    studyViewModel.addComment(
                        subjectId = openSubject.id,
                        pageNumber = page,
                        x = x,
                        y = y,
                        color = color,
                        text = text,
                        onCreated = onCreated
                    )
                },
                onUpdateComment = { annotationId, text, color ->
                    studyViewModel.updateComment(annotationId, text, color)
                },
                onDeleteAnnotation = { annotationId ->
                    studyViewModel.deleteAnnotation(annotationId)
                },
                onBack = { activeActivity = null }
            )
            StudyActivityTypes.QUIZ -> QuizScreen(
                subject = openSubject,
                allContent = loadedItems,
                onBack = { activeActivity = null },
                onQuizCompleted = { score, total, diff, topics, missed ->
                    studyViewModel.saveQuizAttempt(
                        subjectId = openSubject.id,
                        subjectName = openSubject.name,
                        score = score,
                        totalQuestions = total,
                        difficulty = diff,
                        topics = topics,
                        missedQuestions = missed,
                        existingSubject = studentRecord
                    )
                },
                chapters = loadedChapters
            )
            StudyActivityTypes.NOTES -> NotesScreen(
                subject = openSubject,
                record = studentRecord,
                allContent = loadedItems,
                onBack = { activeActivity = null },
                onToggleBookmark = { noteId ->
                    studyViewModel.toggleNoteBookmark(openSubject.id, openSubject.name, noteId, studentRecord)
                },
                onToggleRead = { noteId ->
                    studyViewModel.toggleNoteRead(openSubject.id, openSubject.name, noteId, studentRecord)
                },
                chapters = loadedChapters
            )
            StudyActivityTypes.EXPLANATION -> ExplanationsScreen(
                subject = openSubject,
                record = studentRecord,
                allContent = loadedItems,
                onBack = { activeActivity = null },
                onSaveLastExplained = { topic, level ->
                    studyViewModel.saveLastExplained(openSubject.id, openSubject.name, topic, level, studentRecord)
                },
                defaultTtsSpeed = appPrefs.ttsSpeed,
                chapters = loadedChapters
            )
            StudyActivityTypes.FLASHCARDS -> FlashcardsScreen(
                subject = openSubject,
                allContent = loadedItems,
                onBack = { activeActivity = null },
                onCardResponse = { card, knewIt ->
                    studyViewModel.recordFlashcardResponse(openSubject.id, openSubject.name, card, knewIt, studentRecord)
                },
                onSetCompleted = {
                    studyViewModel.recordFlashcardSetCompleted(openSubject.id)
                },
                onOpenRevise = { activeActivity = StudyActivityTypes.REVISE }
            )
            StudyActivityTypes.REVISE -> ReviseScreen(
                subject = openSubject,
                allRevisionItems = revisionItems,
                onBack = { activeActivity = null },
                onAnswerItem = { item, correct ->
                    studyViewModel.answerRevisionItem(item, correct)
                }
            )
            StudyActivityTypes.OBJECTIVES -> ObjectivesScreen(
                subject = openSubject,
                record = studentRecord,
                allContent = loadedItems,
                onBack = { activeActivity = null },
                onToggleObjective = { objId ->
                    val targetChapter = loadedItems.firstOrNull { it.id == objId }?.chapter
                    val chapterObjectiveIds = if (targetChapter != null) {
                        loadedItems.filter { it.type == "objective" && it.chapter == targetChapter }.map { it.id }
                    } else emptyList()
                    studyViewModel.toggleObjective(
                        openSubject.id,
                        openSubject.name,
                        objId,
                        studentRecord,
                        chapterObjectiveIds
                    )
                }
            )
            StudyActivityTypes.READING -> ReadingTimeScreen(
                subject = openSubject,
                record = studentRecord,
                recentSessions = readingSessions,
                onBack = { activeActivity = null },
                onSaveSession = { seconds, onDone ->
                    studyViewModel.saveReadingSession(openSubject.id, openSubject.name, seconds, studentRecord, onDone)
                }
            )
            StudyActivityTypes.TIPS -> StudyTipsScreen(
                subject = openSubject,
                allContent = loadedItems,
                onBack = { activeActivity = null }
            )
            else -> SubjectDetailScreen(
                subject = openSubject,
                record = studentRecord,
                contentState = subjectContentState,
                dueRevisionCount = dueCountForSubject,
                isOnline = isOnline,
                onBack = { activeSubject = null },
                onOpenActivity = { activity ->
                    studyViewModel.markLastStudied(openSubject.id, openSubject.name, activity, studentRecord != null)
                    activeActivity = activity
                }
            )
        }
        return
    }

    val openStatusSubject = activeStatusSubjectId?.let { targetId ->
        statusSummary.subjectSummaries.firstOrNull { it.subject.id == targetId }
    }
    if (openStatusSubject != null) {
        SubjectStatusDetailScreen(
            summary = openStatusSubject,
            onBack = { activeStatusSubjectId = null },
            onOpenActivity = { activityType ->
                val subj = openStatusSubject.subject
                val rec = (studentSubjectsState as? UiState.Success)?.data
                    ?.firstOrNull { it.id == subj.id }
                studyViewModel.loadSubjectContentForStudent(subj.id)
                studyViewModel.markLastStudied(subj.id, subj.name, activityType, rec != null)
                activeStatusSubjectId = null
                activeSubject = subj
                activeActivity = if (activityType == StudyActivityTypes.OVERVIEW) null else activityType
            }
        )
        return
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = stringResource(R.string.grade_label, (profile?.grade ?: 10L).toInt()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        if (!isOnline) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudOff,
                                        contentDescription = stringResource(R.string.state_offline_short),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.state_offline_short),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showProfileMenu = true },
                                modifier = Modifier.testTag("profile_menu_button")
                            ) {
                                StudentAvatar(
                                    name = profile?.name ?: stringResource(R.string.role_student),
                                    photoUrl = profile?.photoUrl,
                                    size = 34.dp
                                )
                            }
                            DropdownMenu(
                                expanded = showProfileMenu,
                                onDismissRequest = { showProfileMenu = false },
                                modifier = Modifier.width(260.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StudentAvatar(
                                            name = profile?.name ?: stringResource(R.string.role_student),
                                            photoUrl = profile?.photoUrl,
                                            size = 40.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = profile?.name ?: stringResource(R.string.role_student),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (!profile?.email.isNullOrBlank()) {
                                                Text(
                                                    text = profile?.email.orEmpty(),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val roleLabel = when (profile?.role) {
                                        UserProfile.ROLE_EDITOR -> stringResource(R.string.role_editor)
                                        UserProfile.ROLE_TEACHER -> stringResource(R.string.role_teacher)
                                        else -> stringResource(R.string.role_student)
                                    }
                                    Text(
                                        text = stringResource(
                                            R.string.status_card_account_meta,
                                            stringResource(R.string.grade_label, (profile?.grade ?: 10L).toInt()),
                                            roleLabel
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                if (profile?.isEditor == true) {
                                    DropdownMenuItem(
                                        text = { Text(text = stringResource(R.string.editor_title)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.AdminPanelSettings,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showProfileMenu = false
                                            overlay = OverlayScreen.EDITOR
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("menu_editor")
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.settings_menu_item)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        overlay = OverlayScreen.SETTINGS
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("menu_settings")
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_sign_out)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        onSignOut()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("menu_sign_out")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_delete_account),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteForever,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        showDeleteDialog = true
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("menu_delete_account")
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        mainDestinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = { Text(text = stringResource(destination.labelRes)) },
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("main_shell_screen")
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        mainDestinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = { Text(text = stringResource(destination.labelRes)) },
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ScoreUpRoutes.SUBJECTS,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    composable(ScoreUpRoutes.SUBJECTS) {
                        SubjectsListTab(
                            profile = profile,
                            subjectsState = subjectsState,
                            studentSubjectsState = studentSubjectsState,
                            isOnline = isOnline,
                            onOpenSubject = { subject ->
                                studyViewModel.loadSubjectContentForStudent(subject.id)
                                val rec = (studentSubjectsState as? UiState.Success)?.data
                                    ?.firstOrNull { it.id == subject.id }
                                studyViewModel.markLastStudied(
                                    subject.id,
                                    subject.name,
                                    StudyActivityTypes.OVERVIEW,
                                    rec != null
                                )
                                activeActivity = null
                                activeSubject = subject
                            },
                            onContinueLastStudied = { subject, activity ->
                                studyViewModel.loadSubjectContentForStudent(subject.id)
                                activeSubject = subject
                                activeActivity = if (activity == StudyActivityTypes.OVERVIEW) null else activity
                            },
                            onToggleActiveSubject = { subjectId, active ->
                                studyViewModel.setSubjectActive(
                                    subjectId = subjectId,
                                    active = active,
                                    currentActiveIds = profile?.activeSubjectIds.orEmpty()
                                )
                            },
                            onOpenEditor = { overlay = OverlayScreen.EDITOR }
                        )
                    }
                    composable(ScoreUpRoutes.STATUS) {
                        val isLoading = profileState is UiState.Loading ||
                            subjectsState is UiState.Loading ||
                            studentSubjectsState is UiState.Loading ||
                            quizAttemptsState is UiState.Loading ||
                            readingSessionsState is UiState.Loading ||
                            studyEventsState is UiState.Loading ||
                            achievementsState is UiState.Loading
                        val hasError = profileState is UiState.Error ||
                            studentSubjectsState is UiState.Error ||
                            quizAttemptsState is UiState.Error ||
                            readingSessionsState is UiState.Error ||
                            studyEventsState is UiState.Error ||
                            achievementsState is UiState.Error
                        StatusTabScreen(
                            isLoading = isLoading,
                            hasError = hasError,
                            isOnline = isOnline,
                            summary = statusSummary,
                            onRetry = onRetryProfile,
                            onEditAnswers = {
                                if (profile != null) overlay = OverlayScreen.EDIT_ONBOARDING
                            },
                            onOpenSubjectStatus = { subjectStatus ->
                                activeStatusSubjectId = subjectStatus.subject.id
                            },
                            onExecuteAction = { subjectId, activityType ->
                                val subj = allOfficialSubjects.firstOrNull { it.id == subjectId }
                                if (subj != null) {
                                    val rec = (studentSubjectsState as? UiState.Success)?.data
                                        ?.firstOrNull { it.id == subj.id }
                                    studyViewModel.loadSubjectContentForStudent(subj.id)
                                    studyViewModel.markLastStudied(subj.id, subj.name, activityType, rec != null)
                                    activeSubject = subj
                                    activeActivity = if (activityType == StudyActivityTypes.OVERVIEW) null else activityType
                                }
                            }
                        )
                    }
                    composable(ScoreUpRoutes.RANKING) {
                        RankingTabScreen(
                            currentUserId = currentUserId,
                            profile = profile,
                            subjects = allOfficialSubjects,
                            qualifying = qualifyingScores,
                            rankingsState = rankingsState,
                            friendshipsState = friendshipsState,
                            friendProfiles = friendProfiles,
                            actionState = friendActionState,
                            isOnline = isOnline,
                            onRetry = onRetryProfile,
                            onOpenSubjects = { navigateTo(ScoreUpRoutes.SUBJECTS) },
                            onOpenSubjectQuiz = { subj ->
                                val rec = (studentSubjectsState as? UiState.Success)?.data
                                    ?.firstOrNull { it.id == subj.id }
                                studyViewModel.loadSubjectContentForStudent(subj.id)
                                studyViewModel.markLastStudied(subj.id, subj.name, StudyActivityTypes.QUIZ, rec != null)
                                activeSubject = subj
                                activeActivity = StudyActivityTypes.QUIZ
                            },
                            onToggleFriends = { enabled, pos ->
                                if (profile != null) {
                                    rankingViewModel.toggleFriendsEnabled(profile, enabled, qualifyingScores, pos)
                                }
                            },
                            onRegenerateCode = {
                                if (profile != null) rankingViewModel.regenerateCode(profile)
                            },
                            onSendFriendRequest = { rawCode, links ->
                                rankingViewModel.sendFriendRequest(rawCode, links)
                            },
                            onAcceptRequest = rankingViewModel::acceptRequest,
                            onRemoveFriend = rankingViewModel::removeFriend,
                            onBlockFriend = rankingViewModel::blockFriend,
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                    composable(ScoreUpRoutes.ABOUT) {
                        AboutTabScreen(
                            profileState = profileState,
                            isOnline = isOnline,
                            onShowPrivacy = { legalSheet = LegalSheetType.PRIVACY },
                            onShowTerms = { legalSheet = LegalSheetType.TERMS },
                            onShowLicenses = { legalSheet = LegalSheetType.LICENSES },
                            onOpenSettings = { overlay = OverlayScreen.SETTINGS },
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onRetry = onRetryProfile
                        )
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        val isDeleting = deleteAccountState is DeleteAccountState.Deleting
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteDialog = false },
            icon = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            },
            title = { Text(text = stringResource(R.string.delete_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.delete_dialog_body),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (isDeleting) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.delete_in_progress),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onDeleteAccountConfirmed,
                    enabled = !isDeleting,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_delete_account_button")
                ) {
                    Text(text = stringResource(R.string.delete_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    enabled = !isDeleting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("cancel_delete_account_button")
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }

    legalSheet?.let { sheet ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { legalSheet = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when (sheet) {
                            LegalSheetType.PRIVACY -> stringResource(R.string.consent_tab_privacy)
                            LegalSheetType.TERMS -> stringResource(R.string.consent_tab_terms)
                            LegalSheetType.LICENSES -> stringResource(R.string.about_licenses_title)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { legalSheet = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.action_close))
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                when (sheet) {
                    LegalSheetType.PRIVACY -> PrivacyPolicyContent(modifier = Modifier.weight(1f))
                    LegalSheetType.TERMS -> TermsContent(modifier = Modifier.weight(1f))
                    LegalSheetType.LICENSES -> androidx.compose.foundation.lazy.LazyColumn(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        item {
                            Text(
                                text = stringResource(R.string.about_licenses_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
