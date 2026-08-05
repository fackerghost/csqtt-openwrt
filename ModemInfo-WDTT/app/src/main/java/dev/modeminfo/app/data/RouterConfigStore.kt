package dev.modeminfo.app.data

import android.content.Context
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class RouterConfig(
    val host: String,
    val port: Int = 22,
    val username: String = "root",
    val password: String,
    val hostFingerprint: String = "",
    val displayName: String = "",
    val oledTheme: Boolean = false,
)

class RouterConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("router", Context.MODE_PRIVATE)
    private val alias = "modeminfo.router.credentials"

    fun load(): RouterConfig? {
        val host = prefs.getString("host", null) ?: return null
        val encrypted = prefs.getString("password", null) ?: return null
        return RouterConfig(
            host = host,
            port = prefs.getInt("port", 22),
            username = prefs.getString("username", "root") ?: "root",
            password = decrypt(encrypted),
            hostFingerprint = prefs.getString("fingerprint", "") ?: "",
            displayName = prefs.getString("display_name", "") ?: "",
            oledTheme = prefs.getBoolean("oled_theme", false),
        )
    }

    fun save(config: RouterConfig) {
        prefs.edit()
            .putString("host", config.host.trim())
            .putInt("port", config.port)
            .putString("username", config.username.trim())
            .putString("password", encrypt(config.password))
            .putString("fingerprint", config.hostFingerprint.trim())
            .putString("display_name", config.displayName.trim())
            .putBoolean("oled_theme", config.oledTheme)
            .apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(android.security.keystore.KeyGenParameterSpec.Builder(
                alias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
            ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
            generateKey()
        }
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val bytes = cipher.iv + cipher.doFinal(value.toByteArray())
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return cipher.doFinal(bytes.copyOfRange(12, bytes.size)).decodeToString()
    }
}
