package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.CaptainAccountStatus
import com.example.data.CaptainApprovalSnapshot
import com.example.data.CaptainEntity
import com.example.data.ShiftStatus
import com.example.data.WalletSummaryUiState
import com.example.ui.navigation.CaptainBottomNavigationBar
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ShiftsScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.AppThemePreferences
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.ElBatalTheme
import com.example.ui.theme.ExpressRed
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeUnificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppThemePreferences.setDarkTheme(context, true)
    }

    @After
    fun tearDown() {
        AppThemePreferences.setDarkTheme(context, true)
    }

    private fun sampleCaptain(): CaptainEntity = CaptainEntity(
        uid = "cap_theme_1",
        fullName = "كابتن سامي أحمد",
        phoneNumber = "01012345678",
        email = "sami@elbatal.com",
        address = "القاهرة",
        vehicleType = "موتوسيكل",
        rating = 4.9f,
        totalOrdersCount = 24,
        walletBalance = 640.0,
        status = "active"
    )

    @Test
    fun togglingThemeFromProfileUpdatesColorSchemeAcrossAllFiveMainScreens() {
        var selectedTab by mutableIntStateOf(4) // Start on Profile tab
        val capturedSchemesByTab = mutableMapOf<Int, ColorScheme>()

        composeTestRule.setContent {
            val isDark by AppThemePreferences.isDarkTheme.collectAsState()
            ElBatalTheme(darkTheme = isDark) {
                val cs = MaterialTheme.colorScheme
                Scaffold(
                    containerColor = cs.background,
                    bottomBar = {
                        CaptainBottomNavigationBar(
                            selectedTabIndex = selectedTab,
                            onTabSelected = { selectedTab = it }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        capturedSchemesByTab[selectedTab] = MaterialTheme.colorScheme
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                captain = sampleCaptain(),
                                activeOrder = null,
                                availableOrders = emptyList(),
                                pendingIncomingOrder = null,
                                completedCount = 24,
                                totalEarnings = 640.0,
                                onToggleOnline = {},
                                onAcceptOrder = {}
                            )
                            1 -> OrdersScreen(
                                orders = emptyList(),
                                captainUid = "cap_theme_1"
                            )
                            2 -> ShiftsScreen(
                                shifts = emptyList(),
                                shiftStatus = ShiftStatus.NoSchedule(),
                                currentCairoTime = "02:00 م",
                                currentCairoDate = "الخميس",
                                dailyWorkHours = 0.0,
                                weeklyWorkHours = 0.0,
                                isShiftNetworkConnected = true
                            )
                            3 -> WalletScreen(
                                summary = WalletSummaryUiState()
                            )
                            else -> ProfileScreen(
                                captain = sampleCaptain(),
                                accountApproval = CaptainApprovalSnapshot(
                                    status = CaptainAccountStatus.APPROVED,
                                    isApproved = true
                                ),
                                isDarkTheme = isDark,
                                onToggleDarkTheme = { dark ->
                                    AppThemePreferences.setDarkTheme(context, dark)
                                },
                                initialExpandedSections = emptySet(),
                                onLogout = {}
                            )
                        }
                    }
                }
            }
        }

        // Verify initial Dark Mode on Profile
        assertTrue(AppThemePreferences.isDarkTheme.value)
        assertEquals(DarkBackground, capturedSchemesByTab[4]?.background)
        assertEquals(DarkSurface, capturedSchemesByTab[4]?.surface)
        assertEquals(ExpressRed, capturedSchemesByTab[4]?.primary)

        // Toggle to Light Mode from ProfileScreen Appearance dialog
        composeTestRule.onNodeWithTag("profile_menu_appearance").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_dialog_appearance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_theme_switch").performClick()
        composeTestRule.onNodeWithText("تم").performClick()
        composeTestRule.waitForIdle()

        assertFalse("Theme state should switch to Light Mode", AppThemePreferences.isDarkTheme.value)

        // Visit every main tab via bottom navigation and verify Light Mode applies uniformly
        val expectedLightBg = Color(0xFFF6F6F9)
        val tabTags = listOf(
            0 to "bottom_nav_home",
            1 to "bottom_nav_orders_history",
            2 to "bottom_nav_shifts",
            3 to "bottom_nav_wallet",
            4 to "bottom_nav_profile"
        )
        tabTags.forEach { (tabIndex, tag) ->
            composeTestRule.onNodeWithTag(tag).performClick()
            composeTestRule.waitForIdle()
            val scheme = capturedSchemesByTab[tabIndex]
            assertEquals("Tab $tabIndex background should be Light Mode", expectedLightBg, scheme?.background)
            assertEquals("Tab $tabIndex surface should be Light Mode", Color.White, scheme?.surface)
            assertEquals("Tab $tabIndex primary should preserve ExpressRed", ExpressRed, scheme?.primary)
        }

        // Toggle back to Dark Mode from Profile and verify Dashboard returns to Dark Mode
        composeTestRule.onNodeWithTag("profile_menu_appearance").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_theme_switch").performClick()
        composeTestRule.onNodeWithText("تم").performClick()
        composeTestRule.waitForIdle()

        assertTrue("Theme state should return to Dark Mode", AppThemePreferences.isDarkTheme.value)
        composeTestRule.onNodeWithTag("bottom_nav_home").performClick()
        composeTestRule.waitForIdle()
        assertEquals(DarkBackground, capturedSchemesByTab[0]?.background)
        assertEquals(DarkSurface, capturedSchemesByTab[0]?.surface)
    }

    @Test
    fun themeSelectionPersistsAcrossSimulatedAppRestart() {
        AppThemePreferences.setDarkTheme(context, false)
        assertFalse(AppThemePreferences.isDarkTheme.value)

        // Simulate app relaunch reading from SharedPreferences
        AppThemePreferences.init(context)
        assertFalse(
            "Light Mode preference must persist after app restart",
            AppThemePreferences.isDarkTheme.value
        )

        AppThemePreferences.setDarkTheme(context, true)
        AppThemePreferences.init(context)
        assertTrue(
            "Dark Mode preference must persist after app restart",
            AppThemePreferences.isDarkTheme.value
        )
    }
}
