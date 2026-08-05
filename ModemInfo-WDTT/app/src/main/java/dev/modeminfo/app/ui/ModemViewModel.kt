package dev.modeminfo.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.modeminfo.app.data.ModemAction
import dev.modeminfo.app.data.PodkopAction
import dev.modeminfo.app.data.RouterConfig
import dev.modeminfo.app.data.RouterConfigStore
import dev.modeminfo.app.data.SshRouterRepository
import dev.modeminfo.app.data.WdttAction
import dev.modeminfo.app.model.ModemSnapshot
import dev.modeminfo.app.model.PodkopDiagnostics
import dev.modeminfo.app.model.PodkopStatus
import dev.modeminfo.app.model.SmsInbox
import dev.modeminfo.app.model.SignalPoint
import dev.modeminfo.app.model.TrafficDetails
import dev.modeminfo.app.model.WdttSettings
import dev.modeminfo.app.model.WdttStatus
import dev.modeminfo.app.model.demoSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ModemUiState(
    val snapshot: ModemSnapshot = demoSnapshot(),
    val history: List<SignalPoint> = demoHistory(),
    val loading: Boolean = false,
    val configured: Boolean = false,
    val demo: Boolean = true,
    val error: String? = null,
    val showSettings: Boolean = false,
    val routerName: String = "Мобильная сеть",
    val oledTheme: Boolean = false,
    val showTrafficDetails: Boolean = false,
    val trafficDetailsLoading: Boolean = false,
    val trafficDetails: TrafficDetails = TrafficDetails(),
    val showPodkop: Boolean = false,
    val podkopLoading: Boolean = false,
    val podkopStatus: PodkopStatus = PodkopStatus(),
    val podkopDiagnostics: PodkopDiagnostics? = null,
    val podkopLogs: String = "",
    val showWdtt: Boolean = false,
    val wdttLoading: Boolean = false,
    val wdttStatus: WdttStatus = WdttStatus(),
    val wdttLogs: String = "",
    val showMessages: Boolean = false,
    val smsLoading: Boolean = false,
    val smsInbox: SmsInbox = SmsInbox(),
    val ussdResponse: String = "",
)

class ModemViewModel(application: Application) : AndroidViewModel(application) {
    private val store = RouterConfigStore(application)
    private val repository = SshRouterRepository()
    private val _state = MutableStateFlow(ModemUiState())
    val state: StateFlow<ModemUiState> = _state.asStateFlow()
    private var config: RouterConfig? = store.load()
    private var pollingJob: Job? = null
    private var wdttPollingJob: Job? = null

    init {
        if (config != null) {
            _state.value = _state.value.copy(
                configured = true,
                demo = false,
                routerName = config!!.displayName.ifBlank { config!!.host },
                oledTheme = config!!.oledTheme,
            )
            startPolling()
        }
    }

    fun openSettings() { _state.value = _state.value.copy(showSettings = true) }
    fun closeSettings() { _state.value = _state.value.copy(showSettings = false) }
    fun currentConfig() = config

    fun saveConfig(value: RouterConfig) {
        config = value
        store.save(value)
        _state.value = _state.value.copy(
            showSettings = false,
            configured = true,
            demo = false,
            routerName = value.displayName.ifBlank { value.host },
            oledTheme = value.oledTheme,
        )
        startPolling()
    }

    fun refresh() = viewModelScope.launch { loadSnapshot() }

