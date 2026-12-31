package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.example.data.InboxManager
import com.example.data.InboxMessageEntity
import com.example.data.InboxTargetType
import com.example.data.storage.FirebaseStorageRepository
import com.example.ui.components.LocalStorageRepository
import com.example.ui.icons.AccessTime
import com.example.ui.icons.BrokenImage
import com.example.ui.icons.Cancel
import com.example.ui.icons.Inbox
import com.example.ui.icons.MarkEmailRead
import com.example.ui.icons.MarkEmailUnread
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.PhotoLibrary
import com.example.ui.theme.ExpressRed
import com.example.ui.theme.HeroYellow
import com.example.ui.theme.StatusOnlineGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun inboxDisplaySenderName(senderName: String): String {
    val normalized = senderName.trim()
    val looksLikeTechnicalId = normalized.length >= 24 &&
        normalized.all { it.isLetterOrDigit() || it == '_' || it == '-' }

    return if (normalized.isBlank() || looksLikeTechnicalId) {
        "البطل إكسبريس"
    } else {
        normalized
    }
}

@Composable
fun InboxScreen(
    messages: List<InboxMessageEntity>,
    unreadCount: Int,
    onMarkAsRead: (messageId: String) -> Unit,
    onNavigateBack: () -> Unit,
    currentCaptainUid: String = "",
    isSyncing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    errorMessage: String? = null,
    onRetryError: (() -> Unit)? = null
) {
    var selectedMessageId by remember { mutableStateOf<String?>(null) }
    var expandedImageMessageId by remember { mutableStateOf<String?>(null) }

    val selectedMessage = remember(messages, selectedMessageId) {
        selectedMessageId?.let { id -> messages.firstOrNull { it.id == id } }
    }
    val expandedImageMessage = remember(messages, expandedImageMessageId) {
        expandedImageMessageId?.let { id -> messages.firstOrNull { it.id == id } }
    }

    BackHandler(enabled = expandedImageMessage != null) {
        expandedImageMessageId = null
    }
    BackHandler(enabled = expandedImageMessage == null && selectedMessage != null) {
        selectedMessageId = null
    }
    BackHandler(enabled = expandedImageMessage == null && selectedMessage == null, onBack = onNavigateBack)

    val cs = MaterialTheme.colorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(cs.background)
                .testTag("inbox_screen"),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            ) {
                // Header Bar
                Surface(
                    color = cs.surface,
                    tonalElevation = 2.dp,
                    border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("inbox_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "العودة إلى حسابي",
                                    tint = cs.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(HeroYellow.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Inbox,
                                    contentDescription = null,
                                    tint = HeroYellow,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "البريد الوارد",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 20.sp
                                    ),
                                    color = cs.onSurface,
                                    modifier = Modifier.testTag("inbox_screen_title")
                                )
                                Text(
                                    text = "رسائل وإشعارات الإدارة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (unreadCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ExpressRed
                                ) {
                                    Text(
                                        text = "$unreadCount غير مقروءة",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                            .testTag("inbox_unread_summary")
                                    )
                                }
                            } else if (messages.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = StatusOnlineGreen.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "الكل مقروء",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        color = StatusOnlineGreen,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                            .testTag("inbox_unread_summary")
                                    )
                                }
                            }

                            if (onRefresh != null) {
                                IconButton(
                                    onClick = onRefresh,
                                    enabled = !isSyncing,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("inbox_refresh_button")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = HeroYellow,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "تحديث البريد الوارد",
                                            tint = cs.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isSyncing) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .testTag("inbox_sync_progress"),
                        color = HeroYellow,
                        trackColor = cs.surfaceVariant
                    )
                }

                val retryAction = onRetryError ?: onRefresh
                if (!errorMessage.isNullOrBlank() && messages.isNotEmpty()) {
                    InboxErrorBanner(
                        errorMessage = errorMessage,
                        onRetry = retryAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                if (messages.isEmpty()) {
                    when {
                        isSyncing -> {
                            InboxLoadingState(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            )
                        }
                        !errorMessage.isNullOrBlank() -> {
                            InboxErrorState(
                                errorMessage = errorMessage,
                                onRetry = retryAction,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            )
                        }
                        else -> {
                            InboxEmptyState(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("inbox_messages_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = messages,
                            key = { it.id }
                        ) { message ->
                            InboxMessageCard(
                                message = message,
                                currentCaptainUid = currentCaptainUid,
                                onClick = {
                                    selectedMessageId = message.id
                                    if (!message.isRead) {
                                        onMarkAsRead(message.id)
                                    }
                                },
                                onImageClick = {
                                    if (!message.isRead) {
                                        onMarkAsRead(message.id)
                                    }
                                    expandedImageMessageId = message.id
                                }
                            )
                        }
                    }
                }
            }

            if (selectedMessage != null) {
                InboxMessageDetailDialog(
                    message = selectedMessage,
                    currentCaptainUid = currentCaptainUid,
                    errorMessage = errorMessage,
                    onRetryError = onRetryError ?: { onMarkAsRead(selectedMessage.id) },
                    onOpenImageViewer = {
                        expandedImageMessageId = selectedMessage.id
                    },
                    onDismiss = { selectedMessageId = null }
                )
            }

            if (expandedImageMessage != null && expandedImageMessage.imageUrl.isNotBlank()) {
                InboxFullImageViewerDialog(
                    message = expandedImageMessage,
                    currentCaptainUid = currentCaptainUid,
                    onDismiss = { expandedImageMessageId = null }
                )
            }
        }
    }
}

