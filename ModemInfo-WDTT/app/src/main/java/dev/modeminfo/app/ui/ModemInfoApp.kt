package dev.modeminfo.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.modeminfo.app.BuildConfig
import dev.modeminfo.app.data.ModemAction
import dev.modeminfo.app.data.PodkopAction
import dev.modeminfo.app.data.RouterConfig
import dev.modeminfo.app.model.ModemSnapshot
import dev.modeminfo.app.model.DiagnosticSection
import dev.modeminfo.app.model.DiagnosticSeverity
import dev.modeminfo.app.model.PodkopStatus
import dev.modeminfo.app.model.SmsMessage
import dev.modeminfo.app.model.SignalPoint
import dev.modeminfo.app.model.TrafficDetails
import dev.modeminfo.app.model.TrafficEntry
import dev.modeminfo.app.ui.theme.ModemInfoTheme
import java.text.DecimalFormat
import kotlin.math.roundToInt

@Composable
fun ModemInfoApp(vm: ModemViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    ModemInfoTheme(oled = state.oledTheme) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Dashboard(state, vm::refresh, vm::openSettings, vm::runAction, vm::openTrafficDetails, vm::openPodkop, vm::openWdtt, vm::openMessages)
            if (state.showSettings) {
                ConnectionDialog(vm.currentConfig(), vm::closeSettings, vm::saveConfig)
            }
            if (state.showTrafficDetails) {
                TrafficDetailsSheet(
                    snapshot = state.snapshot,
                    details = state.trafficDetails,
                    loading = state.trafficDetailsLoading,
                    onDismiss = vm::closeTrafficDetails,
                )
            }
            if (state.showPodkop) {
                PodkopSheet(
                    state = state,
                    onDismiss = vm::closePodkop,
                    onRefresh = vm::refreshPodkop,
                    onAction = vm::runPodkopAction,
                    onDiagnostics = vm::runPodkopDiagnostics,
                    onLogs = vm::loadPodkopLogs,
                )
            }
            if (state.showWdtt) {
                WdttSheet(
                    state = state,
                    onDismiss = vm::closeWdtt,
                    onRefresh = vm::refreshWdtt,
                    onAction = vm::runWdttAction,
                    onAutostart = vm::setWdttAutostart,
                    onPodkop = vm::setWdttPodkop,
                    onRefreshIps = vm::refreshWdttIps,
                    onImport = vm::importWdtt,
                    onAddHashes = vm::addWdttHashes,
                    onSettings = vm::saveWdttSettings,
                    onCaptchaToken = vm::submitWdttCaptcha,
                    onLogs = vm::loadWdttLogs,
                )
            }
            if (state.showMessages) {
                MessagesSheet(
                    state = state,
                    onDismiss = vm::closeMessages,
                    onRefresh = vm::refreshMessages,
                    onDelete = vm::deleteSms,
                    onDeleteAll = vm::deleteAllSms,
                    onUssd = vm::runUssd,
                )
            }
            state.error?.let { message ->
                Snackbar(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp),
                    action = { TextButton(onClick = vm::dismissError) { Text("OK") } },
                ) { Text(message) }
            }
        }
    }
}

@Composable
private fun Dashboard(
    state: ModemUiState,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onAction: (ModemAction) -> Unit,
    onTrafficDetails: () -> Unit,
    onPodkop: () -> Unit,
    onWdtt: () -> Unit,
    onMessages: () -> Unit,
) {
    CompositionLocalProvider(LocalOverscrollFactory provides null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 52.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { AppHeader(state, onRefresh, onSettings) }
            if (state.demo) item { DemoNotice(onSettings) }
            item { SignalHero(state.snapshot) }
            item { WdttCompactCard(state.wdttStatus, state.wdttLoading, onWdtt) }
            item { SignalChart(state.history) }
            item { MetricGrid(state.snapshot) }
            item { TrafficCard(state.snapshot, onTrafficDetails) }
            item { BandsCard(state.snapshot.bands) }
            item { MessagesEntryCard(onMessages) }
            item { ControlCard(state.loading, onAction, onPodkop, onWdtt) }
        }
    }
}

