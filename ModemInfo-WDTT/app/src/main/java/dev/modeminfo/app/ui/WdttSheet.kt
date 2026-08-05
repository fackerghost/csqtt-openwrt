package dev.modeminfo.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.modeminfo.app.data.WdttAction
import dev.modeminfo.app.model.WdttSettings
import dev.modeminfo.app.model.WdttStatus
import java.text.DecimalFormat
import kotlin.math.max

private val WdttPurple = Color(0xFF7C3AED)
private val WdttBlue = Color(0xFF2563EB)
private val WdttGreen = Color(0xFF2DD4A0)
private val WdttAmber = Color(0xFFF6B94A)
private val WdttRed = Color(0xFFFF5B70)

private data class WdttStateVisual(val title: String, val color: Color)

private fun wdttState(state: String, handshake: Boolean): WdttStateVisual {
    if (handshake) return WdttStateVisual("WireGuard работает", WdttGreen)
    return when (state) {
        "starting" -> WdttStateVisual("Запуск WDTT…", WdttBlue)
        "connecting" -> WdttStateVisual("Подключение к TURN…", WdttBlue)
        "captcha_requested" -> WdttStateVisual("Требуется капча", WdttAmber)
        "captcha_passed" -> WdttStateVisual("Капча пройдена", Color(0xFF22D3EE))
        "wg_config_ready" -> WdttStateVisual("TURN подключён", Color(0xFF22D3EE))
        "wg_starting" -> WdttStateVisual("Запуск WireGuard…", WdttPurple)
        "wg_up" -> WdttStateVisual("Ожидание handshake…", WdttPurple)
        "wg_error" -> WdttStateVisual("Ошибка WireGuard", WdttRed)
        "error" -> WdttStateVisual("Ошибка подключения", WdttRed)
        else -> WdttStateVisual("Остановлен", Color(0xFF94A3B8))
    }
}

