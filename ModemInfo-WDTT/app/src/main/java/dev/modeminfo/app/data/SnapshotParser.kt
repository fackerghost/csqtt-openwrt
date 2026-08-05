package dev.modeminfo.app.data

import dev.modeminfo.app.model.ModemSnapshot
import dev.modeminfo.app.model.SignalMetrics
import dev.modeminfo.app.model.TrafficMetrics
import dev.modeminfo.app.model.TrafficDetails
import dev.modeminfo.app.model.TrafficEntry
import java.time.YearMonth
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object SnapshotParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val numeric = Regex("-?[0-9]+(?:\\.[0-9]+)?")

    fun parse3gInfo(raw3gInfo: String, rawVnStat: String): ModemSnapshot {
        val source = json.parseToJsonElement(extractJson(raw3gInfo)).jsonObject
        val registration = source.text("registration")
        return ModemSnapshot(
            timestamp = System.currentTimeMillis() / 1000,
            operator = source.text("operator_name").ifBlank { "—" },
            accessTechnology = source.text("mode").ifBlank { "LTE" },
            state = if (registration == "1" || registration == "5") "connected" else "disconnected",
            connectionUptimeSeconds = source.text("conn_time_sec").toLongOrNull() ?: 0,
            signal = SignalMetrics(
                quality = source.text("signal").toIntOrNull() ?: 0,
                rsrp = source.number("rsrp"),
                rsrq = source.number("rsrq"),
                sinr = source.number("sinr"),
                rssi = source.number("rssi"),
            ),
            bands = listOf("pband", "s1band", "s2band", "s3band", "s4band")
                .map { source.text(it) }
                .filter { it.isNotBlank() && it != "-" },
            temperatureC = numeric.find(source.text("mtemp"))?.value?.toDoubleOrNull(),
            traffic = parseVnStat(rawVnStat, source.text("rx"), source.text("tx")),
        )
    }

    fun parseTrafficDetails(rawDays: String, rawHours: String): TrafficDetails = TrafficDetails(
        daily = parseTrafficEntries(rawDays, "day", includeTime = false),
        hourly = parseTrafficEntries(rawHours, "hour", includeTime = true),
    )

    private fun parseTrafficEntries(raw: String, period: String, includeTime: Boolean): List<TrafficEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val root = json.parseToJsonElement(extractJson(raw)).jsonObject
            val entries = (root["interfaces"] as? JsonArray)
                ?.firstOrNull().asObject()["traffic"].asObject()[period] as? JsonArray
                ?: JsonArray(emptyList())
            entries.map { item ->
                val entry = item.asObject()
                val date = entry["date"].asObject()
                val day = date.long("day") ?: 0
                val month = date.long("month") ?: 0
                val time = entry["time"].asObject()
                val label = if (includeTime) {
                    "%02d.%02d · %02d:%02d".format(day, month, time.long("hour") ?: 0, time.long("minute") ?: 0)
                } else {
                    "%02d.%02d".format(day, month)
                }
                TrafficEntry(label, entry.long("rx") ?: 0, entry.long("tx") ?: 0)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseVnStat(raw: String, sessionRx: String, sessionTx: String): TrafficMetrics {
        val current = YearMonth.now()
        val fallback = TrafficMetrics(current.toString(), parseHumanBytes(sessionRx), parseHumanBytes(sessionTx))
        if (raw.isBlank()) return fallback
        return runCatching {
            val root = json.parseToJsonElement(extractJson(raw)).jsonObject
            val interfaces = root["interfaces"] as? JsonArray ?: JsonArray(emptyList())
            val months = interfaces.firstOrNull().asObject()["traffic"].asObject()["month"] as? JsonArray
                ?: JsonArray(emptyList())
            val entry = months.firstOrNull { item ->
                val date = item.asObject()["date"].asObject()
                date.long("year") == current.year.toLong() && date.long("month") == current.monthValue.toLong()
            }.asObject()
            if (entry.isEmpty()) fallback else TrafficMetrics(
                month = current.toString(),
                rxBytes = entry.long("rx") ?: 0,
                txBytes = entry.long("tx") ?: 0,
            )
        }.getOrDefault(fallback)
    }

    private fun parseHumanBytes(value: String): Long {
        val match = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*([KMGT]?i?B)", RegexOption.IGNORE_CASE).find(value)
            ?: return 0
        val amount = match.groupValues[1].toDoubleOrNull() ?: return 0
        val factor = when (match.groupValues[2].uppercase()) {
            "KIB" -> 1_024.0
            "MIB" -> 1_048_576.0
            "GIB" -> 1_073_741_824.0
            "TIB" -> 1_099_511_627_776.0
            "KB" -> 1_000.0
            "MB" -> 1_000_000.0
            "GB" -> 1_000_000_000.0
            "TB" -> 1_000_000_000_000.0
            else -> 1.0
        }
        return (amount * factor).toLong()
    }

    private fun extractJson(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        require(start >= 0 && end > start) { "Command returned no JSON" }
        return raw.substring(start, end + 1)
    }

    private fun JsonObject.text(key: String): String =
        get(key)?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.number(key: String): Double? =
        numeric.find(text(key))?.value?.toDoubleOrNull()

    private fun JsonObject.long(key: String): Long? = get(key)?.jsonPrimitive?.longOrNull
    private fun JsonElement?.asObject(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap())
}