@Composable
private fun MessagesEntryCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .38f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = .12f), shape = CircleShape) {
                Icon(Icons.Default.Sms, null, Modifier.padding(11.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Сообщения", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("SMS и USSD-команды", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Icon(Icons.Default.ChevronRight, "Открыть", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
@Composable
private fun AppHeader(state: ModemUiState, onRefresh: () -> Unit, onSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("MODEMINFO · ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                state.routerName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (state.configured) {
                Text(
                    "Автообновление · 10 секунд",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        if (state.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        FilledIconButton(
            onClick = onRefresh,
            enabled = state.configured && !state.loading,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Color.White,
                contentColor = Color.Black,
                disabledContainerColor = Color.White.copy(alpha = .35f),
                disabledContentColor = Color.Black.copy(alpha = .55f),
            ),
        ) {
            Icon(Icons.Default.Refresh, "Обновить")
        }
        FilledTonalIconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Настройки") }
    }
}

@Composable
private fun DemoNotice(onSettings: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = .10f), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Демонстрационный режим", fontWeight = FontWeight.SemiBold)
                Text("Подключите OpenWrt, чтобы увидеть реальные данные", style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onSettings) { Text("Подключить") }
        }
    }
}

@Composable
private fun SignalHero(snapshot: ModemSnapshot) {
    val connected = snapshot.state.lowercase() == "connected"
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .45f)),
    ) {
        Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF12372D), Color(0xFF0D1916)))).padding(22.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).background(if (connected) Color(0xFF58E6B0) else Color.Gray, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(if (connected) "В СЕТИ" else snapshot.state.uppercase(), style = MaterialTheme.typography.labelLarge,
                        color = if (connected) MaterialTheme.colorScheme.primary else Color.Gray)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.SignalCellularAlt, null, tint = MaterialTheme.colorScheme.primary)
                }
                if (connected) {
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Соединение · ${formatUptime(snapshot.connectionUptimeSeconds)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(snapshot.operator, style = MaterialTheme.typography.displaySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(snapshot.accessTechnology, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(snapshot.signal.rsrp?.roundToInt()?.toString() ?: "—", style = MaterialTheme.typography.displaySmall)
                    Text(" dBm RSRP", modifier = Modifier.padding(bottom = 6.dp), color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.weight(1f))
                    Text("${snapshot.signal.quality}%", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun SignalChart(points: List<SignalPoint>) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp)) {
            Row {
                Text("Уровень сигнала", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text("последние 5 минут", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.height(18.dp))
            val lineColor = MaterialTheme.colorScheme.primary
            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = .25f)
            Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                repeat(4) { y -> drawLine(gridColor, Offset(0f, size.height * y / 3), Offset(size.width, size.height * y / 3), 1f) }
                if (points.size > 1) {
                    val values = points.map { it.rsrp }
                    val min = minOf(-120.0, values.minOrNull() ?: -120.0)
                    val max = maxOf(-60.0, values.maxOrNull() ?: -60.0)
                    val coords = values.mapIndexed { index, value ->
                        Offset(size.width * index / values.lastIndex, (size.height * (1 - (value - min) / (max - min))).toFloat())
                    }
                    val fill = Path().apply {
                        moveTo(coords.first().x, size.height); lineTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, size.height); close()
                    }
                    drawPath(fill, Brush.verticalGradient(listOf(lineColor.copy(alpha = .30f), Color.Transparent)))
                    val path = Path().apply { moveTo(coords.first().x, coords.first().y); coords.drop(1).forEach { lineTo(it.x, it.y) } }
                    drawPath(path, lineColor, style = Stroke(5f, cap = StrokeCap.Round))
                }
            }
        }
    }
}

@Composable
private fun MetricGrid(snapshot: ModemSnapshot) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("RSRQ", snapshot.signal.rsrq?.let { "$it dB" } ?: "—", Icons.Default.Equalizer, Modifier.weight(1f))
        MetricCard("SINR", snapshot.signal.sinr?.let { "$it dB" } ?: "—", Icons.Default.Speed, Modifier.weight(1f))
        MetricCard("Температура", snapshot.temperatureC?.let { "${it.roundToInt()}°C" } ?: "—", Icons.Default.DeviceThermostat, Modifier.weight(1f))
    }
}

@Composable
private fun MetricCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .7f))) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(16.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
        }
    }
}

