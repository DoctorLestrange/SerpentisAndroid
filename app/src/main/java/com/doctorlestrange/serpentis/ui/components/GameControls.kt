package com.doctorlestrange.serpentis.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doctorlestrange.serpentis.model.ControlScheme
import com.doctorlestrange.serpentis.model.Direction

@Composable
fun GameControlsBar(
    controlScheme: ControlScheme,
    isRunning: Boolean,
    onDirection: (Direction) -> Unit,
    onRelativeTurn: (Boolean) -> Unit,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (controlScheme) {
        ControlScheme.DPAD -> DPadControls(
            isRunning = isRunning,
            onDirection = onDirection,
            onTogglePause = onTogglePause,
            modifier = modifier
        )
        ControlScheme.SPLIT_BUTTONS -> SplitThumbControls(
            onDirection = onDirection,
            modifier = modifier
        )
        ControlScheme.RELATIVE_STEER -> RelativeSteerControls(
            onRelativeTurn = onRelativeTurn,
            modifier = modifier
        )
        ControlScheme.SWIPE_ONLY -> {
            // Pure gesture arena — full unobstructed vertical space
        }
    }
}

@Composable
private fun DPadControls(
    isRunning: Boolean,
    onDirection: (Direction) -> Unit,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier
) {
    var centerPressed by remember { mutableStateOf(false) }
    val currentOnTogglePause by rememberUpdatedState(onTogglePause)
    val pauseDesc = if (isRunning) "Pause Game" else "Resume Game"
    val centerShape = rememberChamferShape(10.dp)
    val primary = MaterialTheme.colorScheme.primary
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val lipColor = remember(baseColor) { lerp(baseColor, Color.Black, 0.45f) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArcadePadButton(
            icon = Icons.Filled.KeyboardArrowUp,
            contentDesc = "Move Up",
            testTag = "dpad_up",
            onPress = { onDirection(Direction.UP) }
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ArcadePadButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDesc = "Move Left",
                testTag = "dpad_left",
                onPress = { onDirection(Direction.LEFT) }
            )
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .minimumInteractiveComponentSize()
                    .semantics {
                        role = Role.Button
                        contentDescription = pauseDesc
                        onClick {
                            currentOnTogglePause()
                            true
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            centerPressed = true
                            try {
                                currentOnTogglePause()
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                centerPressed = false
                            }
                        }
                    }
                    .testTag("dpad_center_pause")
            ) {
                // Stationary bottom lip
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(top = 4.dp)
                        .clip(centerShape)
                        .background(lipColor)
                )
                // Moving cap
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(bottom = 4.dp)
                        .offset(y = if (centerPressed) 3.dp else 0.dp)
                        .clip(centerShape)
                        .background(if (centerPressed) primary.copy(alpha = 0.30f) else baseColor)
                        .border(
                            width = if (centerPressed) 2.dp else 1.dp,
                            color = primary.copy(alpha = if (centerPressed) 1f else 0.65f),
                            shape = centerShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            ArcadePadButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDesc = "Move Right",
                testTag = "dpad_right",
                onPress = { onDirection(Direction.RIGHT) }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        ArcadePadButton(
            icon = Icons.Filled.KeyboardArrowDown,
            contentDesc = "Move Down",
            testTag = "dpad_down",
            onPress = { onDirection(Direction.DOWN) }
        )
    }
}

@Composable
private fun SplitThumbControls(
    onDirection: (Direction) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ArcadePadButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDesc = "Move Left",
                testTag = "split_left",
                width = 74.dp,
                height = 70.dp,
                onPress = { onDirection(Direction.LEFT) }
            )
            ArcadePadButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDesc = "Move Right",
                testTag = "split_right",
                width = 74.dp,
                height = 70.dp,
                onPress = { onDirection(Direction.RIGHT) }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcadePadButton(
                icon = Icons.Filled.KeyboardArrowUp,
                contentDesc = "Move Up",
                testTag = "split_up",
                width = 90.dp,
                height = 56.dp,
                onPress = { onDirection(Direction.UP) }
            )
            ArcadePadButton(
                icon = Icons.Filled.KeyboardArrowDown,
                contentDesc = "Move Down",
                testTag = "split_down",
                width = 90.dp,
                height = 56.dp,
                onPress = { onDirection(Direction.DOWN) }
            )
        }
    }
}

@Composable
private fun RelativeSteerControls(
    onRelativeTurn: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InstantSteerPaddle(
            label = "TURN LEFT",
            icon = Icons.AutoMirrored.Filled.RotateLeft,
            isRight = false,
            testTag = "steer_ccw_button",
            onPress = { onRelativeTurn(false) },
            modifier = Modifier.weight(1f)
        )
        InstantSteerPaddle(
            label = "TURN RIGHT",
            icon = Icons.AutoMirrored.Filled.RotateRight,
            isRight = true,
            testTag = "steer_cw_button",
            onPress = { onRelativeTurn(true) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun InstantSteerPaddle(
    label: String,
    icon: ImageVector,
    isRight: Boolean,
    testTag: String,
    onPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnPress by rememberUpdatedState(onPress)
    val accent = if (isRight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val lipColor = remember(baseColor) { lerp(baseColor, Color.Black, 0.45f) }
    val shape = rememberChamferShape(12.dp)

    Box(
        modifier = modifier
            .height(72.dp)
            .minimumInteractiveComponentSize()
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick {
                    currentOnPress()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressed = true
                    try {
                        currentOnPress()
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        isPressed = false
                    }
                }
            }
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 5.dp)
                .clip(shape)
                .background(lipColor)
        )
        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = 5.dp)
                .offset(y = if (isPressed) 4.dp else 0.dp)
                .clip(shape)
                .background(if (isPressed) accent.copy(alpha = 0.28f) else baseColor)
                .border(
                    width = if (isPressed) 2.dp else 1.dp,
                    color = accent.copy(alpha = if (isPressed) 1f else 0.62f),
                    shape = shape
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (!isRight) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            if (isRight) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun ArcadePadButton(
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    width: Dp = 78.dp,
    height: Dp = 56.dp,
    onPress: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val currentOnPress by rememberUpdatedState(onPress)
    val primary = MaterialTheme.colorScheme.primary
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val lipColor = remember(baseColor) { lerp(baseColor, Color.Black, 0.45f) }
    val shape = rememberChamferShape(10.dp)

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .minimumInteractiveComponentSize()
            .semantics {
                role = Role.Button
                contentDescription = contentDesc
                onClick {
                    currentOnPress()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressed = true
                    try {
                        currentOnPress()
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        isPressed = false
                    }
                }
            }
            .testTag(testTag)
    ) {
        // Stationary beveled bottom lip
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(shape)
                .background(lipColor)
        )
        // Moving tactile directional keycap (fires immediately on ACTION_DOWN)
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = 4.dp)
                .offset(y = if (isPressed) 3.dp else 0.dp)
                .clip(shape)
                .background(if (isPressed) primary.copy(alpha = 0.28f) else baseColor)
                .border(
                    width = if (isPressed) 2.dp else 1.dp,
                    color = primary.copy(alpha = if (isPressed) 1f else 0.48f),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPressed) primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
