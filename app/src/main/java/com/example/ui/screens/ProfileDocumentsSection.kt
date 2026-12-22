package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.storage.ImageUploadState
import com.example.ui.components.StorageAsyncImage
import com.example.ui.components.UploadStatusBanner
import com.example.ui.icons.Badge
import com.example.ui.icons.CameraAlt
import com.example.ui.icons.CloudUpload
import com.example.ui.icons.DriveEta
import com.example.ui.icons.PhotoLibrary
import com.example.ui.icons.Shield
import com.example.ui.icons.SupportAgent
import com.example.ui.icons.VerifiedUser
import com.example.ui.theme.HeroYellow
import com.example.ui.theme.StatusOnlineGreen

/**
 * Preserves the exact Captain National ID (front + back permanent-lock slots)
 * and Driving/Vehicle License verification UI inside the redesigned Profile Documents section.
 */
@Composable
internal fun ProfileDocumentsContent(
    isNationalIdComplete: Boolean,
    savedIdFrontPath: String,
    savedIdBackPath: String,
    savedLicensePath: String,
    pendingIdFrontPreviewUri: Uri?,
    pendingIdBackPreviewUri: Uri?,
    pendingLicensePreviewUri: Uri?,
    idFrontUploadState: ImageUploadState,
    idBackUploadState: ImageUploadState,
    licenseUploadState: ImageUploadState,
    onPickIdFrontCamera: () -> Unit,
    onPickIdFrontGallery: () -> Unit,
    onConfirmIdFrontUpload: () -> Unit,
    onCancelIdFrontPreview: () -> Unit,
    onPickIdBackCamera: () -> Unit,
    onPickIdBackGallery: () -> Unit,
    onConfirmIdBackUpload: () -> Unit,
    onCancelIdBackPreview: () -> Unit,
    onPickLicenseCamera: () -> Unit,
    onPickLicenseGallery: () -> Unit,
    onConfirmLicenseUpload: () -> Unit,
    onCancelLicensePreview: () -> Unit
) {
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // National ID Documents Card (Front + Back independent slots, locked after upload)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("national_id_section_card"),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                width = if (isNationalIdComplete) 1.5.dp else 1.dp,
                color = if (isNationalIdComplete) {
                    StatusOnlineGreen.copy(alpha = 0.45f)
                } else {
                    cs.outline.copy(alpha = 0.5f)
                }
            ),
            colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(HeroYellow.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = HeroYellow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "صور البطاقة الشخصية",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = HeroYellow
                            )
                            Text(
                                text = "مستندات التوثيق الرسمية",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = StatusOnlineGreen.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "مستندات مشفرة ومحمية",
                                tint = StatusOnlineGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "مشفرة",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusOnlineGreen
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "بياناتك ومستنداتك مشفرة ومحفوظة بأمان، ولا يمكن تعديلها بعد الاعتماد.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = cs.onSurface.copy(alpha = 0.9f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("national_id_top_security_notice"),
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, HeroYellow.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = HeroYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "مستنداتك محفوظة ومؤمّنة بالكامل. لا يمكن تغيير أو استبدال صور البطاقة الشخصية بعد رفعها.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("national_id_completion_banner"),
                    color = if (isNationalIdComplete) {
                        StatusOnlineGreen.copy(alpha = 0.14f)
                    } else {
                        HeroYellow.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isNationalIdComplete) {
                            StatusOnlineGreen.copy(alpha = 0.48f)
                        } else {
                            HeroYellow.copy(alpha = 0.42f)
                        }
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isNationalIdComplete) Icons.Default.VerifiedUser else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isNationalIdComplete) StatusOnlineGreen else HeroYellow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isNationalIdComplete) {
                                "تم توثيق البطاقة الشخصية بنجاح (الوجه الأمامي والخلفي) — المستند مغلق للتعديل 🔒"
                            } else {
                                "المستند غير مكتمل بعد: يجب رفع وحفظ الوجه الأمامي والوجه الخلفي معاً"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isNationalIdComplete) StatusOnlineGreen else HeroYellow
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                NationalIdSideCard(
                    title = "البطاقة الشخصية – الوجه الأمامي",
                    subtitle = "صورة واضحة للوجه الأمامي (الاسم والرقم القومي)",
                    savedStoragePath = savedIdFrontPath,
                    pendingPreviewUri = if (savedIdFrontPath.isBlank()) pendingIdFrontPreviewUri else null,
                    uploadState = idFrontUploadState,
                    tagPrefix = "id_front",
                    onPickCamera = onPickIdFrontCamera,
                    onPickGallery = onPickIdFrontGallery,
                    onConfirmUpload = onConfirmIdFrontUpload,
                    onCancelPreview = onCancelIdFrontPreview
                )

                Spacer(modifier = Modifier.height(14.dp))

                NationalIdSideCard(
                    title = "البطاقة الشخصية – الوجه الخلفي",
                    subtitle = "صورة واضحة للوجه الخلفي (تاريخ الإصدار والسريان)",
                    savedStoragePath = savedIdBackPath,
                    pendingPreviewUri = if (savedIdBackPath.isBlank()) pendingIdBackPreviewUri else null,
                    uploadState = idBackUploadState,
                    tagPrefix = "id_back",
                    onPickCamera = onPickIdBackCamera,
                    onPickGallery = onPickIdBackGallery,
                    onConfirmUpload = onConfirmIdBackUpload,
                    onCancelPreview = onCancelIdBackPreview
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = cs.outline.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("national_id_support_note"),
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SupportAgent,
                            contentDescription = null,
                            tint = HeroYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "لتحديث بيانات البطاقة الشخصية، يرجى التواصل مع الدعم الفني.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Driving / Vehicle License Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_license_section_card"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant.copy(alpha = 0.55f)),
            border = BorderStroke(
                width = 1.dp,
                color = if (savedLicensePath.isNotBlank()) StatusOnlineGreen.copy(alpha = 0.45f) else cs.outline.copy(alpha = 0.5f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.DriveEta,
                            contentDescription = null,
                            tint = HeroYellow,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "رخصة القيادة / المركبة",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = HeroYellow
                        )
                    }
                    if (savedLicensePath.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "مرفوعة وموثقة",
                            tint = StatusOnlineGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (pendingLicensePreviewUri != null || savedLicensePath.isNotBlank()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = cs.surface)
                    ) {
                        if (pendingLicensePreviewUri != null) {
                            AsyncImage(
                                model = pendingLicensePreviewUri,
                                contentDescription = "معاينة رخصة القيادة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            StorageAsyncImage(
                                pathOrUrl = savedLicensePath,
                                contentDescription = "صورة رخصة القيادة المحفوظة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("profile_saved_license_image")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    Text(
                        text = "لم يتم رفع صورة الرخصة بعد (اختياري).",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (pendingLicensePreviewUri != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onConfirmLicenseUpload,
                            enabled = !licenseUploadState.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusOnlineGreen,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حفظ ورفع الرخصة", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onCancelLicensePreview,
                            enabled = !licenseUploadState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("إلغاء", color = cs.onSurfaceVariant)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickLicenseCamera,
                            enabled = !licenseUploadState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = HeroYellow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تصوير", color = cs.onSurface, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onPickLicenseGallery,
                            enabled = !licenseUploadState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = HeroYellow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (savedLicensePath.isBlank()) "من المعرض" else "تحديث الرخصة",
                                color = cs.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (licenseUploadState !is ImageUploadState.Idle) {
                    Spacer(modifier = Modifier.height(10.dp))
                    UploadStatusBanner(
                        state = licenseUploadState,
                        onRetry = if (pendingLicensePreviewUri != null) onConfirmLicenseUpload else null,
                        tagPrefix = "license_upload"
                    )
                }
            }
        }
    }
}

