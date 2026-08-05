package dev.modeminfo.app.model

data class WdttStatus(
    val installed: Boolean = false,
    val enabled: Boolean = false,
    val autostart: Boolean = false,
    val state: String = "stopped",
    val peer: String = "—",
    val workersActive: Int = 0,
    val workersConfigured: Int = 9,
    val rxBytes: Long = 0,
    val txBytes: Long = 0,
    val turnRttMs: Double? = null,
    val dtlsMs: Double? = null,
    val latestHandshake: Long = 0,
    val hashCount: Int = 0,
    val hashesUsed: Int = 0,
    val obfs: String = "audio",
    val mtu: Int = 1380,
    val captchaMode: String = "auto",
    val captchaUrl: String = "",
    val podkopIntegration: Boolean = false,
    val podkopState: String = "disabled",
    val podkopMode: String = "proxy",
    val podkopRunning: Boolean = false,
    val singBoxRunning: Boolean = false,
    val loopGuard: Boolean = false,
    val guardPackets: Long = 0,
    val guardBytes: Long = 0,
    val modemIp: String = "",
    val vpnIp: String = "",
) {
    val trafficBytes: Long get() = rxBytes + txBytes
    val wireGuardReady: Boolean get() = latestHandshake > 0
    val captchaRequested: Boolean get() = state == "captcha_requested" || captchaUrl.isNotBlank()
}

data class WdttSettings(
    val workers: Int = 9,
    val mtu: Int = 1380,
    val obfs: String = "audio",
    val captchaMode: String = "auto",
)

data class WdttImportData(
    val name: String,
    val peer: String,
    val password: String,
    val hashes: List<String>,
)
