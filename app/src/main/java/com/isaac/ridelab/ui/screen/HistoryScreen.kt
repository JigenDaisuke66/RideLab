package com.isaac.ridelab.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import com.isaac.ridelab.ui.theme.RideLabCard
import com.isaac.ridelab.ui.theme.StatusPill
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.isaac.ridelab.R
import com.isaac.ridelab.data.model.StoredRideStatus
import java.text.DateFormat
import java.util.Date
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    state: HistoryState,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    charts: ChartState,
    onLoadCharts: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    deleting: Boolean = false,
    onDelete: (Long, (Boolean) -> Unit) -> Unit = { _, done -> done(false) },
    exporting: Boolean = false,
    onExport: (Long, Long) -> Unit = { _, _ -> },
    backupControls: @Composable () -> Unit = {},
    onAskAi: ((Long, String) -> Unit)? = null
) {
    val view = LocalView.current
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteFailed by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedMonth by rememberSaveable { mutableStateOf<Int?>(null) }
    val zone = ZoneId.systemDefault()
    val groups = remember(state.rides, zone) { groupRideHistory(state.rides, zone) }
    LaunchedEffect(groups) {
        val year = groups.firstOrNull { it.year == selectedYear } ?: groups.firstOrNull()
        selectedYear = year?.year
        if (year?.months?.none { it.month == selectedMonth } != false) selectedMonth = year?.months?.firstOrNull()?.month
    }
    LaunchedEffect(selectedId) { onLoadCharts(selectedId) }

    val back = {
        if (selectedId != null) selectedId = null else onClose()
    }
    BackHandler(onBack = back)

    val locale = LocalConfiguration.current.locales[0]
    val noData = stringResource(R.string.history_no_data)

    val dateTimeFormat = remember(locale) {
        DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM,
            DateFormat.SHORT,
            locale
        )
    }

    val timeFormat = remember(locale) {
        DateFormat.getTimeInstance(
            DateFormat.SHORT,
            locale
        )
    }

    fun date(value: Long?) =
        value?.let { dateTimeFormat.format(Date(it)) } ?: noData

    fun time(value: Long?) =
        value?.let { timeFormat.format(Date(it)) } ?: noData


    fun elapsedStr(value: Long?): String {
        if (value == null) return noData
        val seconds = value / 1000
        return String.format(locale, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
    }

    pendingDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { if (!deleting) pendingDelete = null },
            title = { Text(stringResource(R.string.history_delete)) },
            text = { Column {
                Text(stringResource(R.string.history_delete_message,
                    date(state.rides.find { it.session.id == id }?.session?.startTimeEpochMillis)))
                if (deleteFailed) Text(stringResource(R.string.history_delete_failed), color = MaterialTheme.colorScheme.error)
            } },
            confirmButton = { TextButton(enabled = !deleting, onClick = {
                deleteFailed = false
                onDelete(id) { success ->
                    if (success) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        pendingDelete = null
                        if (selectedId == id) selectedId = null
                    } else deleteFailed = true
                }
            }) { Text(stringResource(if (deleting) R.string.history_deleting else R.string.history_delete)) } },
            dismissButton = { TextButton(enabled = !deleting, onClick = { pendingDelete = null }) {
                Text(stringResource(R.string.erg_cancel))
            } }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(if (selectedId == null) R.string.history_title else R.string.history_detail),
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    backupControls()
                    if (selectedId != null && state.rides.any { it.session.id == selectedId }) {
                        TextButton(enabled = !deleting, onClick = { deleteFailed = false; pendingDelete = selectedId }) {
                            Text(stringResource(R.string.history_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                navigationIcon = {
                    if (selectedId != null) {
                        IconButton(
                            onClick = { selectedId = null }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Crossfade(targetState = selectedId, animationSpec = tween(180), label = "HistoryContent", modifier = Modifier.padding(innerPadding)) { currentSelectedId ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when {
                    state.loading -> item { LoadingView(R.string.history_loading) }

                    state.failed -> item {
                        ErrorView(R.string.history_failed, onRetry, R.string.history_retry)
                    }

                    currentSelectedId != null -> {
                        val entry = state.rides.find { it.session.id == currentSelectedId }
                        if (entry == null) {
                            item { Text(stringResource(R.string.history_missing)) }
                        } else {
                            val ride = entry.session
                            val detail = charts.takeIf { it.sessionId == currentSelectedId }
                            val completed = ride.status == StoredRideStatus.COMPLETED

                            // 1. 精简战报头卡（结果导向，与下方传感器矩阵零重复）
                            item {
                                val heroAccent = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                RideLabCard(Modifier.fillMaxWidth(), accentGlow = heroAccent) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = date(ride.startTimeEpochMillis),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${time(ride.startTimeEpochMillis)} – ${time(ride.endTimeEpochMillis)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (onAskAi != null && completed) {
                                                FilledTonalButton(
                                                    onClick = { onAskAi(ride.id, date(ride.startTimeEpochMillis)) },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier.heightIn(min = 36.dp)
                                                ) {
                                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(stringResource(R.string.ai_review_ride_action),
                                                        style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                            FilledTonalButton(
                                                enabled = !exporting && !deleting,
                                                onClick = { onExport(ride.id, ride.startTimeEpochMillis) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.heightIn(min = 36.dp)
                                            ) {
                                                Text(stringResource(if (exporting) R.string.csv_exporting else R.string.csv_export),
                                                    style = MaterialTheme.typography.labelMedium)
                                            }
                                        }

                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column {
                                                Text(stringResource(R.string.history_duration),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(
                                                    elapsedStr(ride.durationMillis),
                                                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                            StatusPill(
                                                stringResource(if (completed) R.string.history_completed else R.string.history_aborted),
                                                active = completed,
                                                activeColor = heroAccent
                                            )
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                                        // 2x2 宏观训练结果网格（NP / TSS / IF / 热量）
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            CompactMetricBox(
                                                stringResource(R.string.analytics_np),
                                                detail?.analytics?.np?.let { stringResource(R.string.history_watts, it) } ?: noData,
                                                MaterialTheme.colorScheme.primary,
                                                Modifier.weight(1f)
                                            )
                                            CompactMetricBox(
                                                stringResource(R.string.analytics_tss),
                                                detail?.analytics?.tss?.let { stringResource(R.string.analytics_score, it) } ?: noData,
                                                MaterialTheme.colorScheme.primary,
                                                Modifier.weight(1f)
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            CompactMetricBox(
                                                stringResource(R.string.analytics_if),
                                                detail?.analytics?.intensityFactor?.let { stringResource(R.string.analytics_ratio, it) } ?: noData,
                                                MaterialTheme.colorScheme.primary,
                                                Modifier.weight(1f)
                                            )
                                            CompactMetricBox(
                                                stringResource(R.string.energy_title),
                                                detail?.insights?.energyEstimate?.let { stringResource(R.string.energy_kcal, it.kcal) } ?: noData,
                                                com.isaac.ridelab.ui.theme.RideColors.cadence,
                                                Modifier.weight(1f),
                                                subtitle = detail?.insights?.energyEstimate?.let {
                                                    stringResource(R.string.energy_range, it.lowerKcal, it.upperKcal)
                                                }
                                            )
                                        }
                                        // 轻量食物换算横条直接内嵌，省掉一整张能量大卡
                                        detail?.insights?.energyEstimate?.let {
                                            DetailFoodStrip(detail.insights)
                                        }
                                    }
                                }
                            }

                            when {
                                detail?.failed == true -> item {
                                    ErrorView(R.string.chart_failed, { onLoadCharts(currentSelectedId) }, R.string.history_retry)
                                }
                                detail?.data == null -> item { LoadingView(R.string.history_loading) }
                                else -> {
                                    // 2. 多轨联动遥测工作台（可多选叠加 + 共享游标 HUD + 3列传感器对比矩阵）
                                    item { DetailTelemetryPanel(entry, detail) }
                                    // 3. 训练分布二合一（功率区间 | 踏频分布）
                                    item { DetailDistributionPanel(detail.powerAnalysis, detail.insights) }
                                    // 4. 峰值能力二合一（交互式 PDC 曲线 + 最佳功率/PR 双向联动）
                                    detail.powerAnalysis?.let { analysis ->
                                        item { PowerPeakPanel(analysis, ride.bodyWeightKg) }
                                    }
                                    // 5. 录制技术信息（默认折叠单行）
                                    item { DetailRecordingInfo(entry, detail.insights) }
                                    item { Spacer(Modifier.height(24.dp)) }
                                }
                            }
                        }
                    }

                    state.rides.isEmpty() -> item {
                        HistoryEmptyState()
                    }

                    // 列表展示
                    else -> {
                        val year = groups.firstOrNull { it.year == selectedYear } ?: groups.first()
                        val month = year.months.firstOrNull { it.month == selectedMonth } ?: year.months.first()
                        item(key = "history-filters") {
                            HistoryFilterBar(groups, year.year, month.month, month.rides.size, locale,
                                selectYear = { value ->
                                    selectedYear = value
                                    selectedMonth = groups.first { it.year == value }.months.first().month
                                }, selectMonth = { selectedMonth = it })
                        }
                        items(month.rides, key = { "ride-${it.session.id}" }) { entry ->
                            HistoryRideRow(entry, date(entry.session.startTimeEpochMillis),
                                elapsedStr(entry.session.durationMillis), deleting, Modifier.animateItem(),
                                open = { selectedId = entry.session.id },
                                delete = { deleteFailed = false; pendingDelete = entry.session.id })
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun HistoryRideRow(entry: com.isaac.ridelab.data.model.RideHistoryEntry,
    date: String, duration: String, deleting: Boolean, modifier: Modifier,
    open: () -> Unit, delete: () -> Unit) {
    val completed = entry.session.status == StoredRideStatus.COMPLETED
    val accent = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    RideLabCard(modifier.fillMaxWidth(), onClick = open) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(Modifier.size(width = 4.dp, height = 16.dp), CircleShape, color = accent) {}
            Text(date, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            StatusPill(stringResource(if (completed) R.string.history_completed else R.string.history_aborted),
                active = completed, activeColor = accent)
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(enabled = !deleting, onClick = { menu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.history_more_actions),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.history_delete),
                        color = MaterialTheme.colorScheme.error) }, enabled = !deleting,
                        onClick = { menu = false; delete() })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(duration, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HistoryListMetric(Icons.Rounded.Bolt, entry.averagePower?.let {
                stringResource(R.string.history_watts, it)
            } ?: stringResource(R.string.value_placeholder), Modifier.weight(1f), MaterialTheme.colorScheme.primary)
            HistoryListMetric(Icons.Rounded.Favorite, entry.averageHeartRate?.let {
                stringResource(R.string.history_bpm, it)
            } ?: stringResource(R.string.value_placeholder), Modifier.weight(1f), com.isaac.ridelab.ui.theme.RideColors.heartRate)
        }
    }
}

@Composable
private fun HistoryListMetric(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String,
    modifier: Modifier, color: androidx.compose.ui.graphics.Color) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.08f)
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
            Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
        }
    }
}

// ========== 通用基础组件 ==========

@Composable
private fun HistoryFilterBar(groups: List<HistoryYear>, year: Int, month: Int, count: Int,
    locale: java.util.Locale, selectYear: (Int) -> Unit, selectMonth: (Int) -> Unit) {
    var yearMenu by remember { mutableStateOf(false) }
    var monthMenu by remember { mutableStateOf(false) }
    val months = groups.first { it.year == year }.months
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            FilterChip(selected = true, onClick = { yearMenu = true },
                label = { Text(stringResource(R.string.history_group_year, year)) },
                trailingIcon = { Icon(Icons.Rounded.ExpandMore, contentDescription = null) })
            DropdownMenu(yearMenu, onDismissRequest = { yearMenu = false }) {
                groups.forEach { option -> DropdownMenuItem(
                    text = { Text(stringResource(R.string.history_group_year, option.year)) },
                    onClick = { yearMenu = false; selectYear(option.year) }) }
            }
        }
        Box {
            FilterChip(selected = true, onClick = { monthMenu = true },
                label = { Text(Month.of(month).getDisplayName(TextStyle.FULL, locale)) },
                trailingIcon = { Icon(Icons.Rounded.ExpandMore, contentDescription = null) })
            DropdownMenu(monthMenu, onDismissRequest = { monthMenu = false }) {
                months.forEach { option -> DropdownMenuItem(
                    text = { Text(Month.of(option.month).getDisplayName(TextStyle.FULL, locale)) },
                    onClick = { monthMenu = false; selectMonth(option.month) }) }
            }
        }
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.history_group_count, count),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HistoryEmptyState() {
    RideLabCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.DirectionsBike, contentDescription = null,
                        modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.ui_history_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun LoadingView(textRes: Int) {
    RideLabCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            Text(stringResource(textRes), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ErrorView(textRes: Int, onRetry: () -> Unit, retryTextRes: Int) {
    RideLabCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null,
                modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.error)
            Text(stringResource(textRes), color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            FilledTonalButton(onClick = onRetry) {
                Text(stringResource(retryTextRes))
            }
        }
    }
}
