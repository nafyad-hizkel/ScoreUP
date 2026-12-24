package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.google.firebase.Timestamp
import java.text.DateFormat
import java.util.Locale

@Composable
fun OfflineBanner(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("offline_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = stringResource(R.string.state_offline_short),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.state_offline_banner),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun LoadingStateCard(
    message: String = stringResource(R.string.state_loading),
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp)
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ErrorStateCard(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("error_state_card")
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
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("retry_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.action_retry))
            }
        }
    }
}

@Composable
fun StudentAvatar(
    name: String,
    photoUrl: String?,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val initials = name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifEmpty { "S" }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
    ) {
        if (!photoUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = photoUrl,
                contentDescription = stringResource(R.string.profile_avatar_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
                error = {
                    InitialsFallback(initials = initials)
                },
                loading = {
                    InitialsFallback(initials = initials)
                }
            )
        } else {
            InitialsFallback(initials = initials)
        }
    }
}

@Composable
private fun InitialsFallback(initials: String) {
    Text(
        text = initials,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
}

@Composable
fun PolicySectionCard(
    title: String,
    body: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun subjectIconFor(iconKey: String): ImageVector = when (iconKey.lowercase(Locale.ROOT)) {
    "translate" -> Icons.Filled.Translate
    "menu_book" -> Icons.AutoMirrored.Filled.MenuBook
    "forum" -> Icons.Filled.Forum
    "functions" -> Icons.Filled.Functions
    "bolt" -> Icons.Filled.Bolt
    "science" -> Icons.Filled.Science
    "biotech" -> Icons.Filled.Biotech
    "public" -> Icons.Filled.Public
    "history_edu" -> Icons.Filled.HistoryEdu
    "computer" -> Icons.Filled.Computer
    "trending_up" -> Icons.AutoMirrored.Filled.TrendingUp
    "gavel" -> Icons.Filled.Gavel
    "directions_run" -> Icons.Filled.DirectionsRun
    else -> Icons.AutoMirrored.Filled.MenuBook
}

@Composable
fun localizedSubjectName(subjectId: String, fallbackName: String): String {
    return when (subjectId.lowercase(Locale.ROOT)) {
        "afaan_oromoo" -> stringResource(R.string.subject_afaan_oromoo)
        "english" -> stringResource(R.string.subject_english)
        "amharic" -> stringResource(R.string.subject_amharic)
        "mathematics" -> stringResource(R.string.subject_mathematics)
        "physics" -> stringResource(R.string.subject_physics)
        "chemistry" -> stringResource(R.string.subject_chemistry)
        "biology" -> stringResource(R.string.subject_biology)
        "geography" -> stringResource(R.string.subject_geography)
        "history" -> stringResource(R.string.subject_history)
        "information_technology" -> stringResource(R.string.subject_information_technology)
        "economics" -> stringResource(R.string.subject_economics)
        "citizenship" -> stringResource(R.string.subject_citizenship)
        "hpe" -> stringResource(R.string.subject_hpe)
        else -> fallbackName
    }
}

fun formatConsentDate(timestamp: Timestamp?): String? {
    if (timestamp == null) return null
    val formatter = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    return formatter.format(timestamp.toDate())
}

/**
 * One soft background tint and one accessible icon tint per Grade 10 subject.
 */
@Composable
fun subjectSoftColorFor(subjectId: String): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    val isDark = isSystemInDarkTheme() || MaterialTheme.colorScheme.background.red < 0.2f
    return subjectSoftColorFor(subjectId, isDark)
}

fun subjectSoftColorFor(
    subjectId: String,
    isDark: Boolean
): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    return if (!isDark) {
        when (subjectId.lowercase(Locale.ROOT)) {
            "afaan_oromoo" -> androidx.compose.ui.graphics.Color(0xFFDBEAFE) to androidx.compose.ui.graphics.Color(0xFF1E40AF)
            "english" -> androidx.compose.ui.graphics.Color(0xFFE0E7FF) to androidx.compose.ui.graphics.Color(0xFF3730A3)
            "amharic" -> androidx.compose.ui.graphics.Color(0xFFFEF3C7) to androidx.compose.ui.graphics.Color(0xFF92400E)
            "mathematics" -> androidx.compose.ui.graphics.Color(0xFFDBEAFE) to androidx.compose.ui.graphics.Color(0xFF1E3A8A)
            "physics" -> androidx.compose.ui.graphics.Color(0xFFEDE9FE) to androidx.compose.ui.graphics.Color(0xFF5B21B6)
            "chemistry" -> androidx.compose.ui.graphics.Color(0xFFCCFBF1) to androidx.compose.ui.graphics.Color(0xFF115E59)
            "biology" -> androidx.compose.ui.graphics.Color(0xFFDCFCE7) to androidx.compose.ui.graphics.Color(0xFF166534)
            "geography" -> androidx.compose.ui.graphics.Color(0xFFE0F2FE) to androidx.compose.ui.graphics.Color(0xFF075985)
            "history" -> androidx.compose.ui.graphics.Color(0xFFFFEDD5) to androidx.compose.ui.graphics.Color(0xFF9A3412)
            "information_technology" -> androidx.compose.ui.graphics.Color(0xFFE2E8F0) to androidx.compose.ui.graphics.Color(0xFF1E293B)
            "economics" -> androidx.compose.ui.graphics.Color(0xFFECFCCB) to androidx.compose.ui.graphics.Color(0xFF3F6212)
            "citizenship" -> androidx.compose.ui.graphics.Color(0xFFF3E8FF) to androidx.compose.ui.graphics.Color(0xFF6B21A8)
            "hpe" -> androidx.compose.ui.graphics.Color(0xFFFFE4E6) to androidx.compose.ui.graphics.Color(0xFF9F1239)
            else -> androidx.compose.ui.graphics.Color(0xFFDBEAFE) to androidx.compose.ui.graphics.Color(0xFF1E3A8A)
        }
    } else {
        when (subjectId.lowercase(Locale.ROOT)) {
            "afaan_oromoo" -> androidx.compose.ui.graphics.Color(0xFF1E3A5F) to androidx.compose.ui.graphics.Color(0xFF93C5FD)
            "english" -> androidx.compose.ui.graphics.Color(0xFF282B54) to androidx.compose.ui.graphics.Color(0xFFA5B4FC)
            "amharic" -> androidx.compose.ui.graphics.Color(0xFF452E0D) to androidx.compose.ui.graphics.Color(0xFFFCD34D)
            "mathematics" -> androidx.compose.ui.graphics.Color(0xFF172554) to androidx.compose.ui.graphics.Color(0xFF93C5FD)
            "physics" -> androidx.compose.ui.graphics.Color(0xFF2E1F4F) to androidx.compose.ui.graphics.Color(0xFFC4B5FD)
            "chemistry" -> androidx.compose.ui.graphics.Color(0xFF134E4A) to androidx.compose.ui.graphics.Color(0xFF5EEAD4)
            "biology" -> androidx.compose.ui.graphics.Color(0xFF14532D) to androidx.compose.ui.graphics.Color(0xFF86EFAC)
            "geography" -> androidx.compose.ui.graphics.Color(0xFF0C4A6E) to androidx.compose.ui.graphics.Color(0xFF7DD3FC)
            "history" -> androidx.compose.ui.graphics.Color(0xFF431407) to androidx.compose.ui.graphics.Color(0xFFFDBA74)
            "information_technology" -> androidx.compose.ui.graphics.Color(0xFF334155) to androidx.compose.ui.graphics.Color(0xFFCBD5E1)
            "economics" -> androidx.compose.ui.graphics.Color(0xFF1A2E05) to androidx.compose.ui.graphics.Color(0xFFBEF264)
            "citizenship" -> androidx.compose.ui.graphics.Color(0xFF3B0764) to androidx.compose.ui.graphics.Color(0xFFD8B4FE)
            "hpe" -> androidx.compose.ui.graphics.Color(0xFF4C0519) to androidx.compose.ui.graphics.Color(0xFFFDA4AF)
            else -> androidx.compose.ui.graphics.Color(0xFF172554) to androidx.compose.ui.graphics.Color(0xFF93C5FD)
        }
    }
}

