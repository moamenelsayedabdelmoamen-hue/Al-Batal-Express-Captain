package com.example.data

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Immutable
data class WalletOrderTransaction(
    val canonicalKey: String,
    val orderId: Long,
    val orderNumber: String,
    val storeName: String,
    val deliveryFee: Double,
    val completedAtMs: Long,
    val dateKey: String,
    val formattedTimeArabic: String,
    val formattedDateTimeArabic: String
)

@Immutable
data class WalletDailyLog(
    val dateKey: String,
    val displayTitleArabic: String,
    val shortDateLabel: String,
    val isToday: Boolean,
    val totalEarnings: Double,
    val completedOrdersCount: Int,
    val orders: List<WalletOrderTransaction>
)

@Immutable
data class WalletChartDayPoint(
    val dateKey: String,
    val shortDayLabel: String,
    val shortDateLabel: String,
    val earnings: Double,
    val ordersCount: Int,
    val isToday: Boolean
)

@Immutable
data class WalletSummaryUiState(
    val todayDateKey: String = WalletAnalyticsEngine.getCairoDateKey(),
    val cumulativeBalance: Double = 0.0,
    val totalCompletedOrders: Int = 0,
    val todayEarnings: Double = 0.0,
    val todayCompletedOrders: Int = 0,
    val weekEarnings: Double = 0.0,
    val weekCompletedOrders: Int = 0,
    val monthEarnings: Double = 0.0,
    val monthCompletedOrders: Int = 0,
    val last7DaysChart: List<WalletChartDayPoint> = emptyList(),
    val dailyLogs: List<WalletDailyLog> = emptyList(),
    val allTransactions: List<WalletOrderTransaction> = emptyList()
)

/**
 * Pure, deterministic financial aggregation engine for the Captain Wallet screen.
 *
 * Financial rules enforced:
 * 1. Financial day starts strictly at 12:00 AM (00:00:00.000) in Africa/Cairo timezone.
 * 2. Every new day starts at 0.0 EGP while all previous days remain preserved.
 * 3. Cumulative wallet balance is independent of today's earnings and never resets at midnight.
 * 4. Delivered orders are grouped strictly by actual completion timestamp (`completedAt`),
 *    never by `createdAt` (with `createdAt` fallback only for legacy records lacking `completedAt`).
 * 5. Full `deliveryFee` is credited without adding new commissions or deductions.
 * 6. Strict canonical order deduplication guarantees that app restarts, offline/online transitions,
 *    Firestore re-syncs, or re-logins never duplicate earnings.
 */
object WalletAnalyticsEngine {

    val CAIRO_TZ: TimeZone = TimeZone.getTimeZone("Africa/Cairo")
    private val ARABIC_EG_LOCALE: Locale = Locale.forLanguageTag("ar-EG")
    private val DATE_KEY_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")

    /**
     * Returns the Cairo calendar date key ("yyyy-MM-dd") using the 12:00 AM (00:00) rollover boundary.
     */
    fun getCairoDateKey(timestampMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(CAIRO_TZ)
        cal.timeInMillis = timestampMs
        return formatDateKey(cal)
    }

