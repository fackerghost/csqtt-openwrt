package dev.modeminfo.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidSshConfigTest {
    @Test
    fun kexListCannotRequestX25519() {
        assertFalse(AndroidSshAlgorithms.KEX.contains("25519", ignoreCase = true))
        assertTrue(AndroidSshAlgorithms.KEX.contains("group14"))
    }
}
