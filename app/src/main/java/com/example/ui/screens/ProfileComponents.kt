package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.CaptainAccountStatus
import com.example.data.CaptainApprovalSnapshot
import com.example.data.CaptainEntity
import com.example.data.ShiftStatus
import com.example.data.storage.ImageUploadState
import com.example.ui.components.StorageAsyncImage
import com.example.ui.components.UploadStatusBanner
import com.example.ui.icons.AccessTime
import com.example.ui.icons.AccountBalanceWallet
import com.example.ui.icons.AddAPhoto
import com.example.ui.icons.CameraAlt
import com.example.ui.icons.CloudUpload
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.PhotoLibrary
import com.example.ui.icons.ReceiptLong
import com.example.ui.icons.Shield
import com.example.ui.icons.SupportAgent
import com.example.ui.icons.VerifiedUser
import com.example.ui.icons.WbSunny
import com.example.ui.icons.Work
import com.example.ui.icons.WorkOff
import com.example.ui.theme.ExpressRed
import com.example.ui.theme.ExpressRedDark
import com.example.ui.theme.ExpressRedLight
import com.example.ui.theme.HeroYellow
import com.example.ui.theme.StatusOnlineGreen
import java.util.Locale

internal enum class ProfileInfoDialog {
    NOTIFICATIONS,
    APPEARANCE,
    LANGUAGE,
    HELP_CENTER,
    ABOUT_APP
}

internal fun resolveCaptainApprovalInfo(
    captain: CaptainEntity?,
    approval: CaptainApprovalSnapshot?
): Triple<Boolean, String, String> {
    if (approval != null) {
        return when (approval.status) {
            CaptainAccountStatus.APPROVED -> Triple(
                approval.isApproved,
                if (approval.isApproved) "مفعّل ومعتمد" else "قيد المراجعة",
                if (approval.isApproved) "حسابك موثق وجاهز لاستقبال الطلبات" else "بانتظار الاعتماد النهائي"
            )
            CaptainAccountStatus.PENDING -> Triple(false, "قيد المراجعة", "جاري مراجعة بياناتك من الإدارة")
            CaptainAccountStatus.REJECTED -> Triple(false, "مرفوض", approval.rejectionReason.ifBlank { "يرجى مراجعة الدعم الفني" })
            CaptainAccountStatus.SUSPENDED -> Triple(false, "موقوف مؤقتاً", approval.rejectionReason.ifBlank { "تواصل مع الإدارة للاستفسار" })
            CaptainAccountStatus.BLOCKED -> Triple(false, "محظور", approval.rejectionReason.ifBlank { "الحساب موقوف عن العمل" })
        }
    }
    val rawStatus = captain?.status?.trim()?.lowercase().orEmpty()
    val approvedStatuses = setOf("active", "approved", "online", "available", "busy")
    return when {
        rawStatus in approvedStatuses -> Triple(true, "مفعّل ومعتمد", "حسابك موثق وجاهز لاستقبال الطلبات")
        rawStatus == "pending" || rawStatus.isBlank() -> Triple(false, "قيد المراجعة", "جاري مراجعة بياناتك من الإدارة")
        rawStatus == "suspended" -> Triple(false, "موقوف مؤقتاً", "تواصل مع الإدارة للاستفسار")
        rawStatus == "blocked" -> Triple(false, "محظور", "الحساب موقوف عن العمل")
        rawStatus == "rejected" -> Triple(false, "مرفوض", "يرجى مراجعة الدعم الفني")
        else -> Triple(false, "قيد المراجعة", "جاري مراجعة بياناتك من الإدارة")
    }
}