    fun runAction(action: ModemAction) = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(loading = true, error = null)
        runCatching { repository.action(current, action) }
            .onSuccess { applyResult(it.snapshot, it.fingerprint) }
            .onFailure { _state.value = _state.value.copy(loading = false, error = friendlyError(it)) }
    }

    fun dismissError() { _state.value = _state.value.copy(error = null) }

    fun openTrafficDetails() {
        _state.value = _state.value.copy(showTrafficDetails = true, trafficDetailsLoading = true)
        val current = config ?: run {
            _state.value = _state.value.copy(trafficDetailsLoading = false)
            return
        }
        viewModelScope.launch {
            runCatching { repository.trafficDetails(current) }
                .onSuccess { details ->
                    _state.value = _state.value.copy(trafficDetails = details, trafficDetailsLoading = false)
                }
                .onFailure { error ->
                    _state.value = _state.value.copy(trafficDetailsLoading = false, error = friendlyError(error))
                }
        }
    }

    fun closeTrafficDetails() {
        _state.value = _state.value.copy(showTrafficDetails = false)
    }

    fun openPodkop() {
        _state.value = _state.value.copy(showPodkop = true)
        refreshPodkop()
    }

    fun closePodkop() { _state.value = _state.value.copy(showPodkop = false) }

    fun refreshPodkop() = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(podkopLoading = true, error = null)
        runCatching { repository.podkopStatus(current) }
            .onSuccess { _state.value = _state.value.copy(podkopStatus = it, podkopLoading = false) }
            .onFailure { _state.value = _state.value.copy(podkopLoading = false, error = friendlyError(it)) }
    }

    fun runPodkopAction(action: PodkopAction) = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(podkopLoading = true, error = null)
        runCatching { repository.podkopAction(current, action) }
            .onSuccess { _state.value = _state.value.copy(podkopStatus = it, podkopLoading = false) }
            .onFailure { _state.value = _state.value.copy(podkopLoading = false, error = friendlyError(it)) }
    }

    fun runPodkopDiagnostics() = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(podkopLoading = true, podkopDiagnostics = null, error = null)
        runCatching { repository.podkopDiagnostics(current) }
            .onSuccess { _state.value = _state.value.copy(podkopDiagnostics = it, podkopLoading = false) }
            .onFailure { _state.value = _state.value.copy(podkopLoading = false, error = friendlyError(it)) }
    }

    fun loadPodkopLogs(singBox: Boolean) = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(podkopLoading = true, podkopLogs = "", error = null)
        runCatching { repository.podkopLogs(current, singBox) }
            .onSuccess { _state.value = _state.value.copy(podkopLogs = it, podkopLoading = false) }
            .onFailure { _state.value = _state.value.copy(podkopLoading = false, error = friendlyError(it)) }
    }

    fun openWdtt() {
        _state.value = _state.value.copy(showWdtt = true)
        refreshWdtt()
        wdttPollingJob?.cancel()
        wdttPollingJob = viewModelScope.launch {
            while (isActive) {
                delay(3_000)
                loadWdttStatus(silent = true)
            }
        }
    }

    fun closeWdtt() {
        wdttPollingJob?.cancel()
        wdttPollingJob = null
        _state.value = _state.value.copy(showWdtt = false)
    }

    fun refreshWdtt() = viewModelScope.launch { loadWdttStatus(silent = false) }

    fun runWdttAction(action: WdttAction) = viewModelScope.launch {
        mutateWdtt { repository.wdttAction(it, action) }
    }

    fun setWdttAutostart(enabled: Boolean) = viewModelScope.launch {
        mutateWdtt { repository.wdttAutostart(it, enabled) }
    }

    fun setWdttPodkop(enabled: Boolean) = viewModelScope.launch {
        mutateWdtt { repository.wdttPodkop(it, enabled) }
    }

    fun refreshWdttIps() = viewModelScope.launch {
        mutateWdtt { repository.wdttRefreshIps(it) }
    }

    fun importWdtt(link: String) = viewModelScope.launch {
        mutateWdtt { repository.wdttImport(it, link) }
    }

    fun addWdttHashes(links: String) = viewModelScope.launch {
        mutateWdtt { repository.wdttAddHashes(it, links) }
    }

    fun saveWdttSettings(value: WdttSettings) = viewModelScope.launch {
        mutateWdtt { repository.wdttSettings(it, value) }
    }

    fun submitWdttCaptcha(value: String) = viewModelScope.launch {
        mutateWdtt { repository.wdttCaptchaToken(it, value) }
    }

    fun loadWdttLogs() = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(wdttLoading = true, error = null)
        runCatching { repository.wdttLogs(current) }
            .onSuccess { _state.value = _state.value.copy(wdttLogs = it, wdttLoading = false) }
            .onFailure { _state.value = _state.value.copy(wdttLoading = false, error = friendlyError(it)) }
    }

    fun openMessages() {
        _state.value = _state.value.copy(showMessages = true)
        refreshMessages()
    }

    fun closeMessages() { _state.value = _state.value.copy(showMessages = false) }

    fun refreshMessages() = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(smsLoading = true, error = null)
        runCatching { repository.smsInbox(current) }
            .onSuccess { _state.value = _state.value.copy(smsInbox = it, smsLoading = false) }
            .onFailure { _state.value = _state.value.copy(smsLoading = false, error = friendlyError(it)) }
    }

    fun deleteSms(indices: List<Int>) = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(smsLoading = true, error = null)
        runCatching { repository.deleteSms(current, indices) }
            .onSuccess { _state.value = _state.value.copy(smsInbox = it, smsLoading = false) }
            .onFailure { _state.value = _state.value.copy(smsLoading = false, error = friendlyError(it)) }
    }

    fun deleteAllSms() = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(smsLoading = true, error = null)
        runCatching { repository.deleteAllSms(current) }
            .onSuccess { _state.value = _state.value.copy(smsInbox = it, smsLoading = false) }
            .onFailure { _state.value = _state.value.copy(smsLoading = false, error = friendlyError(it)) }
    }

    fun runUssd(code: String) = viewModelScope.launch {
        val current = config ?: return@launch
        _state.value = _state.value.copy(smsLoading = true, ussdResponse = "", error = null)
        runCatching { repository.ussd(current, code) }
            .onSuccess { response -> _state.value = _state.value.copy(ussdResponse = response.ifBlank { "Пустой ответ оператора" }, smsLoading = false) }
            .onFailure { _state.value = _state.value.copy(smsLoading = false, error = friendlyError(it)) }
    }

    private fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            while (isActive) {
                loadSnapshot()
                loadWdttStatus(silent = true)
                delay(10_000)
            }
        }
    }

    private suspend fun loadSnapshot() {
        val current = config ?: return
        _state.value = _state.value.copy(loading = true, error = null)
        runCatching { repository.snapshot(current) }
            .onSuccess { applyResult(it.snapshot, it.fingerprint) }
            .onFailure { _state.value = _state.value.copy(loading = false, error = friendlyError(it)) }
    }

    private suspend fun loadWdttStatus(silent: Boolean) {
        val current = config ?: return
        if (!silent) _state.value = _state.value.copy(wdttLoading = true, error = null)
        runCatching { repository.wdttStatus(current) }
            .onSuccess { _state.value = _state.value.copy(wdttStatus = it, wdttLoading = false) }
            .onFailure {
                _state.value = _state.value.copy(wdttLoading = false)
                if (!silent) _state.value = _state.value.copy(error = friendlyError(it))
            }
    }

    private suspend fun mutateWdtt(block: suspend (RouterConfig) -> WdttStatus) {
        val current = config ?: return
        _state.value = _state.value.copy(wdttLoading = true, error = null)
        runCatching { block(current) }
            .onSuccess { _state.value = _state.value.copy(wdttStatus = it, wdttLoading = false) }
            .onFailure { _state.value = _state.value.copy(wdttLoading = false, error = friendlyError(it)) }
    }

    private fun applyResult(snapshot: ModemSnapshot, fingerprint: String) {
        if (config?.hostFingerprint.isNullOrBlank() && fingerprint.isNotBlank()) {
            config = config?.copy(hostFingerprint = fingerprint)?.also(store::save)
        }
        val point = snapshot.signal.rsrp?.let { SignalPoint(snapshot.timestamp, it) }
        val history = (_state.value.history.takeLast(29) + listOfNotNull(point))
        _state.value = _state.value.copy(snapshot = snapshot, history = history, loading = false, demo = false, error = null)
    }

    private fun friendlyError(error: Throwable): String = when {
        error.message?.contains("verification", true) == true -> "Ключ роутера изменился. Проверьте fingerprint в настройках."
        error.message?.contains("authenticate", true) == true -> "Не удалось войти: проверьте логин и пароль."
        else -> error.message ?: "Не удалось связаться с роутером"
    }
}

private fun demoHistory(): List<SignalPoint> {
    val now = System.currentTimeMillis() / 1000
    val values = listOf(-91.0, -89.0, -92.0, -87.0, -86.0, -84.0, -85.0, -82.0, -84.0, -83.0, -84.0)
    return values.mapIndexed { index, value -> SignalPoint(now - (values.lastIndex - index) * 10L, value) }
}
