package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.TransportMode
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.theme.LocalSpeedometerTheme

private data class TransportTabSpec(
    val mode: TransportMode,
    val labelRes: Int,
    val icon: ImageVector,
)

@Composable
fun TransportModeBar(
    selectedMode: TransportMode,
    onSelectMode: (TransportMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    val theme = LocalSpeedometerTheme.current

    val tabs = remember {
        listOf(
            TransportTabSpec(TransportMode.WALK, R.string.transport_walk, Icons.AutoMirrored.Rounded.DirectionsWalk),
            TransportTabSpec(TransportMode.BICYCLE, R.string.transport_bicycle, Icons.AutoMirrored.Rounded.DirectionsBike),
            TransportTabSpec(TransportMode.MOTORBIKE, R.string.transport_motorbike, Icons.Rounded.TwoWheeler),
            TransportTabSpec(TransportMode.CAR, R.string.transport_car, Icons.Rounded.DirectionsCar),
            TransportTabSpec(TransportMode.TRAIN, R.string.transport_train, Icons.Rounded.Train),
            TransportTabSpec(TransportMode.FLIGHT, R.string.transport_flight, Icons.Rounded.Flight),
        )
    }

    val selectedIndex = tabs.indexOfFirst { it.mode == selectedMode }.coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("transport_mode_bar"),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tabWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "transport_indicator_offset",
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        val isSelected = tab.mode == selectedMode
                        val tint by animateColorAsState(
                            targetValue = if (isSelected) theme.primaryAccent else theme.textMuted.copy(alpha = 0.72f),
                            animationSpec = tween(180),
                            label = "transport_tab_tint",
                        )
                        val labelText = stringResource(tab.labelRes)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true),
                                    onClick = { onSelectMode(tab.mode) },
                                )
                                .padding(vertical = 6.dp)
                                .testTag("transport_${tab.mode.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = labelText,
                                tint = tint,
                                modifier = Modifier.size(if (isSelected) 23.dp else 21.dp),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Hairline base divider + glowing sliding underline indicator
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .align(Alignment.BottomCenter)
                            .background(cockpit.bezelBorder.copy(alpha = 0.75f)),
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset + (tabWidth * 0.16f))
                            .width(tabWidth * 0.68f)
                            .height(2.5.dp)
                            .align(Alignment.BottomStart)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(theme.primaryAccent, theme.secondaryAccent),
                                )
                            ),
                    )
                }
            }
        }
    }
}
