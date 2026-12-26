package com.example.uptime.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uptime.R
import com.example.uptime.ui.theme.AppTheme
import com.example.uptime.ui.theme.AppType

enum class PillStyle { MAIN, SOFT, OUTLINE, BACKGROUND }

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillStyle = PillStyle.SOFT,
    enabled: Boolean = true,
    minHeight: Dp = 48.dp,
    padding: PaddingValues = PaddingValues(horizontal = 18.dp)
) {
    val colors = AppTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button }.alpha(if (enabled) 1f else 0.4f),
        enabled = enabled,
        shape = CircleShape,
        color = when (style) {
            PillStyle.MAIN -> colors.main
            PillStyle.SOFT -> colors.soft
            PillStyle.OUTLINE, PillStyle.BACKGROUND -> colors.background
        },
        contentColor = if (style == PillStyle.MAIN) colors.onMain else colors.ink,
        border = if (style == PillStyle.OUTLINE) BorderStroke(2.dp, colors.line) else null
    ) {
        Row(
            Modifier.heightIn(min = minHeight).padding(padding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // With large text on a small phone, a label shrinks a little instead of breaking in two
            Text(
                text,
                style = AppType.bodyStrong,
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = AppType.bodyStrong.fontSize)
            )
        }
    }
}

/** A back arrow, a title and room for one button at the end. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 24.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BackArrow(onBack)
        Text(
            title,
            Modifier.weight(1f).padding(start = 4.dp, end = 12.dp).semantics { heading() },
            style = AppType.title
        )
        action()
    }
}

@Composable
fun BackArrow(onBack: () -> Unit) {
    IconButton(onBack) {
        Icon(painterResource(R.drawable.ic_back), contentDescription = "Back")
    }
}
