package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.billing.BillingState
import com.example.ui.theme.SpeedometerTheme
import com.example.ui.theme.SpeedometerThemes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val GoldLight = Color(0xFFF5D06B)
private val GoldMid = Color(0xFFEAB308)
private val GoldDeep = Color(0xFFCA8A04)
private val ActiveGreen = Color(0xFF22C55E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSelectorSheet(
    activeThemeId: String,
    isPremiumUnlocked: Boolean,
    billingState: BillingState,
    onSelectTheme: (SpeedometerTheme) -> Unit,
    onUnlockAllThemes: () -> Unit,
    onRestorePurchases: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val themes = SpeedometerThemes.allThemes
    val listState = rememberLazyListState()
    var focusedLockedThemeId by remember { mutableStateOf<String?>(null) }

    val activeDotIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex.coerceIn(0, themes.lastIndex) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF12161E),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.themes_sheet_title),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF5F7FA),
                    )
                    Text(
                        text = stringResource(R.string.themes_sheet_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF8C99A8),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF232A36))
                        .testTag("close_themes_sheet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color(0xFFE2E8F0),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Horizontal carousel of live Canvas theme previews
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_preview_carousel"),
            ) {
                itemsIndexed(items = themes, key = { _, t -> t.id }) { _, theme ->
                    val isActive = theme.id == activeThemeId
                    val isLocked = theme.isPremium && !isPremiumUnlocked
                    val isFocusedLocked = theme.id == focusedLockedThemeId && isLocked

                    ThemePreviewCard(
                        theme = theme,
                        isActive = isActive,
                        isLocked = isLocked,
                        isFocusedLocked = isFocusedLocked,
                        onClick = {
                            if (isLocked) {
                                focusedLockedThemeId = theme.id
                            } else {
                                focusedLockedThemeId = null
                                onSelectTheme(theme)
                            }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Subtle carousel dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                themes.forEachIndexed { index, _ ->
                    val selected = index == activeDotIndex
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (selected) 20.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color(0xFFF5F7FA) else Color(0xFF394554)),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Billing status message when offline / pending / unavailable
            billingState.message?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GoldLight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Unlock All Themes gold CTA button (or Unlocked badge)
            if (isPremiumUnlocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0E2B1E))
                        .border(1.dp, ActiveGreen.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = ActiveGreen,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.theme_unlocked_label),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ActiveGreen,
                    )
                }
            } else {
                val ctaLabel = billingState.formattedPrice?.let { price ->
                    stringResource(R.string.theme_unlock_all_price, price)
                } ?: stringResource(R.string.theme_unlock_all)

                Button(
                    onClick = onUnlockAllThemes,
                    enabled = !billingState.isProcessing,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color(0xFF1A1405),
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(GoldLight, GoldMid, GoldDeep),
                            )
                        )
                        .testTag("unlock_all_themes_button"),
                ) {
                    if (billingState.isProcessing) {
                        CircularProgressIndicator(
                            color = Color(0xFF1A1405),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = Color(0xFF1A1405),
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = ctaLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF1A1405),
                        )
                    }
                }

                TextButton(
                    onClick = onRestorePurchases,
                    modifier = Modifier.testTag("restore_purchases_button"),
                ) {
                    Text(
                        text = stringResource(R.string.theme_restore_purchase),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF94A3B8),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    theme: SpeedometerTheme,
    isActive: Boolean,
    isLocked: Boolean,
    isFocusedLocked: Boolean,
    onClick: () -> Unit,
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            isActive -> ActiveGreen
            isFocusedLocked -> GoldMid
            else -> theme.borderColor.copy(alpha = 0.85f)
        },
        animationSpec = tween(200),
        label = "theme_card_border",
    )

    val cardShape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .width(148.dp)
            .height(232.dp)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(theme.backgroundGlowColor, theme.backgroundColor),
                )
            )
            .border(
                width = if (isActive || isFocusedLocked) 2.5.dp else 1.dp,
                color = borderColor,
                shape = cardShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag("theme_card_${theme.id}"),
    ) {
        // Top-right badge: Active checkmark or Gold Crown for locked premium
        if (isActive) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(50))
                    .background(ActiveGreen)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF04210F),
                    modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.theme_badge_active),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF04210F),
                )
            }
        } else if (isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(GoldLight, GoldMid))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = stringResource(R.string.theme_badge_pro),
                    tint = Color(0xFF1F1602),
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Genuine live miniature Canvas dial rendering this exact theme's bezel, ticks, needle & font
            MiniThemeDialPreview(
                theme = theme,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(1f),
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = theme.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    ),
                    color = theme.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (theme.isPremium) {
                        stringResource(R.string.theme_badge_pro).uppercase()
                    } else {
                        stringResource(R.string.theme_badge_free)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (theme.isPremium) GoldLight else theme.textMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (theme.isPremium) Color(0xFF332609) else theme.surfaceElevatedColor
                        )
                        .border(
                            1.dp,
                            if (theme.isPremium) GoldMid.copy(alpha = 0.4f) else theme.borderColor,
                            RoundedCornerShape(50),
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniThemeDialPreview(
    theme: SpeedometerTheme,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = min(size.width, size.height)
            val c = Offset(size.width / 2f, size.height / 2f)
            val outerR = s * 0.48f
            val bezelW = s * 0.06f
            val faceR = outerR - bezelW * 0.8f
            val arcR = faceR * 0.85f
            val startAngle = 135f
            val totalSweep = 270f
            val previewFraction = 0.56f

            // Outer metallic / neon bezel
            drawCircle(
                brush = Brush.linearGradient(
                    colors = theme.bezelColors,
                    start = Offset(c.x - outerR, c.y - outerR),
                    end = Offset(c.x + outerR, c.y + outerR),
                ),
                radius = outerR - bezelW * 0.4f,
                center = c,
                style = Stroke(width = bezelW),
            )

            // Recessed dial face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.dialFaceCenterColor, theme.dialFaceColor),
                    center = c,
                    radius = faceR,
                ),
                radius = faceR,
                center = c,
            )

            // Dial base track
            drawArc(
                color = theme.dialTrackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(c.x - arcR, c.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = s * 0.036f, cap = StrokeCap.Round),
            )

            // Glowing progress arc
            drawArc(
                color = theme.primaryAccent.copy(alpha = 0.32f),
                startAngle = startAngle,
                sweepAngle = totalSweep * previewFraction,
                useCenter = false,
                topLeft = Offset(c.x - arcR, c.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = s * 0.07f, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(theme.primaryAccent, theme.secondaryAccent),
                    start = Offset(c.x - arcR, c.y),
                    end = Offset(c.x + arcR, c.y),
                ),
                startAngle = startAngle,
                sweepAngle = totalSweep * previewFraction,
                useCenter = false,
                topLeft = Offset(c.x - arcR, c.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = s * 0.036f, cap = StrokeCap.Round),
            )

            // Miniature tick marks
            val tickOuter = faceR * 0.80f
            for (i in 0..12) {
                val frac = i / 12f
                val rad = (startAngle + frac * totalSweep) * (PI / 180.0)
                val isMajor = i % 2 == 0
                val inner = tickOuter - if (isMajor) s * 0.055f else s * 0.03f
                drawLine(
                    color = if (frac <= previewFraction) theme.primaryAccent else theme.dialTickMinorColor,
                    start = Offset(c.x + (cos(rad) * inner).toFloat(), c.y + (sin(rad) * inner).toFloat()),
                    end = Offset(c.x + (cos(rad) * tickOuter).toFloat(), c.y + (sin(rad) * tickOuter).toFloat()),
                    strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Needle stub
            rotate(degrees = startAngle + totalSweep * previewFraction + 90f, pivot = c) {
                drawLine(
                    color = theme.needleGlowColor.copy(alpha = 0.45f),
                    start = Offset(c.x, c.y - faceR * 0.46f),
                    end = Offset(c.x, c.y - faceR * 0.88f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = theme.needleColor,
                    start = Offset(c.x, c.y - faceR * 0.46f),
                    end = Offset(c.x, c.y - faceR * 0.88f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "118",
                fontFamily = theme.speedFontFamily,
                fontStyle = theme.speedFontStyle,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 24.sp,
                color = theme.textPrimary,
            )
            Text(
                text = "KM/H",
                fontFamily = theme.metricFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 8.sp,
                color = theme.primaryAccent,
            )
        }
    }
}
