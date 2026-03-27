package com.example.epoch

import java.io.Serializable
import java.util.UUID

data class TimerEvent(
    val id: String = UUID.randomUUID().toString(),
    val type: EventType,
    var timestamp: Long,
    val label: String = ""
) : Serializable {
    enum class EventType { STARTED, RESTARTED }
}
