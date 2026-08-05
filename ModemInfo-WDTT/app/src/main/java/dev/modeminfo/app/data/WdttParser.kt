package dev.modeminfo.app.data

import dev.modeminfo.app.model.WdttImportData
import dev.modeminfo.app.model.WdttStatus
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object WdttParser {
    private val hashPattern = Regex("^[A-Za-z0-9_-]{10,}$")
    private val vkPattern = Regex("(?:https?://)?(?:m\\.)?vk\\.(?:com|ru)/call/join/([^?#/]+)", RegexOption.IGNORE_CASE)

    fun status(raw: String): WdttStatus {
        val values = raw.lineSequence().mapNotNull { line ->
            val split = line.indexOf('=')
            if (split <= 0) null else line.substring(0, split) to line.substring(split + 1).trim()
        }.toMap()
        fun bool(key: String) = values[key] == "1" || values[key].equals("true", true)
        return WdttStatus(
            installed = bool("installed"),
            enabled = bool("enabled"),
            autostart = bool("autostart"),
            state = values["state"].orEmpty().ifBlank { "stopped" },
            peer = values["peer"].orEmpty().ifBlank { "—" },
            workersActive = values["workers_active"]?.toIntOrNull() ?: 0,
            workersConfigured = values["workers_configured"]?.toIntOrNull() ?: 9,
            rxBytes = values["rx"]?.toLongOrNull() ?: 0,
            txBytes = values["tx"]?.toLongOrNull() ?: 0,
            turnRttMs = values["turn_rtt_ms"]?.toDoubleOrNull(),
            dtlsMs = values["dtls_ms"]?.toDoubleOrNull(),
            latestHandshake = values["latest_handshake"]?.toLongOrNull() ?: 0,
            hashCount = values["hash_count"]?.toIntOrNull() ?: 0,
            hashesUsed = values["hashes_used"]?.toIntOrNull() ?: 0,
            obfs = values["obfs"].orEmpty().ifBlank { "audio" },
            mtu = values["mtu"]?.toIntOrNull() ?: 1380,
            captchaMode = values["captcha_mode"].orEmpty().ifBlank { "auto" },
            captchaUrl = values["captcha_url"].orEmpty(),
            podkopIntegration = bool("pk_enabled"),
            podkopState = values["pk_state"].orEmpty().ifBlank { "disabled" },
            podkopMode = values["pk_mode"].orEmpty().ifBlank { "proxy" },
            podkopRunning = bool("pk_podkop_running"),
            singBoxRunning = bool("pk_singbox_running"),
            loopGuard = bool("pk_guard"),
            guardPackets = values["pk_guard_packets"]?.toLongOrNull() ?: 0,
            guardBytes = values["pk_guard_bytes"]?.toLongOrNull() ?: 0,
            modemIp = values["pk_modem_ip"].orEmpty(),
            vpnIp = values["pk_vpn_ip"].orEmpty(),
        )
    }

    fun decodeLink(value: String): WdttImportData {
        val text = value.trim()
        require(text.startsWith("wdtt://", ignoreCase = true)) { "Ссылка должна начинаться с wdtt://" }
        val decoded = runCatching {
            String(Base64.getDecoder().decode(text.substringAfter("://").filterNot(Char::isWhitespace)), StandardCharsets.UTF_8)
        }.getOrElse { throw IllegalArgumentException("Некорректная Base64-часть WDTT-ссылки") }
        val data = runCatching { Json.parseToJsonElement(decoded).jsonObject }
            .getOrElse { throw IllegalArgumentException("Не удалось разобрать WDTT-ссылку") }
        require(data["vpn"]?.jsonPrimitive?.contentOrNull == "wdtt-in") { "Ссылка предназначена не для WDTT-клиента" }
        val host = data["ip"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val port = data["dtls"]?.jsonPrimitive?.intOrNull ?: 0
        val password = data["pass"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val hashes = extractHashes(data["hash"]?.jsonPrimitive?.contentOrNull.orEmpty())
        require(host.matches(Regex("^[A-Za-z0-9.:-]+$"))) { "Некорректный адрес WDTT-сервера" }
        require(port in 1..65535) { "Некорректный DTLS-порт" }
        require(password.isNotBlank() && !password.contains(Regex("[\\r\\n]"))) { "В ссылке отсутствует пароль" }
        val peer = if (host.contains(':') && !host.startsWith("[")) "[$host]:$port" else "$host:$port"
        return WdttImportData(data["name"]?.jsonPrimitive?.contentOrNull.orEmpty(), peer, password, hashes)
    }

    fun extractHashes(value: String): List<String> = value.split(Regex("[\\s,]+"))
        .mapNotNull { item ->
            if (item.isBlank()) return@mapNotNull null
            val raw = vkPattern.find(item)?.groupValues?.get(1) ?: item
            val hash = runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)
            require(hashPattern.matches(hash)) { "Не удалось получить хэш из: $item" }
            hash
        }.distinct().also { require(it.isNotEmpty()) { "Вставьте хотя бы одну ссылку VK" } }

    fun captchaToken(value: String): String {
        val text = value.trim()
        val raw = Regex("[?&#]success_token=([^&#]+)").find(text)?.groupValues?.get(1) ?: text
        val token = runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)
        require(token.isNotBlank() && token.length <= 4096 && !token.contains(Regex("[\\r\\n]"))) { "Некорректный токен капчи" }
        return token
    }
}