@Composable
fun WdttCompactCard(status: WdttStatus, loading: Boolean, onClick: () -> Unit) {
    val visual = wdttState(status.state, status.wireGuardReady)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(23.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, WdttPurple.copy(alpha = .45f)),
    ) {
        Box(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(Color(0xFF181334), Color(0xFF1D285B), Color(0xFF164E63)))
            ).padding(18.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color.White.copy(alpha = .10f), shape = RoundedCornerShape(13.dp)) {
                        Icon(Icons.Default.VpnLock, null, Modifier.padding(10.dp), tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("WDTT VPN", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(status.peer, color = Color(0xFFBAC7E8), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    else StatusPill(visual.title, visual.color)
                }
                Spacer(Modifier.height(15.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactMetric("TURN", "${status.workersActive}/${status.workersConfigured}", Modifier.weight(1f))
                    CompactMetric("WG", if (status.wireGuardReady) "Online" else "—", Modifier.weight(1f))
                    CompactMetric("Трафик", formatBytes(status.trafficBytes), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CompactMetric(label: String, value: String, modifier: Modifier) {
    Surface(modifier, color = Color.White.copy(alpha = .07f), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(label, color = Color(0xFF93A4CE), style = MaterialTheme.typography.labelSmall)
            Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WdttSheet(
    state: ModemUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (WdttAction) -> Unit,
    onAutostart: (Boolean) -> Unit,
    onPodkop: (Boolean) -> Unit,
    onRefreshIps: () -> Unit,
    onImport: (String) -> Unit,
    onAddHashes: (String) -> Unit,
    onSettings: (WdttSettings) -> Unit,
    onCaptchaToken: (String) -> Unit,
    onLogs: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(tab) { if (tab == 2) onLogs() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.96f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("WDTT VPN", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("TURN-реле и WireGuard", color = MaterialTheme.colorScheme.secondary)
                }
                if (state.wdttLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                IconButton(onClick = onRefresh, enabled = !state.wdttLoading) { Icon(Icons.Default.Refresh, "Обновить") }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Закрыть") }
            }
            Spacer(Modifier.height(10.dp))
            PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                listOf("Главная", "Настройки", "Журнал").forEachIndexed { index, title ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
                }
            }
            when (tab) {
                0 -> WdttOverview(state.wdttStatus, state.wdttLoading, onAction, onAutostart, onPodkop, onRefreshIps, onCaptchaToken)
                1 -> WdttConfiguration(state.wdttStatus, state.wdttLoading, onImport, onAddHashes, onSettings)
                else -> WdttLogs(state.wdttLogs, state.wdttLoading, onLogs)
            }
        }
    }
}

@Composable
private fun WdttOverview(
    status: WdttStatus,
    loading: Boolean,
    onAction: (WdttAction) -> Unit,
    onAutostart: (Boolean) -> Unit,
    onPodkop: (Boolean) -> Unit,
    onRefreshIps: () -> Unit,
    onCaptchaToken: (String) -> Unit,
) {
    val visual = wdttState(status.state, status.wireGuardReady)
    LazyColumn(
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF24113F), Color(0xFF312E81), Color(0xFF164E63)))).padding(20.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Защищённый туннель", color = Color(0xFFDCE5FF), style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(4.dp))
                                Text(visual.title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(status.peer, color = Color(0xFFBEC9EB), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            StatusOrb(visual.color)
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Button(
                                onClick = { onAction(if (status.enabled) WdttAction.STOP else WdttAction.START) },
                                enabled = !loading,
                                colors = ButtonDefaults.buttonColors(containerColor = if (status.enabled) WdttRed else WdttGreen, contentColor = Color(0xFF08131C)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(if (status.enabled) Icons.Default.StopCircle else Icons.Default.PlayCircle, null)
                                Spacer(Modifier.width(7.dp)); Text(if (status.enabled) "Отключить" else "Подключить", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { onAction(WdttAction.RESTART) }, enabled = !loading) {
                                Icon(Icons.Default.RestartAlt, null); Spacer(Modifier.width(6.dp)); Text("Перезапуск")
                            }
                        }
                    }
                }
            }
        }
        item { WdttStages(status) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WdttMetric("TURN-воркеры", "${status.workersActive} / ${status.workersConfigured}", "активно / настроено", Icons.Default.CloudSync, Modifier.weight(1f))
                WdttMetric("Трафик", formatBytes(status.trafficBytes), "↓ ${formatBytes(status.rxBytes)} · ↑ ${formatBytes(status.txBytes)}", Icons.Default.DataUsage, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WdttMetric("TURN RTT", status.turnRttMs?.let { "${it.toInt()} мс" } ?: "—", "до relay-сервера", Icons.Default.Speed, Modifier.weight(1f))
                WdttMetric("WireGuard", handshakeText(status.latestHandshake), "последний handshake", Icons.Default.Key, Modifier.weight(1f))
            }
        }
        item {
            SettingsSwitchCard("Автозапуск WDTT", "Подключаться после загрузки роутера", status.autostart, loading, onAutostart)
        }
        item {
            SettingsSwitchCard(
                "Интеграция с Podkop",
                podkopModeText(status),
                status.podkopIntegration,
                loading,
                onPodkop,
            )
        }
        item { PodkopHealthCard(status) }
        item { IpCard(status, loading, onRefreshIps) }
        if (status.captchaRequested) item { CaptchaCard(status, loading, onCaptchaToken) }
        item {
            Text(
                "WDTT исключён из перехвата Podkop. При отключении сначала восстанавливается Proxy, затем удаляется WireGuard-интерфейс.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }
}

private fun podkopModeText(status: WdttStatus): String = when {
    !status.podkopRunning -> "Podkop не запущен"
    status.podkopState == "returning_proxy" -> "Возврат на Proxy…"
    status.podkopState == "switching_vpn" -> "Переход на VPN через WDTT…"
    status.podkopState == "vpn" || status.podkopMode == "vpn" -> "VPN через wdtt_wg"
    status.enabled && status.podkopIntegration && status.podkopState == "waiting" -> "Ожидание WireGuard"
    else -> "Proxy через sing-box"
}

@Composable
private fun WdttStages(status: WdttStatus) {
    val active = when {
        status.wireGuardReady -> 3
        status.state in setOf("wg_config_ready", "wg_starting", "wg_up") -> 2
        status.state in setOf("captcha_requested", "captcha_passed") -> 1
        status.enabled -> 0
        else -> -1
    }
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Text("Этапы подключения", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("TURN", "Капча", "WireGuard", "Готово").forEachIndexed { index, title ->
                    Surface(
                        Modifier.weight(1f),
                        color = when { index < active -> WdttGreen.copy(alpha = .14f); index == active -> WdttPurple.copy(alpha = .20f); else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f) },
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, if (index == active) WdttPurple.copy(alpha = .65f) else MaterialTheme.colorScheme.outline.copy(alpha = .18f)),
                    ) { Text(title, Modifier.padding(vertical = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
private fun WdttMetric(title: String, value: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(15.dp)) {
            Icon(icon, null, tint = WdttPurple, modifier = Modifier.size(21.dp))
            Spacer(Modifier.height(9.dp)); Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsSwitchCard(title: String, subtitle: String, checked: Boolean, loading: Boolean, onChange: (Boolean) -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
            Switch(checked = checked, onCheckedChange = onChange, enabled = !loading)
        }
    }
}

@Composable
private fun PodkopHealthCard(status: WdttStatus) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF312E81).copy(alpha = .15f)), border = BorderStroke(1.dp, WdttPurple.copy(alpha = .35f))) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Shield, null, tint = WdttPurple); Spacer(Modifier.width(8.dp)); Text("Podkop", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HealthChip("Podkop", status.podkopRunning, Modifier.weight(1f))
                HealthChip("sing-box", status.singBoxRunning, Modifier.weight(1f))
                HealthChip("Защита", status.loopGuard, Modifier.weight(1f))
            }
            Text("${status.guardPackets} пакетов · ${formatBytes(status.guardBytes)} защищено от петли", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun HealthChip(title: String, ok: Boolean, modifier: Modifier) {
    Surface(modifier, color = (if (ok) WdttGreen else WdttRed).copy(alpha = .11f), shape = RoundedCornerShape(11.dp)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(if (ok) WdttGreen else WdttRed, CircleShape)); Spacer(Modifier.width(7.dp)); Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun IpCard(status: WdttStatus, loading: Boolean, onRefresh: () -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Проверка внешних IP", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                IconButton(onClick = onRefresh, enabled = !loading) { Icon(Icons.Default.Refresh, "Обновить IP") }
            }
            IpLine("IP модема", status.modemIp.ifBlank { "Не определён" }, "api.ipify.org")
            Spacer(Modifier.height(9.dp))
            IpLine("IP VPN", status.vpnIp.ifBlank { "VPN не подключён" }, "showip.net · wdtt_wg")
        }
    }
}

@Composable
private fun IpLine(title: String, value: String, source: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Text(value, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = WdttGreen, style = MaterialTheme.typography.titleMedium)
            Text(source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun CaptchaCard(status: WdttStatus, loading: Boolean, onSubmit: (String) -> Unit) {
    var token by remember { mutableStateOf("") }
    val context = LocalContext.current
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = WdttAmber.copy(alpha = .10f)), border = BorderStroke(1.dp, WdttAmber.copy(alpha = .45f))) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.VerifiedUser, null, tint = WdttAmber); Spacer(Modifier.width(8.dp)); Text("Требуется капча VK", fontWeight = FontWeight.Bold) }
            Text("Откройте проверку, затем вставьте success_token или итоговый URL.", Modifier.padding(vertical = 9.dp), style = MaterialTheme.typography.bodySmall)
            if (status.captchaUrl.isNotBlank()) Button(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(status.captchaUrl))) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.OpenInBrowser, null); Spacer(Modifier.width(7.dp)); Text("Открыть капчу") }
            OutlinedTextField(token, { token = it }, label = { Text("Токен или URL результата") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { onSubmit(token); token = "" }, enabled = !loading && token.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Передать токен WDTT") }
        }
    }
}

