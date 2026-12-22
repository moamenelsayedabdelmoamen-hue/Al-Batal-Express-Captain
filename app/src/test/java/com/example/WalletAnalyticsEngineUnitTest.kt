package com.example

import com.example.data.OrderEntity
import com.example.data.OrderStatus
import com.example.data.WalletAnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WalletAnalyticsEngineUnitTest {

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
        status: OrderStatus = OrderStatus.DELIVERED
    ): OrderEntity {
        return OrderEntity(
            id = id,
            orderNumber = orderNumber,
            customerName = "عميل",
            customerPhone = "01012345678",
            storeName = "مطعم البطل",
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
    fun completedOrderAddsFullDeliveryFeeToTodayAndCumulativeBalance() {
        val nowMs = cairoMillis(2026, Calendar.DECEMBER, 7, 14, 0)
        val order1 = deliveredOrder(1L, "ELB-101", 40.0, cairoMillis(2026, Calendar.DECEMBER, 7, 12, 0))
        val order2 = deliveredOrder(2L, "ELB-102", 35.5, cairoMillis(2026, Calendar.DECEMBER, 7, 13, 30))

        val summary = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = listOf(order1, order2),
            captainUid = "cap_uid_1",
            captainWalletBalance = 675.5,
            captainTotalOrdersCount = 15,
            nowMs = nowMs
        )

        assertEquals(75.5, summary.todayEarnings, 0.001)
        assertEquals(2, summary.todayCompletedOrders)
        assertEquals(675.5, summary.cumulativeBalance, 0.001)
        assertEquals(15, summary.totalCompletedOrders)
    }

    @Test
    fun cairoMidnightRolloverStartsNewDayAtZeroAndPreservesPreviousDaysAndCumulativeBalance() {
        val beforeMidnight = cairoMillis(2026, Calendar.DECEMBER, 6, 23, 59, 59, 999)
        val afterMidnight = cairoMillis(2026, Calendar.DECEMBER, 7, 0, 0, 0, 0)
        val dec6Order = deliveredOrder(10L, "ELB-201", 85.0, beforeMidnight)

        val dec6Summary = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = listOf(dec6Order),
            captainUid = "cap_uid_1",
            captainWalletBalance = 1200.0,
            captainTotalOrdersCount = 30,
            nowMs = beforeMidnight
        )
        assertEquals("2026-12-06", dec6Summary.todayDateKey)
        assertEquals(85.0, dec6Summary.todayEarnings, 0.001)
        assertEquals(1200.0, dec6Summary.cumulativeBalance, 0.001)

        val dec7Summary = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = listOf(dec6Order),
            captainUid = "cap_uid_1",
            captainWalletBalance = 1200.0,
            captainTotalOrdersCount = 30,
            nowMs = afterMidnight
        )
        assertEquals("2026-12-07", dec7Summary.todayDateKey)
        assertEquals(0.0, dec7Summary.todayEarnings, 0.001)
        assertEquals(0, dec7Summary.todayCompletedOrders)
        assertEquals(1200.0, dec7Summary.cumulativeBalance, 0.001)

        val todayLog = dec7Summary.dailyLogs.first { it.dateKey == "2026-12-07" }
        val prevDayLog = dec7Summary.dailyLogs.first { it.dateKey == "2026-12-06" }
        assertTrue(todayLog.isToday)
        assertEquals(0.0, todayLog.totalEarnings, 0.001)
        assertFalse(prevDayLog.isToday)
        assertEquals(85.0, prevDayLog.totalEarnings, 0.001)
        assertEquals(1, prevDayLog.completedOrdersCount)
    }

    @Test
    fun groupsByActualCompletionDateRatherThanCreationDateAndPreventsDuplicates() {
        val createdBeforeMidnight = cairoMillis(2026, Calendar.DECEMBER, 6, 23, 50)
        val completedAfterMidnight = cairoMillis(2026, Calendar.DECEMBER, 7, 0, 5)
        val localCopy = deliveredOrder(
            id = 5L,
            orderNumber = "ELB-301",
            deliveryFee = 60.0,
            createdAt = createdBeforeMidnight,
            completedAt = completedAfterMidnight,
            firestoreDocId = ""
        )
        val firestoreCopy = deliveredOrder(
            id = 99L,
            orderNumber = "ELB-301",
            deliveryFee = 60.0,
            createdAt = createdBeforeMidnight,
            completedAt = completedAfterMidnight,
            firestoreDocId = "fs_301"
        )

        val summary = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = listOf(localCopy, firestoreCopy, firestoreCopy),
            captainUid = "cap_uid_1",
            nowMs = cairoMillis(2026, Calendar.DECEMBER, 7, 1, 0)
        )

        assertEquals(60.0, summary.todayEarnings, 0.001)
        assertEquals(1, summary.todayCompletedOrders)
        assertEquals(1, summary.allTransactions.size)
        assertEquals("2026-12-07", summary.allTransactions.single().dateKey)
        assertTrue(summary.dailyLogs.none { it.dateKey == "2026-12-06" })
    }

    @Test
    fun sevenDayChartAndTodayWeekMonthTotalsMatchDeliveredOrdersExactly() {
        val nowMs = cairoMillis(2026, Calendar.DECEMBER, 15, 20, 0)
        val orders = listOf(
            deliveredOrder(1L, "ELB-401", 50.0, cairoMillis(2026, Calendar.DECEMBER, 15, 11, 0)),
            deliveredOrder(2L, "ELB-402", 40.0, cairoMillis(2026, Calendar.DECEMBER, 12, 16, 0)),
            deliveredOrder(3L, "ELB-403", 30.0, cairoMillis(2026, Calendar.DECEMBER, 9, 10, 0)),
            deliveredOrder(4L, "ELB-404", 100.0, cairoMillis(2026, Calendar.DECEMBER, 2, 14, 0)),
            deliveredOrder(5L, "ELB-405", 200.0, cairoMillis(2026, Calendar.NOVEMBER, 25, 19, 0))
        )

        val summary = WalletAnalyticsEngine.computeWalletSummary(
            allOrders = orders,
            captainUid = "cap_uid_1",
            nowMs = nowMs
        )

        assertEquals(50.0, summary.todayEarnings, 0.001)
        assertEquals(120.0, summary.weekEarnings, 0.001)
        assertEquals(7, summary.last7DaysChart.size)
        assertEquals(120.0, summary.last7DaysChart.sumOf { it.earnings }, 0.001)
        assertEquals(220.0, summary.monthEarnings, 0.001)
        assertEquals(420.0, summary.cumulativeBalance, 0.001)
        assertEquals(5, summary.totalCompletedOrders)
    }
}
