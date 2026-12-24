package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.GaugeMode
import com.example.ui.theme.LocalCockpitColors

@Composable
fun GaugeModeSelector(
    selectedMode: GaugeMode,
    onSelectMode: (GaugeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    val modes = remember {
        listOf(
            GaugeMode.ANALOGUE to R.string.gauge_mode_analogue,
            GaugeMode.HYBRID to R.string.gauge_mode_hybrid,
            GaugeMode.DIGITAL to R.string.gauge_mode_digital,
        )
    }
    val selectedIndex = modes.indexOfFirst { it.first == selectedMode }.coerceAtLeast(0)
    val outerShape = RoundedCornerShape(50)
    val pillShape = RoundedCornerShape(50)

    val pillBrush = when (selectedMode) {
        GaugeMode.DIGITAL -> Brush.horizontalGradient(
            colors = listOf(cockpit.speedNormal, cockpit.speedNormal.copy(alpha = 0.78f)),
        )
        GaugeMode.HYBRID -> Brush.horizontalGradient(
            colors = listOf(cockpit.speedCruise, cockpit.speedDanger.copy(alpha = 0.85f)),
        )
        GaugeMode.ANALOGUE -> Brush.horizontalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(outerShape)
            .background(cockpit.podSurface)
            .border(1.dp, cockpit.bezelBorder, outerShape)
            .padding(4.dp)
            .testTag("gauge_mode_selector"),
    ) {
        val segmentWidth = maxWidth / modes.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "gauge_mode_pill_offset",
        )

        // Sliding active pill indicator
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(pillShape)
                .background(pillBrush)
                .border(
                    width = 1.dp,
                    color = when (selectedMode) {
                        GaugeMode.DIGITAL -> cockpit.speedNormal.copy(alpha = 0.6f)
                        GaugeMode.HYBRID -> cockpit.speedCruise.copy(alpha = 0.65f)
                        GaugeMode.ANALOGUE -> cockpit.bezelBorder.copy(alpha = 0.9f)
                    },
                    shape = pillShape,
                ),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            modes.forEach { (mode, labelRes) ->
                val isSelected = mode == selectedMode
                val textColor by animateColorAsState(
                    targetValue = when {
                        isSelected && (mode == GaugeMode.DIGITAL || mode == GaugeMode.HYBRID) -> Color(0xFF06090D)
                        isSelected -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(180),
                    label = "gauge_mode_label_color",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = { onSelectMode(mode) },
                        )
                        .testTag("gauge_mode_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
