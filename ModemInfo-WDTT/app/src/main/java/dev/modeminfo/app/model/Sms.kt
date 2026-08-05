package dev.modeminfo.app.model

data class SmsMessage(
    val indices: List<Int>,
    val sender: String,
    val timestamp: String,
    val content: String,
    val receivedAt: Long = 0,
)

data class SmsStorage(val type: String = "SM", val used: Int = 0, val total: Int = 0)

data class SmsInbox(
    val messages: List<SmsMessage> = emptyList(),
    val storage: SmsStorage = SmsStorage(),
)
