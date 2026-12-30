package com.doctorlestrange.serpentis.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doctorlestrange.serpentis.data.CareerStats
import kotlin.math.min

/**
 * Lightweight 45-degree chamfered polygon shape used across Serpentis to replace generic
 * rounded Material 3 cards with a sharp, tactile arcade frame language.
 */
fun chamferShape(
    cutPx: Float,
    topStart: Boolean = true,
    topEnd: Boolean = true,
    bottomEnd: Boolean = true,
    bottomStart: Boolean = true
): Shape = GenericShape { size, _ ->
    val maxCut = min(size.width, size.height) * 0.45f
    val c = cutPx.coerceIn(0f, maxCut)
    val tl = if (topStart) c else 0f
    val tr = if (topEnd) c else 0f
    val br = if (bottomEnd) c else 0f
    val bl = if (bottomStart) c else 0f

    moveTo(tl, 0f)
    lineTo(size.width - tr, 0f)
    if (tr > 0f) lineTo(size.width, tr)
    lineTo(size.width, size.height - br)
    if (br > 0f) lineTo(size.width - br, size.height)
    lineTo(bl, size.height)
    if (bl > 0f) lineTo(0f, size.height - bl)
    lineTo(0f, tl)
    close()
}

@Composable
fun rememberChamferShape(
    cut: Dp = 10.dp,
    topStart: Boolean = true,
    topEnd: Boolean = true,
    bottomEnd: Boolean = true,
    bottomStart: Boolean = true
): Shape {
    val density = LocalDensity.current
    val cutPx = with(density) { cut.toPx() }
    return remember(cutPx, topStart, topEnd, bottomEnd, bottomStart) {
        chamferShape(cutPx, topStart, topEnd, bottomEnd, bottomStart)
    }
}

/**
 * Framed tactical arcade panel with optional top inner specular highlight and corner ticks.
 * Stays true #000000 / #0C0C0E on AMOLED Black and warm off-white on Soft Light.
 */
@Composable
fun ArcadePanel(
    modifier: Modifier = Modifier,
    cut: Dp = 12.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.72f),
    borderWidth: Dp = 1.dp,
    showCornerTicks: Boolean = false,
    tickColor: Color = MaterialTheme.colorScheme.primary,
    showTopHighlight: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = rememberChamferShape(cut)
    val isLight = containerColor.luminance() > 0.5f
    val isPureBlack = containerColor == Color.Black
    val highlightColor = when {
        isLight -> Color.White.copy(alpha = 0.55f)
        isPureBlack -> Color.White.copy(alpha = 0.08f)
        else -> Color.White.copy(alpha = 0.10f)
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(
            modifier = Modifier
                .drawWithContent {
                    drawContent()
                    val c = cut.toPx().coerceAtMost(min(size.width, size.height) * 0.45f)
                    if (showTopHighlight) {
                        drawLine(
                            color = highlightColor,
                            start = Offset(c + 2f, 1.5f),
                            end = Offset(size.width - c - 2f, 1.5f),
                            strokeWidth = 1.5f
                        )
                    }
                    if (showCornerTicks) {
                        val tLen = 10.dp.toPx().coerceAtMost(size.width * 0.16f)
                        val tStroke = 2.dp.toPx()
                        val tc = tickColor.copy(alpha = 0.92f)
                        // Top-left L tick along chamfer edge
                        drawLine(tc, Offset(0f, c), Offset(c, 0f), strokeWidth = tStroke)
                        drawLine(tc, Offset(c, 0f), Offset(c + tLen, 0f), strokeWidth = tStroke)
                        // Bottom-right L tick along chamfer edge
                        drawLine(tc, Offset(size.width, size.height - c), Offset(size.width - c, size.height), strokeWidth = tStroke)
                        drawLine(tc, Offset(size.width - c, size.height), Offset(size.width - c - tLen, size.height), strokeWidth = tStroke)
                    }
                }
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Physically tactile beveled arcade CTA button with a 3D bottom extrusion lip
 * that collapses smoothly on press for genuine mechanical arcade feel.
 */
@Composable
fun ArcadeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cut: Dp = 10.dp,
    lipHeight: Dp = 4.dp,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    borderColor: Color = Color.Transparent,
    showSheen: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = rememberChamferShape(cut)
    val pressDepth by animateDpAsState(
        targetValue = if (isPressed && enabled) (lipHeight - 1.dp).coerceAtLeast(0.dp) else 0.dp,
        animationSpec = spring(stiffness = 1400f, dampingRatio = 0.75f),
        label = "arcade_btn_press"
    )
    val actualContainer = if (enabled) containerColor else containerColor.copy(alpha = 0.42f)
    val lipColor = remember(actualContainer) {
        lerp(actualContainer, Color.Black, 0.46f)
    }
    val topEdgeHighlight = remember(actualContainer) {
        lerp(actualContainer, Color.White, 0.34f)
    }
    val sheenBrush = remember(actualContainer) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.16f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.08f)
            )
        )
    }

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp + lipHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        // Bottom 3D extrusion base (sizes strictly from the cap via matchParentSize)
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = lipHeight)
                .clip(shape)
                .background(lipColor)
        )
        // Moving tactile top cap (participates in layout so wrap-content buttons never collapse to 0px)
        Box(
            modifier = Modifier
                .padding(bottom = lipHeight)
                .offset(y = pressDepth)
                .clip(shape)
                .background(actualContainer)
                .then(
                    if (showSheen) Modifier.background(sheenBrush) else Modifier
                )
                .then(
                    if (borderColor.alpha > 0f) Modifier.border(1.dp, borderColor, shape) else Modifier
                )
                .drawBehind {
                    val c = cut.toPx().coerceAtMost(min(size.width, size.height) * 0.45f)
                    drawLine(
                        color = topEdgeHighlight.copy(alpha = 0.65f),
                        start = Offset(c + 1f, 1.5f),
                        end = Offset(size.width - c - 1f, 1.5f),
                        strokeWidth = 2f
                    )
                }
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides contentColor
                    ) {
                        content()
                    }
                }
            )
        }
    }
}

