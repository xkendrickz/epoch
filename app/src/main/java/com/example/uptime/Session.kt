package com.example.uptime

import java.io.Serializable

data class Session(
    val index: Int,
    val shortLabel: String,   // "05 Jan"
    val fullLabel: String,    // "05 Jan 2026 · 14:32"
    val durationMs: Long,
    val startMs: Long,
    val endMs: Long,
    val pausedMs: Long,
    val type: TimerEvent.EventType
) : Serializable
