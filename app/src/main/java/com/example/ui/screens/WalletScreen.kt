package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.WalletDailyLog
import com.example.data.WalletOrderTransaction
import com.example.data.WalletSummaryUiState
import com.example.ui.icons.ArrowUpward
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.History
import com.example.ui.icons.ReceiptLong
import com.example.ui.icons.Today
import com.example.ui.theme.ExpressRed
import com.example.ui.theme.ExpressRedLight
import com.example.ui.theme.StatusOnlineGreen

private const val WALLET_TAB_DAILY_LOG = 0
private const val WALLET_TAB_ALL_TRANSACTIONS = 1

@Composable
fun WalletScreen(
    summary: WalletSummaryUiState,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onOpenDayInOrders: (String) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(WALLET_TAB_DAILY_LOG) }
    var selectedDayKeyForDetail by remember { mutableStateOf<String?>(null) }

    val selectedDayLog = remember(selectedDayKeyForDetail, summary.dailyLogs) {
        val key = selectedDayKeyForDetail ?: return@remember null
        summary.dailyLogs.find { it.dateKey == key }
            ?: WalletDailyLog(
                dateKey = key,
                displayTitleArabic = com.example.data.WalletAnalyticsEngine.formatDailyTitleArabic(
                    dateKey = key,
                    todayDateKey = summary.todayDateKey
                ),
                shortDateLabel = com.example.data.WalletAnalyticsEngine.formatShortDayMonth(key),
                isToday = key == summary.todayDateKey,
                totalEarnings = 0.0,
                completedOrdersCount = 0,
                orders = emptyList()
            )
    }

    BackHandler(enabled = selectedDayLog != null) {
        selectedDayKeyForDetail = null
    }

    val cs = MaterialTheme.colorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(cs.background),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("wallet_screen_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                item(key = "wallet_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "المحفظة",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 24.sp
                                ),
                                color = cs.onBackground
                            )
                            Text(
                                text = "الرصيد التراكمي وسجل الأرباح اليومية",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = cs.surface,
                            border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.7f))
                        ) {
                            IconButton(
                                onClick = onRefresh,
                                enabled = !isRefreshing,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("wallet_refresh_button")
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = ExpressRed
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "تحديث بيانات المحفظة",
                                        tint = cs.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Primary Cumulative Wallet Balance Card
                item(key = "wallet_hero") {
                    WalletHeroBalanceCard(
                        cumulativeBalance = summary.cumulativeBalance,
                        totalCompletedOrders = summary.totalCompletedOrders
                    )
                }

                // 3 Period Cards: Today, Week, Month
                item(key = "wallet_period_stats") {
                    WalletPeriodStatsRow(
                        todayEarnings = summary.todayEarnings,
                        todayCompletedOrders = summary.todayCompletedOrders,
                        weekEarnings = summary.weekEarnings,
                        weekCompletedOrders = summary.weekCompletedOrders,
                        monthEarnings = summary.monthEarnings,
                        monthCompletedOrders = summary.monthCompletedOrders
                    )
                }

                // Last 7 Days Earnings Chart
                item(key = "wallet_7day_chart") {
                    WalletLast7DaysChartCard(
                        chartPoints = summary.last7DaysChart,
                        weekTotalEarnings = summary.weekEarnings,
                        onSelectDateKey = { dateKey ->
                            selectedDayKeyForDetail = dateKey
                        }
                    )
                }

                // Segmented Tabs: Daily Log vs All Transactions
                item(key = "wallet_tabs") {
                    WalletSegmentedTabs(
                        selectedTab = selectedTab,
                        dailyCount = summary.dailyLogs.size,
                        transactionsCount = summary.allTransactions.size,
                        onTabSelected = { selectedTab = it }
                    )
                }

                if (selectedTab == WALLET_TAB_DAILY_LOG) {
                    if (summary.dailyLogs.isEmpty()) {
                        item(key = "wallet_daily_empty") {
                            WalletEmptyStateCard(
                                icon = Icons.Default.CalendarMonth,
                                title = "لا يوجد سجل يومي حتى الآن",
                                subtitle = "عند إتمام أول طلب ستظهر أرباح اليوم هنا تلقائياً"
                            )
                        }
                    } else {
                        items(
                            items = summary.dailyLogs,
                            key = { "daily_${it.dateKey}" }
                        ) { dayLog ->
                            WalletDailyLogCard(
                                dayLog = dayLog,
                                onClick = { selectedDayKeyForDetail = dayLog.dateKey }
                            )
                        }
                    }
                } else {
                    if (summary.allTransactions.isEmpty()) {
                        item(key = "wallet_tx_empty") {
                            WalletEmptyStateCard(
                                icon = Icons.Default.ReceiptLong,
                                title = "لا توجد معاملات مكتملة حتى الآن",
                                subtitle = "ستظهر هنا كل طلباتك المكتملة مع تاريخ ووقت التسليم والأجر المستحق"
                            )
                        }
                    } else {
                        items(
                            items = summary.allTransactions,
                            key = { "tx_${it.canonicalKey}" }
                        ) { tx ->
                            WalletTransactionCard(tx = tx)
                        }
                    }
                }

                item(key = "wallet_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (selectedDayLog != null) {
                WalletDayDetailSheet(
                    dayLog = selectedDayLog,
                    onDismiss = { selectedDayKeyForDetail = null },
                    onOpenDayInOrders = onOpenDayInOrders
                )
            }
        }
    }
}