/**
 * Secondary chamfered outlined arcade button with crisp press tint and bottom lip cue.
 */
@Composable
fun ArcadeOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cut: Dp = 10.dp,
    accentColor: Color = MaterialTheme.colorScheme.outline,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = rememberChamferShape(cut)
    val bg by animateColorAsState(
        targetValue = if (isPressed) accentColor.copy(alpha = 0.20f) else containerColor,
        label = "arcade_outline_bg"
    )
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) 1.5.dp else 0.dp,
        animationSpec = spring(stiffness = 1400f),
        label = "arcade_outline_press"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .offset(y = pressOffset)
            .clip(shape)
            .background(bg)
            .border(if (isPressed) 1.5.dp else 1.dp, accentColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides contentColor
            ) {
                content()
            }
        }
    }
}

/**
 * Compact chamfered icon button for headers, HUD, and top utility bars.
 */
@Composable
fun ArcadeIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cut: Dp = 8.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = rememberChamferShape(cut)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(if (isPressed) tint.copy(alpha = 0.22f) else containerColor)
                .border(if (isPressed) 1.5.dp else 1.dp, if (isPressed) tint else borderColor, shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Sharp chamfered micro-badge replacing Material 3 pills for multipliers, ranks, and tags.
 */
@Composable
fun ArcadeBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    containerColor: Color = color.copy(alpha = 0.16f),
    borderColor: Color = color.copy(alpha = 0.58f),
    cut: Dp = 5.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 7.dp, vertical = 2.dp)
) {
    val shape = rememberChamferShape(cut)
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Selectable chamfered option chip replacing flat M3 FilterChip.
 */
@Composable
fun ArcadeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    selectedContainerColor: Color = accentColor.copy(alpha = 0.20f),
    selectedContentColor: Color = accentColor
) {
    val shape = rememberChamferShape(7.dp)
    val bg = if (selected) selectedContainerColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val border = if (selected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val textColor = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .background(bg)
            .border(if (selected) 1.5.dp else 1.dp, border, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Segmented tactical gauge bar drawn with discrete glowing cells instead of a flat progress line.
 */
@Composable
fun ArcadeMeterBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    segments: Int = 14,
    trackColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
    height: Dp = 7.dp
) {
    val clamped = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val count = segments.coerceAtLeast(1)
        val gap = (2.dp.toPx()).coerceAtMost(size.width / (count * 3f))
        val segW = (size.width - gap * (count - 1)) / count
        val filledExact = clamped * count
        for (i in 0 until count) {
            val left = i * (segW + gap)
            val fillFraction = (filledExact - i).coerceIn(0f, 1f)
            drawRect(
                color = trackColor,
                topLeft = Offset(left, 0f),
                size = Size(segW, size.height)
            )
            if (fillFraction > 0f) {
                drawRect(
                    color = color.copy(alpha = 0.4f + 0.6f * fillFraction),
                    topLeft = Offset(left, 0f),
                    size = Size(segW * fillFraction, size.height)
                )
            }
        }
    }
}

/**
 * Single-row beveled segmented selector showing all options side-by-side without horizontal clipping.
 */
@Composable
fun <T> ArcadeSegmentedSelector(
    options: List<T>,
    selected: T,
    titleFor: (T) -> String,
    subtitleFor: (T) -> String,
    tagFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.secondary
) {
    val outerShape = rememberChamferShape(9.dp)
    val itemShape = rememberChamferShape(6.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), outerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg = if (isSelected) accentColor.copy(alpha = 0.24f) else Color.Transparent
            val border = if (isSelected) accentColor else Color.Transparent
            Column(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 46.dp)
                    .clip(itemShape)
                    .background(bg)
                    .then(
                        if (isSelected) Modifier.border(1.5.dp, border, itemShape) else Modifier
                    )
                    .clickable(role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 3.dp, vertical = 5.dp)
                    .testTag(tagFor(option)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = titleFor(option),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 9.sp,
                        letterSpacing = 0.sp
                    ),
                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleFor(option),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Slim tactical top bar for sub-screens (Workshop, Records, Settings) replacing the M3 bottom bar.
 */
@Composable
fun ArcadeHeaderBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingBadge: String? = null,
    backTestTag: String = "subscreen_back_button"
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                ArcadeIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier.testTag(backTestTag)
                )
                Column {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 1.4.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (!trailingBadge.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                ArcadeBadge(
                    text = trailingBadge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        val dividerBase = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        val dividerAccent = MaterialTheme.colorScheme.primary
        // Crisp geometric divider rule with leading accent notch
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        ) {
            drawRect(
                color = dividerBase,
                topLeft = Offset.Zero,
                size = Size(size.width, 1.dp.toPx())
            )
            drawRect(
                color = dividerAccent,
                topLeft = Offset.Zero,
                size = Size(48.dp.toPx().coerceAtMost(size.width * 0.2f), 2.dp.toPx())
            )
        }
    }
}

/**
 * Compact uppercase game section header with an accent side bar.
 */
@Composable
fun ArcadeSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (subtitle != null) 28.dp else 16.dp)
                .background(accentColor)
        )
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Column {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ArcadeToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

/**
 * Geometric serpent-fang emblem drawn via pure Canvas primitives (zero bitmap bloat, razor-sharp at any DPI).
 */
@Composable
fun SerpentisEmblem(
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            // Angular viper diamond crest
            moveTo(w * 0.5f, h * 0.04f)
            lineTo(w * 0.94f, h * 0.44f)
            lineTo(w * 0.72f, h * 0.94f)
            lineTo(w * 0.5f, h * 0.74f)
            lineTo(w * 0.28f, h * 0.94f)
            lineTo(w * 0.06f, h * 0.44f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(primaryColor, secondaryColor))
        )
        // Inner fang cutouts
        val innerColor = Color(0xFF0A0C10).copy(alpha = 0.85f)
        drawLine(
            color = innerColor,
            start = Offset(w * 0.30f, h * 0.44f),
            end = Offset(w * 0.44f, h * 0.56f),
            strokeWidth = w * 0.09f
        )
        drawLine(
            color = innerColor,
            start = Offset(w * 0.70f, h * 0.44f),
            end = Offset(w * 0.56f, h * 0.56f),
            strokeWidth = w * 0.09f
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = w * 0.06f,
            center = Offset(w * 0.5f, h * 0.26f)
        )
    }
}

