package dev.modeminfo.app.model

data class PodkopStatus(
    val podkopRunning: Boolean? = null,
    val singBoxRunning: Boolean? = null,
    val podkopVersion: String = "—",
    val singBoxVersion: String = "—",
)

enum class DiagnosticSeverity { OK, WARNING, ERROR, INFO }

data class DiagnosticLine(val text: String, val severity: DiagnosticSeverity)

data class DiagnosticSection(
    val title: String,
    val severity: DiagnosticSeverity,
    val lines: List<DiagnosticLine>,
)

data class PodkopDiagnostics(
    val systemInfo: List<String> = emptyList(),
    val sections: List<DiagnosticSection> = emptyList(),
)
