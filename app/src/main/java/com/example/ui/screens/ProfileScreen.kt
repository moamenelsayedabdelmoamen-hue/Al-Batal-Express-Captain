package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.CaptainApprovalSnapshot
import com.example.data.CaptainEntity
import com.example.data.ShiftStatus
import com.example.data.storage.ImageUploadState
import com.example.ui.components.rememberImageSourceLauncher
import com.example.ui.icons.Badge
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.Inbox
import com.example.ui.icons.Save
import com.example.ui.icons.Shield
import com.example.ui.icons.SupportAgent
import com.example.ui.icons.TwoWheeler
import com.example.ui.icons.WbSunny
import com.example.ui.theme.ExpressRed
import com.example.ui.theme.HeroYellow
import com.example.ui.theme.StatusOnlineGreen

enum class ProfileExpandableSection {
    PERSONAL_INFO,
    VEHICLE_INFO,
    DOCUMENTS;

    companion object {
        val ALL = setOf(PERSONAL_INFO, VEHICLE_INFO, DOCUMENTS)
    }
}

@Composable
fun ProfileScreen(
    captain: CaptainEntity?,
    profileUploadState: ImageUploadState = ImageUploadState.Idle,
    idFrontUploadState: ImageUploadState = ImageUploadState.Idle,
    idBackUploadState: ImageUploadState = ImageUploadState.Idle,
    licenseUploadState: ImageUploadState = ImageUploadState.Idle,
    onUploadProfilePhoto: (Uri, onCompleted: () -> Unit) -> Unit = { _, _ -> },
    onUploadIdFront: (Uri, onCompleted: () -> Unit) -> Unit = { _, _ -> },
    onUploadIdBack: (Uri, onCompleted: () -> Unit) -> Unit = { _, _ -> },
    onUploadLicensePhoto: (Uri, onCompleted: () -> Unit) -> Unit = { _, _ -> },
    onResetProfileUploadState: () -> Unit = {},
    onResetIdFrontUploadState: () -> Unit = {},
    onResetIdBackUploadState: () -> Unit = {},
    onResetLicenseUploadState: () -> Unit = {},
    onSaveProfile: (fullName: String, phone: String, email: String, vehicleType: String, licensePlate: String, avatarUri: String) -> Unit = { _, _, _, _, _, _ -> },
    onSaveProfileDetails: ((fullName: String, phone: String, email: String, address: String, vehicleType: String, licensePlate: String, avatarUri: String) -> Unit)? = null,
    onLogout: () -> Unit,
    shiftStatus: ShiftStatus = ShiftStatus.NoSchedule(),
    accountApproval: CaptainApprovalSnapshot? = null,
    completedCount: Int = captain?.totalOrdersCount ?: 0,
    completionRatePercent: Int? = null,
    walletBalance: Double = captain?.walletBalance ?: 0.0,
    isDarkTheme: Boolean = true,
    onToggleDarkTheme: (Boolean) -> Unit = {},
    onNavigateToShifts: () -> Unit = {},
    unreadInboxCount: Int = 0,
    onOpenInbox: () -> Unit = {},
    initialExpandedSections: Set<ProfileExpandableSection> = ProfileExpandableSection.ALL
) {
    var fullName by remember(captain?.uid, captain?.fullName) { mutableStateOf(captain?.fullName ?: "") }
    var phone by remember(captain?.uid, captain?.phoneNumber) { mutableStateOf(captain?.phoneNumber ?: "") }
    var email by remember(captain?.uid, captain?.email) { mutableStateOf(captain?.email ?: "") }
    var address by remember(captain?.uid, captain?.address) { mutableStateOf(captain?.address ?: "") }
    var vehicleType by remember(captain?.uid, captain?.vehicleType) {
        mutableStateOf(captain?.vehicleType ?: "سكوتر / دراجة نارية")
    }
    var licensePlate by remember(captain?.uid, captain?.licensePlate) {
        mutableStateOf(captain?.licensePlate ?: "أ ب ج 1 2 3")
    }

    // Preview-before-save local selections (never marked saved until cloud upload confirms)
    var pendingProfilePreviewUri by remember { mutableStateOf<Uri?>(null) }
    var pendingIdFrontPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var pendingIdBackPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var pendingLicensePreviewUri by remember { mutableStateOf<Uri?>(null) }

    var expandedSections by remember(initialExpandedSections) { mutableStateOf(initialExpandedSections) }
    var activeInfoDialog by remember { mutableStateOf<ProfileInfoDialog?>(null) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }

    val savedProfilePath = captain?.effectiveProfileImage.orEmpty()
    val savedIdFrontPath = captain?.effectiveIdFrontImage.orEmpty()
    val savedIdBackPath = captain?.effectiveIdBackImage.orEmpty()
    val savedLicensePath = captain?.effectiveLicenseImage.orEmpty()
    val isNationalIdComplete = captain?.isNationalIdComplete == true

    val (isAccountApproved, accountStatusLabel, accountStatusSubtitle) = remember(captain?.status, accountApproval) {
        resolveCaptainApprovalInfo(captain, accountApproval)
    }

    val profileLauncher = rememberImageSourceLauncher(
        filePrefix = "profile_photo",
        dialogTitle = "الصورة الشخصية للكابتن"
    ) { uri ->
        onResetProfileUploadState()
        pendingProfilePreviewUri = uri
    }

    val idFrontLauncher = rememberImageSourceLauncher(
        filePrefix = "id_front",
        dialogTitle = "البطاقة الشخصية - الوجه الأمامي"
    ) { uri ->
        onResetIdFrontUploadState()
        pendingIdFrontPreviewUri = uri
    }

    val idBackLauncher = rememberImageSourceLauncher(
        filePrefix = "id_back",
        dialogTitle = "البطاقة الشخصية - الوجه الخلفي"
    ) { uri ->
        onResetIdBackUploadState()
        pendingIdBackPreviewUri = uri
    }

    val licenseLauncher = rememberImageSourceLauncher(
        filePrefix = "license_photo",
        dialogTitle = "صورة رخصة القيادة / المركبة"
    ) { uri ->
        onResetLicenseUploadState()
        pendingLicensePreviewUri = uri
    }

    fun toggleSection(section: ProfileExpandableSection) {
        expandedSections = if (section in expandedSections) {
            expandedSections - section
        } else {
            expandedSections + section
        }
    }

    fun saveAllProfileFields() {
        val trimmedName = fullName.trim()
        val trimmedPhone = phone.trim()
        val trimmedEmail = email.trim()
        val trimmedAddress = address.trim()
        val trimmedVehicle = vehicleType.trim()
        val trimmedPlate = licensePlate.trim()
        if (onSaveProfileDetails != null) {
            onSaveProfileDetails(
                trimmedName,
                trimmedPhone,
                trimmedEmail,
                trimmedAddress,
                trimmedVehicle,
                trimmedPlate,
                savedProfilePath
            )
        } else {
            onSaveProfile(
                trimmedName,
                trimmedPhone,
                trimmedEmail,
                trimmedVehicle,
                trimmedPlate,
                savedProfilePath
            )
        }
    }

    BackHandler(enabled = activeInfoDialog != null || showLogoutConfirmDialog) {
        activeInfoDialog = null
        showLogoutConfirmDialog = false
    }

    val scrollState = rememberScrollState()
    val cs = MaterialTheme.colorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(cs.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Screen Top Title
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "حسابي",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 24.sp
                            ),
                            color = cs.onBackground,
                            modifier = Modifier.testTag("profile_screen_title")
                        )
                        Text(
                            text = "إدارة ملف الكابتن والإعدادات والوثائق",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                // 1. Captain Data Hero Header Card (Avatar + Verified Badge + 4 Real Metrics)
                ProfileHeaderHeroCard(
                    captain = captain,
                    isAccountApproved = isAccountApproved,
                    completedCount = completedCount,
                    completionRatePercent = completionRatePercent,
                    walletBalance = walletBalance,
                    savedProfilePath = savedProfilePath,
                    pendingProfilePreviewUri = pendingProfilePreviewUri,
                    profileUploadState = profileUploadState,
                    onOpenPhotoPicker = { profileLauncher.openSourceDialog() },
                    onPickCamera = { profileLauncher.captureFromCamera() },
                    onPickGallery = { profileLauncher.pickFromGallery() },
                    onConfirmPhotoUpload = {
                        val previewUri = pendingProfilePreviewUri ?: return@ProfileHeaderHeroCard
                        onUploadProfilePhoto(previewUri) {
                            pendingProfilePreviewUri = null
                        }
                    },
                    onCancelPhotoPreview = {
                        pendingProfilePreviewUri = null
                        onResetProfileUploadState()
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 2. Account Status & Current Shift Status Cards
                ProfileStatusCardsRow(
                    isAccountApproved = isAccountApproved,
                    accountStatusLabel = accountStatusLabel,
                    accountStatusSubtitle = accountStatusSubtitle,
                    shiftStatus = shiftStatus,
                    onShiftCardClick = onNavigateToShifts
                )

                Spacer(modifier = Modifier.height(20.dp))

                // 3. Account Settings Menu Section
                Text(
                    text = "إعدادات الحساب",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    ),
                    color = cs.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // البريد الوارد (إشعارات ورسائل الإدارة)
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.Inbox,
                        title = "البريد الوارد",
                        subtitle = if (unreadInboxCount > 0) {
                            "لديك $unreadInboxCount رسالة غير مقروءة من الإدارة"
                        } else {
                            "رسائل وإشعارات الإدارة"
                        },
                        iconTint = HeroYellow,
                        unreadCountBadge = unreadInboxCount,
                        unreadBadgeTestTag = "profile_inbox_unread_badge",
                        isExpandable = false,
                        testTag = "profile_menu_inbox",
                        onClick = onOpenInbox
                    )

                    // 1. بياناتي الشخصية
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.Person,
                        title = "بياناتي الشخصية",
                        subtitle = fullName.ifBlank { "الاسم، رقم الهاتف، البريد والعنوان" },
                        iconTint = HeroYellow,
                        isExpandable = true,
                        isExpanded = ProfileExpandableSection.PERSONAL_INFO in expandedSections,
                        testTag = "profile_menu_personal_info",
                        onClick = { toggleSection(ProfileExpandableSection.PERSONAL_INFO) }
                    ) {
                        ProfilePersonalInfoForm(
                            fullName = fullName,
                            phone = phone,
                            email = email,
                            address = address,
                            onFullNameChange = { fullName = it },
                            onPhoneChange = { phone = it },
                            onAddressChange = { address = it },
                            onSave = { saveAllProfileFields() }
                        )
                    }

                    // 2. بيانات المركبة
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.TwoWheeler,
                        title = "بيانات المركبة",
                        subtitle = "$vehicleType • $licensePlate",
                        iconTint = HeroYellow,
                        isExpandable = true,
                        isExpanded = ProfileExpandableSection.VEHICLE_INFO in expandedSections,
                        testTag = "profile_menu_vehicle_info",
                        onClick = { toggleSection(ProfileExpandableSection.VEHICLE_INFO) }
                    ) {
                        ProfileVehicleInfoForm(
                            vehicleType = vehicleType,
                            licensePlate = licensePlate,
                            onVehicleTypeChange = { vehicleType = it },
                            onLicensePlateChange = { licensePlate = it },
                            onSave = { saveAllProfileFields() }
                        )
                    }

                    // 3. المستندات
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.Badge,
                        title = "المستندات",
                        subtitle = "البطاقة الشخصية (أمامي وخلفي) ورخصة القيادة",
                        iconTint = HeroYellow,
                        trailingBadge = if (isNationalIdComplete) "موثقة" else "مطلوب",
                        trailingBadgeColor = if (isNationalIdComplete) StatusOnlineGreen else HeroYellow,
                        isExpandable = true,
                        isExpanded = ProfileExpandableSection.DOCUMENTS in expandedSections,
                        testTag = "profile_menu_documents",
                        onClick = { toggleSection(ProfileExpandableSection.DOCUMENTS) }
                    ) {
                        ProfileDocumentsContent(
                            isNationalIdComplete = isNationalIdComplete,
                            savedIdFrontPath = savedIdFrontPath,
                            savedIdBackPath = savedIdBackPath,
                            savedLicensePath = savedLicensePath,
                            pendingIdFrontPreviewUri = pendingIdFrontPreviewUri,
                            pendingIdBackPreviewUri = pendingIdBackPreviewUri,
                            pendingLicensePreviewUri = pendingLicensePreviewUri,
                            idFrontUploadState = idFrontUploadState,
                            idBackUploadState = idBackUploadState,
                            licenseUploadState = licenseUploadState,
                            onPickIdFrontCamera = { idFrontLauncher.captureFromCamera() },
                            onPickIdFrontGallery = { idFrontLauncher.pickFromGallery() },
                            onConfirmIdFrontUpload = {
                                val uri = pendingIdFrontPreviewUri ?: return@ProfileDocumentsContent
                                onUploadIdFront(uri) { pendingIdFrontPreviewUri = null }
                            },
                            onCancelIdFrontPreview = {
                                pendingIdFrontPreviewUri = null
                                onResetIdFrontUploadState()
                            },
                            onPickIdBackCamera = { idBackLauncher.captureFromCamera() },
                            onPickIdBackGallery = { idBackLauncher.pickFromGallery() },
                            onConfirmIdBackUpload = {
                                val uri = pendingIdBackPreviewUri ?: return@ProfileDocumentsContent
                                onUploadIdBack(uri) { pendingIdBackPreviewUri = null }
                            },
                            onCancelIdBackPreview = {
                                pendingIdBackPreviewUri = null
                                onResetIdBackUploadState()
                            },
                            onPickLicenseCamera = { licenseLauncher.captureFromCamera() },
                            onPickLicenseGallery = { licenseLauncher.pickFromGallery() },
                            onConfirmLicenseUpload = {
                                val uri = pendingLicensePreviewUri ?: return@ProfileDocumentsContent
                                onUploadLicensePhoto(uri) { pendingLicensePreviewUri = null }
                            },
                            onCancelLicensePreview = {
                                pendingLicensePreviewUri = null
                                onResetLicenseUploadState()
                            }
                        )
                    }

                    // 4. الشفتات (Extra shortcut ONLY -> opens the exact existing Shifts screen)
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "الشفتات",
                        subtitle = "عرض جدول الورديات ومواعيد العمل الحالية",
                        iconTint = HeroYellow,
                        trailingBadge = when (shiftStatus) {
                            is ShiftStatus.Active -> "داخل الشفت"
                            is ShiftStatus.UpcomingSoon -> "قريباً"
                            else -> "الجدول"
                        },
                        trailingBadgeColor = when (shiftStatus) {
                            is ShiftStatus.Active -> StatusOnlineGreen
                            is ShiftStatus.UpcomingSoon -> HeroYellow
                            else -> ExpressRed
                        },
                        isExpandable = false,
                        testTag = "profile_menu_shifts",
                        onClick = onNavigateToShifts
                    )

                    // 5. الإشعارات
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.Notifications,
                        title = "الإشعارات",
                        subtitle = "حالة تنبيهات الطلبات وإعدادات النظام",
                        iconTint = HeroYellow,
                        isExpandable = false,
                        testTag = "profile_menu_notifications",
                        onClick = { activeInfoDialog = ProfileInfoDialog.NOTIFICATIONS }
                    )

                    // 6. مظهر التطبيق (داكن / فاتح)
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.WbSunny,
                        title = "مظهر التطبيق",
                        subtitle = "التبديل بين الوضع الداكن والوضع الفاتح",
                        iconTint = HeroYellow,
                        trailingBadge = if (isDarkTheme) "داكن" else "فاتح",
                        trailingBadgeColor = HeroYellow,
                        isExpandable = false,
                        testTag = "profile_menu_appearance",
                        onClick = { activeInfoDialog = ProfileInfoDialog.APPEARANCE }
                    )

                    // 7. اللغة
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.Info,
                        title = "اللغة",
                        subtitle = "لغة واجهة التطبيق واتجاه العرض",
                        iconTint = HeroYellow,
                        trailingBadge = "العربية",
                        trailingBadgeColor = StatusOnlineGreen,
                        isExpandable = false,
                        testTag = "profile_menu_language",
                        onClick = { activeInfoDialog = ProfileInfoDialog.LANGUAGE }
                    )

                    // 8. مركز المساعدة
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.SupportAgent,
                        title = "مركز المساعدة",
                        subtitle = "إرشادات الكابتن والدعم الفني",
                        iconTint = HeroYellow,
                        isExpandable = false,
                        testTag = "profile_menu_help_center",
                        onClick = { activeInfoDialog = ProfileInfoDialog.HELP_CENTER }
                    )

                    // 9. عن التطبيق
                    ProfileSettingsMenuCard(
                        icon = Icons.Default.Shield,
                        title = "عن التطبيق",
                        subtitle = "البطل إكسبريس كابتن — معلومات الإصدار",
                        iconTint = HeroYellow,
                        trailingBadge = "v${BuildConfig.VERSION_NAME}",
                        trailingBadgeColor = cs.onSurfaceVariant,
                        isExpandable = false,
                        testTag = "profile_menu_about_app",
                        onClick = { activeInfoDialog = ProfileInfoDialog.ABOUT_APP }
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // 4. Red Logout Button at Bottom with Confirmation Dialog
                Button(
                    onClick = { showLogoutConfirmDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ExpressRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("bottom_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ExitToApp,
                        contentDescription = "تسجيل الخروج",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تسجيل الخروج",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Info & Settings Dialogs
        ProfileInfoDialogHost(
            activeDialog = activeInfoDialog,
            isDarkTheme = isDarkTheme,
            onToggleDarkTheme = onToggleDarkTheme,
            onDismiss = { activeInfoDialog = null }
        )

        // Logout Confirmation Dialog
        if (showLogoutConfirmDialog) {
            LogoutConfirmationDialog(
                onConfirmLogout = {
                    showLogoutConfirmDialog = false
                    onLogout()
                },
                onDismiss = { showLogoutConfirmDialog = false }
            )
        }
    }
}

@Composable
private fun ProfilePersonalInfoForm(
    fullName: String,
    phone: String,
    email: String,
    address: String,
    onFullNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onSave: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = HeroYellow,
        unfocusedBorderColor = cs.outline,
        focusedTextColor = cs.onSurface,
        unfocusedTextColor = cs.onSurface,
        disabledTextColor = cs.onSurfaceVariant,
        disabledBorderColor = cs.outline.copy(alpha = 0.5f),
        focusedLabelColor = HeroYellow,
        unfocusedLabelColor = cs.onSurfaceVariant,
        disabledLabelColor = cs.onSurfaceVariant
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = fullName,
            onValueChange = onFullNameChange,
            label = { Text("الاسم الكامل") },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = HeroYellow) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_fullname_input")
        )

        OutlinedTextField(
            value = phone,
            onValueChange = onPhoneChange,
            label = { Text("رقم الهاتف") },
            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = HeroYellow) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_phone_input")
        )

        OutlinedTextField(
            value = email,
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text("البريد الإلكتروني") },
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = HeroYellow) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_email_input")
        )

        OutlinedTextField(
            value = address,
            onValueChange = onAddressChange,
            label = { Text("العنوان") },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = HeroYellow) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_address_input")
        )

        Button(
            onClick = onSave,
            colors = ButtonDefaults.buttonColors(
                containerColor = ExpressRed,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_profile_info_button")
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("حفظ البيانات الشخصية", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProfileVehicleInfoForm(
    vehicleType: String,
    licensePlate: String,
    onVehicleTypeChange: (String) -> Unit,
    onLicensePlateChange: (String) -> Unit,
    onSave: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = HeroYellow,
        unfocusedBorderColor = cs.outline,
        focusedTextColor = cs.onSurface,
        unfocusedTextColor = cs.onSurface,
        focusedLabelColor = HeroYellow,
        unfocusedLabelColor = cs.onSurfaceVariant
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = vehicleType,
            onValueChange = onVehicleTypeChange,
            label = { Text("نوع المركبة") },
            leadingIcon = { Icon(Icons.Default.TwoWheeler, contentDescription = null, tint = HeroYellow) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_vehicle_input")
        )

        OutlinedTextField(
            value = licensePlate,
            onValueChange = onLicensePlateChange,
            label = { Text("رقم لوحة المركبة") },
            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, tint = HeroYellow) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_plate_input")
        )

        Button(
            onClick = onSave,
            colors = ButtonDefaults.buttonColors(
                containerColor = ExpressRed,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_vehicle_info_button")
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("حفظ بيانات المركبة", fontWeight = FontWeight.Bold)
        }
    }
}
