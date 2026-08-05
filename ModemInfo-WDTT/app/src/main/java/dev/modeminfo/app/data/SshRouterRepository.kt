package dev.modeminfo.app.data

import android.util.Base64
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import dev.modeminfo.app.model.ModemSnapshot
import dev.modeminfo.app.model.PodkopDiagnostics
import dev.modeminfo.app.model.PodkopStatus
import dev.modeminfo.app.model.SmsInbox
import dev.modeminfo.app.model.TrafficDetails
import dev.modeminfo.app.model.WdttSettings
import dev.modeminfo.app.model.WdttStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

data class RouterResult(val snapshot: ModemSnapshot, val fingerprint: String)

enum class PodkopAction(val command: String) {
    START("podkop start"), STOP("podkop stop"), RESTART("podkop restart"),
    RELOAD("podkop reload"), UPDATE_LISTS("podkop list_update"),
    SING_BOX_START("/etc/init.d/sing-box start"),
    SING_BOX_STOP("/etc/init.d/sing-box stop"),
    SING_BOX_RESTART("/etc/init.d/sing-box restart"),
}

enum class WdttAction(val command: String) {
    START("start"), STOP("stop"), RESTART("restart"),
}

enum class ModemAction(val argument: String) {
    ENABLE("enable"), DISABLE("disable"), RESET("reset");

    val command: String get() = when (this) {
        ENABLE -> "network=\$(uci -q get '3ginfo.@3ginfo[0].network'); ifup \"\${network:-modem2}\""
        DISABLE -> "network=\$(uci -q get '3ginfo.@3ginfo[0].network'); ifdown \"\${network:-modem2}\""
        RESET -> "info=\$(sh /usr/share/3ginfo-lite/3ginfo.sh); port=\$(printf '%s' \"\$info\" | jsonfilter -e '@.cport'); case \"\$port\" in /dev/ttyUSB*) sms_tool -d \"\$port\" at 'AT+CFUN=1,1' ;; *) exit 2 ;; esac"
    }
}

class SshRouterRepository {
    suspend fun snapshot(config: RouterConfig): RouterResult = withContext(Dispatchers.IO) {
        connect(config) { ssh, fingerprint ->
            RouterResult(readSnapshot(ssh), fingerprint)
        }
    }

    suspend fun action(config: RouterConfig, action: ModemAction): RouterResult = withContext(Dispatchers.IO) {
        connect(config) { ssh, fingerprint ->
            exec(ssh, action.command)
            RouterResult(readSnapshot(ssh), fingerprint)
        }
    }

