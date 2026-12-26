package com.example.uptime.domain

import kotlinx.serialization.Serializable
import java.util.UUID

/** One press of start or restart. Field and enum names are part of the saved format. */
@Serializable
data class TimerEvent(
    val id: String = UUID.randomUUID().toString(),
    val type: EventType,
    val timestamp: Long,
    val pausedMs: Long = 0L
) {
    enum class EventType { STARTED, RESTARTED }
}
