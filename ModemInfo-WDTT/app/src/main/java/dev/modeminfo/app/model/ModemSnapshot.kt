package dev.modeminfo.app.model

import kotlinx.serialization.Serializable

@Serializable
data class ModemSnapshot(
    val timestamp: Long = 0,
    val operator: String = "—",
    val accessTechnology: String = "LTE",
    val state: String = "unknown",
    val connectionUptimeSeconds: Long = 0,
    val signal: SignalMetrics = SignalMetrics(),
    val bands: List<String> = emptyList(),
    val temperatureC: Double? = null,
    val traffic: TrafficMetrics = TrafficMetrics(),
)

@Serializable
data class SignalMetrics(
    val quality: Int = 0,
    val rsrp: Double? = null,
    val rsrq: Double? = null,
    val sinr: Double? = null,
    val rssi: Double? = null,
)

@Serializable
data class TrafficMetrics(
    val month: String = "",
    val rxBytes: Long = 0,
    val txBytes: Long = 0,
) {
    val totalBytes: Long get() = rxBytes + txBytes
}

data class SignalPoint(val epochSeconds: Long, val rsrp: Double)

data class TrafficEntry(
    val label: String,
    val rxBytes: Long,
    val txBytes: Long,
) {
    val totalBytes: Long get() = rxBytes + txBytes
}

data class TrafficDetails(
    val daily: List<TrafficEntry> = emptyList(),
    val hourly: List<TrafficEntry> = emptyList(),
)

fun demoSnapshot() = ModemSnapshot(
    timestamp = System.currentTimeMillis() / 1000,
    operator = "MegaFon",
    accessTechnology = "LTE Advanced",
    state = "connected",
    connectionUptimeSeconds = 33_594,
    signal = SignalMetrics(82, -84.0, -9.0, 18.5, -58.0),
    bands = listOf("B3 · 1800 MHz", "B7 · 2600 MHz", "B20 · 800 MHz"),
    temperatureC = 43.0,
    traffic = TrafficMetrics("2026-07", 76_987_432_960, 8_267_120_640),
)