@Composable
private fun NationalIdSideCard(
    title: String,
    subtitle: String,
    savedStoragePath: String,
    pendingPreviewUri: Uri?,
    uploadState: ImageUploadState,
    tagPrefix: String,
    onPickCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onConfirmUpload: () -> Unit,
    onCancelPreview: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isUploadedAndSaved = savedStoragePath.isNotBlank()
    val hasPendingPreview = !isUploadedAndSaved && pendingPreviewUri != null
    var showFinalLockConfirmDialog by remember { mutableStateOf(false) }

    if (showFinalLockConfirmDialog && hasPendingPreview) {
        AlertDialog(
            onDismissRequest = { showFinalLockConfirmDialog = false },
            containerColor = cs.surface,
            icon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = HeroYellow,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "تأكيد الحفظ والتوثيق النهائي",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface
                )
            },
            text = {
                Text(
                    text = "تنبيه: يرجى التأكد من وضوح صورة البطاقة قبل الحفظ، حيث لن تتمكن من تغييرها أو استبدالها مرة أخرى بعد الرفع.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinalLockConfirmDialog = false
                        onConfirmUpload()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusOnlineGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${tagPrefix}_dialog_confirm_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تأكيد الحفظ والرفع", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showFinalLockConfirmDialog = false },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${tagPrefix}_dialog_cancel_button")
                ) {
                    Text("مراجعة الصورة", color = cs.secondary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}_card"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isUploadedAndSaved || hasPendingPreview) 1.5.dp else 1.dp,
            color = when {
                hasPendingPreview -> HeroYellow.copy(alpha = 0.8f)
                isUploadedAndSaved -> StatusOnlineGreen.copy(alpha = 0.55f)
                else -> cs.outline.copy(alpha = 0.55f)
            }
        ),
        colors = CardDefaults.cardColors(containerColor = cs.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = if (isUploadedAndSaved) {
                        Brush.verticalGradient(
                            colors = listOf(StatusOnlineGreen.copy(alpha = 0.10f), Color.Transparent)
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = when {
                            hasPendingPreview -> "معاينة قبل الحفظ — يرجى مراجعة وضوح البطاقة قبل التأكيد"
                            isUploadedAndSaved -> "تم الحفظ والتوثيق بنجاح 🔒"
                            else -> subtitle
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isUploadedAndSaved || hasPendingPreview) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = when {
                            hasPendingPreview -> cs.secondary
                            isUploadedAndSaved -> StatusOnlineGreen
                            else -> cs.onSurfaceVariant
                        }
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isUploadedAndSaved) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = StatusOnlineGreen.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "موثقة ومقفلة",
                                tint = StatusOnlineGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "موثقة",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusOnlineGreen
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.Badge,
                        contentDescription = null,
                        tint = HeroYellow,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (hasPendingPreview || isUploadedAndSaved) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isUploadedAndSaved) StatusOnlineGreen.copy(alpha = 0.42f) else HeroYellow.copy(alpha = 0.45f)
                    ),
                    colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (hasPendingPreview) {
                            AsyncImage(
                                model = pendingPreviewUri,
                                contentDescription = "معاينة $title",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            StorageAsyncImage(
                                pathOrUrl = savedStoragePath,
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp),
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = StatusOnlineGreen,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "مستند موثق ومحمي",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = StatusOnlineGreen
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            when {
                isUploadedAndSaved -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${tagPrefix}_locked_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = StatusOnlineGreen.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = StatusOnlineGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "🔒 تم قفل المستند بعد الرفع. في حال وجود خطأ أو لتجديد البطاقة، يرجى التواصل مع الإدارة / الدعم الفني.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }

                hasPendingPreview -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showFinalLockConfirmDialog = true },
                            enabled = !uploadState.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusOnlineGreen,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("${tagPrefix}_confirm_upload_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حفظ ورفع المستند", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onCancelPreview,
                            enabled = !uploadState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("${tagPrefix}_cancel_preview_button")
                        ) {
                            Text("إلغاء", color = cs.onSurfaceVariant)
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickCamera,
                            enabled = !uploadState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("${tagPrefix}_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "تصوير", tint = HeroYellow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تصوير", color = cs.onSurface, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onPickGallery,
                            enabled = !uploadState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("${tagPrefix}_gallery_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "المعرض", tint = HeroYellow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("من المعرض", color = cs.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (uploadState !is ImageUploadState.Idle) {
                Spacer(modifier = Modifier.height(10.dp))
                UploadStatusBanner(
                    state = uploadState,
                    onRetry = if (hasPendingPreview) onConfirmUpload else null,
                    tagPrefix = tagPrefix
                )
            }
        }
    }
}
