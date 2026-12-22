package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.WalletChartDayPoint
import com.example.data.WalletDailyLog
import com.example.data.WalletOrderTransaction
import com.example.ui.icons.AccessTime
import com.example.ui.icons.AccountBalanceWallet
import com.example.ui.icons.ArrowUpward
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.ReceiptLong
import com.example.ui.icons.Today
import com.example.ui.theme.ExpressRed
import com.example.ui.theme.ExpressRedDark
import com.example.ui.theme.ExpressRedLight
import com.example.ui.theme.StatusOnlineGreen
import java.text.NumberFormat
import java.util.Locale

internal fun formatWalletAmount(value: Double): String {
    val safe = if (value.isFinite() && value >= 0.0) value else 0.0
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        isGroupingUsed = true
        minimumFractionDigits = 0
        maximumFractionDigits = if (safe % 1.0 == 0.0) 0 else 2
    }
    return formatter.format(safe)
}

internal fun formatCompactChartAmount(value: Double): String {
    val safe = if (value.isFinite() && value >= 0.0) value else 0.0
    return when {
        safe >= 1000.0 -> String.format(Locale.US, "%.1fk", safe / 1000.0)
        safe % 1.0 == 0.0 -> safe.toInt().toString()
        else -> String.format(Locale.US, "%.0f", safe)
    }
}

