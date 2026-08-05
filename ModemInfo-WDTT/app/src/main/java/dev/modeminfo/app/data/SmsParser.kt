package dev.modeminfo.app.data

import dev.modeminfo.app.model.SmsMessage
import dev.modeminfo.app.model.SmsStorage
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object SmsParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val dateFormat = DateTimeFormatter.ofPattern("MM/dd/yy HH:mm:ss")

    fun messages(raw: String): List<SmsMessage> {
        val root = runCatching { json.parseToJsonElement(extractJson(raw)).jsonObject }.getOrNull() ?: return emptyList()
        val parts = (root["msg"] as? JsonArray).orEmpty().mapNotNull { item ->
            val value = item as? JsonObject ?: return@mapNotNull null
            SmsPart(
                index = value.int("index") ?: return@mapNotNull null,
                sender = value.text("sender").ifBlank { "Неизвестный отправитель" },
                timestamp = value.text("timestamp"),
                reference = value.int("reference"),
                part = value.int("part") ?: 1,
                total = value.int("total") ?: 1,
                content = value.text("content"),
            )
        }
        return parts.groupBy { part ->
            if (part.total > 1 && part.reference != null) "${part.sender}|${part.timestamp}|${part.reference}"
            else "single|${part.index}"
        }.values.map { group ->
            val first = group.first()
            SmsMessage(
                indices = group.map { it.index }.sorted(),
                sender = first.sender,
                timestamp = first.timestamp,
                content = group.sortedBy { it.part }.joinToString("") { it.content }.trim(),
                receivedAt = parseTime(first.timestamp),
            )
        }.sortedWith(compareByDescending<SmsMessage> { it.receivedAt }.thenByDescending { it.indices.maxOrNull() })
    }

    fun storage(raw: String): SmsStorage {
        val match = Regex("Storage type:\\s*([^,]+),\\s*used:\\s*(\\d+),\\s*total:\\s*(\\d+)", RegexOption.IGNORE_CASE)
            .find(raw) ?: return SmsStorage()
        return SmsStorage(match.groupValues[1].trim(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
    }

    fun ussdResponse(raw: String): String {
        val text = raw.trim()
        val patterns = listOf(
            Regex("(?is).*new reply from network:\\s*['\"](.*)['\"]\\s*$"),
            Regex("(?is).*successfully initiated USSD:\\s*['\"](.*)['\"]\\s*$"),
            Regex("(?is).*response:\\s*['\"](.*)['\"]\\s*$"),
        )
        return patterns.firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1)?.trim() }
            ?.takeIf { it.isNotBlank() }
            ?: text
    }

    private fun parseTime(value: String): Long = runCatching {
        LocalDateTime.parse(value, dateFormat).atZone(ZoneId.systemDefault()).toEpochSecond()
    }.getOrDefault(0)

    private fun extractJson(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        require(start >= 0 && end > start) { "Команда SMS не вернула JSON" }
        return raw.substring(start, end + 1)
    }

    private fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
    private fun JsonObject.int(key: String) = get(key)?.jsonPrimitive?.intOrNull

    private data class SmsPart(
        val index: Int,
        val sender: String,
        val timestamp: String,
        val reference: Int?,
        val part: Int,
        val total: Int,
        val content: String,
    )
}
