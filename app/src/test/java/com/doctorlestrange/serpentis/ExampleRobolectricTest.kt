package com.doctorlestrange.serpentis

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read app_name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Serpentis", appName)
    }

    @Test
    fun `navigate across arcade tabs, customize difficulty popup, and launch arena`() {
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

        composeTestRule.onNodeWithTag("launch_arena_button")
            .performScrollTo()
            .assertIsDisplayed()

        // Navigate to Workshop tab and select a skin
        composeTestRule.onNodeWithTag("nav_tab_workshop").performClick()
        composeTestRule.onNodeWithTag("skin_card_solar_flare")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        // Navigate to Settings tab and change control layout (difficulty toggles live in Home Customize popup)
        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.onNodeWithTag("control_scheme_split_buttons")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        // Navigate to Arena tab and verify board canvas and swipe region are displayed
        composeTestRule.onNodeWithTag("nav_tab_arena").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("snake_board_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("arena_swipe_region").assertIsDisplayed()
    }

    @Test
    fun `switch app themes, custom accents, device colors, and minimalist light or dark play boards`() {
        // Open Workshop and test App Interface Themes (Soft Light, Midnight Cyber, Dark Graphite)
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

        // Switch between Soft Paper (off-white board), AMOLED Black, and Graphite Matte (dark gray board)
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

        // Open Settings and verify quick theme & dynamic color controls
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

    @Test
    fun `pause menu discard button discards run after confirmation and returns to home`() {
        composeTestRule.onNodeWithTag("mode_card_zen")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("nav_tab_arena").performClick()
        composeTestRule.waitForIdle()

        // Use direct semantics click while starting/pausing to avoid Robolectric real-time loop advancing into a wall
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

        // Returned safely to Home screen
        composeTestRule.onNodeWithTag("launch_arena_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `records tab renders paginated hall of fame without errors`() {
        composeTestRule.onNodeWithTag("nav_tab_records").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("HALL OF FAME & TELEMETRY").assertIsDisplayed()
        composeTestRule.onNodeWithTag("records_lazy_column")
            .performScrollToNode(hasTestTag("filter_mode_all"))
        composeTestRule.onNodeWithTag("filter_mode_all").assertIsDisplayed()
    }
}
