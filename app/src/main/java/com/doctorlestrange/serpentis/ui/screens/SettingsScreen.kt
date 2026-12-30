package com.doctorlestrange.serpentis.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.doctorlestrange.serpentis.BuildConfig
import com.doctorlestrange.serpentis.R
import com.doctorlestrange.serpentis.model.AppAccent
import com.doctorlestrange.serpentis.model.AppThemeMode
import com.doctorlestrange.serpentis.model.ControlScheme
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.ui.components.ArcadeChip
import com.doctorlestrange.serpentis.ui.components.ArcadeHeaderBar
import com.doctorlestrange.serpentis.ui.components.ArcadeOutlineButton
import com.doctorlestrange.serpentis.ui.components.ArcadePanel
import com.doctorlestrange.serpentis.ui.components.ArcadeSectionHeader
import com.doctorlestrange.serpentis.ui.components.ArcadeToggleRow
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onSelectAppThemeMode: (AppThemeMode) -> Unit,
    onSelectAppAccent: (AppAccent) -> Unit,
    onSetUseDynamicColors: (Boolean) -> Unit,
    onSelectControlScheme: (ControlScheme) -> Unit,
    onSetSwipeSensitivity: (Float) -> Unit,
    onSetSmoothMovement: (Boolean) -> Unit,
    onSetShowGridLines: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onTestFeedback: () -> Unit,
    onResetDefaults: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showResetDialog by remember { mutableStateOf(false) }

    val systemDark = isSystemInDarkTheme()
    val effectiveIsDark = when (settings.appThemeMode) {
        AppThemeMode.DARK_GRAPHITE, AppThemeMode.MIDNIGHT_CYBER, AppThemeMode.AMOLED_BLACK -> true
        AppThemeMode.SOFT_LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val supportsDynamicColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArcadeHeaderBar(
            title = "Settings",
            subtitle = "v${BuildConfig.VERSION_NAME} • Controls, Display & Audio",
            onBack = onBack,
            backTestTag = "settings_back_button"
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Appearance & Device Theme
            ArcadePanel(
                cut = 12.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArcadeSectionHeader(
                        title = "App Theme & Accents",
                        icon = Icons.Filled.ColorLens
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            ArcadeChip(
                                label = mode.title,
                                selected = settings.appThemeMode == mode,
                                onClick = { onSelectAppThemeMode(mode) },
                                modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                            )
                        }
                    }

                    ArcadeToggleRow(
                        title = "Follow Device Theme Colors",
                        subtitle = if (supportsDynamicColors) {
                            "Match Material You dynamic colors from your device wallpaper"
                        } else {
                            "Available on Android 12+; uses your selected accent palette on older devices"
                        },
                        checked = settings.useDynamicColors,
                        testTag = "toggle_dynamic_colors",
                        onCheckedChange = onSetUseDynamicColors
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (settings.useDynamicColors && supportsDynamicColors) {
                                "Accent Color (Tap any swatch to customize)"
                            } else {
                                "Accent Color: ${settings.appAccent.title}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppAccent.entries.forEach { accent ->
                                val swatchColor = if (effectiveIsDark) accent.darkPrimary else accent.lightPrimary
                                val iconTint = if (effectiveIsDark) accent.darkOnPrimary else accent.lightOnPrimary
                                val isSelected = !settings.useDynamicColors && settings.appAccent == accent
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                            shape = CircleShape
                                        )
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = "Accent ${accent.title}"
                                        }
                                        .clickable { onSelectAppAccent(accent) }
                                        .testTag("settings_accent_${accent.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = iconTint,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Control Scheme Picker
            ArcadeSectionHeader(
                title = "Ergonomic Control Scheme",
                icon = Icons.Filled.Gamepad
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ControlScheme.entries.forEach { scheme ->
                    val selected = settings.controlScheme == scheme
                    ArcadePanel(
                        cut = 10.dp,
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                        borderWidth = if (selected) 2.dp else 1.dp,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectControlScheme(scheme) }
                            .testTag("control_scheme_${scheme.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = scheme.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = scheme.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Display, Input & Motion Calibration
            ArcadePanel(
                cut = 12.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArcadeSectionHeader(
                        title = "Display & Input Calibration",
                        icon = Icons.Filled.Tune,
                        accentColor = MaterialTheme.colorScheme.secondary
                    )

                    Text(
                        text = "Difficulty rules (speed scaling, poison, food, power-ups, play area) live on the Title Screen under Rules / Customize.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Swipe Gesture Distance",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            val pct = ((2.0f - settings.swipeSensitivity) * 100).roundToInt()
                            Text(
                                text = "${pct}% Sensitivity",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.swipeSensitivity,
                            onValueChange = onSetSwipeSensitivity,
                            valueRange = 0.5f..1.5f,
                            modifier = Modifier.testTag("swipe_sensitivity_slider")
                        )
                        Text(
                            text = "Shorter swipe distance = faster turns",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    ArcadeToggleRow(
                        title = "Smooth Native-Hz Interpolation",
                        subtitle = "Uncapped VSYNC-locked motion synced to your display's full refresh rate (60–165Hz+)",
                        checked = settings.smoothMovement,
                        testTag = "toggle_smooth_movement",
                        onCheckedChange = onSetSmoothMovement
                    )

                    ArcadeToggleRow(
                        title = "Show Tactical Grid Lines",
                        subtitle = "Display cell coordinate grid inside the arena",
                        checked = settings.showGridLines,
                        testTag = "toggle_grid_lines",
                        onCheckedChange = onSetShowGridLines
                    )

                    ArcadeToggleRow(
                        title = "Reduced Motion / Disable Shake",
                        subtitle = "Turns off micro screen-shake, edge flashes, score roll-up, and ambient Home demo motion",
                        checked = settings.reducedMotion,
                        testTag = "toggle_reduced_motion",
                        onCheckedChange = onSetReducedMotion
                    )
                }
            }

            // 4. Audio & Haptics
            ArcadePanel(
                cut = 12.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArcadeSectionHeader(
                        title = "Synthesized Audio & Haptics",
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        accentColor = MaterialTheme.colorScheme.tertiary
                    )

                    ArcadeToggleRow(
                        title = "Arcade Chiptune Sound Effects",
                        subtitle = "Real-time synthesized waveform audio on bites, warps, and combos",
                        checked = settings.soundEnabled,
                        testTag = "toggle_sound_fx",
                        onCheckedChange = onSetSoundEnabled
                    )

                    ArcadeToggleRow(
                        title = "Tactile Haptic Vibration",
                        subtitle = "Crisp physical pulse feedback on turns and orb pickups",
                        checked = settings.hapticsEnabled,
                        testTag = "toggle_haptics",
                        onCheckedChange = onSetHapticsEnabled
                    )

                    ArcadeOutlineButton(
                        onClick = onTestFeedback,
                        cut = 8.dp,
                        accentColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_audio_haptics_button")
                    ) {
                        Text("TEST SOUND & HAPTIC PULSE", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // 5. Reset Defaults
            ArcadeOutlineButton(
                onClick = { showResetDialog = true },
                cut = 9.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("reset_settings_button")
            ) {
                Icon(imageVector = Icons.Filled.RestartAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.reset_defaults).uppercase(), style = MaterialTheme.typography.labelMedium)
            }

            Text(
                text = "Serpentis v${BuildConfig.VERSION_NAME} • DoctorLestrange",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showResetDialog) {
        ArcadeConfirmDialog(
            title = "Reset All Settings?",
            message = "Restores themes, controls, audio, haptics, reduced motion, and grid options to defaults. Your Records and Achievements are kept.",
            confirmLabel = "RESET",
            isDestructive = true,
            confirmTestTag = "confirm_reset_settings_button",
            onConfirm = {
                showResetDialog = false
                onResetDefaults()
            },
            onDismiss = { showResetDialog = false }
        )
    }
}
