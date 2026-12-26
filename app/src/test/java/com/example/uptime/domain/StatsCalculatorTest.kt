package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class StatsCalculatorTest {

    @Test
    fun `no past sessions home stats handled gracefully`() {
        val stats = StatsCalculator.calculateHomeStats(
            currentMs = TimeUnit.HOURS.toMillis(5),
            pastDurationsMs = emptyList()
        )
        assertEquals("Now", stats.col1Label)
        assertEquals("5h", stats.col1Value)
        assertEquals("first session", stats.col1Subtext)
        assertEquals("First session in progress.", stats.summaryLine)
    }

    @Test
    fun `running session after 3 hours shows Now state`() {
        val current = TimeUnit.HOURS.toMillis(52) // 2d 4h
        val past = listOf(
            TimeUnit.HOURS.toMillis(10),
            TimeUnit.HOURS.toMillis(20),
            TimeUnit.HOURS.toMillis(44) // typical ~20h
        )
        val stats = StatsCalculator.calculateHomeStats(current, past)

        assertEquals("Now", stats.col1Label)
        assertEquals("2d 4h", stats.col1Value)
        assertEquals("typical 20h", stats.col1Subtext)
        assertEquals("Longer than 3 of your 3 past gaps.", stats.summaryLine)
    }

    @Test
    fun `recent restart shows Last gap state and wrap-up summary`() {
        val current = TimeUnit.MINUTES.toMillis(10) // 10 minutes
        val past = listOf(
            TimeUnit.HOURS.toMillis(10),
            TimeUnit.HOURS.toMillis(20),
            TimeUnit.HOURS.toMillis(52) // last finished gap = 2d 4h
        )
        val stats = StatsCalculator.calculateHomeStats(current, past)

        assertEquals("Last gap", stats.col1Label)
        assertEquals("2d 4h", stats.col1Value)
        assertEquals("typical 20h", stats.col1Subtext)
        assertEquals("That gap was longer than 2 of your 2 earlier ones.", stats.summaryLine)
    }
}