    /** Returns the current Cairo calendar month key (yyyy-MM). */
    fun getCairoMonthKey(timestampMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(CAIRO_TZ)
        cal.timeInMillis = timestampMs
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    /**
     * Returns [startMs, endMs] for a Cairo financial day (00:00:00.000 to 23:59:59.999 Africa/Cairo).
     */
    fun getCairoDayBoundsMs(dateKey: String): Pair<Long, Long> {
        val startCal = parseDateKeyToCairoCalendar(dateKey).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    /**
     * Shifts a Cairo date key ("yyyy-MM-dd") by [deltaDays].
     */
    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val cal = parseDateKeyToCairoCalendar(dateKey)
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return formatDateKey(cal)
    }

    /**
     * Actual completion timestamp used for financial day attribution.
     * Uses `completedAt` whenever present (> 0L); falls back to `createdAt` only for legacy rows.
     */
    fun getCompletionTimestampMs(order: OrderEntity): Long {
        return when {
            order.completedAt > 0L -> order.completedAt
            order.createdAt > 0L -> order.createdAt
            else -> 0L
        }
    }

    /**
     * Returns the Cairo financial day key ("yyyy-MM-dd") for a delivered order's completion timestamp.
     */
    fun getOrderCompletionDateKey(order: OrderEntity): String {
        val ts = getCompletionTimestampMs(order)
        if (ts <= 0L) return ""
        return getCairoDateKey(ts)
    }

    /**
     * Deduplicates DELIVERED orders belonging to the captain so re-syncing, app restarts,
     * or local+remote overlap can never double-count any order's deliveryFee.
     */
    fun deduplicateDeliveredOrders(
        orders: List<OrderEntity>,
        captainUid: String = "",
        captainPhone: String = ""
    ): List<OrderEntity> {
        val filterByOwner = captainUid.isNotBlank() || captainPhone.isNotBlank()
        val entries = mutableListOf<OrderEntity>()
        val indexByDocId = HashMap<String, Int>()
        val indexByOrderNumber = HashMap<String, Int>()
        val indexByLocalId = HashMap<Long, Int>()

        for (order in orders) {
            if (order.status != OrderStatus.DELIVERED) continue
            if (filterByOwner && !DailyWalletManager.isCaptainOwnOrder(order, captainUid, captainPhone)) {
                continue
            }

            val docId = order.firestoreDocId.trim()
            val cleanNum = order.cleanOrderNumber

            val existingIdx: Int? = when {
                docId.isNotBlank() && indexByDocId.containsKey(docId) -> indexByDocId[docId]
                cleanNum.isNotBlank() && indexByOrderNumber.containsKey(cleanNum) -> {
                    val candidateIdx = indexByOrderNumber[cleanNum]!!
                    val existingDocId = entries[candidateIdx].firestoreDocId.trim()
                    if (docId.isBlank() || existingDocId.isBlank() || existingDocId == docId) {
                        candidateIdx
                    } else {
                        null
                    }
                }
                docId.isBlank() && cleanNum.isBlank() && order.id > 0L && indexByLocalId.containsKey(order.id) -> {
                    indexByLocalId[order.id]
                }
                else -> null
            }

            if (existingIdx == null) {
                val newIdx = entries.size
                entries.add(order)
                if (docId.isNotBlank()) indexByDocId[docId] = newIdx
                if (cleanNum.isNotBlank()) indexByOrderNumber.putIfAbsent(cleanNum, newIdx)
                if (order.id > 0L) indexByLocalId.putIfAbsent(order.id, newIdx)
            } else {
                val merged = choosePreferredOrderRecord(entries[existingIdx], order)
                entries[existingIdx] = merged
                val mergedDocId = merged.firestoreDocId.trim()
                val mergedCleanNum = merged.cleanOrderNumber
                if (mergedDocId.isNotBlank()) indexByDocId[mergedDocId] = existingIdx
                if (mergedCleanNum.isNotBlank()) indexByOrderNumber[mergedCleanNum] = existingIdx
                if (merged.id > 0L) indexByLocalId[merged.id] = existingIdx
            }
        }

        return entries.sortedWith(
            compareByDescending<OrderEntity> { getCompletionTimestampMs(it) }
                .thenByDescending { it.id }
        )
    }

    /**
     * Computes the complete Wallet UI state from real Firebase-synced / Room-cached orders
     * and the captain's existing cumulative wallet balance.
     */
    fun computeWalletSummary(
        allOrders: List<OrderEntity>,
        captainUid: String = "",
        captainPhone: String = "",
        captainWalletBalance: Double = 0.0,
        captainTotalOrdersCount: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
        todayDateKeyOverride: String? = null
    ): WalletSummaryUiState {
        val todayDateKey = todayDateKeyOverride
            ?.takeIf { DATE_KEY_REGEX.matches(it) }
            ?: getCairoDateKey(nowMs)

        val dedupedOrders = deduplicateDeliveredOrders(
            orders = allOrders,
            captainUid = captainUid,
            captainPhone = captainPhone
        )

        val allTransactions = dedupedOrders.mapNotNull { order ->
            val completionTs = getCompletionTimestampMs(order)
            val dateKey = if (completionTs > 0L) getCairoDateKey(completionTs) else ""
            if (dateKey.isBlank()) return@mapNotNull null

            val fee = safeDeliveryFee(order.deliveryFee)
            val cleanNumber = order.cleanOrderNumber.ifBlank { order.id.toString() }
            val canonicalKey = order.firestoreDocId.trim().ifBlank { "ord_${cleanNumber}_${order.id}" }

            WalletOrderTransaction(
                canonicalKey = canonicalKey,
                orderId = order.id,
                orderNumber = cleanNumber,
                storeName = order.storeName.trim(),
                deliveryFee = fee,
                completedAtMs = completionTs,
                dateKey = dateKey,
                formattedTimeArabic = formatTimeArabic(completionTs),
                formattedDateTimeArabic = formatDateTimeArabic(completionTs)
            )
        }

        val transactionsByDay: Map<String, List<WalletOrderTransaction>> =
            allTransactions.groupBy { it.dateKey }

        // Cumulative balance & order count: strictly independent of today's rollover,
        // preserving the app's exact existing cumulative calculation without new commissions/deductions.
        val deliveredOrdersSum = dedupedOrders.sumOf { safeDeliveryFee(it.deliveryFee) }
        val safeCaptainBalance = if (captainWalletBalance.isFinite() && captainWalletBalance > 0.0) {
            captainWalletBalance
        } else {
            0.0
        }
        val cumulativeBalance = maxOf(deliveredOrdersSum, safeCaptainBalance)
        val totalCompletedOrders = maxOf(dedupedOrders.size, captainTotalOrdersCount.coerceAtLeast(0))

        // Today (Cairo 12:00 AM -> 11:59 PM): starts strictly at 0.0 on a new day
        val todayTx = transactionsByDay[todayDateKey].orEmpty()
        val todayEarnings = todayTx.sumOf { it.deliveryFee }
        val todayCompletedOrders = todayTx.size

        // Last 7 days chart (oldest -> today) & Weekly totals (last 7 Cairo days inclusive)
        val last7Keys = (6 downTo 0).map { offset -> shiftDateKey(todayDateKey, -offset) }
        val last7DaysChart = last7Keys.map { key ->
            val dayTx = transactionsByDay[key].orEmpty()
            WalletChartDayPoint(
                dateKey = key,
                shortDayLabel = formatShortWeekdayArabic(key, todayDateKey),
                shortDateLabel = formatShortDayMonth(key),
                earnings = dayTx.sumOf { it.deliveryFee },
                ordersCount = dayTx.size,
                isToday = key == todayDateKey
            )
        }
        val weekEarnings = last7DaysChart.sumOf { it.earnings }
        val weekCompletedOrders = last7DaysChart.sumOf { it.ordersCount }

        // Current Cairo calendar month (1st of month -> today)
        val monthPrefix = todayDateKey.take(7) // "yyyy-MM"
        val monthTx = allTransactions.filter {
            it.dateKey.startsWith(monthPrefix) && it.dateKey <= todayDateKey
        }
        val monthEarnings = monthTx.sumOf { it.deliveryFee }
        val monthCompletedOrders = monthTx.size

        // Daily log cards: always include today (even at 0 EGP) + all previous days that have orders
        val dailyKeys = linkedSetOf<String>()
        dailyKeys.add(todayDateKey)
        dailyKeys.addAll(transactionsByDay.keys.filter { it <= todayDateKey })

        val dailyLogs = dailyKeys
            .sortedDescending()
            .map { key ->
                val dayOrders = transactionsByDay[key].orEmpty()
                WalletDailyLog(
                    dateKey = key,
                    displayTitleArabic = formatDailyTitleArabic(key, todayDateKey),
                    shortDateLabel = formatShortDayMonth(key),
                    isToday = key == todayDateKey,
                    totalEarnings = dayOrders.sumOf { it.deliveryFee },
                    completedOrdersCount = dayOrders.size,
                    orders = dayOrders
                )
            }

        return WalletSummaryUiState(
            todayDateKey = todayDateKey,
            cumulativeBalance = cumulativeBalance,
            totalCompletedOrders = totalCompletedOrders,
            todayEarnings = todayEarnings,
            todayCompletedOrders = todayCompletedOrders,
            weekEarnings = weekEarnings,
            weekCompletedOrders = weekCompletedOrders,
            monthEarnings = monthEarnings,
            monthCompletedOrders = monthCompletedOrders,
            last7DaysChart = last7DaysChart,
            dailyLogs = dailyLogs,
            allTransactions = allTransactions
        )
    }

    fun formatDailyTitleArabic(dateKey: String, todayDateKey: String = getCairoDateKey()): String {
        val cal = parseDateKeyToCairoCalendar(dateKey)
        val yesterdayKey = shiftDateKey(todayDateKey, -1)
        val dayMonthFmt = SimpleDateFormat("EEEE d MMMM", ARABIC_EG_LOCALE).apply { timeZone = CAIRO_TZ }
        val fullFmt = SimpleDateFormat("EEEE d MMMM yyyy", ARABIC_EG_LOCALE).apply { timeZone = CAIRO_TZ }
        return when (dateKey) {
            todayDateKey -> "اليوم • ${dayMonthFmt.format(cal.time)}"
            yesterdayKey -> "أمس • ${dayMonthFmt.format(cal.time)}"
            else -> fullFmt.format(cal.time)
        }
    }

    fun formatShortWeekdayArabic(dateKey: String, todayDateKey: String = getCairoDateKey()): String {
        if (dateKey == todayDateKey) return "اليوم"
        val cal = parseDateKeyToCairoCalendar(dateKey)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> "سبت"
            Calendar.SUNDAY -> "أحد"
            Calendar.MONDAY -> "إثنين"
            Calendar.TUESDAY -> "ثلاثاء"
            Calendar.WEDNESDAY -> "أربعاء"
            Calendar.THURSDAY -> "خميس"
            Calendar.FRIDAY -> "جمعة"
            else -> formatShortDayMonth(dateKey)
        }
    }

