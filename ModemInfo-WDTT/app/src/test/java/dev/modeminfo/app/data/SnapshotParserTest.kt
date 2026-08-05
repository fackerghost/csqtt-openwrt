package dev.modeminfo.app.data

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class SnapshotParserTest {
    @Test
    fun combines3gInfoAndCurrentVnStatMonth() {
        val now = YearMonth.now()
        val modem = """
            {"operator_name":"YOTA","mode":"LTE | B7 (2600 MHz)","registration":"1","conn_time_sec":"33594","rx":"861.0 MiB","tx":"68.4 MiB",
             "signal":"58","mtemp":"47 &deg;C","pband":"B7 (2600 MHz) @20.0 MHz",
             "s1band":"-","rsrp":"-107.4","rsrq":"-13.3","rssi":"-64.4","sinr":"-4.0"}
        """.trimIndent()
        val traffic = """
            {"vnstatversion":"2.11","jsonversion":"2","interfaces":[{"name":"wwan0",
             "traffic":{"total":{"rx":999,"tx":888},"month":[
             {"id":1,"date":{"year":${now.year},"month":${now.monthValue}},"timestamp":1,"rx":100,"tx":25}]}}]}
        """.trimIndent()

        val result = SnapshotParser.parse3gInfo(modem, traffic)

        assertEquals("YOTA", result.operator)
        assertEquals(-107.4, result.signal.rsrp!!, 0.01)
        assertEquals(47.0, result.temperatureC!!, 0.01)
        assertEquals(33594L, result.connectionUptimeSeconds)
        assertEquals(listOf("B7 (2600 MHz) @20.0 MHz"), result.bands)
        assertEquals(125, result.traffic.totalBytes)
    }

    @Test
    fun signalStillParsesWhenVnStatHasNoData() {
        val result = SnapshotParser.parse3gInfo(
            """{"operator_name":"YOTA","registration":"1","signal":"58","rsrp":"-90","rx":"10 MiB","tx":"2 MiB"}""",
            "",
        )

        assertEquals("connected", result.state)
        assertEquals(12L * 1_048_576L, result.traffic.totalBytes)
    }

    @Test
    fun parsesDailyAndHourlyTrafficDetails() {
        val days = """{"interfaces":[{"traffic":{"day":[{"date":{"year":2026,"month":7,"day":17},"timestamp":1,"rx":300,"tx":40}]}}]}"""
        val hours = """{"interfaces":[{"traffic":{"hour":[{"date":{"year":2026,"month":7,"day":17},"time":{"hour":9,"minute":0},"timestamp":1,"rx":20,"tx":5}]}}]}"""

        val result = SnapshotParser.parseTrafficDetails(days, hours)

        assertEquals("17.07", result.daily.single().label)
        assertEquals(340, result.daily.single().totalBytes)
        assertEquals("17.07 · 09:00", result.hourly.single().label)
        assertEquals(25, result.hourly.single().totalBytes)
    }
}
