package dev.modeminfo.app.data

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WdttParserTest {
    @Test fun parsesStatus() {
        val value = WdttParser.status("enabled=1\nstate=wg_up\nworkers_active=9\npk_state=vpn\npk_mode=vpn\npk_singbox_running=1\n")
        assertTrue(value.enabled)
        assertEquals("wg_up", value.state)
        assertEquals(9, value.workersActive)
        assertEquals("vpn", value.podkopMode)
        assertTrue(value.singBoxRunning)
    }

    @Test fun decodesLinkAndVkHashes() {
        val json = """{"vpn":"wdtt-in","name":"Test","ip":"vpn.example.org","dtls":56000,"pass":"secret","hash":"abcdefghij_12345"}"""
        val link = "wdtt://" + Base64.getEncoder().encodeToString(json.toByteArray())
        val value = WdttParser.decodeLink(link)
        assertEquals("vpn.example.org:56000", value.peer)
        assertEquals(listOf("abcdefghij_12345"), value.hashes)
    }
}
