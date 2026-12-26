package com.example.uptime.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.uptime.domain.InsightsCalculator
import com.example.uptime.ui.components.BackArrow
import com.example.uptime.ui.components.PillButton
import com.example.uptime.ui.components.PillStyle
import com.example.uptime.ui.theme.AppTheme
import com.example.uptime.ui.theme.AppType

private val targets = listOf(0 to "Off", 3 to "3 days", 5 to "5 days", 7 to "7 days")

/** Every chart has its finding as its title. [report] is null until it has been worked out. */
@Composable
fun InsightsScreen(
    report: InsightsCalculator.Report?,
    targetDays: Int,
    onSetTarget: (Int) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.padding(start = 8.dp, top = 12.dp)) { BackArrow(onBack) }
        if (report == null) return@Column
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
            Text(report.headline, Modifier.padding(top = 4.dp).semantics { heading() }, style = AppType.headline)
            Text(report.summary, Modifier.padding(top = 10.dp), color = AppTheme.colors.inkSoft)

            report.comparison?.let {
                SectionTitle(it.title)
                RunStrip(it)
            }
            SectionTitle(report.weeks.title)
            WeekBars(report.weeks)
            SectionTitle(report.hours.title)
            HourDial(report.hours)

            HorizontalDivider(Modifier.padding(top = 28.dp), color = AppTheme.colors.line)
            Target(targetDays, onSetTarget)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(top = 32.dp, bottom = 8.dp).semantics { heading() }, style = AppType.section)
}

@Composable
private fun Target(days: Int, onSet: (Int) -> Unit) {
    Text("Target", Modifier.padding(top = 24.dp).semantics { heading() }, style = AppType.section)
    Text(
        if (days == 0) "Off. The app only keeps track."
        else "The home screen counts down to $days days, and you get one quiet notification.",
        Modifier.padding(top = 4.dp, bottom = 14.dp),
        color = AppTheme.colors.inkSoft
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        targets.forEach { (value, label) ->
            PillButton(
                label,
                { onSet(value) },
                Modifier.weight(1f).semantics { selected = value == days },
                style = if (value == days) PillStyle.MAIN else PillStyle.SOFT,
                minHeight = 52.dp,
                padding = PaddingValues(horizontal = 4.dp)
            )
        }
    }
}
