package com.example.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.OrderStatus
import com.example.ui.CaptainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.LocalStorageRepository
import com.example.ui.screens.AccountApprovalScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmailVerificationScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ShiftsScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SplashVideoPlaybackMode
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.AppThemePreferences
import com.example.ui.theme.ExpressRed

sealed class ScreenRoute(val route: String) {
    object Splash : ScreenRoute("splash")
    object Login : ScreenRoute("login")
    object SignUp : ScreenRoute("signup")
    object VerifyEmail : ScreenRoute("verify_email")
    object AccountApproval : ScreenRoute("account_approval")
    object Main : ScreenRoute("main")
}

data class BottomNavItem(
    val title: String,
    @DrawableRes val iconRes: Int,
    val index: Int,
    val testTag: String
)

val bottomNavItems = listOf(
    BottomNavItem("الرئيسية", R.drawable.ic_nav_home, 0, "bottom_nav_home"),
    BottomNavItem("سجل الطلبات", R.drawable.ic_nav_clipboard_list, 1, "bottom_nav_orders_history"),
    BottomNavItem("الشفتات", R.drawable.ic_nav_calendar_clock, 2, "bottom_nav_shifts"),
    BottomNavItem("المحفظة", R.drawable.ic_nav_wallet, 3, "bottom_nav_wallet"),
    BottomNavItem("حسابي", R.drawable.ic_nav_user_round, 4, "bottom_nav_profile")
)