    fun formatShortDayMonth(dateKey: String): String {
        val parts = dateKey.split("-")
        return if (parts.size == 3) {
            val d = parts[2].toIntOrNull() ?: return dateKey
            val m = parts[1].toIntOrNull() ?: return dateKey
            "$d/$m"
        } else {
            dateKey
        }
    }

    fun formatTimeArabic(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val fmt = SimpleDateFormat("hh:mm a", ARABIC_EG_LOCALE).apply { timeZone = CAIRO_TZ }
        return fmt.format(Date(timestampMs))
    }

    fun formatDateTimeArabic(timestampMs: Long): String {
        if (timestampMs <= 0L) return "غير محدد"
        val fmt = SimpleDateFormat("dd/MM/yyyy • hh:mm a", ARABIC_EG_LOCALE).apply { timeZone = CAIRO_TZ }
        return fmt.format(Date(timestampMs))
    }

    private fun safeDeliveryFee(fee: Double): Double {
        return if (fee.isFinite() && fee > 0.0) fee else 0.0
    }

    private fun choosePreferredOrderRecord(existing: OrderEntity, incoming: OrderEntity): OrderEntity {
        val mergedCompletedAt = maxOf(existing.completedAt, incoming.completedAt)
        val mergedDocId = incoming.firestoreDocId.trim().ifBlank { existing.firestoreDocId.trim() }
        val base = when {
            incoming.firestoreDocId.isNotBlank() && existing.firestoreDocId.isBlank() -> incoming
            existing.firestoreDocId.isNotBlank() && incoming.firestoreDocId.isBlank() -> existing
            incoming.completedAt > existing.completedAt -> incoming
            existing.completedAt > incoming.completedAt -> existing
            incoming.id >= existing.id -> incoming
            else -> existing
        }
        return base.copy(
            firestoreDocId = mergedDocId,
            completedAt = mergedCompletedAt
        )
    }

    private fun parseDateKeyToCairoCalendar(dateKey: String): Calendar {
        val cal = Calendar.getInstance(CAIRO_TZ)
        val parts = dateKey.split("-")
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull() ?: cal.get(Calendar.YEAR)
            val m = (parts[1].toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
            val d = parts[2].toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
            cal.set(y, m, d, 12, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }
        return cal
    }

    private fun formatDateKey(cal: Calendar): String {
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}
