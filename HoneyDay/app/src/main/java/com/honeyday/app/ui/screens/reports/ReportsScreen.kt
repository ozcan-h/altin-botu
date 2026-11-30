package com.honeyday.app.ui.screens.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.domain.BudgetLevel
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.CategoryVisuals
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyProgressBar
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.LabelValue
import com.honeyday.app.ui.components.MonthSelector
import com.honeyday.app.ui.components.SectionHeader
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.core.cartesian.axis.Axis
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.common.shape.CorneredShape

@Composable
fun ReportsScreen(nav: NavController, vm: ReportsViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { HoneyTopBar("Aylık raporlar", onBack = com.honeyday.app.ui.tabAwareBack(nav, Routes.REPORTS)) }, containerColor = HoneyColors.Background) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { MonthSelector(st.month, vm::setMonth) }
            item { SummaryCard(st) }
            item { SectionHeader("Son 6 ay: gelir ve gider") }
            item { HoneyCard { IncomeExpenseChart(st) } }
            item { SectionHeader("Kategori bazlı giderler") }
            item {
                HoneyCard {
                    if (st.categories.none { it.amount > 0 }) {
                        EmptyState("Bu ay gider yok", "Gider ve kart harcaması ekledikçe dağılım burada görünür.", image = com.honeyday.app.R.drawable.art_bee)
                    } else CategoryBreakdown(st)
                }
            }
            item { SectionHeader("Borç, alacak ve kartlar") }
            item {
                HoneyCard {
                    LabelValue("Borç değişimi (yeni borç − ödeme)", Money.format(st.debtChange, showPlus = true),
                        if (st.debtChange > 0) HoneyColors.NegativeDark else HoneyColors.PositiveDark)
                    LabelValue("Alacak değişimi (yeni alacak − tahsilat)", Money.format(st.receivableChange, showPlus = true))
                    Spacer(Modifier.height(8.dp))
                    Text("Kredi kartı kullanım oranı (ay sonu): %${st.cardUtilization}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    HoneyProgressBar(Money.ratio(st.cardUsed, st.cardLimit), color = when {
                        st.cardUtilization >= 80 -> HoneyColors.NegativeDark
                        st.cardUtilization >= 50 -> HoneyColors.HoneyDeep
                        else -> HoneyColors.PositiveDark
                    })
                    Text("${Money.format(st.cardUsed)} / ${Money.format(st.cardLimit)}", style = MaterialTheme.typography.bodySmall)
                }
            }
            item { SectionHeader("Bütçe performansı", action = "Bütçeler", onAction = { nav.navigate(Routes.BUDGETS) }) }
            item {
                HoneyCard {
                    if (st.budgets.isEmpty()) Text("Henüz bütçe tanımlanmamış.", style = MaterialTheme.typography.bodyMedium)
                    st.budgets.forEachIndexed { i, b ->
                        if (i > 0) Spacer(Modifier.height(10.dp))
                        Row {
                            Text(b.category?.name ?: "", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${Money.format(b.spent)} / ${Money.format(b.limit)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(4.dp))
                        HoneyProgressBar(b.ratio, height = 8.dp, color = when (b.level) {
                            BudgetLevel.OK -> HoneyColors.PositiveDark; BudgetLevel.WARNING -> HoneyColors.HoneyDeep; BudgetLevel.EXCEEDED -> HoneyColors.NegativeDark
                        })
                    }
                    if (st.budgets.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("${st.budgets.count { it.level != BudgetLevel.EXCEEDED }}/${st.budgets.size} bütçe hedefinde kalındı.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private fun changeText(current: Long, previous: Long): String {
    if (previous == 0L) return if (current == 0L) "değişim yok" else "önceki ay veri yok"
    val pct = ((current - previous) * 100.0 / previous)
    val arrow = if (pct >= 0) "▲" else "▼"
    return "$arrow %${"%.0f".format(kotlin.math.abs(pct))} önceki aya göre"
}

@Composable
private fun SummaryCard(st: ReportState) {
    HoneyCard(color = HoneyColors.HoneyLight) {
        Row {
            Column(Modifier.weight(1f)) {
                Text("Toplam gelir", style = MaterialTheme.typography.labelMedium)
                AmountText(st.totals.income, positive = true)
                Text(changeText(st.totals.income, st.previous.income), style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.weight(1f)) {
                Text("Toplam gider", style = MaterialTheme.typography.labelMedium)
                AmountText(st.totals.expense, positive = false)
                Text(changeText(st.totals.expense, st.previous.expense), style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row {
            Column(Modifier.weight(1f)) {
                Text("Net nakit akışı", style = MaterialTheme.typography.labelMedium)
                AmountText(st.totals.net, positive = st.totals.net >= 0, showPlus = true)
            }
            Column(Modifier.weight(1f)) {
                Text("Aylık tasarruf oranı", style = MaterialTheme.typography.labelMedium)
                Text("%${st.savingsRate}", style = MaterialTheme.typography.titleMedium, color = if (st.savings >= 0) HoneyColors.PositiveDark else HoneyColors.NegativeDark)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Önceki ay (${DateUtils.formatMonth(st.month.minusMonths(1))}) net: ${Money.format(st.previous.net, showPlus = true)}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun IncomeExpenseChart(st: ReportState) {
    val producer = remember { CartesianChartModelProducer() }
    val labels = st.history.map { DateUtils.shortMonthName(it.first.monthValue) }
    LaunchedEffect(st.history) {
        if (st.history.isNotEmpty()) producer.runTransaction {
            columnSeries {
                series(st.history.map { it.second.income / 100.0 })
                series(st.history.map { it.second.expense.coerceAtLeast(0) / 100.0 })
            }
        }
    }
    val bottomFormatter = remember(labels) {
        object : CartesianValueFormatter {
            override fun format(context: CartesianMeasuringContext, value: Double, verticalAxisPosition: Axis.Position.Vertical?): CharSequence =
                labels.getOrElse(value.toInt()) { " " }
        }
    }
    val startFormatter = remember {
        object : CartesianValueFormatter {
            override fun format(context: CartesianMeasuringContext, value: Double, verticalAxisPosition: Axis.Position.Vertical?): CharSequence =
                Money.formatCompact((value * 100).toLong())
        }
    }
    val label = rememberTextComponent(color = HoneyColors.TextSoft)
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(
                ColumnCartesianLayer.ColumnProvider.series(
                    rememberLineComponent(fill = fill(HoneyColors.Positive), thickness = 12.dp, shape = CorneredShape.rounded(40, 40, 0, 0)),
                    rememberLineComponent(fill = fill(HoneyColors.Negative), thickness = 12.dp, shape = CorneredShape.rounded(40, 40, 0, 0)),
                ),
            ),
            startAxis = VerticalAxis.rememberStart(label = label, valueFormatter = startFormatter),
            bottomAxis = HorizontalAxis.rememberBottom(label = label, valueFormatter = bottomFormatter),
        ),
        modelProducer = producer,
        modifier = Modifier.fillMaxWidth().height(220.dp),
    )
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
        LegendDot(HoneyColors.Positive, "Gelir"); Spacer(Modifier.width(16.dp)); LegendDot(HoneyColors.Negative, "Gider")
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun CategoryBreakdown(st: ReportState) {
    val current = st.categories.filter { it.amount > 0 }
    val total = current.sumOf { it.amount }
    val colors = current.map { CategoryVisuals.color(it.iconKey, it.categoryId ?: 0) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(150.dp)) {
                val stroke = 26.dp.toPx()
                val diameter = size.minDimension - stroke
                val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                var start = -90f
                current.forEachIndexed { i, c ->
                    val sweep = 360f * c.amount / total
                    drawArc(colors[i], start, (sweep - 1.5f).coerceAtLeast(0.5f), false, topLeft, Size(diameter, diameter), style = Stroke(stroke, cap = StrokeCap.Butt))
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Toplam", style = MaterialTheme.typography.labelSmall)
                Text(Money.formatCompact(total), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            current.take(6).forEachIndexed { i, c ->
                Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colors[i]))
                    Spacer(Modifier.width(6.dp))
                    Text(c.name, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("%${Money.percent(c.amount, total)}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    st.categories.forEach { c ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(c.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.format(c.amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Önceki ay ${Money.format(c.previous)}", style = MaterialTheme.typography.labelSmall,
                    color = if (c.amount > c.previous) HoneyColors.NegativeDark else HoneyColors.PositiveDark)
            }
        }
    }
}
