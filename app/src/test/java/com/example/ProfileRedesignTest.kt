package com.example

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.data.CaptainAccountStatus
import com.example.data.CaptainApprovalSnapshot
import com.example.data.CaptainEntity
import com.example.data.ShiftEntity
import com.example.data.ShiftStatus
import com.example.ui.navigation.CaptainBottomNavigationBar
import com.example.ui.navigation.bottomNavItems
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.ElBatalTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfileRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleApprovedCaptain(): CaptainEntity = CaptainEntity(
        uid = "cap_profile_1",
        fullName = "أحمد محمود السيد",
        phoneNumber = "01012345678",
        email = "ahmed.captain@elbatal.com",
        address = "القاهرة - مدينة نصر",
        vehicleType = "موتوسيكل هوجن 150",
        licensePlate = "س ط م 4 8 2",
        rating = 4.9f,
        totalOrdersCount = 142,
        walletBalance = 1850.5,
        status = "active"
    )

    @Test
    fun headerDisplaysRealCaptainMetricsVerifiedBadgeAndStatusCards() {
        val activeShift = ShiftStatus.Active(
            shift = ShiftEntity(
                id = "shift_sat",
                captainUid = "cap_profile_1",
                dayOfWeek = 7,
                dayNameArabic = "السبت",
                startTime = "10:00",
                endTime = "18:00"
            ),
            remainingMillis = 3_600_000L,
            remainingFormatted = "01:00:00",
            startFormatted = "10:00 ص",
            endFormatted = "06:00 م"
        )
        val approval = CaptainApprovalSnapshot(
            status = CaptainAccountStatus.APPROVED,
            isApproved = true
        )

        composeTestRule.setContent {
            ElBatalTheme {
                ProfileScreen(
                    captain = sampleApprovedCaptain(),
                    shiftStatus = activeShift,
                    accountApproval = approval,
                    completedCount = 142,
                    completionRatePercent = 96,
                    walletBalance = 1850.5,
                    initialExpandedSections = emptySet(),
                    onLogout = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_captain_name")
            .assertIsDisplayed()
            .assertTextContains("أحمد محمود السيد")
        composeTestRule.onNodeWithTag("profile_verified_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_stat_rating").assertTextContains("4.9")
        composeTestRule.onNodeWithTag("profile_stat_completed_orders").assertTextContains("142")
        composeTestRule.onNodeWithTag("profile_stat_completion_rate").assertTextContains("96%")
        composeTestRule.onNodeWithTag("profile_stat_wallet_balance").assertTextContains("1,850.5", substring = true)

        composeTestRule.onNodeWithTag("profile_account_status_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("مفعّل ومعتمد").assertIsDisplayed()

        composeTestRule.onNodeWithTag("profile_current_shift_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("10:00 ص - 06:00 م").assertIsDisplayed()
    }

    @Test
    fun completionRateShowsDashWhenUnavailableAndOutsideShiftDisplaysCorrectly() {
        val outsideShift = ShiftStatus.OutsideShift(
            nextShift = ShiftEntity(
                id = "shift_sun",
                captainUid = "cap_profile_1",
                dayOfWeek = 1,
                dayNameArabic = "الأحد",
                startTime = "12:00",
                endTime = "20:00"
            ),
            nextShiftDescription = "الأحد 12:00 م",
            isDayOffToday = false
        )

        composeTestRule.setContent {
            ElBatalTheme {
                ProfileScreen(
                    captain = sampleApprovedCaptain().copy(status = "pending"),
                    shiftStatus = outsideShift,
                    accountApproval = CaptainApprovalSnapshot(
                        status = CaptainAccountStatus.PENDING,
                        isApproved = false
                    ),
                    completedCount = 0,
                    completionRatePercent = null,
                    walletBalance = 0.0,
                    initialExpandedSections = emptySet(),
                    onLogout = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_verified_badge").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_stat_completion_rate").assertTextContains("--")
        composeTestRule.onNodeWithTag("profile_account_status_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("قيد المراجعة").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_current_shift_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("خارج الشفت").assertIsDisplayed()
    }

    @Test
    fun allNineSettingsMenuCardsWorkAndThemeToggleUpdatesState() {
        var savedName = ""
        var savedVehicle = ""
        var isDark by mutableStateOf(true)

        composeTestRule.setContent {
            ElBatalTheme(darkTheme = isDark) {
                ProfileScreen(
                    captain = sampleApprovedCaptain(),
                    isDarkTheme = isDark,
                    onToggleDarkTheme = { isDark = it },
                    onSaveProfileDetails = { name, _, _, _, vehicle, _, _ ->
                        savedName = name
                        savedVehicle = vehicle
                    },
                    initialExpandedSections = emptySet(),
                    onLogout = {}
                )
            }
        }

        // 1. Personal Info expandable card + save
        composeTestRule.onNodeWithTag("profile_menu_personal_info").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_fullname_input")
            .performScrollTo()
            .performTextReplacement("كريم حسن علي")
        composeTestRule.onNodeWithTag("save_profile_info_button").performScrollTo().performClick()
        assertEquals("كريم حسن علي", savedName)

        // 2. Vehicle Info expandable card + save
        composeTestRule.onNodeWithTag("profile_menu_vehicle_info").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_vehicle_input")
            .performScrollTo()
            .performTextReplacement("دراجة دايون 4")
        composeTestRule.onNodeWithTag("save_vehicle_info_button").performScrollTo().performClick()
        assertEquals("دراجة دايون 4", savedVehicle)

        // 3. Documents expandable card
        composeTestRule.onNodeWithTag("profile_menu_documents").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("national_id_section_card").performScrollTo().assertIsDisplayed()
        // Collapse documents back to keep scrolling compact
        composeTestRule.onNodeWithTag("profile_menu_documents").performScrollTo().performClick()

        // 5. Notifications dialog
        composeTestRule.onNodeWithTag("profile_menu_notifications").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_dialog_notifications").assertIsDisplayed()
        composeTestRule.onNodeWithText("إغلاق").performClick()

        // 6. Appearance dialog + Dark/Light switch
        composeTestRule.onNodeWithTag("profile_menu_appearance").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_dialog_appearance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_theme_switch").performClick()
        assertFalse("Toggling theme switch should switch to light mode", isDark)
        composeTestRule.onNodeWithText("تم").performClick()

        // 7. Language dialog
        composeTestRule.onNodeWithTag("profile_menu_language").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_dialog_language").assertIsDisplayed()
        composeTestRule.onNodeWithText("حسناً").performClick()

        // 8. Help Center dialog
        composeTestRule.onNodeWithTag("profile_menu_help_center").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_dialog_help_center").assertIsDisplayed()
        composeTestRule.onNodeWithText("فهمت").performClick()

        // 9. About App dialog
        composeTestRule.onNodeWithTag("profile_menu_about_app").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_dialog_about_app").assertIsDisplayed()
        composeTestRule.onNodeWithText("إغلاق").performClick()
    }

    @Test
    fun shiftsShortcutAndShiftStatusCardOpenExistingShiftsAndBottomBarRemainsUnchanged() {
        var navigateToShiftsCalls = 0
        var selectedBottomTab by mutableIntStateOf(4)

        composeTestRule.setContent {
            ElBatalTheme {
                androidx.compose.material3.Scaffold(
                    bottomBar = {
                        CaptainBottomNavigationBar(
                            selectedTabIndex = selectedBottomTab,
                            onTabSelected = { selectedBottomTab = it }
                        )
                    }
                ) { innerPadding ->
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        ProfileScreen(
                            captain = sampleApprovedCaptain(),
                            initialExpandedSections = emptySet(),
                            onNavigateToShifts = {
                                navigateToShiftsCalls++
                                selectedBottomTab = 2
                            },
                            onLogout = {}
                        )
                    }
                }
            }
        }

        // Verify all 5 bottom navigation items remain in exact order
        assertEquals(5, bottomNavItems.size)
        assertEquals(
            listOf("الرئيسية", "سجل الطلبات", "الشفتات", "المحفظة", "حسابي"),
            bottomNavItems.map { it.title }
        )
        composeTestRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_nav_orders_history").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_nav_shifts").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_nav_wallet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_nav_profile").assertIsDisplayed()

        // 1. Clicking Current Shift status card navigates to Shifts tab (index 2)
        composeTestRule.onNodeWithTag("profile_current_shift_card").performScrollTo().performClick()
        assertEquals(1, navigateToShiftsCalls)
        assertEquals(2, selectedBottomTab)

        // Switch back to Profile tab via bottom bar
        composeTestRule.onNodeWithTag("bottom_nav_profile").performClick()
        assertEquals(4, selectedBottomTab)

        // 2. Clicking "الشفتات" menu card shortcut opens the exact same Shifts tab (index 2)
        composeTestRule.onNodeWithTag("profile_menu_shifts").performScrollTo().performClick()
        assertEquals(2, navigateToShiftsCalls)
        assertEquals(2, selectedBottomTab)

        // 3. Clicking the Shifts icon directly in the bottom bar still works
        selectedBottomTab = 0
        composeTestRule.onNodeWithTag("bottom_nav_shifts").performClick()
        assertEquals(2, selectedBottomTab)
    }

    @Test
    fun logoutButtonShowsConfirmationDialogBeforeLoggingOut() {
        var logoutInvoked = false

        composeTestRule.setContent {
            ElBatalTheme {
                ProfileScreen(
                    captain = sampleApprovedCaptain(),
                    initialExpandedSections = emptySet(),
                    onLogout = { logoutInvoked = true }
                )
            }
        }

        // Click red logout button -> opens confirmation dialog
        composeTestRule.onNodeWithTag("bottom_logout_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("logout_confirm_dialog").assertIsDisplayed()

        // Cancel must NOT trigger logout
        composeTestRule.onNodeWithTag("cancel_logout_dialog_button").performClick()
        assertFalse(logoutInvoked)

        // Click red logout button again -> confirm triggers logout
        composeTestRule.onNodeWithTag("bottom_logout_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("confirm_logout_dialog_button").performClick()
        assertTrue(logoutInvoked)
    }
}