    suspend fun trafficDetails(config: RouterConfig): TrafficDetails = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            val iface = readModemInterface(session)
            val days = exec(session, "vnstat -i '$iface' --json d 31")
            val hours = exec(session, "vnstat -i '$iface' --json h 24")
            SnapshotParser.parseTrafficDetails(days, hours)
        }
    }

    suspend fun podkopStatus(config: RouterConfig): PodkopStatus = withContext(Dispatchers.IO) {
        connect(config) { session, _ -> readPodkopStatus(session) }
    }

    suspend fun podkopAction(config: RouterConfig, action: PodkopAction): PodkopStatus = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            exec(session, action.command)
            readPodkopStatus(session)
        }
    }

    suspend fun podkopDiagnostics(config: RouterConfig): PodkopDiagnostics = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            val result = execResult(session, "podkop global_check")
            PodkopParser.diagnostics(result.combined)
        }
    }

    suspend fun podkopLogs(config: RouterConfig, singBox: Boolean): String = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            val command = if (singBox) "podkop check_sing_box_logs" else "podkop check_logs"
            execResult(session, command).combined.takeLast(20_000)
        }
    }

    suspend fun wdttStatus(config: RouterConfig): WdttStatus = withContext(Dispatchers.IO) {
        connect(config) { session, _ -> readWdttStatus(session) }
    }

    suspend fun wdttAction(config: RouterConfig, action: WdttAction): WdttStatus = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            exec(session, "/usr/sbin/modeminfo-wdtt ${action.command}")
            readWdttStatus(session)
        }
    }

    suspend fun wdttAutostart(config: RouterConfig, enabled: Boolean): WdttStatus = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            exec(session, "/usr/sbin/modeminfo-wdtt autostart ${if (enabled) "on" else "off"}")
            readWdttStatus(session)
        }
    }

    suspend fun wdttPodkop(config: RouterConfig, enabled: Boolean): WdttStatus = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            exec(session, "/usr/sbin/modeminfo-wdtt podkop ${if (enabled) "on" else "off"}")
            readWdttStatus(session)
        }
    }

    suspend fun wdttRefreshIps(config: RouterConfig): WdttStatus = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            execResult(session, "/usr/sbin/modeminfo-wdtt refresh-ip")
            readWdttStatus(session)
        }
    }

    suspend fun wdttImport(config: RouterConfig, link: String): WdttStatus = withContext(Dispatchers.IO) {
        val data = WdttParser.decodeLink(link)
        connect(config) { session, _ ->
            exec(session, "/usr/sbin/modeminfo-wdtt import ${b64(data.peer)} ${b64(data.password)} ${b64(data.hashes.joinToString(","))}")
            readWdttStatus(session)
        }
    }

    suspend fun wdttAddHashes(config: RouterConfig, links: String): WdttStatus = withContext(Dispatchers.IO) {
        val hashes = WdttParser.extractHashes(links)
        connect(config) { session, _ ->
            exec(session, "/usr/sbin/modeminfo-wdtt add-hashes ${b64(hashes.joinToString(","))}")
            readWdttStatus(session)
        }
    }

    suspend fun wdttSettings(config: RouterConfig, value: WdttSettings): WdttStatus = withContext(Dispatchers.IO) {
        require(value.workers in setOf(9, 18, 27, 36) && value.mtu in 1280..1500)
        require(value.obfs in setOf("audio", "video") && value.captchaMode in setOf("auto", "rjs", "wv"))
        connect(config) { session, _ ->
            exec(session, "/usr/sbin/modeminfo-wdtt settings ${value.workers} ${value.mtu} ${value.obfs} ${value.captchaMode}")
            readWdttStatus(session)
        }
    }

    suspend fun wdttCaptchaToken(config: RouterConfig, value: String): WdttStatus = withContext(Dispatchers.IO) {
        val token = WdttParser.captchaToken(value)
        connect(config) { session, _ ->
            exec(session, "/usr/sbin/modeminfo-wdtt captcha-token ${b64(token)}")
            readWdttStatus(session)
        }
    }

    suspend fun wdttLogs(config: RouterConfig): String = withContext(Dispatchers.IO) {
        connect(config) { session, _ -> execResult(session, "/usr/sbin/modeminfo-wdtt logs").combined.takeLast(24_000) }
    }

    suspend fun smsInbox(config: RouterConfig): SmsInbox = withContext(Dispatchers.IO) {
        connect(config) { session, _ -> readSmsInbox(session) }
    }

    suspend fun deleteSms(config: RouterConfig, indices: List<Int>): SmsInbox = withContext(Dispatchers.IO) {
        require(indices.isNotEmpty() && indices.all { it >= 0 }) { "Некорректный индекс SMS" }
        connect(config) { session, _ ->
            val port = readSmsPort(session)
            indices.distinct().forEach { index -> exec(session, "sms_tool -d '$port' delete $index") }
            readSmsInbox(session, port)
        }
    }

    suspend fun deleteAllSms(config: RouterConfig): SmsInbox = withContext(Dispatchers.IO) {
        connect(config) { session, _ ->
            val port = readSmsPort(session)
            exec(session, "sms_tool -d '$port' delete all")
            readSmsInbox(session, port)
        }
    }

    suspend fun ussd(config: RouterConfig, code: String): String = withContext(Dispatchers.IO) {
        require(code.matches(Regex("[0-9*#]{2,32}"))) { "Разрешены только цифры, * и #" }
        connect(config) { session, _ ->
            val command = "modem=\$(mmcli -L | sed -n 's#.*Modem/\\([0-9][0-9]*\\).*#\\1#p' | head -n1); " +
                "[ -n \"\$modem\" ] || { echo 'ModemManager не обнаружил модем' >&2; exit 2; }; " +
                "mmcli -m \"\$modem\" --3gpp-ussd-cancel >/dev/null 2>&1 || true; " +
                "mmcli -m \"\$modem\" --3gpp-ussd-initiate='$code'"
            val result = execResult(session, command)
            check(result.exitStatus <= 0) { result.stderr.trim().ifBlank { "USSD-запрос завершился с кодом ${result.exitStatus}" } }
            SmsParser.ussdResponse(result.combined)
        }
    }

    private fun readSmsInbox(session: Session, knownPort: String? = null): SmsInbox {
        val port = knownPort ?: readSmsPort(session)
        val messages = exec(session, "sms_tool -d '$port' -j recv")
        val status = runCatching { exec(session, "sms_tool -d '$port' status") }.getOrDefault("")
        return SmsInbox(SmsParser.messages(messages), SmsParser.storage(status))
    }

    private fun readSmsPort(session: Session): String {
        val port = exec(
            session,
            "sh /usr/share/3ginfo-lite/3ginfo.sh | jsonfilter -e '@.cport'"
        ).trim()
        require(port.matches(Regex("/dev/ttyUSB[0-9]+"))) { "3ginfo не вернул подходящий SMS-порт" }
        return port
    }

    private fun readPodkopStatus(session: Session): PodkopStatus {
        val podkop = execResult(session, "podkop get_status").combined
        val singBox = execResult(session, "podkop get_sing_box_status").combined
        return PodkopStatus(
            podkopRunning = PodkopParser.jsonFlag(podkop, "enabled") ?: PodkopParser.running(podkop),
            singBoxRunning = PodkopParser.jsonFlag(singBox, "running") ?: PodkopParser.running(singBox),
            podkopVersion = PodkopParser.version(execResult(session, "podkop show_version").combined),
            singBoxVersion = PodkopParser.version(execResult(session, "podkop show_sing_box_version").combined),
        )
    }

    private fun readWdttStatus(session: Session): WdttStatus {
        val result = execResult(session, "/usr/sbin/modeminfo-wdtt status")
        check(result.exitStatus <= 0) {
            result.stderr.trim().ifBlank { "Компаньон ModemInfo WDTT не установлен на роутере" }
        }
        return WdttParser.status(result.stdout)
    }

    private fun readSnapshot(session: Session): ModemSnapshot {
        val modem = exec(session, "sh /usr/share/3ginfo-lite/3ginfo.sh")
        val iface = readModemInterface(session)
        val traffic = runCatching { exec(session, "vnstat -i '$iface' --json m 1") }.getOrDefault("")
        return SnapshotParser.parse3gInfo(modem, traffic)
    }

    private fun readModemInterface(session: Session): String {
        val iface = exec(
            session,
            "network=\$(uci -q get '3ginfo.@3ginfo[0].network'); ifstatus \"\${network:-modem2}\" | jsonfilter -e '@.l3_device'"
        ).trim()
        require(iface.matches(Regex("[A-Za-z0-9_.:-]+"))) { "Не удалось определить сетевой интерфейс модема" }
        return iface
    }

    private fun <T> connect(config: RouterConfig, block: (Session, String) -> T): T {
        val verifier = PinnedHostKeyRepository(config.hostFingerprint)
        val jsch = JSch().apply { hostKeyRepository = verifier }
        val session = jsch.getSession(config.username, config.host, config.port).apply {
            setPassword(config.password.toByteArray())
            setConfig("StrictHostKeyChecking", "yes")
            setConfig("PreferredAuthentications", "password,keyboard-interactive")
            setConfig("kex", AndroidSshAlgorithms.KEX)
            setConfig("server_host_key", AndroidSshAlgorithms.HOST_KEYS)
            timeout = 60_000
        }
        try {
            session.connect(8_000)
            return block(session, verifier.presentedFingerprint)
        } finally {
            session.disconnect()
        }
    }

    private fun exec(session: Session, command: String): String {
        val result = execResult(session, command)
        check(result.exitStatus <= 0) {
            result.stderr.trim().ifBlank { "Команда завершилась с кодом ${result.exitStatus}" }
        }
        return result.stdout
    }

    private data class CommandResult(val stdout: String, val stderr: String, val exitStatus: Int) {
        val combined: String get() = listOf(stdout, stderr).filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun execResult(session: Session, command: String): CommandResult {
        val channel = session.openChannel("exec") as ChannelExec
        val errors = ByteArrayOutputStream()
        return try {
            channel.setCommand(command)
            channel.setErrStream(errors)
            val stdout = channel.inputStream
            channel.connect(15_000)
            val output = stdout.bufferedReader().readText()
            val deadline = System.nanoTime() + 5_000_000_000L
            while (!channel.isClosed && System.nanoTime() < deadline) {
                Thread.sleep(20)
            }
            val status = channel.exitStatus
            CommandResult(output, errors.toString(Charsets.UTF_8.name()), status)
        } finally {
            channel.disconnect()
        }
    }
}

