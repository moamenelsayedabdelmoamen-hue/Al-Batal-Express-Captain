package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.OrderEntity
import com.example.data.OrderStatus
import com.example.data.WalletAnalyticsEngine
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.ElBatalTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WalletRedesignAndDailyLogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun cairoMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int = 0,
        millisecond: Int = 0
    ): Long {
        return Calendar.getInstance(WalletAnalyticsEngine.CAIRO_TZ).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, millisecond)
        }.timeInMillis
    }

    private fun deliveredOrder(
        id: Long,
        orderNumber: String,
        deliveryFee: Double,
        completedAt: Long,
        createdAt: Long = completedAt - 30 * 60_000L,
        firestoreDocId: String = "doc_$orderNumber",
        captainId: String = "cap_uid_1",
        storeName: String = "مطعم البطل",
        status: OrderStatus = OrderStatus.DELIVERED
    ): OrderEntity {
        return OrderEntity(
            id = id,
            orderNumber = orderNumber,
            customerName = "عميل تجريبي",
            customerPhone = "01012345678",
            storeName = storeName,
            pickupAddress = "العنوان 1",
            deliveryAddress = "العنوان 2",
            itemsSummary = "طلب توصيل",
            itemsCount = 1,
            orderTotalAmount = 200.0,
            deliveryFee = deliveryFee,
            distanceKm = 3.2,
            status = status,
            createdAt = createdAt,
            completedAt = completedAt,
            firestoreDocId = firestoreDocId,
            captainId = captainId
        )
    }

    @Test
    fun `1_completedOrderCreditsFullDeliveryFeeToTodayAndCumulativeBalance`() {
        val nowMs = cairoMillis(2026, Calendar.DECEMBER, 6, 15, 30)
        val completedOrder1 = deliveredOrder(
            id = 1L,
            orderNumber = "ELB-1001",
            deliveryFee = 45.5,
            completedAt = cairoMillis(2026, Calendar.DECEMBER, 6, 14, 10)
        )
        val pendingOrder = deliveredOrder(
            id = 2L,
            orderNumber = "ELB-1002",
            deliveryFee = 90.0,
            completedAt = nowMs,
            status = OrderStatus.EN_ROUTE
        )
        val foreignCaptainOrder = deliveredOrder(
            id = 3L,
            orderNumber = "ELB-1003",
            deliveryFee = 80.0,
            completedAt = nowMs,
            captainId = "other_captain_uid"
        )

        val beforeNewOrder = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = listOf(completedOrder1, pendingOrder, foreignCaptainOrder),
            captainUid = "cap_uid_1",
            captainWalletBalance = 500.0,
            captainTotalOrdersCount = 10,
            nowMs = nowMs
        )

        assertEquals(45.5, beforeNewOrder.todayEarnings, 0.001)
        assertEquals(1, beforeNewOrder.todayCompletedOrders)
        assertEquals(500.0, beforeNewOrder.cumulativeBalance, 0.001)
        assertEquals(10, beforeNewOrder.totalCompletedOrders)

        // Complete another order today (deliveryFee = 34.5) and server credits cumulative balance to 534.5
        val completedOrder2 = deliveredOrder(
            id = 4L,
            orderNumber = "ELB-1004",
            deliveryFee = 34.5,
            completedAt = cairoMillis(2026, Calendar.DECEMBER, 6, 15, 25)
        )
        val afterNewOrder = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = listOf(completedOrder1, completedOrder2, pendingOrder, foreignCaptainOrder),
            captainUid = "cap_uid_1",
            captainWalletBalance = 534.5,
            captainTotalOrdersCount = 11,
            nowMs = nowMs
        )

        assertEquals(80.0, afterNewOrder.todayEarnings, 0.001)
        assertEquals(2, afterNewOrder.todayCompletedOrders)
        assertEquals(534.5, afterNewOrder.cumulativeBalance, 0.001)
        assertEquals(11, afterNewOrder.totalCompletedOrders)
    }

    @Test
    fun `2_cairoMidnightRolloverResetsTodayToZeroPreservesPreviousDaysAndCumulativeBalance`() {
        val justBeforeMidnight = cairoMillis(2026, Calendar.DECEMBER, 6, 23, 59, 59, 999)
        val exactMidnightNewDay = cairoMillis(2026, Calendar.DECEMBER, 7, 0, 0, 0, 0)

        assertEquals("2026-12-06", WalletAnalyticsEngine.getCairoDateKey(justBeforeMidnight))
        assertEquals("2026-12-07", WalletAnalyticsEngine.getCairoDateKey(exactMidnightNewDay))

        val dec6Orders = listOf(
            deliveredOrder(
                id = 10L,
                orderNumber = "ELB-2001",
                deliveryFee = 60.0,
                completedAt = cairoMillis(2026, Calendar.DECEMBER, 6, 18, 0)
            ),
            deliveredOrder(
                id = 11L,
                orderNumber = "ELB-2002",
                deliveryFee = 40.0,
                completedAt = justBeforeMidnight
            )
        )

        // Before midnight on Dec 6
        val summaryBeforeMidnight = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = dec6Orders,
            captainUid = "cap_uid_1",
            captainWalletBalance = 950.0,
            captainTotalOrdersCount = 20,
            nowMs = justBeforeMidnight
        )
        assertEquals("2026-12-06", summaryBeforeMidnight.todayDateKey)
        assertEquals(100.0, summaryBeforeMidnight.todayEarnings, 0.001)
        assertEquals(2, summaryBeforeMidnight.todayCompletedOrders)
        assertEquals(950.0, summaryBeforeMidnight.cumulativeBalance, 0.001)

        // Immediately at 12:00:00 AM Cairo on Dec 7
        val summaryAtMidnight = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = dec6Orders,
            captainUid = "cap_uid_1",
            captainWalletBalance = 950.0,
            captainTotalOrdersCount = 20,
            nowMs = exactMidnightNewDay
        )

        assertEquals("2026-12-07", summaryAtMidnight.todayDateKey)
        // New day starts strictly at 0
        assertEquals(0.0, summaryAtMidnight.todayEarnings, 0.001)
        assertEquals(0, summaryAtMidnight.todayCompletedOrders)
        // Cumulative wallet balance is independent and never reset
        assertEquals(950.0, summaryAtMidnight.cumulativeBalance, 0.001)
        assertEquals(20, summaryAtMidnight.totalCompletedOrders)

        // Both today's empty log and yesterday's preserved log exist in dailyLogs
        val dec7Log = summaryAtMidnight.dailyLogs.first { it.dateKey == "2026-12-07" }
        val dec6Log = summaryAtMidnight.dailyLogs.first { it.dateKey == "2026-12-06" }

        assertTrue(dec7Log.isToday)
        assertEquals(0.0, dec7Log.totalEarnings, 0.001)
        assertEquals(0, dec7Log.completedOrdersCount)

        assertFalse(dec6Log.isToday)
        assertEquals(100.0, dec6Log.totalEarnings, 0.001)
        assertEquals(2, dec6Log.completedOrdersCount)
        assertEquals(listOf("ELB-2002", "ELB-2001"), dec6Log.orders.map { it.orderNumber })
    }

    @Test
    fun `3_groupsStrictlyByCompletionDateNotCreationDateAcrossMidnight`() {
        val createdBeforeMidnight = cairoMillis(2026, Calendar.DECEMBER, 6, 23, 45)
        val completedAfterMidnight = cairoMillis(2026, Calendar.DECEMBER, 7, 0, 12)

        val overnightOrder = deliveredOrder(
            id = 20L,
            orderNumber = "ELB-3001",
            deliveryFee = 55.0,
            createdAt = createdBeforeMidnight,
            completedAt = completedAfterMidnight
        )

        val summary = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = listOf(overnightOrder),
            captainUid = "cap_uid_1",
            nowMs = cairoMillis(2026, Calendar.DECEMBER, 7, 1, 0)
        )

        // Must be counted under Dec 7 (completion date), NOT Dec 6 (creation date)
        assertEquals(55.0, summary.todayEarnings, 0.001)
        assertEquals(1, summary.todayCompletedOrders)
        assertEquals("2026-12-07", summary.allTransactions.single().dateKey)
        assertTrue(summary.dailyLogs.none { it.dateKey == "2026-12-06" })
    }

    @Test
    fun `4_noDuplicateEarningsOnAppReopenRoomResyncOrDuplicateRecords`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val orderDao = db.orderDao()
            val completedAtMs = cairoMillis(2026, Calendar.DECEMBER, 6, 16, 0)

            // Simulate local optimistic copy + Firestore synced copy of the exact same order
            val localCopy = deliveredOrder(
                id = 0L,
                orderNumber = "ELB-4001",
                deliveryFee = 50.0,
                completedAt = completedAtMs,
                firestoreDocId = ""
            )
            val remoteCopy = deliveredOrder(
                id = 0L,
                orderNumber = "ELB-4001",
                deliveryFee = 50.0,
                completedAt = completedAtMs,
                firestoreDocId = "fs_doc_4001"
            )
            val secondOrder = deliveredOrder(
                id = 0L,
                orderNumber = "ELB-4002",
                deliveryFee = 35.0,
                completedAt = completedAtMs + 600_000L,
                firestoreDocId = "fs_doc_4002"
            )

            // Repeated Room sync cycles (simulating reopen / reconnect / re-login)
            orderDao.insertOrder(localCopy)
            orderDao.upsertAllByFirestoreIds(listOf(remoteCopy, secondOrder))
            orderDao.upsertAllByFirestoreIds(listOf(remoteCopy, secondOrder))

            val storedOrders = orderDao.getAllOrdersFlow().first()
            // Even if both localCopy + duplicate remoteCopy appear in the raw list, engine must never double-count
            val summary1 = WalletAnalyticsEngine.computeWalletSummary(
                allOrders = storedOrders + remoteCopy + localCopy,
                captainUid = "cap_uid_1",
                nowMs = completedAtMs + 1_200_000L
            )
            val summary2 = WalletAnalyticsEngine.computeWalletSummary(
                allOrders = storedOrders + remoteCopy + localCopy,
                captainUid = "cap_uid_1",
                nowMs = completedAtMs + 1_200_000L
            )

            assertEquals(85.0, summary1.todayEarnings, 0.001)
            assertEquals(2, summary1.todayCompletedOrders)
            assertEquals(85.0, summary1.cumulativeBalance, 0.001)
            assertEquals(2, summary1.allTransactions.size)
            assertEquals(summary1, summary2)
        } finally {
            db.close()
        }
    }

    @Test
    fun `5_chartLast7DaysAndTodayWeekMonthTotalsAreAccurate`() {
        val todayMs = cairoMillis(2026, Calendar.DECEMBER, 15, 19, 0)
        val orders = listOf(
            // Today (Dec 15): 50 + 30 = 80
            deliveredOrder(1, "ELB-501", 50.0, cairoMillis(2026, Calendar.DECEMBER, 15, 12, 0)),
            deliveredOrder(2, "ELB-502", 30.0, cairoMillis(2026, Calendar.DECEMBER, 15, 18, 0)),
            // 2 days ago (Dec 13): 70
            deliveredOrder(3, "ELB-503", 70.0, cairoMillis(2026, Calendar.DECEMBER, 13, 14, 0)),
            // 6 days ago (Dec 9 - boundary of last 7 days): 40
            deliveredOrder(4, "ELB-504", 40.0, cairoMillis(2026, Calendar.DECEMBER, 9, 10, 0)),
            // 10 days ago (Dec 5 - same month, OUTSIDE last 7 days): 100
            deliveredOrder(5, "ELB-505", 100.0, cairoMillis(2026, Calendar.DECEMBER, 5, 11, 0)),
            // Previous month (Nov 28 - OUTSIDE Dec month & week, INCLUDED in cumulative): 200
            deliveredOrder(6, "ELB-506", 200.0, cairoMillis(2026, Calendar.NOVEMBER, 28, 16, 0))
        )

        val summary = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = orders,
            captainUid = "cap_uid_1",
            nowMs = todayMs
        )

        // Today = 80 (2 orders)
        assertEquals(80.0, summary.todayEarnings, 0.001)
        assertEquals(2, summary.todayCompletedOrders)

        // Last 7 days (Dec 9 .. Dec 15) = 80 + 70 + 40 = 190 (4 orders)
        assertEquals(7, summary.last7DaysChart.size)
        assertEquals("2026-12-09", summary.last7DaysChart.first().dateKey)
        assertEquals("2026-12-15", summary.last7DaysChart.last().dateKey)
        assertTrue(summary.last7DaysChart.last().isToday)
        assertEquals(190.0, summary.weekEarnings, 0.001)
        assertEquals(4, summary.weekCompletedOrders)
        assertEquals(summary.weekEarnings, summary.last7DaysChart.sumOf { it.earnings }, 0.001)

        // Verify individual chart bars including zero-earning days
        val chartByDate = summary.last7DaysChart.associateBy { it.dateKey }
        assertEquals(40.0, chartByDate["2026-12-09"]!!.earnings, 0.001)
        assertEquals(0.0, chartByDate["2026-12-10"]!!.earnings, 0.001)
        assertEquals(0.0, chartByDate["2026-12-14"]!!.earnings, 0.001)
        assertEquals(70.0, chartByDate["2026-12-13"]!!.earnings, 0.001)
        assertEquals(80.0, chartByDate["2026-12-15"]!!.earnings, 0.001)

        // Month (December 2026) = 80 + 70 + 40 + 100 = 290 (5 orders)
        assertEquals(290.0, summary.monthEarnings, 0.001)
        assertEquals(5, summary.monthCompletedOrders)

        // Cumulative total = 290 + 200 = 490 (6 orders)
        assertEquals(490.0, summary.cumulativeBalance, 0.001)
        assertEquals(6, summary.totalCompletedOrders)

        // Previous days preserved in descending order
        assertEquals(
            listOf("2026-12-15", "2026-12-13", "2026-12-09", "2026-12-05", "2026-11-28"),
            summary.dailyLogs.map { it.dateKey }
        )
    }

    @Test
    fun `6_walletScreenRendersHeroPeriodsChartDailyLogDetailSheetAndAllTransactionsTab`() {
        val nowMs = cairoMillis(2026, Calendar.DECEMBER, 6, 17, 0)
        val orders = listOf(
            deliveredOrder(101, "ELB-901", 45.0, cairoMillis(2026, Calendar.DECEMBER, 6, 15, 0), storeName = "مطعم الشرق"),
            deliveredOrder(102, "ELB-902", 65.0, cairoMillis(2026, Calendar.DECEMBER, 5, 20, 30), storeName = "مطعم النيل")
        )
        val summary = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = orders,
            captainUid = "cap_uid_1",
            captainWalletBalance = 1250.0,
            captainTotalOrdersCount = 30,
            nowMs = nowMs
        )

        var openedDateInOrders: String? = null
        composeTestRule.setContent {
            ElBatalTheme {
                WalletScreen(
                    summary = summary,
                    onOpenDayInOrders = { openedDateInOrders = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify Hero Cumulative Card, 3 Period Cards, and 7-day Chart
        composeTestRule.onNodeWithTag("wallet_cumulative_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("1,250").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_today_earnings_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_week_earnings_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_month_earnings_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("wallet_screen_list")
            .performScrollToNode(hasTestTag("wallet_last_7_days_chart"))
        composeTestRule.onNodeWithTag("wallet_last_7_days_chart").assertIsDisplayed()

        // Tap yesterday's daily card to open Day Detail Sheet
        composeTestRule.onNodeWithTag("wallet_screen_list")
            .performScrollToNode(hasTestTag("wallet_daily_card_2026-12-05"))
        composeTestRule.onNodeWithTag("wallet_daily_card_2026-12-05").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("wallet_day_detail_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_day_detail_order_ELB-902").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_day_detail_open_orders_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("2026-12-05", openedDateInOrders)

        // Switch to All Transactions tab and verify transaction cards appear
        composeTestRule.onNodeWithTag("wallet_screen_list")
            .performScrollToNode(hasTestTag("wallet_tab_all_transactions"))
        composeTestRule.onNodeWithTag("wallet_tab_all_transactions").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("wallet_screen_list")
            .performScrollToNode(hasTestTag("wallet_transaction_card_ELB-901"))
        composeTestRule.onNodeWithTag("wallet_transaction_card_ELB-901").assertIsDisplayed()
    }
}