@Composable
private fun InboxMessageCard(
    message: InboxMessageEntity,
    currentCaptainUid: String,
    onClick: () -> Unit,
    onImageClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isUnread = !message.isRead
    val hasImage = message.imageUrl.isNotBlank()
    val cardBorderColor = if (isUnread) {
        ExpressRed.copy(alpha = 0.72f)
    } else {
        cs.outline.copy(alpha = 0.45f)
    }
    val cardContainer = if (isUnread) {
        cs.surfaceVariant
    } else {
        cs.surface
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inbox_item_${message.sourceMessageId}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (isUnread) 1.4.dp else 1.dp, cardBorderColor),
        colors = CardDefaults.cardColors(containerColor = cardContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(modifier = Modifier.size(40.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isUnread) HeroYellow.copy(alpha = 0.18f)
                                    else cs.outline.copy(alpha = 0.18f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isUnread) Icons.Default.MarkEmailUnread else Icons.Default.MarkEmailRead,
                                contentDescription = if (isUnread) "رسالة جديدة" else "رسالة مقروءة",
                                tint = if (isUnread) HeroYellow else StatusOnlineGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (isUnread) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(ExpressRed)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (isUnread) FontWeight.Black else FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = inboxDisplaySenderName(message.senderName),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isUnread) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ExpressRed
                    ) {
                        Text(
                            text = "جديد • غير مقروءة",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("inbox_item_new_badge_${message.sourceMessageId}")
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = StatusOnlineGreen.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "مقروءة",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            ),
                            color = StatusOnlineGreen,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("inbox_item_read_badge_${message.sourceMessageId}")
                        )
                    }
                }
            }

            if (message.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    ),
                    color = if (isUnread) cs.onSurface else cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasImage) {
                Spacer(modifier = Modifier.height(10.dp))
                InboxNotificationImage(
                    message = message,
                    activeCaptainUid = currentCaptainUid,
                    maxHeight = 156.dp,
                    isThumbnail = true,
                    imageTestTag = "inbox_item_image_${message.sourceMessageId}",
                    statusTagPrefix = "inbox_item_image_${message.sourceMessageId}",
                    onImageClick = onImageClick
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = cs.outline.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = InboxManager.formatInboxListTimestamp(message.createdAtMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hasImage) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = HeroYellow.copy(alpha = 0.14f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = "مرفق صورة",
                                    tint = HeroYellow,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "صورة",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = HeroYellow
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.outline.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = if (message.targetType == InboxTargetType.ALL) "إشعار عام" else "رسالة خاصة",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxEmptyState(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier.testTag("inbox_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.45f)),
            colors = CardDefaults.cardColors(containerColor = cs.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(HeroYellow.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Inbox,
                        contentDescription = "البريد الوارد فارغ",
                        tint = HeroYellow,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "لا توجد رسائل في البريد الوارد حالياً",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    ),
                    color = cs.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ستظهر هنا جميع الرسائل والتنبيهات المرسلة لك من لوحة تحكم الإدارة فور وصولها.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun InboxLoadingState(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier.testTag("inbox_loading_state"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.45f)),
            colors = CardDefaults.cardColors(containerColor = cs.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    color = HeroYellow,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "جاري تحميل الإشعارات...",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    ),
                    color = cs.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun InboxErrorBanner(
    errorMessage: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier.testTag("inbox_error_banner"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ExpressRed.copy(alpha = 0.65f)),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp
                ),
                color = cs.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .testTag("inbox_error_message")
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, HeroYellow),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("inbox_error_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "إعادة المحاولة",
                        tint = HeroYellow,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "إعادة المحاولة",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = HeroYellow
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxErrorState(
    errorMessage: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier.testTag("inbox_error_state"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, ExpressRed.copy(alpha = 0.55f)),
            colors = CardDefaults.cardColors(containerColor = cs.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 21.sp
                    ),
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("inbox_error_message")
                )
                if (onRetry != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ExpressRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inbox_error_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "إعادة المحاولة",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "إعادة المحاولة",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxMessageDetailDialog(
    message: InboxMessageEntity,
    currentCaptainUid: String,
    errorMessage: String? = null,
    onRetryError: (() -> Unit)? = null,
    onOpenImageViewer: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        modifier = Modifier.testTag("inbox_detail_dialog"),
        title = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = HeroYellow.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = inboxDisplaySenderName(message.senderName),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = HeroYellow,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = StatusOnlineGreen.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (message.isRead) "مقروءة" else "جديد",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (message.isRead) StatusOnlineGreen else ExpressRed,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = message.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp
                        ),
                        color = cs.onSurface
                    )
                }
            }
        },
        text = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (message.imageUrl.isNotBlank()) {
                        InboxNotificationImage(
                            message = message,
                            activeCaptainUid = currentCaptainUid,
                            maxHeight = 260.dp,
                            isThumbnail = false,
                            imageTestTag = "inbox_detail_image",
                            statusTagPrefix = "inbox_detail_image",
                            onImageClick = onOpenImageViewer
                        )
                    }

                    Text(
                        text = message.body.ifBlank { "لا يوجد نص إضافي للرسالة." },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        ),
                        color = cs.onSurface,
                        modifier = Modifier.testTag("inbox_detail_body")
                    )

                    HorizontalDivider(color = cs.outline.copy(alpha = 0.45f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = InboxManager.formatInboxDateTime(message.createdAtMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ExpressRed.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, ExpressRed.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inbox_detail_error_box")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (onRetryError != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = onRetryError,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, HeroYellow),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("inbox_detail_error_retry_button")
                                    ) {
                                        Text(
                                            text = "إعادة المحاولة",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = HeroYellow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ExpressRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("inbox_detail_close_button")
            ) {
                Text(
                    text = "إغلاق",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

/**
 * Resolves and renders an attached notification image strictly from its original source URL
 * or Firebase Storage reference without re-uploading or duplicating it, preserving natural
 * aspect ratio (`ContentScale.Fit`) and providing clear loading, error, and retry states.
 */
@Composable
private fun InboxNotificationImage(
    message: InboxMessageEntity,
    activeCaptainUid: String,
    maxHeight: Dp,
    isThumbnail: Boolean,
    imageTestTag: String,
    statusTagPrefix: String,
    onImageClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val repo = LocalStorageRepository.current ?: remember(context) {
        FirebaseStorageRepository.getInstance(context)
    }

    val rawRef = message.imageUrl.trim()
    val authorized = remember(message.id, message.ownerCaptainUid, rawRef, activeCaptainUid) {
        InboxManager.canCaptainAccessMessageImage(message, activeCaptainUid)
    }

    if (!authorized) {
        InboxImageErrorCard(
            errorMessage = "تعذر عرض الصورة: غير مصرح بالوصول إلى هذا المرفق.",
            showRetry = false,
            errorTestTag = "${statusTagPrefix}_error",
            retryTestTag = "${statusTagPrefix}_retry",
            onRetry = {}
        )
        return
    }

    val isDirectHttp = remember(rawRef) {
        rawRef.startsWith("https://", ignoreCase = true) || rawRef.startsWith("http://", ignoreCase = true)
    }

    var retryTick by remember(rawRef) { mutableIntStateOf(0) }
    var resolvedModel by remember(rawRef) { mutableStateOf<Any?>(if (isDirectHttp) rawRef else null) }
    var naturalAspectRatio by remember(rawRef) { mutableStateOf<Float?>(null) }
    var isResolving by remember(rawRef) { mutableStateOf(!isDirectHttp) }
    var resolveFailed by remember(rawRef) { mutableStateOf(false) }
    var coilLoading by remember(rawRef) { mutableStateOf(isDirectHttp) }
    var coilFailed by remember(rawRef) { mutableStateOf(false) }

    if (!isDirectHttp) {
        LaunchedEffect(rawRef, retryTick) {
            isResolving = true
            resolveFailed = false
            coilFailed = false
            val result = repo.resolveDisplayModel(rawRef)
            if (result.isSuccess) {
                val model = result.getOrNull()
                if (model is ByteArray) {
                    val ratio = withContext(Dispatchers.Default) { decodeAspectRatio(model) }
                    if (ratio != null) {
                        naturalAspectRatio = ratio
                    }
                }
                resolvedModel = model
                isResolving = false
            } else {
                resolvedModel = null
                resolveFailed = true
                isResolving = false
            }
        }
    }

    val hasError = resolveFailed || coilFailed
    val isLoading = isResolving || (resolvedModel != null && coilLoading && !hasError)

    if (hasError) {
        InboxImageErrorCard(
            errorMessage = if (resolveFailed) "تعذر تحميل الصورة من التخزين السحابي" else "تعذر تحميل الصورة المرفقة",
            showRetry = true,
            errorTestTag = "${statusTagPrefix}_error",
            retryTestTag = "${statusTagPrefix}_retry",
            onRetry = {
                coilFailed = false
                resolveFailed = false
                if (!isDirectHttp) isResolving = true else coilLoading = true
                retryTick++
            }
        )
        return
    }

    val cornerShape = RoundedCornerShape(if (isThumbnail) 12.dp else 14.dp)
    val frameModifier = if (naturalAspectRatio != null) {
        Modifier
            .heightIn(min = if (isThumbnail) 72.dp else 100.dp, max = maxHeight)
            .aspectRatio(naturalAspectRatio!!.coerceIn(0.4f, 3.5f))
    } else {
        Modifier
            .fillMaxWidth()
            .height(if (isThumbnail) 128.dp else 172.dp)
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = frameModifier
                .clip(cornerShape)
                .background(cs.surfaceVariant.copy(alpha = 0.42f))
                .border(1.dp, cs.outline.copy(alpha = 0.35f), cornerShape)
                .clickable(enabled = !isLoading, onClick = onImageClick),
            contentAlignment = Alignment.Center
        ) {
            val activeModel = resolvedModel
            if (activeModel != null) {
                key(rawRef, retryTick, activeModel) {
                    val request = remember(activeModel, retryTick) {
                        ImageRequest.Builder(context)
                            .data(activeModel)
                            .setParameter("retry", retryTick, memoryCacheKey = null)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = "صورة مرفقة بالإشعار — اضغط للتكبير",
                        contentScale = ContentScale.Fit,
                        onState = { state ->
                            when (state) {
                                is AsyncImagePainter.State.Loading -> {
                                    coilLoading = true
                                    coilFailed = false
                                }
                                is AsyncImagePainter.State.Success -> {
                                    coilLoading = false
                                    coilFailed = false
                                    val intrinsic = state.painter.intrinsicSize
                                    if (intrinsic.width > 0f && intrinsic.height > 0f) {
                                        naturalAspectRatio = intrinsic.width / intrinsic.height
                                    }
                                }
                                is AsyncImagePainter.State.Error -> {
                                    coilLoading = false
                                    coilFailed = true
                                }
                                else -> Unit
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(imageTestTag)
                    )
                }
            }

            if (isLoading) {
                CircularProgressIndicator(
                    color = HeroYellow,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("${statusTagPrefix}_loading")
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.60f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = "عرض الصورة بحجم أكبر",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        if (!isThumbnail) {
                            Text(
                                text = "تكبير",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxImageErrorCard(
    errorMessage: String,
    showRetry: Boolean,
    errorTestTag: String,
    retryTestTag: String,
    onRetry: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ExpressRed.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, ExpressRed.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(errorTestTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.BrokenImage,
                    contentDescription = "تعذر تحميل الصورة",
                    tint = ExpressRed,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurface
                )
            }
            if (showRetry) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, ExpressRed.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(retryTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = ExpressRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "إعادة",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ExpressRed
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxFullImageViewerDialog(
    message: InboxMessageEntity,
    currentCaptainUid: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val repo = LocalStorageRepository.current ?: remember(context) {
        FirebaseStorageRepository.getInstance(context)
    }

    val rawRef = message.imageUrl.trim()
    val authorized = remember(message.id, message.ownerCaptainUid, rawRef, currentCaptainUid) {
        InboxManager.canCaptainAccessMessageImage(message, currentCaptainUid)
    }
    val isDirectHttp = remember(rawRef) {
        rawRef.startsWith("https://", ignoreCase = true) || rawRef.startsWith("http://", ignoreCase = true)
    }

    var retryTick by remember(rawRef) { mutableIntStateOf(0) }
    var resolvedModel by remember(rawRef) { mutableStateOf<Any?>(if (isDirectHttp) rawRef else null) }
    var isResolving by remember(rawRef) { mutableStateOf(!isDirectHttp && authorized) }
    var resolveFailed by remember(rawRef) { mutableStateOf(false) }
    var coilLoading by remember(rawRef) { mutableStateOf(isDirectHttp && authorized) }
    var coilFailed by remember(rawRef) { mutableStateOf(false) }

    var scale by remember(rawRef) { mutableFloatStateOf(1f) }
    var offset by remember(rawRef) { mutableStateOf(Offset.Zero) }

    if (authorized && !isDirectHttp) {
        LaunchedEffect(rawRef, retryTick) {
            isResolving = true
            resolveFailed = false
            coilFailed = false
            val result = repo.resolveDisplayModel(rawRef)
            if (result.isSuccess) {
                resolvedModel = result.getOrNull()
                isResolving = false
            } else {
                resolvedModel = null
                resolveFailed = true
                isResolving = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("inbox_image_viewer_dialog")
            ) {
                // Interactive Zoomable Image Canvas (ContentScale.Fit keeps exact original ratio)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp, bottom = 52.dp, start = 12.dp, end = 12.dp)
                        .pointerInput(rawRef) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.2f
                                    }
                                }
                            )
                        }
                        .pointerInput(rawRef) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                offset = if (newScale > 1.02f) {
                                    Offset(offset.x + pan.x, offset.y + pan.y)
                                } else {
                                    Offset.Zero
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val viewerError = !authorized || resolveFailed || coilFailed
                    when {
                        !authorized -> {
                            Text(
                                text = "غير مصرح بالوصول إلى هذه الصورة.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.testTag("inbox_image_viewer_error")
                            )
                        }
                        viewerError -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.testTag("inbox_image_viewer_error")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BrokenImage,
                                    contentDescription = "تعذر تحميل الصورة",
                                    tint = ExpressRed,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "تعذر عرض الصورة بحجمها الكامل",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Button(
                                    onClick = {
                                        coilFailed = false
                                        resolveFailed = false
                                        if (!isDirectHttp) isResolving = true else coilLoading = true
                                        retryTick++
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ExpressRed,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("إعادة المحاولة")
                                }
                            }
                        }
                        resolvedModel != null -> {
                            key(rawRef, retryTick, resolvedModel) {
                                val req = remember(resolvedModel, retryTick) {
                                    ImageRequest.Builder(context)
                                        .data(resolvedModel)
                                        .setParameter("retry", retryTick, memoryCacheKey = null)
                                        .crossfade(true)
                                        .build()
                                }
                                AsyncImage(
                                    model = req,
                                    contentDescription = "عرض الصورة المرفقة بالحجم الكامل",
                                    contentScale = ContentScale.Fit,
                                    onState = { state ->
                                        when (state) {
                                            is AsyncImagePainter.State.Loading -> {
                                                coilLoading = true
                                                coilFailed = false
                                            }
                                            is AsyncImagePainter.State.Success -> {
                                                coilLoading = false
                                                coilFailed = false
                                            }
                                            is AsyncImagePainter.State.Error -> {
                                                coilLoading = false
                                                coilFailed = true
                                            }
                                            else -> Unit
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offset.x,
                                            translationY = offset.y
                                        )
                                        .testTag("inbox_image_viewer_image")
                                )
                            }
                        }
                    }

                    if ((isResolving || coilLoading) && authorized && !resolveFailed && !coilFailed) {
                        CircularProgressIndicator(
                            color = HeroYellow,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = message.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .testTag("inbox_image_viewer_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = "إغلاق عارض الصورة",
                            tint = Color.White
                        )
                    }
                }

                // Bottom Hint
                Text(
                    text = "اضغط مرتين أو استخدم إصبعين للتكبير والتصغير",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                )
            }
        }
    }
}

private fun decodeAspectRatio(bytes: ByteArray): Float? {
    if (bytes.isEmpty()) return null
    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth > 0 && opts.outHeight > 0) {
            opts.outWidth.toFloat() / opts.outHeight.toFloat()
        } else {
            null
        }
    }.getOrNull()
}
