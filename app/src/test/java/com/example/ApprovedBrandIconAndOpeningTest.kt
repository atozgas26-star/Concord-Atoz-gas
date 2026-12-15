package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ThemePreset
import com.example.ui.components.STARTUP_LAUNCH_DURATION_SECONDS
import com.example.ui.components.StartupSplashOverlay
import com.example.ui.theme.ConcordGasTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ApprovedBrandIconAndOpeningTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun approvedAppIconAndOpeningBackdropAssets_loadCleanlyAcrossResources() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val iconDrawable = ContextCompat.getDrawable(context, R.drawable.img_ca_gas_icon)
        assertNotNull("Approved C&A Gas icon artwork drawable must exist", iconDrawable)

        val backdropBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.img_ca_gas_opening_backdrop)
        assertNotNull("Approved opening backdrop must decode cleanly", backdropBitmap)
        assertTrue(backdropBitmap.width > 0 && backdropBitmap.height > 0)

        val launcherForeground = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)
        val launcherBackground = ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)
        val launcherMipmap = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        val launcherRoundMipmap = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        assertNotNull(launcherForeground)
        assertNotNull(launcherBackground)
        assertNotNull(launcherMipmap)
        assertNotNull(launcherRoundMipmap)
    }

    @Test
    fun openingAnimationDuration_isThreeToFourSeconds_andRendersCleanCaGasBrandingWithoutClutter() {
        assertTrue(
            "Opening duration should be approximately 3-4 seconds",
            STARTUP_LAUNCH_DURATION_SECONDS in 3.0f..4.2f
        )

        var preparedNextScreen = false
        var splashFinished = false
        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                StartupSplashOverlay(
                    themePreset = ThemePreset.EMERALD_CORPORATE,
                    soundEnabled = false,
                    onPrepareNextScreen = { preparedNextScreen = true },
                    onSplashFinished = { splashFinished = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("startup_splash_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("animated_logo_emblem").assertExists()
        composeRule.onNodeWithTag("splash_welcome_headline").assertExists()
        composeRule.onNodeWithTag("splash_company_headline").assertExists()
        composeRule.onNodeWithTag("splash_loading_indicator").assertExists()
        composeRule.onNodeWithText("C&A GAS").assertExists()
        // No unnecessary buttons, audio toggles, or countdown labels
        composeRule.onNodeWithTag("splash_skip_button").assertDoesNotExist()
        composeRule.onNodeWithTag("splash_sound_mute_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("splash_countdown_label").assertDoesNotExist()

        composeRule.waitUntil(timeoutMillis = 6_000L) { splashFinished }
        assertTrue("Login Screen preparation must run prior to dissolve", preparedNextScreen)
        assertTrue("Splash must smoothly transition when complete", splashFinished)
        assertEquals(3.2f, STARTUP_LAUNCH_DURATION_SECONDS)
    }
}