@Composable
private fun TrafficCard(snapshot: ModemSnapshot, onClick: () -> Unit) {
    val traffic = snapshot.traffic
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DataUsage, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Трафик за месяц", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text(traffic.month, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.ChevronRight, "Подробнее", tint = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.height(20.dp))
            Text(formatBytes(traffic.totalBytes), style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(14.dp))
            Row {
                TrafficDirection("Получено", traffic.rxBytes, Icons.Default.SouthWest, Modifier.weight(1f))
                TrafficDirection("Отправлено", traffic.txBytes, Icons.Default.NorthEast, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrafficDetailsSheet(
    snapshot: ModemSnapshot,
    details: TrafficDetails,
    loading: Boolean,
    onDismiss: () -> Unit,
) {
    var showHours by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Text("Подробный трафик", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "За месяц · ${formatBytes(snapshot.traffic.totalBytes)}",
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = !showHours,
                    onClick = { showHours = false },
                    label = { Text("По дням") },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, null, Modifier.size(18.dp)) },
                )
                FilterChip(
                    selected = showHours,
                    onClick = { showHours = true },
                    label = { Text("По часам") },
                    leadingIcon = { Icon(Icons.Default.Schedule, null, Modifier.size(18.dp)) },
                )
            }
            Spacer(Modifier.height(12.dp))
            if (loading) {
                Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val entries = if (showHours) details.hourly else details.daily
                if (entries.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Text("vnStat ещё не накопил данные", color = MaterialTheme.colorScheme.secondary)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(entries, key = { it.label }) { entry -> TrafficEntryRow(entry) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrafficEntryRow(entry: TrafficEntry) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.label, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "↓ ${formatBytes(entry.rxBytes)}   ↑ ${formatBytes(entry.txBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Text(formatBytes(entry.totalBytes), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun TrafficDirection(label: String, bytes: Long, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.width(8.dp))
        Column { Text(formatBytes(bytes), fontWeight = FontWeight.SemiBold); Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
    }
}

@Composable
private fun BandsCard(bands: List<String>) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp)) {
            Text("Активные диапазоны", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(14.dp))
            if (bands.isEmpty()) Text("ModemManager не сообщил диапазоны", color = MaterialTheme.colorScheme.secondary)
            else bands.forEach { band ->
                Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = .10f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CellTower, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp)); Text(band, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlCard(loading: Boolean, onAction: (ModemAction) -> Unit, onPodkop: () -> Unit, onWdtt: () -> Unit) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp)) {
            Text("Управление модемом", style = MaterialTheme.typography.titleMedium)
            Text("Команды выполняются через защищённый SSH", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedButton(onClick = { onAction(ModemAction.ENABLE) }, enabled = !loading, modifier = Modifier.weight(1f)) { Text("Включить") }
                OutlinedButton(onClick = { onAction(ModemAction.DISABLE) }, enabled = !loading, modifier = Modifier.weight(1f)) { Text("Выключить") }
            }
            Spacer(Modifier.height(9.dp))
            Button(onClick = { onAction(ModemAction.RESET) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.RestartAlt, null); Spacer(Modifier.width(8.dp)); Text("Перезапустить модем")
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = onPodkop,
                enabled = !loading,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = .09f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .45f)),
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Podkop", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Управление Podkop и sing-box", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Icon(Icons.Default.ChevronRight, "Открыть", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = onWdtt,
                enabled = !loading,
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF4338CA).copy(alpha = .13f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = .55f)),
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VpnLock, null, tint = Color(0xFF8B5CF6))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("WDTT VPN", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("TURN, WireGuard, капча и интеграция с Podkop", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Icon(Icons.Default.ChevronRight, "Открыть", tint = Color(0xFF8B5CF6))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PodkopSheet(
    state: ModemUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (PodkopAction) -> Unit,
    onDiagnostics: () -> Unit,
    onLogs: (Boolean) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.94f)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Podkop", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text("Маршрутизация и sing-box", color = MaterialTheme.colorScheme.secondary)
                }
                if (state.podkopLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                IconButton(onClick = onRefresh, enabled = !state.podkopLoading) { Icon(Icons.Default.Refresh, "Обновить") }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Закрыть") }
            }
            Spacer(Modifier.height(12.dp))
            StatusOverview(state.podkopStatus)
            PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                listOf("Управление", "Диагностика", "Логи").forEachIndexed { index, title ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
                }
            }
            when (tab) {
                0 -> PodkopManagement(state.podkopLoading, onAction)
                1 -> PodkopDiagnosticsView(state, onDiagnostics)
                else -> PodkopLogsView(state, onLogs)
            }
        }
    }
}

