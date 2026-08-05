package dev.modeminfo.app.data

import dev.modeminfo.app.model.DiagnosticSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PodkopParserTest {
    @Test fun parsesServiceStatusesAndVersions() {
        assertTrue(PodkopParser.running("Podkop is running") == true)
        assertFalse(PodkopParser.running("sing-box service is not running") == true)
        assertEquals("0.7.21", PodkopParser.version("Podkop version: 0.7.21"))
        assertTrue(PodkopParser.jsonFlag("{\"enabled\":1,\"status\":\"enabled\"}", "enabled") == true)
        assertTrue(PodkopParser.jsonFlag("{\"running\":1,\"enabled\":0}", "running") == true)
    }

    @Test fun groupsGlobalCheckAndKeepsWarnings() {
        val raw = """
            🛠️ System info
            🕳️ Podkop: 0.7.21
            ━━━━━━━━━━━━━━━━━━━━━━━
            ➡️ DNS status
            ✅ Main DNS: 77.88.8.8 [udp]
            ━━━━━━━━━━━━━━━━━━━━━━━
            📦 Sing-box status
            ✅ Sing-box installed
            ✅ Sing-box process running
            ━━━━━━━━━━━━━━━━━━━━━━━
            🧱 NFT rules status
            ✅ Table exist
            ⚠️ Additional marking rules found:
            meta mark set 1
            ━━━━━━━━━━━━━━━━━━━━━━━
            ⚠️ Zapret detected
            ━━━━━━━━━━━━━━━━━━━━━━━
            🥸 FakeIP status
            ✅ Router DNS is routed through sing-box
        """.trimIndent()

        val result = PodkopParser.diagnostics(raw)

        assertEquals(4, result.sections.size)
        assertEquals(DiagnosticSeverity.OK, result.sections.first { it.title == "DNS проверки" }.severity)
        assertEquals(DiagnosticSeverity.OK, result.sections.first { it.title == "Nftables проверки" }.severity)
        assertEquals("Обнаружен Zapret", result.sections.first { it.title == "Nftables проверки" }.lines.last().text)
        assertEquals(DiagnosticSeverity.OK, result.sections.first { it.title == "FakeIP проверки" }.severity)
    }
}
