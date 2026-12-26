package com.example.uptime

import java.io.Serializable
import java.util.UUID

data class TimerEvent(
    val id: String = UUID.randomUUID().toString(),
    val type: EventType,
    var timestamp: Long,
    val pausedMs: Long = 0L
) : Serializable {
    enum class EventType { STARTED, RESTARTED }
}
