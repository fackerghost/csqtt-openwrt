package dev.modeminfo.app.data

import dev.modeminfo.app.model.DiagnosticLine
import dev.modeminfo.app.model.DiagnosticSection
import dev.modeminfo.app.model.DiagnosticSeverity
import dev.modeminfo.app.model.PodkopDiagnostics

object PodkopParser {
    private val ansi = Regex("\\u001B\\[[;\\d]*[A-Za-z]")

    fun running(value: String): Boolean? {
        val text = clean(value).lowercase()
        if (text.contains(Regex("not running|stopped|inactive|failed|не запущен|остановлен"))) return false
        if (text.contains(Regex("running|active|started|запущен|работает"))) return true
        return null
    }

    fun jsonFlag(value: String, key: String): Boolean? {
        val match = Regex("\"${Regex.escape(key)}\"\\s*:\\s*(1|0|true|false)", RegexOption.IGNORE_CASE)
            .find(clean(value))?.groupValues?.get(1)?.lowercase() ?: return null
        return match == "1" || match == "true"
    }

    fun version(value: String): String = Regex("\\d+\\.\\d+(?:\\.\\d+)?")
        .find(clean(value))?.value ?: "—"

    fun diagnostics(raw: String): PodkopDiagnostics {
        val normalized = clean(raw).replace(
            Regex("⚠️?\\s*Additional marking rules found:", RegexOption.IGNORE_CASE),
            "✅ Обнаружен Zapret",
        )
        val chunks = normalized.lines()
            .filterNot { it.trim().startsWith("root@") || it.contains("Global check run") }
            .joinToString("\n")
            .split(Regex("━{5,}"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val system = chunks.firstOrNull { it.contains("System info", true) }
            ?.lines()?.drop(1)?.map(::stripMarker)?.filter { it.isNotBlank() }.orEmpty()

        val sections = chunks.mapNotNull(::parseSection)
        return PodkopDiagnostics(system, sections.distinctBy { it.title })
    }

    private fun parseSection(chunk: String): DiagnosticSection? {
        val lines = chunk.lines().map { it.trim() }.filter { it.isNotBlank() }
        val title = when {
            lines.firstOrNull()?.contains("DNS status", true) == true -> "DNS проверки"
            lines.firstOrNull()?.contains("Sing-box status", true) == true -> "Sing-box проверки"
            lines.firstOrNull()?.contains("NFT rules status", true) == true -> "Nftables проверки"
            lines.firstOrNull()?.contains("FakeIP status", true) == true -> "FakeIP проверки"
            lines.firstOrNull()?.contains("Outbound", true) == true -> "Outbounds проверки"
            else -> return null
        }
        val diagnosticLines = lines.drop(1).mapNotNull { line ->
            when {
                line.startsWith("✅") -> DiagnosticLine(stripMarker(line), DiagnosticSeverity.OK)
                line.startsWith("⚠") -> DiagnosticLine(stripMarker(line), DiagnosticSeverity.WARNING)
                line.startsWith("❌") -> DiagnosticLine(stripMarker(line), DiagnosticSeverity.ERROR)
                else -> null // nft/config dumps are deliberately not exposed
            }
        }
        val severity = when {
            diagnosticLines.any { it.severity == DiagnosticSeverity.ERROR } -> DiagnosticSeverity.ERROR
            diagnosticLines.any { it.severity == DiagnosticSeverity.WARNING } -> DiagnosticSeverity.WARNING
            diagnosticLines.isNotEmpty() -> DiagnosticSeverity.OK
            else -> DiagnosticSeverity.INFO
        }
        return DiagnosticSection(title, severity, diagnosticLines)
    }

    private fun clean(value: String) = value.replace(ansi, "").replace("\r", "")
    private fun stripMarker(value: String) = value.trim().replace(Regex("^[^\\p{L}\\p{N}/]+"), "").trim()
}
