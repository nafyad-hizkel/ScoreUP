package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PolicySectionCard
import com.example.viewmodel.ConsentSaveState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsentScreen(
    studentName: String,
    isOnline: Boolean,
    consentSaveState: ConsentSaveState,
    onAccept: (String) -> Unit,
    onSignOut: () -> Unit,
    isPolicyUpdate: Boolean = false,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var privacyChecked by rememberSaveable { mutableStateOf(false) }
    var termsChecked by rememberSaveable { mutableStateOf(false) }

    val consentVersion = stringResource(R.string.consent_version)
    val firstName = studentName.trim().substringBefore(" ").ifBlank {
        stringResource(R.string.role_student)
    }
    val canAccept = privacyChecked && termsChecked && consentSaveState !is ConsentSaveState.Saving

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.consent_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = stringResource(R.string.consent_version_badge, consentVersion),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("consent_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_sign_out))
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    ConsentCheckboxRow(
                        checked = privacyChecked,
                        onCheckedChange = { privacyChecked = it },
                        label = stringResource(R.string.consent_check_privacy),
                        testTag = "consent_checkbox_privacy"
                    )
                    ConsentCheckboxRow(
                        checked = termsChecked,
                        onCheckedChange = { termsChecked = it },
                        label = stringResource(R.string.consent_check_terms),
                        testTag = "consent_checkbox_terms"
                    )

                    AnimatedVisibility(visible = consentSaveState is ConsentSaveState.Error) {
                        Text(
                            text = stringResource(R.string.consent_save_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }

                    AnimatedVisibility(visible = !isOnline && consentSaveState !is ConsentSaveState.Saving) {
                        Text(
                            text = stringResource(R.string.consent_offline_saved),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = { onAccept(consentVersion) },
                        enabled = canAccept,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("consent_accept_button")
                    ) {
                        if (consentSaveState is ConsentSaveState.Saving) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(text = stringResource(R.string.consent_saving))
                        } else {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.consent_accept_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("consent_screen")
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OfflineBanner(visible = !isOnline)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Text(
                    text = stringResource(R.string.consent_greeting, firstName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                if (isPolicyUpdate) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.consent_update_banner, consentVersion),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("consent_tab_privacy"),
                        text = {
                            Text(
                                text = stringResource(R.string.consent_tab_privacy),
                                fontWeight = if (selectedTab == 0) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("consent_tab_terms"),
                        text = {
                            Text(
                                text = stringResource(R.string.consent_tab_terms),
                                fontWeight = if (selectedTab == 1) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            if (selectedTab == 0) {
                PrivacyPolicyContent(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            } else {
                TermsContent(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                )
            }
        }
    }
}

@Composable
private fun ConsentCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
            .testTag(testTag)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun PrivacyPolicyContent(modifier: Modifier = Modifier) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        item {
            PolicySectionCard(
                title = stringResource(R.string.privacy_intro_title),
                body = stringResource(R.string.privacy_intro_body),
                icon = Icons.Filled.PrivacyTip
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.privacy_collect_title),
                body = stringResource(R.string.privacy_collect_body),
                icon = Icons.Filled.Person
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.privacy_why_title),
                body = stringResource(R.string.privacy_why_body),
                icon = Icons.Filled.Info
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.privacy_who_title),
                body = stringResource(R.string.privacy_who_body),
                icon = Icons.Filled.Security
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.privacy_no_ai_title),
                body = stringResource(R.string.privacy_no_ai_body),
                icon = Icons.Filled.VerifiedUser
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.privacy_delete_title),
                body = stringResource(R.string.privacy_delete_body),
                icon = Icons.Filled.DeleteForever
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.privacy_contact_title),
                body = stringResource(R.string.privacy_contact_body),
                icon = Icons.Filled.Email
            )
        }
    }
}

@Composable
fun TermsContent(modifier: Modifier = Modifier) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        item {
            PolicySectionCard(
                title = stringResource(R.string.terms_intro_title),
                body = stringResource(R.string.terms_intro_body),
                icon = Icons.Filled.Description
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.terms_account_title),
                body = stringResource(R.string.terms_account_body),
                icon = Icons.Filled.AccountBalance
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.terms_under18_title),
                body = stringResource(R.string.terms_under18_body),
                icon = Icons.Filled.FamilyRestroom
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.terms_content_title),
                body = stringResource(R.string.terms_content_body),
                icon = Icons.Filled.MenuBook
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.terms_respect_title),
                body = stringResource(R.string.terms_respect_body),
                icon = Icons.Filled.Handshake
            )
        }
        item {
            PolicySectionCard(
                title = stringResource(R.string.terms_updates_title),
                body = stringResource(R.string.terms_updates_body),
                icon = Icons.Filled.Update
            )
        }
    }
}
