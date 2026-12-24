package com.example.ui.ranking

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FriendProfile
import com.example.data.FriendRequestResult
import com.example.data.Friendship
import com.example.data.QualifyingScoreSummary
import com.example.data.RankPosition
import com.example.data.RankingCalculator
import com.example.data.RankingRecord
import com.example.data.Subject
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.localizedSubjectName
import com.example.ui.components.subjectIconFor
import com.example.viewmodel.FriendActionState
import kotlin.math.roundToInt

private sealed interface FriendConfirmAction {
    data class Remove(val pairId: String) : FriendConfirmAction
    data class Block(val pairId: String) : FriendConfirmAction
}

@Composable
fun RankingTabScreen(
    currentUserId: String,
    profile: UserProfile?,
    subjects: List<Subject>,
    qualifying: QualifyingScoreSummary,
    rankingsState: UiState<List<RankingRecord>>,
    friendshipsState: UiState<List<Friendship>>,
    friendProfiles: Map<String, FriendProfile>,
    actionState: FriendActionState,
    isOnline: Boolean,
    onRetry: () -> Unit,
    onOpenSubjects: () -> Unit,
    onOpenSubjectQuiz: (Subject) -> Unit,
    onToggleFriends: (Boolean, RankPosition?) -> Unit,
    onRegenerateCode: () -> Unit,
    onSendFriendRequest: (String, List<Friendship>) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onBlockFriend: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var codeInput by rememberSaveable { mutableStateOf("") }
    var confirmAction by remember { mutableStateOf<FriendConfirmAction?>(null) }

    val allRecords = (rankingsState as? UiState.Success)?.data.orEmpty()
    val overallPosition = remember(profile?.rankRecordId, qualifying.overallScore, allRecords) {
        RankingCalculator.computeOverallPosition(
            myRankRecordId = profile?.rankRecordId,
            myScore = qualifying.overallScore,
            allRecords = allRecords
        )
    }

    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val incomingPending = friendships.filter {
        it.status == Friendship.STATUS_PENDING && it.receiverUid == currentUserId
    }
    val outgoingPending = friendships.filter {
        it.status == Friendship.STATUS_PENDING && it.requesterUid == currentUserId
    }
    val acceptedFriends = friendships.filter { it.status == Friendship.STATUS_ACCEPTED }
    val blockedByMe = friendships.filter {
        it.status == Friendship.STATUS_BLOCKED && it.blockedBy == currentUserId
    }

    val isWorking = actionState is FriendActionState.Working
    val codeCopiedMsg = stringResource(R.string.friends_code_copied)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .testTag("ranking_tab")
    ) {
        OfflineBanner(visible = !isOnline)

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = stringResource(R.string.ranking_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.ranking_private_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // --- OVERALL ANONYMOUS RANK CARD ---
            when {
                rankingsState is UiState.Loading -> item { LoadingStateCard() }
                rankingsState is UiState.Error -> item {
                    ErrorStateCard(
                        title = stringResource(R.string.ranking_error_load),
                        message = stringResource(R.string.state_error_generic),
                        onRetry = onRetry
                    )
                }
                overallPosition == null -> item {
                    UnrankedHeroCard(onGoToSubjects = onOpenSubjects)
                }
                else -> item {
                    OverallRankHeroCard(
                        position = overallPosition,
                        subjectCount = qualifying.subjectBest.size
                    )
                }
            }

            // --- HOW RANK IS CALCULATED ---
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.ranking_rule_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = stringResource(R.string.ranking_rule_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // --- RANK PER SUBJECT ---
            item {
                Text(
                    text = stringResource(R.string.ranking_by_subject_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
            items(subjects, key = { "rank_${it.id}" }) { subject ->
                val mySubjectBest = qualifying.subjectBest[subject.id]
                val subjectPos = remember(profile?.rankRecordId, subject.id, mySubjectBest, allRecords) {
                    RankingCalculator.computeSubjectPosition(
                        myRankRecordId = profile?.rankRecordId,
                        subjectId = subject.id,
                        mySubjectScore = mySubjectBest,
                        allRecords = allRecords
                    )
                }
                SubjectRankRowCard(
                    subject = subject,
                    position = subjectPos,
                    onClick = { onOpenSubjectQuiz(subject) }
                )
            }

            // --- FRIENDS SECTION (OFF BY DEFAULT) ---
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.friends_section_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            item {
                val friendsOn = profile?.friendsEnabled == true
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("friends_toggle_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Group,
                                contentDescription = null,
                                tint = if (friendsOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.friends_toggle_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (friendsOn) {
                                        stringResource(R.string.friends_toggle_desc_on)
                                    } else {
                                        stringResource(R.string.friends_toggle_desc_off)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = friendsOn,
                                enabled = !isWorking && profile != null,
                                onCheckedChange = { checked ->
                                    onToggleFriends(checked, overallPosition)
                                },
                                modifier = Modifier.testTag("friends_toggle_switch")
                            )
                        }

                        if (friendsOn && !profile?.friendCode.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val displayCode = RankingCalculator.formatFriendCodeDisplay(profile?.friendCode)
                            Text(
                                text = stringResource(R.string.friends_code_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                ) {
                                    Text(
                                        text = displayCode,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(displayCode))
                                            onShowMessage(codeCopiedMsg)
                                        },
                                        modifier = Modifier.testTag("friends_copy_code_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.friends_code_copy),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    IconButton(
                                        onClick = onRegenerateCode,
                                        enabled = !isWorking,
                                        modifier = Modifier.testTag("friends_regenerate_code_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = stringResource(R.string.friends_code_regenerate),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Text(
                                text = stringResource(R.string.friends_code_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (profile?.friendsEnabled == true) {
                // Add friend by private code
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.friends_add_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { raw ->
                                    codeInput = raw.uppercase().filter {
                                        it in 'A'..'Z' || it in '0'..'9' || it == '-'
                                    }.take(9)
                                },
                                label = { Text(stringResource(R.string.friends_add_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("friends_code_input")
                            )
                            Button(
                                onClick = {
                                    onSendFriendRequest(codeInput, friendships)
                                },
                                enabled = !isWorking && RankingCalculator.normalizeFriendCode(codeInput).length == 8,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("friends_send_request_button")
                            ) {
                                if (isWorking) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PersonAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.friends_add_button))
                            }
                            if (actionState is FriendActionState.RequestOutcome) {
                                val (msgRes, isErr) = when (actionState.result) {
                                    FriendRequestResult.Sent -> R.string.friends_req_sent to false
                                    FriendRequestResult.InvalidCode -> R.string.friends_req_invalid to true
                                    FriendRequestResult.CodeNotFound -> R.string.friends_req_not_found to true
                                    FriendRequestResult.CodeDisabled -> R.string.friends_req_disabled to true
                                    FriendRequestResult.CannotAddSelf -> R.string.friends_req_self to true
                                    FriendRequestResult.AlreadyLinked -> R.string.friends_req_exists to true
                                    FriendRequestResult.Blocked -> R.string.friends_req_blocked to true
                                    FriendRequestResult.Failed -> R.string.friends_req_failed to true
                                }
                                Text(
                                    text = stringResource(msgRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isErr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }

                // Incoming requests (mutual acceptance!)
                if (incomingPending.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.friends_incoming_title, incomingPending.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(incomingPending, key = { "in_${it.id}" }) { req ->
                        IncomingRequestCard(
                            enabled = !isWorking,
                            onAccept = { onAcceptRequest(req.id) },
                            onDecline = { onRemoveFriend(req.id) },
                            onBlock = { confirmAction = FriendConfirmAction.Block(req.id) }
                        )
                    }
                }

                // Outgoing requests
                if (outgoingPending.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.friends_outgoing_title, outgoingPending.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(outgoingPending, key = { "out_${it.id}" }) { req ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.friends_request_from) +
                                        " (${RankingCalculator.formatFriendCodeDisplay(req.targetCode)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onRemoveFriend(req.id) },
                                    enabled = !isWorking,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(text = stringResource(R.string.friends_cancel_req))
                                }
                            }
                        }
                    }
                }

                // Accepted friends
                item {
                    Text(
                        text = stringResource(R.string.friends_accepted_title, acceptedFriends.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                if (acceptedFriends.isEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.friends_empty_accepted),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(acceptedFriends, key = { "acc_${it.id}" }) { link ->
                        val friendUid = link.otherUserId(currentUserId)
                        AcceptedFriendCard(
                            friendProfile = friendProfiles[friendUid],
                            enabled = !isWorking,
                            onRemove = { confirmAction = FriendConfirmAction.Remove(link.id) },
                            onBlock = { confirmAction = FriendConfirmAction.Block(link.id) }
                        )
                    }
                }

                // Blocked list (owner can unblock anytime)
                if (blockedByMe.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.friends_blocked_title, blockedByMe.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(blockedByMe, key = { "blk_${it.id}" }) { link ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.friends_block),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onRemoveFriend(link.id) },
                                    enabled = !isWorking,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(text = stringResource(R.string.friends_unblock))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    confirmAction?.let { pending ->
        val isBlock = pending is FriendConfirmAction.Block
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = {
                Text(
                    text = stringResource(
                        if (isBlock) R.string.friends_confirm_block_title else R.string.friends_confirm_remove_title
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (isBlock) R.string.friends_confirm_block_body else R.string.friends_confirm_remove_body
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (pending) {
                            is FriendConfirmAction.Remove -> onRemoveFriend(pending.pairId)
                            is FriendConfirmAction.Block -> onBlockFriend(pending.pairId)
                        }
                        confirmAction = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(if (isBlock) R.string.friends_block else R.string.friends_remove)
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmAction = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun UnrankedHeroCard(onGoToSubjects: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ranking_empty_state")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.ranking_no_attempt_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.ranking_no_attempt_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onGoToSubjects,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ranking_go_subjects_button")
            ) {
                Text(text = stringResource(R.string.ranking_take_quiz_cta))
            }
        }
    }
}

@Composable
private fun OverallRankHeroCard(
    position: RankPosition,
    subjectCount: Int
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ranking_position_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ranking_privacy_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Text(
                text = stringResource(
                    R.string.ranking_position_headline,
                    position.ordinalLabel(),
                    position.total
                ),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = stringResource(R.string.ranking_score_badge, position.score.roundToInt()),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.ranking_subjects_counted, subjectCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.ranking_improve_tip),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun SubjectRankRowCard(
    subject: Subject,
    position: RankPosition?,
    onClick: () -> Unit
) {
    val name = localizedSubjectName(subject.id, subject.name)
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .testTag("ranking_subject_${subject.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (position != null) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
            ) {
                Icon(
                    imageVector = subjectIconFor(subject.icon),
                    contentDescription = null,
                    tint = if (position != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (position != null) {
                        stringResource(
                            R.string.ranking_subject_pos,
                            position.ordinalLabel(),
                            position.total,
                            position.score.roundToInt()
                        )
                    } else {
                        stringResource(R.string.ranking_subject_unranked)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (position != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IncomingRequestCard(
    enabled: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onBlock: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.friends_request_from),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onAccept,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(text = stringResource(R.string.friends_accept))
                }
                OutlinedButton(
                    onClick = onDecline,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(text = stringResource(R.string.friends_decline))
                }
                IconButton(
                    onClick = onBlock,
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = stringResource(R.string.friends_block),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AcceptedFriendCard(
    friendProfile: FriendProfile?,
    enabled: Boolean,
    onRemove: () -> Unit,
    onBlock: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            if (friendProfile == null) {
                Text(
                    text = stringResource(R.string.friends_card_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Text(
                            text = friendProfile.displayName.take(1).uppercase().ifBlank { "?" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = friendProfile.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val scoreText = friendProfile.overallScore?.let {
                            stringResource(R.string.friends_card_score, it.roundToInt())
                        } ?: stringResource(R.string.friends_card_unranked)
                        val rankText = if (friendProfile.overallRank != null && friendProfile.overallTotal != null) {
                            val dummy = RankPosition(
                                position = friendProfile.overallRank.toInt(),
                                total = friendProfile.overallTotal.toInt(),
                                score = friendProfile.overallScore ?: 0.0,
                                subjectCount = friendProfile.subjectBest.size
                            )
                            "  •  " + stringResource(
                                R.string.friends_card_rank,
                                dummy.ordinalLabel(),
                                dummy.total
                            )
                        } else ""
                        Text(
                            text = scoreText + rankText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onRemove,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(text = stringResource(R.string.friends_remove))
                }
                OutlinedButton(
                    onClick = onBlock,
                    enabled = enabled,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(text = stringResource(R.string.friends_block))
                }
            }
        }
    }
}