@Composable
private fun WalletSegmentedTabs(
    selectedTab: Int,
    dailyCount: Int,
    transactionsCount: Int,
    onTabSelected: (Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WalletTabButton(
                title = "السجل اليومي",
                count = dailyCount,
                selected = selectedTab == WALLET_TAB_DAILY_LOG,
                testTag = "wallet_tab_daily_log",
                onClick = { onTabSelected(WALLET_TAB_DAILY_LOG) },
                modifier = Modifier.weight(1f)
            )
            WalletTabButton(
                title = "كل المعاملات",
                count = transactionsCount,
                selected = selectedTab == WALLET_TAB_ALL_TRANSACTIONS,
                testTag = "wallet_tab_all_transactions",
                onClick = { onTabSelected(WALLET_TAB_ALL_TRANSACTIONS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WalletTabButton(
    title: String,
    count: Int,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ExpressRed else Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) Color.White else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) Color.Black.copy(alpha = 0.25f) else cs.surfaceVariant
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) Color.White else cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun WalletDailyLogCard(
    dayLog: WalletDailyLog,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("wallet_daily_card_${dayLog.dateKey}"),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (dayLog.isToday) ExpressRed.copy(alpha = 0.45f) else cs.outline.copy(alpha = 0.65f)
        ),
        colors = CardDefaults.cardColors(containerColor = cs.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (dayLog.isToday) ExpressRed.copy(alpha = 0.16f)
                            else cs.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (dayLog.isToday) Icons.Default.Today else Icons.Default.History,
                        contentDescription = null,
                        tint = if (dayLog.isToday) ExpressRedLight else StatusOnlineGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = dayLog.displayTitleArabic,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (dayLog.isToday) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ExpressRed.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "نشط",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = ExpressRedLight,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = if (dayLog.completedOrdersCount == 0 && dayLog.isToday) {
                            "يوم مالي جديد • 0 طلب مكتمل"
                        } else {
                            "${dayLog.completedOrdersCount} طلب مكتمل • اضغط لعرض الطلبات"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (dayLog.totalEarnings > 0.0) {
                        "+ ${formatWalletAmount(dayLog.totalEarnings)} ج.م"
                    } else {
                        "0 ج.م"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    ),
                    color = if (dayLog.totalEarnings > 0.0) StatusOnlineGreen else cs.onSurfaceVariant
                )
                Text(
                    text = "التفاصيل",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ExpressRedLight
                )
            }
        }
    }
}

@Composable
private fun WalletTransactionCard(tx: WalletOrderTransaction) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_transaction_card_${tx.orderNumber}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.6f)),
        colors = CardDefaults.cardColors(containerColor = cs.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(StatusOnlineGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = "أرباح مضافة",
                        tint = StatusOnlineGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "أرباح توصيل طلب #${tx.orderNumber}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tx.storeName.isNotBlank()) {
                        Text(
                            text = tx.storeName,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = tx.formattedDateTimeArabic,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "+ ${formatWalletAmount(tx.deliveryFee)} ج.م",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = StatusOnlineGreen
            )
        }
    }
}

@Composable
private fun WalletEmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.6f)),
        colors = CardDefaults.cardColors(containerColor = cs.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = cs.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