@Composable
internal fun ProfileHeaderHeroCard(
    captain: CaptainEntity?,
    isAccountApproved: Boolean,
    completedCount: Int,
    completionRatePercent: Int?,
    walletBalance: Double,
    savedProfilePath: String,
    pendingProfilePreviewUri: Uri?,
    profileUploadState: ImageUploadState,
    onOpenPhotoPicker: () -> Unit,
    onPickCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onConfirmPhotoUpload: () -> Unit,
    onCancelPhotoPreview: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val displayName = captain?.fullName?.takeIf { it.isNotBlank() } ?: "الكابتن"
    val ratingText = captain?.rating?.let {
        if (it.isFinite() && it > 0f) String.format(Locale.US, "%.1f", it) else "--"
    } ?: "--"
    val completionText = completionRatePercent?.let { "$it%" } ?: "--"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_captain_header_card"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, ExpressRed.copy(alpha = 0.32f)),
        colors = CardDefaults.cardColors(containerColor = cs.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        color = ExpressRed.copy(alpha = 0.14f),
                        radius = size.minDimension * 0.65f,
                        center = Offset(size.width * 0.12f, 0f)
                    )
                    drawCircle(
                        color = HeroYellow.copy(alpha = 0.07f),
                        radius = size.minDimension * 0.45f,
                        center = Offset(size.width * 0.92f, size.height * 0.18f)
                    )
                }
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Avatar + Camera badge
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(ExpressRed, ExpressRedDark)
                        )
                    )
                    .border(
                        width = 3.dp,
                        color = if (pendingProfilePreviewUri != null) StatusOnlineGreen else HeroYellow,
                        shape = CircleShape
                    )
                    .clickable(enabled = !profileUploadState.isBusy) { onOpenPhotoPicker() }
                    .testTag("profile_photo_avatar_box"),
                contentAlignment = Alignment.Center
            ) {
                when {
                    pendingProfilePreviewUri != null -> {
                        AsyncImage(
                            model = pendingProfilePreviewUri,
                            contentDescription = "معاينة الصورة الشخصية قبل الحفظ",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    savedProfilePath.isNotBlank() -> {
                        StorageAsyncImage(
                            pathOrUrl = savedProfilePath,
                            contentDescription = "الصورة الشخصية للكابتن",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    else -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.AddAPhoto,
                                contentDescription = null,
                                tint = HeroYellow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(HeroYellow)
                        .border(2.dp, cs.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "تغيير الصورة الشخصية",
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Name + Verified badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 21.sp
                    ),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("profile_captain_name")
                )
                if (isAccountApproved) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = "حساب موثق ومعتمد",
                        tint = StatusOnlineGreen,
                        modifier = Modifier
                            .size(20.dp)
                            .testTag("profile_verified_badge")
                    )
                }
            }

            if (isAccountApproved) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = StatusOnlineGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "كابتن معتمد وموثق",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = StatusOnlineGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            // Photo action buttons / preview confirmation
            Spacer(modifier = Modifier.height(12.dp))
            if (pendingProfilePreviewUri != null) {
                Text(
                    text = "معاينة الصورة الشخصية الجديدة قبل الحفظ",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = HeroYellow
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onConfirmPhotoUpload,
                        enabled = !profileUploadState.isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusOnlineGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("confirm_upload_profile_photo_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ ورفع الصورة", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onCancelPhotoPreview,
                        enabled = !profileUploadState.isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cancel_profile_preview_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إلغاء", color = cs.onSurfaceVariant)
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onPickCamera,
                        enabled = !profileUploadState.isBusy,
                        border = BorderStroke(1.dp, cs.outline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("profile_camera_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "كاميرا", tint = HeroYellow, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("الكاميرا", color = cs.onSurface, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onPickGallery,
                        enabled = !profileUploadState.isBusy,
                        border = BorderStroke(1.dp, cs.outline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("profile_gallery_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "المعرض", tint = HeroYellow, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (savedProfilePath.isBlank()) "تحديد صورة" else "تغيير الصورة",
                            color = cs.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (profileUploadState !is ImageUploadState.Idle) {
                Spacer(modifier = Modifier.height(10.dp))
                UploadStatusBanner(
                    state = profileUploadState,
                    onRetry = if (pendingProfilePreviewUri != null) onConfirmPhotoUpload else null,
                    tagPrefix = "profile_upload"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = cs.outline.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(14.dp))

            // 4 Real Metrics Grid (2x2): Rating, Completed Orders, Completion Rate, Current Wallet Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileMetricTile(
                    icon = Icons.Default.Star,
                    iconTint = HeroYellow,
                    label = "التقييم",
                    value = ratingText,
                    valueColor = HeroYellow,
                    testTag = "profile_stat_rating",
                    modifier = Modifier.weight(1f)
                )
                ProfileMetricTile(
                    icon = Icons.Default.ReceiptLong,
                    iconTint = HeroYellow,
                    label = "الطلبات المكتملة",
                    value = completedCount.toString(),
                    valueColor = cs.onSurface,
                    testTag = "profile_stat_completed_orders",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileMetricTile(
                    icon = Icons.Default.CheckCircle,
                    iconTint = StatusOnlineGreen,
                    label = "معدل الإنجاز",
                    value = completionText,
                    valueColor = if (completionRatePercent != null) StatusOnlineGreen else cs.onSurfaceVariant,
                    testTag = "profile_stat_completion_rate",
                    modifier = Modifier.weight(1f)
                )
                ProfileMetricTile(
                    icon = Icons.Default.AccountBalanceWallet,
                    iconTint = StatusOnlineGreen,
                    label = "رصيد المحفظة",
                    value = "${formatWalletAmount(walletBalance)} ج.م",
                    valueColor = StatusOnlineGreen,
                    testTag = "profile_stat_wallet_balance",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ProfileMetricTile(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueColor: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    ),
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun ProfileStatusCardsRow(
    isAccountApproved: Boolean,
    accountStatusLabel: String,
    accountStatusSubtitle: String,
    shiftStatus: ShiftStatus,
    onShiftCardClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme

    val shiftBadgeText: String
    val shiftTimeSummary: String
    val shiftAccent: Color
    val shiftIcon: ImageVector
    when (shiftStatus) {
        is ShiftStatus.Active -> {
            shiftBadgeText = "داخل الشفت"
            shiftTimeSummary = "${shiftStatus.startFormatted} - ${shiftStatus.endFormatted}"
            shiftAccent = StatusOnlineGreen
            shiftIcon = Icons.Default.Work
        }
        is ShiftStatus.UpcomingSoon -> {
            shiftBadgeText = "يبدأ قريباً"
            shiftTimeSummary = "${shiftStatus.startFormatted} - ${shiftStatus.endFormatted}"
            shiftAccent = HeroYellow
            shiftIcon = Icons.Default.AccessTime
        }
        is ShiftStatus.OutsideShift -> {
            shiftBadgeText = "خارج الشفت"
            shiftTimeSummary = shiftStatus.nextShift?.let {
                "${it.dayNameArabic}: ${com.example.data.ShiftManager.formatTimeArabic(it.startTime)} - ${com.example.data.ShiftManager.formatTimeArabic(it.endTime)}"
            } ?: shiftStatus.nextShiftDescription
            shiftAccent = ExpressRedLight
            shiftIcon = Icons.Default.WorkOff
        }
        is ShiftStatus.NoSchedule -> {
            shiftBadgeText = "خارج الشفت"
            shiftTimeSummary = shiftStatus.message
            shiftAccent = cs.onSurfaceVariant
            shiftIcon = Icons.Default.WorkOff
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Account Status Card
        val accountAccent = if (isAccountApproved) StatusOnlineGreen else HeroYellow
        Card(
            modifier = Modifier
                .weight(1f)
                .testTag("profile_account_status_card"),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, accountAccent.copy(alpha = 0.4f)),
            colors = CardDefaults.cardColors(containerColor = cs.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isAccountApproved) Icons.Default.VerifiedUser else Icons.Default.Warning,
                        contentDescription = null,
                        tint = accountAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "حالة الحساب",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Text(
                    text = accountStatusLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                    color = accountAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = accountStatusSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 2. Current Shift Card
        Card(
            onClick = onShiftCardClick,
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("profile_current_shift_card"),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, shiftAccent.copy(alpha = 0.4f)),
            colors = CardDefaults.cardColors(containerColor = cs.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = shiftIcon,
                        contentDescription = null,
                        tint = shiftAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "الشفت الحالي",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Text(
                    text = shiftBadgeText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                    color = shiftAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = shiftTimeSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun ProfileSettingsMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color = HeroYellow,
    trailingBadge: String? = null,
    trailingBadgeColor: Color = HeroYellow,
    unreadCountBadge: Int = 0,
    unreadBadgeTestTag: String? = null,
    isExpandable: Boolean = false,
    isExpanded: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
    expandedContent: (@Composable () -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) ExpressRed.copy(alpha = 0.45f) else cs.outline.copy(alpha = 0.55f)
        ),
        colors = CardDefaults.cardColors(containerColor = cs.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(iconTint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = iconTint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (unreadCountBadge > 0) {
                        val badgeLabel = if (unreadCountBadge > 99) "99+" else unreadCountBadge.toString()
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ExpressRed)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                ),
                                color = Color.White,
                                modifier = if (!unreadBadgeTestTag.isNullOrBlank()) {
                                    Modifier.testTag(unreadBadgeTestTag)
                                } else {
                                    Modifier
                                }
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    } else if (!trailingBadge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = trailingBadgeColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, trailingBadgeColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = trailingBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = trailingBadgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    Icon(
                        imageVector = if (isExpandable && isExpanded) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (isExpandable && expandedContent != null) {
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 16.dp)
                    ) {
                        HorizontalDivider(color = cs.outline.copy(alpha = 0.45f))
                        Spacer(modifier = Modifier.height(14.dp))
                        expandedContent()
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProfileInfoDialogHost(
    activeDialog: ProfileInfoDialog?,
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    if (activeDialog == null) return
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    when (activeDialog) {
        ProfileInfoDialog.NOTIFICATIONS -> {
            val areEnabled = runCatching {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }.getOrDefault(true)

            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = cs.surface,
                modifier = Modifier.testTag("profile_dialog_notifications"),
                icon = {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = HeroYellow,
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "إعدادات الإشعارات",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = (if (areEnabled) StatusOnlineGreen else ExpressRed).copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (areEnabled) {
                                    "إشعارات الطلبات والورديات مفعّلة على هذا الجهاز"
                                } else {
                                    "الإشعارات معطّلة في إعدادات الهاتف — قد تفوتك الطلبات الجديدة"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = if (areEnabled) StatusOnlineGreen else ExpressRed,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Text(
                            text = "تشمل الإشعارات: عروض الطلبات الجديدة، تنبيهات بداية ونهاية الشفت، والإشعارات الإدارية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ExpressRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إعدادات النظام", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                        Text("إغلاق", color = HeroYellow, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        ProfileInfoDialog.APPEARANCE -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = cs.surface,
                modifier = Modifier.testTag("profile_dialog_appearance"),
                icon = {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = HeroYellow,
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "مظهر التطبيق",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface
                    )
                },
                text = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceVariant)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isDarkTheme) "الوضع الداكن (الافتراضي)" else "الوضع الفاتح",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = cs.onSurface
                            )
                            Text(
                                text = "بدّل بين الوضع الداكن والفاتح",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ExpressRed
                            ),
                            modifier = Modifier.testTag("profile_theme_switch")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = ExpressRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("تم", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        ProfileInfoDialog.LANGUAGE -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = cs.surface,
                modifier = Modifier.testTag("profile_dialog_language"),
                icon = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = HeroYellow,
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "لغة التطبيق",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusOnlineGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "العربية (مصر)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = cs.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "اللغة النشطة",
                                    tint = StatusOnlineGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "اللغة العربية هي اللغة المعتمدة لتطبيق البطل إكسبريس كابتن مع دعم كامل لاتجاه العرض من اليمين إلى اليسار (RTL).",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = ExpressRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("حسناً", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        ProfileInfoDialog.HELP_CENTER -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = cs.surface,
                modifier = Modifier.testTag("profile_dialog_help_center"),
                icon = {
                    Icon(
                        imageVector = Icons.Default.SupportAgent,
                        contentDescription = null,
                        tint = HeroYellow,
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "مركز المساعدة والدعم",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "• لتحديث صور البطاقة الشخصية المقفلة أو مراجعة حالة الحساب، تواصل مع إدارة العمليات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface
                        )
                        Text(
                            text = "• تأكد من تفعيل خدمة الموقع (GPS) والإشعارات قبل بداية الشفت بـ 30 دقيقة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface
                        )
                        Text(
                            text = "• تتم إضافة أرباح التوصيل تلقائياً إلى سجل اليوم والمحفظة التراكمية فور تأكيد التسليم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = ExpressRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("فهمت", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        ProfileInfoDialog.ABOUT_APP -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = cs.surface,
                modifier = Modifier.testTag("profile_dialog_about_app"),
                icon = {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = HeroYellow,
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "عن تطبيق البطل إكسبريس كابتن",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "تطبيق الكابتن الرسمي لاستقبال وتنفيذ طلبات التوصيل وإدارة الورديات والمحفظة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cs.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "الإصدار: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = HeroYellow
                                )
                                Text(
                                    text = "جميع بياناتك ومستنداتك محمية ومشفرة بالكامل.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = ExpressRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("إغلاق", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}

@Composable
internal fun LogoutConfirmationDialog(
    onConfirmLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        modifier = Modifier.testTag("logout_confirm_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Default.ExitToApp,
                contentDescription = null,
                tint = ExpressRed,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "تأكيد تسجيل الخروج",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = cs.onSurface
            )
        },
        text = {
            Text(
                text = "هل أنت متأكد من تسجيل الخروج من حساب الكابتن؟ يمكنك تسجيل الدخول مرة أخرى في أي وقت.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmLogout,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ExpressRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_logout_dialog_button")
            ) {
                Text("تسجيل الخروج", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("cancel_logout_dialog_button")
            ) {
                Text("إلغاء", color = HeroYellow, fontWeight = FontWeight.Bold)
            }
        }
    )
}