@Composable
fun CaptainBottomNavigationBar(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    NavigationBar(
        modifier = modifier.testTag("captain_bottom_navigation_bar"),
        containerColor = cs.surface,
        contentColor = cs.onSurface
    ) {
        bottomNavItems.forEach { item ->
            val isSelected = selectedTabIndex == item.index
            val activeTint = if (isSelected) ExpressRed else cs.onSurfaceVariant
            NavigationBarItem(
                modifier = Modifier.testTag(item.testTag),
                selected = isSelected,
                onClick = { onTabSelected(item.index) },
                icon = {
                    Icon(
                        painter = painterResource(id = item.iconRes),
                        contentDescription = item.title,
                        tint = activeTint,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        text = item.title,
                        color = activeTint,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ExpressRed,
                    selectedTextColor = ExpressRed,
                    unselectedIconColor = cs.onSurfaceVariant,
                    unselectedTextColor = cs.onSurfaceVariant,
                    indicatorColor = ExpressRed.copy(alpha = 0.14f)
                )
            )
        }
    }
}

@Composable
fun AppNavigation(
    viewModel: CaptainViewModel,
    splashPlaybackMode: SplashVideoPlaybackMode = SplashVideoPlaybackMode.ExoPlayerDefault
) {
    val context = LocalContext.current
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val pendingNavigateTab by viewModel.pendingNavigateTab.collectAsStateWithLifecycle()
    val pendingOpenInbox by viewModel.pendingOpenInbox.collectAsStateWithLifecycle()
    var selectedBottomTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(pendingNavigateTab) {
        pendingNavigateTab?.let { targetTab ->
            selectedBottomTab = targetTab
            viewModel.consumePendingNavigateTab()
        }
    }

    LaunchedEffect(pendingOpenInbox) {
        if (pendingOpenInbox) {
            selectedBottomTab = 4
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            viewModel.onLocationPermissionGranted()
        } else {
            viewModel.onLocationPermissionDenied()
            val activity = context as? Activity
            if (activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
            ) {
                runCatching {
                    val settingsIntent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    activity.startActivity(settingsIntent)
                }
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(currentRoute) {
        if (currentRoute == ScreenRoute.Main.route) {
            viewModel.refreshInbox(forceServer = false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    val requestLocationPermissionsAction: () -> Unit = remember(locationPermissionLauncher, context) {
        {
            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.POST_NOTIFICATIONS
                )
            } else {
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            }
            runCatching {
                locationPermissionLauncher.launch(perms)
            }.onFailure {
                Toast.makeText(
                    context,
                    "تعذر فتح نافذة إذن الموقع. يرجى تفعيل الإذن من إعدادات التطبيق.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        // Start network-backed Auth + admin approval validation immediately, in parallel
        // with the branded intro animation.
        viewModel.prepareStartupSessionCheck()
        viewModel.eventFlow.collect { event ->
            when (event) {
                is UiEvent.ShowToast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                UiEvent.OrderAccepted -> {
                    selectedBottomTab = 0
                }
                UiEvent.OrderCompleted -> {
                    selectedBottomTab = 0
                }
                UiEvent.RequestLocationPermission -> {
                    requestLocationPermissionsAction()
                }
                UiEvent.RequestGpsEnable -> {
                    runCatching {
                        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                            if (context !is android.app.Activity) {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        }
                        context.startActivity(intent)
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "يرجى تفعيل خدمة الموقع (GPS) يدوياً من إعدادات الهاتف.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalStorageRepository provides viewModel.repository.storageRepository) {
        when (currentRoute) {
            ScreenRoute.Splash.route -> {
                val captain by viewModel.captainState.collectAsStateWithLifecycle()
                SplashScreen(
                    isLoggedIn = captain?.isLoggedIn == true,
                    playbackMode = splashPlaybackMode,
                    // Keep the branded intro, but never let video decoding delay app entry for long.
                    safetyTimeoutMs = 1_200L,
                    onNavigateNext = {
                        viewModel.onIntroSplashFinished()
                    }
                )
            }
            ScreenRoute.Login.route -> {
                val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
                LoginScreen(
                    isLoading = isLoading,
                    onLoginClick = { phoneOrEmail, pass, onNeedsEmailVerification, onError ->
                        viewModel.login(
                            phoneOrEmail = phoneOrEmail,
                            pass = pass,
                            onSuccess = { viewModel.navigateTo(ScreenRoute.Main.route) },
                            onNeedsEmailVerification = { email ->
                                viewModel.setUnverifiedEmail(email)
                                onNeedsEmailVerification(email)
                            },
                            onAwaitingApproval = {
                                viewModel.navigateTo(ScreenRoute.AccountApproval.route)
                            },
                            onError = onError
                        )
                    },
                    onNavigateSignUp = { viewModel.navigateTo(ScreenRoute.SignUp.route) },
                    onNavigateVerifyEmail = { email ->
                        viewModel.setUnverifiedEmail(email)
                        viewModel.navigateTo(ScreenRoute.VerifyEmail.route)
                    },
                    onForgotPasswordClick = { phoneOrEmail, onSuccess, onError ->
                        viewModel.sendPasswordReset(phoneOrEmail, onSuccess, onError)
                    }
                )
            }
            ScreenRoute.SignUp.route -> {
                val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
                BackHandler {
                    viewModel.navigateTo(ScreenRoute.Login.route)
                }
                SignUpScreen(
                    isLoading = isLoading,
                    onSignUpClick = { fullName, phone, email, pass, confirmPass, address, avatarUri, avatarIndex, vehicleType, nationalIdUri, idBackUri, licenseUri, onError ->
                        viewModel.signUp(
                            fullName = fullName,
                            phone = phone,
                            email = email,
                            pass = pass,
                            confirmPass = confirmPass,
                            address = address,
                            avatarUri = avatarUri,
                            avatarPresetIndex = avatarIndex,
                            vehicleType = vehicleType,
                            nationalIdUri = nationalIdUri,
                            idBackUri = idBackUri,
                            licenseUri = licenseUri,
                            onEmailSent = { sentEmail ->
                                viewModel.setUnverifiedEmail(sentEmail)
                                viewModel.navigateTo(ScreenRoute.VerifyEmail.route)
                            },
                            onError = onError
                        )
                    },
                    onNavigateLogin = { viewModel.navigateTo(ScreenRoute.Login.route) }
                )
            }
            ScreenRoute.VerifyEmail.route -> {
                val captain by viewModel.captainState.collectAsStateWithLifecycle()
                val unverifiedEmail by viewModel.unverifiedEmail.collectAsStateWithLifecycle()
                BackHandler {
                    viewModel.navigateTo(ScreenRoute.Login.route)
                }
                EmailVerificationScreen(
                    email = unverifiedEmail.ifBlank { captain?.email ?: "" },
                    onCheckVerification = { onVerified, onNotVerified ->
                        viewModel.checkEmailVerification(
                            onVerified = onVerified,
                            onNotVerified = onNotVerified,
                            onAwaitingApproval = {
                                viewModel.navigateTo(ScreenRoute.AccountApproval.route)
                            }
                        )
                    },
                    onResendEmail = { onResult ->
                        viewModel.resendVerificationEmail(onResult)
                    },
                    onNavigateLogin = {
                        viewModel.navigateTo(ScreenRoute.Login.route)
                    },
                    onVerifiedSuccess = {
                        viewModel.navigateTo(ScreenRoute.Main.route)
                    }
                )
            }
            ScreenRoute.AccountApproval.route -> {
                val accountApproval by viewModel.accountApprovalState.collectAsStateWithLifecycle()
                val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
                val approvalFeedback by viewModel.approvalFeedback.collectAsStateWithLifecycle()
                BackHandler {
                    viewModel.logout {
                        selectedBottomTab = 0
                        viewModel.navigateTo(ScreenRoute.Login.route)
                    }
                }
                AccountApprovalScreen(
                    approval = accountApproval,
                    isRefreshing = isLoading,
                    statusFeedback = approvalFeedback,
                    onRefreshStatus = {
                        viewModel.refreshAccountApprovalStatus()
                    },
                    onLogout = {
                        viewModel.logout {
                            selectedBottomTab = 0
                            viewModel.navigateTo(ScreenRoute.Login.route)
                        }
                    }
                )
            }
            ScreenRoute.Main.route -> {
                BackHandler(enabled = selectedBottomTab != 0) {
                    selectedBottomTab = 0
                }
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
                    bottomBar = {
                        CaptainBottomNavigationBar(
                            selectedTabIndex = selectedBottomTab,
                            onTabSelected = { targetIndex ->
                                if (targetIndex == 1 && selectedBottomTab != 1) {
                                    viewModel.openOrdersHistoryToday()
                                }
                                selectedBottomTab = targetIndex
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                            .imePadding()
                    ) {
                        when (selectedBottomTab) {
                            0 -> DashboardTabRoute(
                                viewModel = viewModel,
                                onRequestLocationPermission = requestLocationPermissionsAction,
                                onNavigateToShifts = { selectedBottomTab = 2 }
                            )
                            1 -> OrdersTabRoute(viewModel = viewModel)
                            2 -> ShiftsTabRoute(viewModel = viewModel)
                            3 -> WalletTabRoute(
                                viewModel = viewModel,
                                onOpenDayInOrders = { dayKey ->
                                    viewModel.selectHistoryDay(dayKey)
                                    selectedBottomTab = 1
                                }
                            )
                            4 -> ProfileTabRoute(
                                viewModel = viewModel,
                                openInboxSignal = pendingOpenInbox,
                                onConsumeOpenInboxSignal = { viewModel.consumePendingOpenInbox() },
                                onNavigateToShifts = { selectedBottomTab = 2 },
                                onLoggedOut = {
                                    selectedBottomTab = 0
                                    viewModel.navigateTo(ScreenRoute.Login.route)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTabRoute(
    viewModel: CaptainViewModel,
    onRequestLocationPermission: () -> Unit,
    onNavigateToShifts: () -> Unit
) {
    val captain by viewModel.captainState.collectAsStateWithLifecycle()
    val activeOrder by viewModel.activeOrder.collectAsStateWithLifecycle()
    val availableOrders by viewModel.availableOrders.collectAsStateWithLifecycle()
    val pendingOrder by viewModel.pendingIncomingOrder.collectAsStateWithLifecycle()
    val currentDayCompletedCount by viewModel.currentDayCompletedCount.collectAsStateWithLifecycle()
    val currentDayWalletBalance by viewModel.currentDayWalletBalance.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isUpdatingOnlineStatus by viewModel.isUpdatingOnlineStatusState.collectAsStateWithLifecycle()
    val gpsStatus by viewModel.gpsStatus.collectAsStateWithLifecycle()
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val receiptUploadState by viewModel.receiptUploadState.collectAsStateWithLifecycle()
    val orderActionError by viewModel.orderActionError.collectAsStateWithLifecycle()
    val shiftStatus by viewModel.shiftStatus.collectAsStateWithLifecycle()
    val shifts by viewModel.shifts.collectAsStateWithLifecycle()
    val currentCairoTime by viewModel.currentCairoTime.collectAsStateWithLifecycle()
    val currentCairoDate by viewModel.currentCairoDate.collectAsStateWithLifecycle()
    val dailyWorkHours by viewModel.dailyWorkHours.collectAsStateWithLifecycle()
    val weeklyWorkHours by viewModel.weeklyWorkHours.collectAsStateWithLifecycle()
    val isShiftNetworkConnected by viewModel.isShiftNetworkConnected.collectAsStateWithLifecycle()

    DashboardScreen(
        captain = captain,
        activeOrder = activeOrder,
        availableOrders = availableOrders,
        pendingIncomingOrder = pendingOrder,
        completedCount = currentDayCompletedCount,
        totalEarnings = currentDayWalletBalance,
        isLoading = isLoading,
        isUpdatingOnlineStatus = isUpdatingOnlineStatus,
        gpsStatus = gpsStatus,
        currentLocation = currentLocation,
        onRequestLocationPermission = onRequestLocationPermission,
        onToggleOnline = { viewModel.toggleOnlineStatus() },
        onAcceptOrder = { viewModel.acceptIncomingOrder(it) },
        onTimeoutOrder = { viewModel.expireIncomingOrder(it) },
        onMarkArrivedAtMerchant = { viewModel.markArrivedAtStore(it) },
        onConfirmPickup = { viewModel.confirmPickup(it) },
        onSaveOrderCustomerData = { orderId, name, phone, notes, uri, onSuccess, onError ->
            viewModel.saveOrderCustomerData(orderId, name, phone, notes, uri, onSuccess, onError)
        },
        receiptUploadState = receiptUploadState,
        onResetReceiptUploadState = { viewModel.resetReceiptUploadState() },
        orderActionError = orderActionError,
        onDismissOrderActionError = { viewModel.dismissOrderActionError() },
        onAdvanceOrderStatus = { viewModel.advanceActiveOrderStatus(it) },
        onSimulateMerchantConfirm = null,
        onRefreshOrders = { viewModel.refreshOrders() },
        onRefreshMerchantLocation = { viewModel.refreshMerchantLocationForOrder(it) },
        shiftStatus = shiftStatus,
        shifts = shifts,
        currentCairoTime = currentCairoTime,
        currentCairoDate = currentCairoDate,
        dailyWorkHours = dailyWorkHours,
        weeklyWorkHours = weeklyWorkHours,
        isShiftNetworkConnected = isShiftNetworkConnected,
        onRefreshShifts = { viewModel.refreshShifts() },
        onNavigateToShifts = onNavigateToShifts
    )
}

@Composable
private fun OrdersTabRoute(viewModel: CaptainViewModel) {
    val captain by viewModel.captainState.collectAsStateWithLifecycle()
    val archivedOrdersForSelectedDate by viewModel.archivedOrdersForSelectedDate.collectAsStateWithLifecycle()
    val selectedHistoryDateKey by viewModel.selectedHistoryDateKey.collectAsStateWithLifecycle()
    val todayCalendarDateKey by viewModel.todayCalendarDateKey.collectAsStateWithLifecycle()
    val selectedHistoryTab by viewModel.selectedHistoryTab.collectAsStateWithLifecycle()
    val isSyncingOrdersHistory by viewModel.isSyncingOrdersHistory.collectAsStateWithLifecycle()
    val historySyncError by viewModel.historySyncError.collectAsStateWithLifecycle()

    OrdersScreen(
        orders = archivedOrdersForSelectedDate,
        captainUid = captain?.uid.orEmpty(),
        captainPhone = captain?.phoneNumber.orEmpty(),
        selectedDateKey = selectedHistoryDateKey,
        todayDateKey = todayCalendarDateKey,
        selectedTab = selectedHistoryTab,
        isSyncing = isSyncingOrdersHistory,
        syncError = historySyncError,
        onSelectDateKey = { viewModel.selectHistoryDate(it) },
        onReturnToToday = { viewModel.resetHistoryDateToToday() },
        onSelectTab = { viewModel.selectHistoryTab(it) },
        onSyncHistory = { viewModel.syncOrdersHistory(silentSuccess = false, forceRefresh = true) }
    )
}

@Composable
private fun ShiftsTabRoute(viewModel: CaptainViewModel) {
    val shifts by viewModel.shifts.collectAsStateWithLifecycle()
    val shiftStatus by viewModel.shiftStatus.collectAsStateWithLifecycle()
    val currentCairoTime by viewModel.currentCairoTime.collectAsStateWithLifecycle()
    val currentCairoDate by viewModel.currentCairoDate.collectAsStateWithLifecycle()
    val dailyWorkHours by viewModel.dailyWorkHours.collectAsStateWithLifecycle()
    val weeklyWorkHours by viewModel.weeklyWorkHours.collectAsStateWithLifecycle()
    val isShiftNetworkConnected by viewModel.isShiftNetworkConnected.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    ShiftsScreen(
        shifts = shifts,
        shiftStatus = shiftStatus,
        currentCairoTime = currentCairoTime,
        currentCairoDate = currentCairoDate,
        dailyWorkHours = dailyWorkHours,
        weeklyWorkHours = weeklyWorkHours,
        isShiftNetworkConnected = isShiftNetworkConnected,
        isLoading = isLoading,
        onRefreshShifts = { viewModel.refreshShifts() }
    )
}

@Composable
private fun WalletTabRoute(
    viewModel: CaptainViewModel,
    onOpenDayInOrders: (String) -> Unit
) {
    val walletSummary by viewModel.walletSummary.collectAsStateWithLifecycle()
    val isRefreshingWallet by viewModel.isRefreshingWallet.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshWalletHistory(forceRefresh = false)
    }

    WalletScreen(
        summary = walletSummary,
        isRefreshing = isRefreshingWallet,
        onRefresh = { viewModel.refreshWalletHistory(forceRefresh = true) },
        onOpenDayInOrders = onOpenDayInOrders
    )
}

@Composable
private fun ProfileTabRoute(
    viewModel: CaptainViewModel,
    openInboxSignal: Boolean = false,
    onConsumeOpenInboxSignal: () -> Unit = {},
    onNavigateToShifts: () -> Unit,
    onLoggedOut: () -> Unit
) {
    val context = LocalContext.current
    val captain by viewModel.captainState.collectAsStateWithLifecycle()
    val shiftStatus by viewModel.shiftStatus.collectAsStateWithLifecycle()
    val accountApproval by viewModel.accountApprovalState.collectAsStateWithLifecycle()
    val completedCount by viewModel.completedCount.collectAsStateWithLifecycle()
    val totalEarnings by viewModel.totalEarnings.collectAsStateWithLifecycle()
    val captainHistoryOrders by viewModel.captainHistoryOrders.collectAsStateWithLifecycle()
    val inboxMessages by viewModel.inboxMessages.collectAsStateWithLifecycle()
    val unreadInboxCount by viewModel.unreadInboxCount.collectAsStateWithLifecycle()
    val isSyncingInbox by viewModel.isSyncingInbox.collectAsStateWithLifecycle()
    val inboxError by viewModel.inboxError.collectAsStateWithLifecycle()
    val isDarkTheme by AppThemePreferences.isDarkTheme.collectAsStateWithLifecycle()
    val profileUploadState by viewModel.profileUploadState.collectAsStateWithLifecycle()
    val idFrontUploadState by viewModel.idFrontUploadState.collectAsStateWithLifecycle()
    val idBackUploadState by viewModel.idBackUploadState.collectAsStateWithLifecycle()
    val licenseUploadState by viewModel.licenseUploadState.collectAsStateWithLifecycle()
    var showInboxScreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openInboxSignal) {
        if (openInboxSignal) {
            showInboxScreen = true
            onConsumeOpenInboxSignal()
        }
    }

    LaunchedEffect(showInboxScreen) {
        viewModel.refreshInbox(forceServer = showInboxScreen)
    }

    val completionRatePercent = remember(captainHistoryOrders) {
        val delivered = captainHistoryOrders.count { it.status == OrderStatus.DELIVERED }
        val cancelled = captainHistoryOrders.count { it.status == OrderStatus.CANCELLED }
        val finished = delivered + cancelled
        if (finished > 0) ((delivered * 100.0) / finished).toInt().coerceIn(0, 100) else null
    }

    if (showInboxScreen) {
        InboxScreen(
            messages = inboxMessages,
            unreadCount = unreadInboxCount,
            onMarkAsRead = { messageId -> viewModel.markInboxMessageAsRead(messageId) },
            onNavigateBack = { showInboxScreen = false },
            currentCaptainUid = captain?.uid.orEmpty(),
            isSyncing = isSyncingInbox,
            onRefresh = { viewModel.refreshInbox(forceServer = true) },
            errorMessage = inboxError,
            onRetryError = { viewModel.retryLastFailedInboxAction() }
        )
    } else {
        ProfileScreen(
            captain = captain,
            profileUploadState = profileUploadState,
            idFrontUploadState = idFrontUploadState,
            idBackUploadState = idBackUploadState,
            licenseUploadState = licenseUploadState,
            onUploadProfilePhoto = { uri, onDone ->
                viewModel.uploadCaptainProfilePhoto(uri, onDone)
            },
            onUploadIdFront = { uri, onDone ->
                viewModel.uploadCaptainIdFront(uri, onDone)
            },
            onUploadIdBack = { uri, onDone ->
                viewModel.uploadCaptainIdBack(uri, onDone)
            },
            onUploadLicensePhoto = { uri, onDone ->
                viewModel.uploadCaptainLicensePhoto(uri, onDone)
            },
            onResetProfileUploadState = { viewModel.resetProfileUploadState() },
            onResetIdFrontUploadState = { viewModel.resetIdFrontUploadState() },
            onResetIdBackUploadState = { viewModel.resetIdBackUploadState() },
            onResetLicenseUploadState = { viewModel.resetLicenseUploadState() },
            onSaveProfile = { name, phone, email, vehicle, plate, avatarUri ->
                viewModel.updateProfileInfo(name, phone, email, vehicle, plate, avatarUri)
            },
            onSaveProfileDetails = { name, phone, email, address, vehicle, plate, avatarUri ->
                viewModel.updateProfileInfo(name, phone, email, vehicle, plate, avatarUri, address)
            },
            onLogout = {
                showInboxScreen = false
                viewModel.logout(onLoggedOut)
            },
            shiftStatus = shiftStatus,
            accountApproval = accountApproval,
            completedCount = completedCount,
            completionRatePercent = completionRatePercent,
            walletBalance = totalEarnings,
            isDarkTheme = isDarkTheme,
            onToggleDarkTheme = { dark ->
                AppThemePreferences.setDarkTheme(context, dark)
            },
            onNavigateToShifts = onNavigateToShifts,
            unreadInboxCount = unreadInboxCount,
            onOpenInbox = { showInboxScreen = true },
            initialExpandedSections = emptySet()
        )
    }
}
