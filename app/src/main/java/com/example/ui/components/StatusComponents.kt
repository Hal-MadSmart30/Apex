package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.GpsStatus
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.LocalCockpitColors

@Composable
fun GpsStatusPill(
    status: GpsStatus,
    satellitesUsed: Int,
    satellitesInView: Int,
    accuracyMeters: Float?,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    val pulse = rememberInfiniteTransition(label = "gps_pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gps_dot_alpha",
    )

    val (dotColor, bgColor, textColor, labelText) = when (status) {
        GpsStatus.LOCKED -> Quad(
            cockpit.statusGood,
            cockpit.statusGoodContainer,
            cockpit.statusGood,
            stringResource(R.string.gps_status_locked),
        )
        GpsStatus.SEARCHING -> Quad(
            cockpit.statusWarn,
            cockpit.statusWarnContainer,
            cockpit.statusWarn,
            stringResource(R.string.gps_status_searching),
        )
        GpsStatus.GPS_DISABLED -> Quad(
            cockpit.statusError,
            cockpit.statusErrorContainer,
            cockpit.statusError,
            stringResource(R.string.gps_status_disabled),
        )
        GpsStatus.SIGNAL_LOST -> Quad(
            cockpit.statusWarn,
            cockpit.statusWarnContainer,
            cockpit.statusWarn,
            stringResource(R.string.gps_status_signal_lost),
        )
        GpsStatus.NO_PERMISSION -> Quad(
            cockpit.statusError,
            cockpit.statusErrorContainer,
            cockpit.statusError,
            stringResource(R.string.gps_status_no_permission),
        )
    }

    val cd = stringResource(R.string.cd_gps_signal)
    val shouldPulse = status == GpsStatus.SEARCHING || status == GpsStatus.SIGNAL_LOST

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, dotColor.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .semantics { contentDescription = "$cd: $labelText" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .alpha(if (shouldPulse) pulseAlpha else 1f)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = labelText.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (satellitesInView > 0 || status == GpsStatus.LOCKED) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "·",
                style = MaterialTheme.typography.labelMedium,
                color = textColor.copy(alpha = 0.6f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (accuracyMeters != null && status == GpsStatus.LOCKED) {
                    stringResource(R.string.gps_accuracy_format, accuracyMeters)
                } else {
                    stringResource(R.string.gps_satellites_format, satellitesUsed, satellitesInView)
                },
                style = MaterialTheme.typography.labelMedium,
                color = textColor.copy(alpha = 0.9f),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun TelemetryPod(
    label: String,
    value: String,
    unit: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val cockpit = LocalCockpitColors.current
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(cockpit.podSurface)
            .border(1.dp, cockpit.bezelBorder, MaterialTheme.shapes.medium)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.9f),
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = value,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 5.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