@Composable
private fun StatusOverview(status: PodkopStatus) {
    Surface(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .45f)),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ServiceStatus("Podkop", status.podkopVersion, status.podkopRunning, Modifier.weight(1f))
            ServiceStatus("sing-box", status.singBoxVersion, status.singBoxRunning, Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun ServiceStatus(name: String, version: String, running: Boolean?, modifier: Modifier) {
    val works = running == true
    val color = if (works) Color(0xFF35CF8B) else Color(0xFFFF4D67)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .background(color.copy(alpha = .20f), CircleShape)
                    .padding(3.dp)
                    .background(color, CircleShape)
            )
            Spacer(Modifier.width(7.dp))
            Text(name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(
            if (works) "Работает" else "Не работает",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
        Text(
            "Версия $version",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessagesSheet(
    state: ModemUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: (List<Int>) -> Unit,
    onDeleteAll: () -> Unit,
    onUssd: (String) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<SmsMessage?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.94f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Сообщения", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                }
                if (state.smsLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                IconButton(onClick = onRefresh, enabled = !state.smsLoading && tab == 0) { Icon(Icons.Default.Refresh, "Обновить") }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Закрыть") }
            }
            Spacer(Modifier.height(10.dp))
            PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("SMS") }, icon = { Icon(Icons.Default.Sms, null) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("USSD") }, icon = { Icon(Icons.Default.Dialpad, null) })
            }
            if (tab == 0) {
                SmsInboxView(
                    state = state,
                    onOpen = { selected = it },
                    onDeleteAll = { confirmDeleteAll = true },
                )
            } else {
                UssdView(state.smsLoading, state.ussdResponse, onUssd)
            }
        }
    }
    selected?.let { message ->
        AlertDialog(
            onDismissRequest = { selected = null },
            icon = { Icon(Icons.Default.Markunread, null) },
            title = { Text(message.sender) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(message.timestamp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(14.dp))
                    Text(message.content, color = MaterialTheme.colorScheme.onSurface)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onDelete(message.indices); selected = null },
                    enabled = !state.smsLoading,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(6.dp)); Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Закрыть") } },
        )
    }
    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            icon = { Icon(Icons.Default.DeleteSweep, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Удалить все SMS?") },
            text = { Text("Все сообщения будут безвозвратно удалены из памяти SIM-карты.") },
            confirmButton = {
                Button(
                    onClick = { confirmDeleteAll = false; onDeleteAll() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Удалить все") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun SmsInboxView(
    state: ModemUiState,
    onOpen: (SmsMessage) -> Unit,
    onDeleteAll: () -> Unit,
) {
    val storage = state.smsInbox.storage
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SimCard, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Память SIM", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("${storage.used} из ${storage.total} сообщений", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        TextButton(onClick = onDeleteAll, enabled = storage.used > 0 && !state.smsLoading) { Text("Очистить", color = MaterialTheme.colorScheme.error) }
                    }
                    if (storage.total > 0) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { storage.used.toFloat() / storage.total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        if (state.smsInbox.messages.isEmpty() && !state.smsLoading) {
            item {
                Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Drafts, null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(10.dp))
                        Text("Сообщений нет", color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
        items(state.smsInbox.messages, key = { it.indices.joinToString("-") }) { message ->
            Card(
                onClick = { onOpen(message) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(17.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.Top) {
                    Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = .12f), shape = CircleShape) {
                        Icon(Icons.Default.Email, null, Modifier.padding(9.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(message.sender, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Text(message.timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(message.content, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun UssdView(loading: Boolean, response: String, onUssd: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    val valid = code.matches(Regex("[0-9*#]{2,32}"))
    val scrollState = rememberScrollState()
    LaunchedEffect(response) {
        if (response.isNotBlank()) scrollState.animateScrollTo(0)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(scrollState).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Быстрые команды Yota", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Button(onClick = { onUssd("*101#") }, enabled = !loading, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.AccountBalanceWallet, null); Spacer(Modifier.width(6.dp)); Text("Баланс")
            }
            OutlinedButton(onClick = { onUssd("*103#") }, enabled = !loading, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Phone, null); Spacer(Modifier.width(6.dp)); Text("Мой номер")
            }
        }
        if (response.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = .08f),
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .45f)),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Ответ оператора", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(response, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        OutlinedTextField(
            value = code,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            label = { Text("USSD-код") },
            placeholder = { Text("Например, *101#") },
            singleLine = true,
            readOnly = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            leadingIcon = { Icon(Icons.Default.Dialpad, null) },
            trailingIcon = {
                IconButton(onClick = { if (code.isNotEmpty()) code = code.dropLast(1) }, enabled = code.isNotEmpty()) {
                    Icon(Icons.Default.Backspace, "Удалить символ")
                }
            },
        )
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .28f)),
        ) {
            Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("*", "0", "#"),
                ).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { symbol ->
                            val accent = symbol == "*" || symbol == "#"
                            Surface(
                                onClick = { if (code.length < 32) code += symbol },
                                modifier = Modifier.size(68.dp),
                                shape = CircleShape,
                                color = if (accent) MaterialTheme.colorScheme.primary.copy(alpha = .16f)
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (accent) MaterialTheme.colorScheme.primary.copy(alpha = .45f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = .22f),
                                ),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        symbol,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = { code = "" }, enabled = code.isNotEmpty(), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Icon(Icons.Default.Clear, null); Spacer(Modifier.width(7.dp)); Text("Очистить")
                }
            }
        }
        Button(onClick = { onUssd(code) }, enabled = valid && !loading, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Filled.Send, null); Spacer(Modifier.width(8.dp)); Text("Выполнить запрос")
        }
    }
}

@Composable
private fun PodkopManagement(loading: Boolean, onAction: (PodkopAction) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ServiceControls(
            title = "Podkop",
            subtitle = "Сервис маршрутизации трафика",
            loading = loading,
            start = { onAction(PodkopAction.START) },
            stop = { onAction(PodkopAction.STOP) },
            restart = { onAction(PodkopAction.RESTART) },
        )
        ServiceControls(
            title = "sing-box",
            subtitle = "Прокси-ядро Podkop",
            loading = loading,
            start = { onAction(PodkopAction.SING_BOX_START) },
            stop = { onAction(PodkopAction.SING_BOX_STOP) },
            restart = { onAction(PodkopAction.SING_BOX_RESTART) },
        )
        OutlinedButton(
            onClick = { onAction(PodkopAction.RELOAD) }, enabled = !loading, modifier = Modifier.fillMaxWidth(),
        ) { Icon(Icons.Default.Sync, null); Spacer(Modifier.width(8.dp)); Text("Перезагрузить конфигурацию") }
        Button(
            onClick = { onAction(PodkopAction.UPDATE_LISTS) }, enabled = !loading, modifier = Modifier.fillMaxWidth(),
        ) { Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text("Обновить списки доменов") }
    }
}

@Composable
private fun ServiceControls(
    title: String,
    subtitle: String,
    loading: Boolean,
    start: () -> Unit,
    stop: () -> Unit,
    restart: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = start, enabled = !loading, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp)) { Text("Запустить") }
                OutlinedButton(onClick = stop, enabled = !loading, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 5.dp)) { Text("Остановить") }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = restart, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.RestartAlt, null); Spacer(Modifier.width(7.dp)); Text("Перезапустить")
            }
        }
    }
}