private fun b64(value: String): String = Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

private class PinnedHostKeyRepository(private val expectedFingerprint: String) : HostKeyRepository {
    var presentedFingerprint: String = ""
        private set

    override fun check(host: String, key: ByteArray): Int {
        presentedFingerprint = fingerprint(key)
        return if (expectedFingerprint.isBlank() ||
            expectedFingerprint.equals(presentedFingerprint, ignoreCase = true)
        ) HostKeyRepository.OK else HostKeyRepository.CHANGED
    }

    override fun add(hostkey: HostKey, ui: UserInfo?) = Unit
    override fun remove(host: String, type: String) = Unit
    override fun remove(host: String, type: String, key: ByteArray) = Unit
    override fun getKnownHostsRepositoryID(): String = "ModemInfo pinned host key"
    override fun getHostKey(): Array<HostKey> = emptyArray()
    override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()

    private fun fingerprint(key: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key)
        return "SHA256:" + Base64.encodeToString(digest, Base64.NO_WRAP or Base64.NO_PADDING)
    }
}

internal object AndroidSshAlgorithms {
    const val KEX = "ecdh-sha2-nistp256,diffie-hellman-group14-sha256,diffie-hellman-group14-sha1"
    const val HOST_KEYS = "ecdsa-sha2-nistp256,rsa-sha2-512,rsa-sha2-256,ssh-rsa,ssh-ed25519"
}