@Composable
internal fun WalletHeroBalanceCard(
    cumulativeBalance: Double,
    totalCompletedOrders: Int,
    modifier: Modifier = Modifier
) {
    val cardGradient = Brush.linearGradient(
        colors = listOf(ExpressRed, ExpressRedDark, Color(0xFF3A0C12))
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wallet_cumulative_balance_card"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, ExpressRedLight.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .drawBehind {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.07f),
                        radius = size.minDimension * 0.58f,
                        center = Offset(size.width * 0.12f, size.height * 0.14f)
                    )
                    drawCircle(
                        color = ExpressRedLight.copy(alpha = 0.12f),
                        radius = size.minDimension * 0.42f,
                        center = Offset(size.width * 0.92f, size.height * 0.88f)
                    )
                }
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "إجمالي رصيد المحفظة",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "إجمالي رصيد المحفظة",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                            Text(
                                text = "رصيد تراكمي مستقل لا يُصفّر بنهاية اليوم",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.25f)
                    ) {
                        Text(
                            text = "تراكمي",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatWalletAmount(cumulativeBalance),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 38.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = Color.White,
                        modifier = Modifier.testTag("wallet_cumulative_balance_amount")
                    )
                    Text(
                        text = "ج.م",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$totalCompletedOrders طلب مكتمل",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "اليوم المالي: 12:00 ص (مصر)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WalletPeriodStatsRow(
    todayEarnings: Double,
    todayCompletedOrders: Int,
    weekEarnings: Double,
    weekCompletedOrders: Int,
    monthEarnings: Double,
    monthCompletedOrders: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PeriodStatCard(
            title = "أرباح اليوم",
            amount = todayEarnings,
            subtitle = "$todayCompletedOrders طلب",
            accentColor = ExpressRed,
            testTag = "wallet_today_earnings_card",
            modifier = Modifier.weight(1f)
        )
        PeriodStatCard(
            title = "أرباح الأسبوع",
            amount = weekEarnings,
            subtitle = "$weekCompletedOrders طلب",
            accentColor = StatusOnlineGreen,
            testTag = "wallet_week_earnings_card",
            modifier = Modifier.weight(1f)
        )
        PeriodStatCard(
            title = "أرباح الشهر",
            amount = monthEarnings,
            subtitle = "$monthCompletedOrders طلب",
            accentColor = StatusOnlineGreen,
            testTag = "wallet_month_earnings_card",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PeriodStatCard(
    title: String,
    amount: Double,
    subtitle: String,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.65f)),
        colors = CardDefaults.cardColors(containerColor = cs.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    ),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "${formatWalletAmount(amount)} ج.م",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                ),
                color = if (amount > 0.0) StatusOnlineGreen else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun WalletLast7DaysChartCard(
    chartPoints: List<WalletChartDayPoint>,
    weekTotalEarnings: Double,
    onSelectDateKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var selectedDateKey by remember(chartPoints) {
        mutableStateOf(chartPoints.lastOrNull()?.dateKey)
    }
    val selectedPoint = chartPoints.find { it.dateKey == selectedDateKey } ?: chartPoints.lastOrNull()
    val maxEarnings = remember(chartPoints) {
        (chartPoints.maxOfOrNull { it.earnings } ?: 0.0).coerceAtLeast(1.0)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wallet_last_7_days_chart"),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.65f)),
        colors = CardDefaults.cardColors(containerColor = cs.surface)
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
                Column {
                    Text(
                        text = "أرباح آخر 7 أيام",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface
                    )
                    Text(
                        text = "اضغط على أي يوم لعرض التفاصيل",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusOnlineGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "+ ${formatWalletAmount(weekTotalEarnings)} ج.م",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = StatusOnlineGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (chartPoints.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "لا توجد بيانات للأيام السبعة الأخيرة",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            } else {
                // Interactive 7-day bar chart with subtle dashed grid lines drawn on Canvas
                val chartGridColor = cs.outline.copy(alpha = 0.45f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .align(Alignment.TopCenter)
                            .padding(top = 20.dp)
                    ) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        val steps = 3
                        for (i in 0..steps) {
                            val y = size.height * (i.toFloat() / steps.toFloat())
                            drawLine(
                                color = chartGridColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = if (i == steps) null else dash
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        chartPoints.forEach { point ->
                            val isSelected = point.dateKey == selectedDateKey
                            val targetFraction = if (point.earnings <= 0.0) {
                                0.06f
                            } else {
                                (point.earnings / maxEarnings).toFloat().coerceIn(0.14f, 1f)
                            }
                            val animatedFraction by animateFloatAsState(
                                targetValue = targetFraction,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                ),
                                label = "chart_bar_${point.dateKey}"
                            )

                            val barBrush = when {
                                point.earnings <= 0.0 -> Brush.verticalGradient(
                                    listOf(cs.surfaceVariant, cs.surfaceVariant)
                                )
                                point.isToday || isSelected -> Brush.verticalGradient(
                                    listOf(ExpressRedLight, ExpressRed)
                                )
                                else -> Brush.verticalGradient(
                                    listOf(StatusOnlineGreen, StatusOnlineGreen.copy(alpha = 0.65f))
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (selectedDateKey == point.dateKey) {
                                            onSelectDateKey(point.dateKey)
                                        } else {
                                            selectedDateKey = point.dateKey
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                                    .testTag("wallet_chart_bar_${point.dateKey}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(
                                    text = if (point.earnings > 0.0) formatCompactChartAmount(point.earnings) else "",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected || point.isToday) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (point.isToday || isSelected) cs.onSurface else StatusOnlineGreen,
                                    maxLines = 1
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.62f)
                                            .fillMaxHeight(animatedFraction)
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                            .background(barBrush)
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(
                                                        1.dp,
                                                        cs.onSurface.copy(alpha = 0.45f),
                                                        RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = point.shortDayLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (point.isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (point.isToday) ExpressRedLight else if (isSelected) cs.onSurface else cs.onSurfaceVariant,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = point.shortDateLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = cs.onSurfaceVariant.copy(alpha = 0.78f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = selectedPoint != null) {
                    selectedPoint?.let { point ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectDateKey(point.dateKey) },
                            shape = RoundedCornerShape(12.dp),
                            color = cs.surfaceVariant,
                            border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${point.shortDayLabel} (${point.shortDateLabel})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = cs.onSurface
                                    )
                                    Text(
                                        text = "${point.ordersCount} طلب مكتمل",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${formatWalletAmount(point.earnings)} ج.م",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (point.earnings > 0.0) StatusOnlineGreen else cs.onSurfaceVariant
                                    )
                                    if (point.ordersCount > 0 || point.isToday) {
                                        Text(
                                            text = "التفاصيل",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = ExpressRedLight
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WalletDayDetailSheet(
    dayLog: WalletDailyLog,
    onDismiss: () -> Unit,
    onOpenDayInOrders: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surface,
        contentColor = cs.onSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .testTag("wallet_day_detail_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = dayLog.displayTitleArabic,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp
                            ),
                            color = cs.onSurface
                        )
                        Text(
                            text = "اليوم المالي: 12:00 ص – 11:59 م (توقيت مصر)",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wallet_day_detail_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق التفاصيل",
                            tint = cs.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Day Summary Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = StatusOnlineGreen.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, StatusOnlineGreen.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "إجمالي أرباح اليوم",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "+ ${formatWalletAmount(dayLog.totalEarnings)} ج.م",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                color = StatusOnlineGreen
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceVariant,
                        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "الطلبات المكتملة",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${dayLog.completedOrdersCount} طلب",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                color = cs.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "تفاصيل الطلبات المكتملة",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (dayLog.orders.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = cs.background,
                        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "لا توجد طلبات مكتملة في هذا اليوم حتى الآن",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(
                            items = dayLog.orders,
                            key = { it.canonicalKey }
                        ) { tx ->
                            WalletDayOrderRow(tx = tx)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        onDismiss()
                        onOpenDayInOrders(dayLog.dateKey)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("wallet_day_detail_open_orders_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ExpressRed,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "عرض هذا اليوم في سجل الطلبات",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun WalletDayOrderRow(tx: WalletOrderTransaction) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_day_detail_order_${tx.orderNumber}"),
        shape = RoundedCornerShape(14.dp),
        color = cs.background,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(StatusOnlineGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = null,
                        tint = StatusOnlineGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "طلب #${tx.orderNumber}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (tx.storeName.isNotBlank()) {
                            append(tx.storeName)
                            append(" • ")
                        }
                        append(tx.formattedTimeArabic.ifBlank { tx.formattedDateTimeArabic })
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "+ ${formatWalletAmount(tx.deliveryFee)} ج.م",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = StatusOnlineGreen
            )
        }
    }
}