@Composable
private fun WdttConfiguration(
    status: WdttStatus,
    loading: Boolean,
    onImport: (String) -> Unit,
    onAddHashes: (String) -> Unit,
    onSettings: (WdttSettings) -> Unit,
) {
    var link by remember { mutableStateOf("") }
    var vkLinks by remember { mutableStateOf("") }
    var workers by remember(status.workersConfigured) { mutableIntStateOf(status.workersConfigured) }
    var mtu by remember(status.mtu) { mutableStateOf(status.mtu.toString()) }
    var obfs by remember(status.obfs) { mutableStateOf(status.obfs) }
    var captcha by remember(status.captchaMode) { mutableStateOf(status.captchaMode) }
    LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ConfigCard("Импорт WDTT-ссылки", "Сервер, DTLS-порт, пароль и хэши заполнятся автоматически.", Icons.Default.Link) {
                OutlinedTextField(link, { link = it }, label = { Text("wdtt://…") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                Spacer(Modifier.height(9.dp)); Button(onClick = { onImport(link); link = "" }, enabled = !loading && link.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Импортировать") }
            }
        }
        item {
            ConfigCard("Добавить ссылки VK", "Сохраняется только хэш после /call/join/. Сейчас: ${status.hashCount}.", Icons.Default.AddLink) {
                OutlinedTextField(vkLinks, { vkLinks = it }, label = { Text("https://vk.com/call/join/…") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                Spacer(Modifier.height(9.dp)); Button(onClick = { onAddHashes(vkLinks); vkLinks = "" }, enabled = !loading && vkLinks.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Добавить хэши") }
            }
        }
        item {
            ConfigCard("Параметры туннеля", "Рекомендуемый профиль WH3000 Pro: 9 воркеров, Audio, MTU 1380.", Icons.Default.Tune) {
                Text("TURN-воркеры", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(9, 18, 27, 36).forEachIndexed { index, value ->
                        SegmentedButton(selected = workers == value, onClick = { workers = value }, shape = SegmentedButtonDefaults.itemShape(index, 4)) { Text(value.toString()) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(mtu, { mtu = it.filter(Char::isDigit).take(4) }, label = { Text("MTU 1280–1500") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp)); Text("RTP-маскировка", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(obfs == "audio", { obfs = "audio" }, { Text("Audio") }); FilterChip(obfs == "video", { obfs = "video" }, { Text("Video") }) }
                Text("Режим капчи", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("auto" to "Авто", "rjs" to "RJS", "wv" to "Ручная").forEach { (value, title) -> FilterChip(captcha == value, { captcha = value }, { Text(title) }) }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onSettings(WdttSettings(workers, mtu.toIntOrNull() ?: 1380, obfs, captcha)) },
                    enabled = !loading && (mtu.toIntOrNull() ?: 0) in 1280..1500,
                    modifier = Modifier.fillMaxWidth(),
                ) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(7.dp)); Text("Сохранить настройки") }
            }
        }
    }
}

@Composable
private fun ConfigCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(17.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = WdttPurple); Spacer(Modifier.width(9.dp)); Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
            Text(subtitle, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            content()
        }
    }
}

@Composable
private fun WdttLogs(logs: String, loading: Boolean, onRefresh: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Журнал WDTT", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text("TURN, DTLS, WireGuard и Podkop", color = MaterialTheme.colorScheme.secondary) }
            IconButton(onClick = onRefresh, enabled = !loading) { Icon(Icons.Default.Refresh, "Обновить") }
        }
        Spacer(Modifier.height(12.dp))
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1020), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, WdttPurple.copy(alpha = .35f))) {
            SelectionContainer {
                Text(
                    logs.ifBlank { "Журнал WDTT пока пуст." },
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
                    color = Color(0xFFD8E2FF),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable private fun StatusPill(text: String, color: Color) = Surface(color = color.copy(alpha = .16f), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, color.copy(alpha = .35f))) { Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(8.dp).background(color, CircleShape)); Spacer(Modifier.width(6.dp)); Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1) } }
@Composable private fun StatusOrb(color: Color) = Box(Modifier.size(52.dp).background(color.copy(alpha = .16f), CircleShape).padding(13.dp).background(color, CircleShape))

private fun formatBytes(value: Long): String {
    var number = max(0, value).toDouble(); val units = listOf("Б", "КБ", "МБ", "ГБ", "ТБ"); var index = 0
    while (number >= 1024 && index < units.lastIndex) { number /= 1024; index++ }
    return (if (index == 0) number.toLong().toString() else DecimalFormat(if (number < 10) "0.00" else "0.0").format(number)) + " " + units[index]
}

private fun handshakeText(epoch: Long): String {
    if (epoch <= 0) return "Нет handshake"
    val seconds = max(0, System.currentTimeMillis() / 1000 - epoch)
    return when { seconds < 60 -> "$seconds сек"; seconds < 3600 -> "${seconds / 60} мин"; else -> "${seconds / 3600} ч" }
}
