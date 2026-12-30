package com.doctorlestrange.serpentis

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-420dpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private fun withMainActivity(
        reducedMotion: Boolean = true,
        block: () -> Unit
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("serpentis_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .putBoolean("reducedMotion", reducedMotion)
            .commit()

        ActivityScenario.launch(MainActivity::class.java).use {
            block()
        }
    }

    @Test
    fun `default launch renders living title hub with animated demo serpent without errors`() {
        composeTestRule.mainClock.autoAdvance = false
        withMainActivity(reducedMotion = false) {
            repeat(6) { composeTestRule.mainClock.advanceTimeByFrame() }
            composeTestRule.onNodeWithTag("launch_arena_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("home_customize_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("mode_card_classic").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tab_workshop").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tab_records").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tab_settings").assertIsDisplayed()
        }
    }

    @Test
    fun `read app_name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Serpentis", appName)
    }

    @Test
    fun `navigate across title hub, customize difficulty popup, sub-screens, and fullscreen arena`() {
        withMainActivity {
            composeTestRule.waitForIdle()

            // Open Home Customize popup and toggle difficulty modifiers
            composeTestRule.onNodeWithTag("home_customize_button")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("customize_difficulty_dialog").assertIsDisplayed()
            composeTestRule.onNodeWithTag("customize_total_multiplier").assertIsDisplayed()

            composeTestRule.onNodeWithTag("poison_mode_triple")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.onNodeWithTag("powerups_mode_classic_none")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.onNodeWithTag("food_count_two")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.onNodeWithTag("board_size_compact")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.onNodeWithTag("toggle_full_area_grid")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.onNodeWithTag("toggle_dynamic_speed")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()

            // Reset back to 1.00x baseline and close popup
            composeTestRule.onNodeWithTag("customize_reset_button").performClick()
            composeTestRule.onNodeWithTag("customize_done_button").performClick()
            composeTestRule.waitForIdle()

            // Navigate from Home dock to Workshop, select a skin, and return via back header
            composeTestRule.onNodeWithTag("nav_tab_workshop").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("skin_card_solar_flare")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.onNodeWithTag("workshop_back_button").performClick()
            composeTestRule.waitForIdle()

            // Navigate from Home utility strip to Settings, change control layout & toggle reduced motion, return home
            composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("control_scheme_split_buttons")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            // Toggle reduced motion off then back on so Settings toggle works AND Home stays idle for Espresso
            composeTestRule.onNodeWithTag("toggle_reduced_motion")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
                .performClick()
            composeTestRule.onNodeWithTag("settings_back_button").performClick()
            composeTestRule.waitForIdle()

            // Launch fullscreen Arena and verify canvas + swipe region exist with zero bottom nav dock
            composeTestRule.onNodeWithTag("launch_arena_button")
                .performScrollTo()
                .performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("snake_board_canvas").assertIsDisplayed()
            composeTestRule.onNodeWithTag("arena_swipe_region").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tab_workshop").assertDoesNotExist()
            composeTestRule.onNodeWithTag("nav_tab_records").assertDoesNotExist()
        }
    }

    @Test
    fun `switch app themes, custom accents, device colors, and minimalist light or dark play boards`() {
        withMainActivity {
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("nav_tab_workshop").performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("app_theme_soft_light")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("accent_card_cobalt_teal")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("workshop_dynamic_colors_toggle")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("app_theme_amoled_black")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("theme_card_amoled_pure_black")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("theme_card_paper_minimal")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("theme_card_graphite_minimal")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("workshop_back_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("settings_theme_amoled_black")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("settings_theme_midnight_cyber")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("toggle_dynamic_colors")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()
        }
    }

    @Test
    fun `pause menu discard button discards run after confirmation and returns to home`() {
        withMainActivity {
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("mode_card_zen")
                .performClick()
            composeTestRule.onNodeWithTag("launch_arena_button")
                .performScrollTo()
                .performClick()
            composeTestRule.waitForIdle()

            // Direct semantics click while starting/pausing avoids Robolectric real-time loop advancing
            composeTestRule.mainClock.autoAdvance = false
            composeTestRule.onNodeWithTag("arena_ready_start_button")
                .performSemanticsAction(SemanticsActions.OnClick)
            composeTestRule.onNodeWithTag("hud_pause_button")
                .performSemanticsAction(SemanticsActions.OnClick)
            composeTestRule.mainClock.autoAdvance = true
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("pause_discard_button")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("confirm_discard_run_button")
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("launch_arena_button")
                .performScrollTo()
                .assertIsDisplayed()
        }
    }

    @Test
    fun `records tab renders arcade hall of fame and navigates back cleanly`() {
        withMainActivity {
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("nav_tab_records").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("HALL OF FAME & TELEMETRY").assertIsDisplayed()
            composeTestRule.onNodeWithTag("records_lazy_column")
                .performScrollToNode(hasTestTag("filter_mode_all"))
            composeTestRule.onNodeWithTag("filter_mode_all").assertIsDisplayed()

            composeTestRule.onNodeWithTag("records_back_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("launch_arena_button")
                .performScrollTo()
                .assertIsDisplayed()
        }
    }

    @Test
    fun `fresh launch defaults to swipe-only arena and customize multiplier is sequence-independent`() {
        withMainActivity {
            composeTestRule.waitForIdle()

            // Sequence A: customize Classic + Hyper + Flat + Full Area BEFORE visiting Arena
            composeTestRule.onNodeWithTag("home_customize_button")
                .performScrollTo()
                .performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("customize_speed_hyper").performScrollTo().performClick()
            composeTestRule.onNodeWithTag("toggle_dynamic_speed").performScrollTo().performClick()
            composeTestRule.onNodeWithTag("toggle_full_area_grid").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            val multNodeA = composeTestRule.onNodeWithTag("customize_total_multiplier").fetchSemanticsNode()
            val multTextA = multNodeA.config[androidx.compose.ui.semantics.SemanticsProperties.Text]
                .joinToString("") { it.text }
            composeTestRule.onNodeWithTag("customize_done_button").performClick()
            composeTestRule.waitForIdle()

            // Launch Arena and verify SWIPE_ONLY (no D-Pad buttons) on first launch
            composeTestRule.onNodeWithTag("launch_arena_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("dpad_up").assertDoesNotExist()
            composeTestRule.onNodeWithTag("arena_swipe_region").assertIsDisplayed()

            // Return home via Pause -> Discard
            composeTestRule.mainClock.autoAdvance = false
            composeTestRule.onNodeWithTag("arena_ready_start_button")
                .performSemanticsAction(SemanticsActions.OnClick)
            composeTestRule.onNodeWithTag("hud_pause_button")
                .performSemanticsAction(SemanticsActions.OnClick)
            composeTestRule.mainClock.autoAdvance = true
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("pause_discard_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("confirm_discard_run_button").performClick()
            composeTestRule.waitForIdle()

            // Sequence B: reset, apply same rules in reverse order, verify EXACT same multiplier
            composeTestRule.onNodeWithTag("home_customize_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("customize_reset_button").performClick()
            composeTestRule.onNodeWithTag("toggle_full_area_grid").performScrollTo().performClick()
            composeTestRule.onNodeWithTag("toggle_dynamic_speed").performScrollTo().performClick()
            composeTestRule.onNodeWithTag("customize_speed_hyper").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            val multNodeB = composeTestRule.onNodeWithTag("customize_total_multiplier").fetchSemanticsNode()
            val multTextB = multNodeB.config[androidx.compose.ui.semantics.SemanticsProperties.Text]
                .joinToString("") { it.text }
            assertEquals(multTextA, multTextB)
        }
    }
}