@Composable
private fun PodkopDiagnosticsView(state: ModemUiState, onDiagnostics: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Button(onClick = onDiagnostics, enabled = !state.podkopLoading, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Search, null); Spacer(Modifier.width(8.dp)); Text("Запустить диагностику")
            }
        }
        val diagnostics = state.podkopDiagnostics
        if (diagnostics == null && !state.podkopLoading) {
            item {
                Text("Проверим DNS, sing-box, правила nftables, outbounds и FakeIP.", color = MaterialTheme.colorScheme.secondary)
            }
        }
        diagnostics?.let { result ->
            if (result.systemInfo.isNotEmpty()) item { SystemInfoCard(result.systemInfo) }
            items(result.sections, key = { it.title }) { DiagnosticCard(it) }
        }
    }
}

@Composable
private fun SystemInfoCard(lines: List<String>) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text("Система", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
        }
    }
}

@Composable
private fun DiagnosticCard(section: DiagnosticSection) {
    val color = when (section.severity) {
        DiagnosticSeverity.OK -> Color(0xFF35CF8B)
        DiagnosticSeverity.WARNING -> Color(0xFFFFB800)
        DiagnosticSeverity.ERROR -> Color(0xFFFF5D73)
        DiagnosticSeverity.INFO -> MaterialTheme.colorScheme.secondary
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (section.severity == DiagnosticSeverity.OK) Icons.Default.CheckCircle else Icons.Default.Warning,
                    null, tint = color, modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(9.dp))
                Column {
                    Text(section.title, color = color, fontWeight = FontWeight.SemiBold)
                    Text(
                        when (section.severity) { DiagnosticSeverity.OK -> "Проверки пройдены"; DiagnosticSeverity.WARNING -> "Обнаружены предупреждения"; DiagnosticSeverity.ERROR -> "Обнаружены ошибки"; else -> "Информация" },
                        style = MaterialTheme.typography.bodySmall, color = color,
                    )
                }
            }
            section.lines.forEach { line ->
                Spacer(Modifier.height(7.dp))
                Row(Modifier.padding(start = 27.dp)) {
                    Text(if (line.severity == DiagnosticSeverity.OK) "✓" else if (line.severity == DiagnosticSeverity.WARNING) "△" else "×", color = color)
                    Spacer(Modifier.width(8.dp))
                    Text(line.text, style = MaterialTheme.typography.bodySmall, color = color)
                }
            }
        }
    }
}