@Immutable
data class ArcadeRankInfo(
    val title: String,
    val tierColor: Color,
    val progressToNext: Float
)

fun computeArcadeRank(stats: CareerStats): ArcadeRankInfo {
    val best = stats.bestScoreOverall.coerceAtLeast(0)
    return when {
        best >= 5000 -> ArcadeRankInfo("GRANDMASTER", Color(0xFFE040FB), 1f)
        best >= 3000 -> ArcadeRankInfo("APEX", Color(0xFFFFC837), ((best - 3000) / 2000f).coerceIn(0f, 1f))
        best >= 1500 -> ArcadeRankInfo("VIPER", Color(0xFFFF8C42), ((best - 1500) / 1500f).coerceIn(0f, 1f))
        best >= 750 -> ArcadeRankInfo("STRIKER", Color(0xFF00E696), ((best - 750) / 750f).coerceIn(0f, 1f))
        best >= 250 -> ArcadeRankInfo("VECTOR", Color(0xFF38D9F5), ((best - 250) / 500f).coerceIn(0f, 1f))
        else -> ArcadeRankInfo("ROOKIE", Color(0xFF94A3B8), (best / 250f).coerceIn(0f, 1f))
    }
}

/**
 * Helper to calibrate saturated arcade badge colors on warm light surfaces.
 */
@Composable
fun calibrateOnSurface(raw: Color): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return if (isLight) lerp(raw, Color(0xFF14161A), 0.36f) else raw
}