@Composable
private fun PodkopLogsView(state: ModemUiState, onLogs: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onLogs(false) }, enabled = !state.podkopLoading, modifier = Modifier.weight(1f)) { Text("Podkop") }
            OutlinedButton(onClick = { onLogs(true) }, enabled = !state.podkopLoading, modifier = Modifier.weight(1f)) { Text("sing-box") }
        }
        Spacer(Modifier.height(12.dp))
        Surface(Modifier.fillMaxSize(), color = Color(0xFF08110F), shape = RoundedCornerShape(16.dp)) {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    state.podkopLogs.ifBlank { "Выберите журнал для просмотра" },
                    modifier = Modifier.padding(14.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.podkopLogs.isBlank()) MaterialTheme.colorScheme.secondary else Color(0xFF7FE7BC),
                )
            }
        }
    }
}

@Composable
private fun ConnectionDialog(current: RouterConfig?, onDismiss: () -> Unit, onSave: (RouterConfig) -> Unit) {
    var displayName by remember { mutableStateOf(current?.displayName?.ifBlank { current.host } ?: "WH3000Pro") }
    var oledTheme by remember { mutableStateOf(current?.oledTheme ?: false) }
    var host by remember { mutableStateOf(current?.host ?: "192.168.1.1") }
    var port by remember { mutableStateOf((current?.port ?: 22).toString()) }
    var username by remember { mutableStateOf(current?.username ?: "root") }
    var password by remember { mutableStateOf(current?.password ?: "") }
    var fingerprint by remember { mutableStateOf(current?.hostFingerprint ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Router, null) },
        title = { Text("Подключение к OpenWrt") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(displayName, { displayName = it }, label = { Text("Название роутера") }, singleLine = true)
                OutlinedTextField(host, { host = it }, label = { Text("Адрес роутера") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(port, { port = it.filter(Char::isDigit) }, label = { Text("Порт") }, modifier = Modifier.weight(.35f), singleLine = true)
                    OutlinedTextField(username, { username = it }, label = { Text("Логин") }, modifier = Modifier.weight(.65f), singleLine = true)
                }
                OutlinedTextField(password, { password = it }, label = { Text("Пароль SSH") }, singleLine = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("OLED-тема", style = MaterialTheme.typography.titleMedium)
                        Text("Абсолютно чёрный фон", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Switch(checked = oledTheme, onCheckedChange = { oledTheme = it })
                }
                AnimatedVisibility(fingerprint.isNotBlank()) {
                    OutlinedTextField(fingerprint, { fingerprint = it }, label = { Text("Fingerprint ключа") }, supportingText = { Text("Закреплён после первого подключения") })
                }
                Text("Пароль хранится только на устройстве и шифруется Android Keystore.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        RouterConfig(
                            host = host,
                            port = port.toIntOrNull() ?: 22,
                            username = username,
                            password = password,
                            hostFingerprint = fingerprint,
                            displayName = displayName,
                            oledTheme = oledTheme,
                        )
                    )
                },
                enabled = displayName.isNotBlank() && host.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

private fun formatBytes(bytes: Long): String {
    val gb = bytes / 1_073_741_824.0
    return if (gb >= 1) "${DecimalFormat("0.0").format(gb)} ГБ" else "${DecimalFormat("0").format(bytes / 1_048_576.0)} МБ"
}

private fun formatUptime(seconds: Long): String {
    val days = seconds / 86_400
    val hours = seconds % 86_400 / 3_600
    val minutes = seconds % 3_600 / 60
    val secs = seconds % 60
    return if (days > 0) "$days д ${hours} ч ${minutes} мин" else "%02d:%02d:%02d".format(hours, minutes, secs)
}
