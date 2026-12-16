package dev.wledalarm.ui

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.wledalarm.R
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.DeviceSettings
import dev.wledalarm.settings.DiagnosticLog
import dev.wledalarm.settings.SettingsStorage
import dev.wledalarm.wled.WledFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val bedroom = DeviceSettings(address = "192.168.1.40", name = "Bedroom")

    private class FakeStorage(var saved: AppSettings) : SettingsStorage {
        override fun read(): AppSettings = saved
        override fun save(settings: AppSettings) {
            saved = settings
        }
    }

    /** Renders MainScreen against a fake store and records the system actions the screen asks for. */
    private inner class Screen(
        settings: AppSettings,
        private val hasAccess: Boolean,
        private val setup: WledSetupState = WledSetupState()
    ) {
        val storage = FakeStorage(settings)
        var accessRequests = 0
        private val editor = DeviceEditor(storage, clearDeviceResults = {}, onSaved = {})
        private val actions = ScreenActions(
            editor = editor,
            onPermissionClick = { accessRequests++ },
            onExactAlarmClick = {},
            onCheckConnection = {},
            onCheckDevice = {},
            onDiscover = {},
            onStopDiscovery = {},
            onLoadPresets = {},
            onPreview = {},
            onResolveNames = {},
            onAppSettings = {},
            onAppearanceChange = {}
        )

        init {
            compose.setContent {
                MaterialTheme {
                    val state = ScreenState(
                        settings = editor.settings,
                        selectedDevice = editor.selected,
                        permissionGranted = hasAccess,
                        diagnostics = DiagnosticLog(),
                        setup = setup,
                        appearance = Appearance.SYSTEM,
                        nextAlarm = null,
                        sunrise = SunriseState()
                    )
                    MainScreen(state, actions)
                }
            }
        }
    }

    private fun text(@StringRes id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun firstLaunchAsksForAccessAndALight() {
        val screen = Screen(AppSettings(), hasAccess = false)

        compose.onNodeWithText(text(R.string.no_lights)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.access_warning)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.access_allow)).performClick()

        assertEquals(1, screen.accessRequests)
    }

    @Test
    fun switchExplainsMissingAccessInsteadOfDoingNothing() {
        val screen = Screen(AppSettings(listOf(bedroom)), hasAccess = false)

        compose.onNodeWithText(text(R.string.sync_switch)).performClick()

        compose.onNodeWithText(text(R.string.needs_access_first)).assertIsDisplayed()
        assertEquals(false, screen.storage.saved.isEnabled)
    }

    @Test
    fun switchExplainsMissingLight() {
        Screen(AppSettings(), hasAccess = true)

        compose.onNodeWithText(text(R.string.sync_switch)).performClick()

        compose.onNodeWithText(text(R.string.needs_light_first)).assertIsDisplayed()
    }

    @Test
    fun switchTurnsAlarmLightsOnAndOff() {
        val screen = Screen(AppSettings(listOf(bedroom)), hasAccess = true)
        val switch = compose.onNodeWithText(text(R.string.sync_switch))

        switch.performClick()
        switch.assertIsOn()
        assertTrue(screen.storage.saved.isEnabled)

        switch.performClick()
        switch.assertIsOff()
        assertEquals(false, screen.storage.saved.isEnabled)
    }

    @Test
    fun lightShowsNameAndAddress() {
        Screen(AppSettings(listOf(bedroom)), hasAccess = true)

        compose.onNodeWithText("Bedroom").assertIsDisplayed()
        compose.onNodeWithText("192.168.1.40").assertIsDisplayed()
    }

    @Test
    fun removingTheOnlyLightReturnsToTheEmptyState() {
        val screen = Screen(AppSettings(listOf(bedroom)), hasAccess = true)

        compose.onNodeWithText("Bedroom").performClick()
        compose.onNodeWithContentDescription(text(R.string.light_options)).performClick()
        compose.onNodeWithText(text(R.string.remove_light)).performClick()
        compose.onNodeWithText(text(R.string.remove)).performClick()

        compose.onNodeWithText(text(R.string.no_lights)).assertIsDisplayed()
        assertEquals(listOf(DeviceSettings()), screen.storage.saved.devices)
    }

    @Test
    fun failedPreviewIsExplainedInPlainLanguage() {
        val setup = WledSetupState(
            connection = RequestStatus.Failed(WledFailure.UNREACHABLE),
            preview = RequestStatus.Failed(WledFailure.UNREACHABLE)
        )
        Screen(AppSettings(listOf(bedroom)), hasAccess = true, setup = setup)

        compose.onNodeWithText("Bedroom").performClick()

        compose.onNodeWithText(text(R.string.connection_offline)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.failure_unreachable)).assertIsDisplayed()
    }

    @Test
    fun doneSavesTheLightChanges() {
        val screen = Screen(AppSettings(listOf(bedroom.copy(presetId = 3))), hasAccess = true)

        compose.onNodeWithText("Bedroom").performClick()
        compose.onNodeWithText(text(R.string.preset)).performClick()
        compose.onNodeWithText(text(R.string.keep_current_preset), useUnmergedTree = true).performClick()
        compose.onNodeWithText(text(R.string.done)).performClick()

        assertEquals(null, screen.storage.saved.devices.single().presetId)
    }

    @Test
    fun closingTheSheetWithBackKeepsTheLightChanges() {
        val screen = Screen(AppSettings(listOf(bedroom.copy(presetId = 3))), hasAccess = true)

        compose.onNodeWithText("Bedroom").performClick()
        compose.onNodeWithText(text(R.string.preset)).performClick()
        compose.onNodeWithText(text(R.string.keep_current_preset), useUnmergedTree = true).performClick()
        Espresso.pressBack()
        compose.waitForIdle()

        assertEquals(null, screen.storage.saved.devices.single().presetId)
        compose.onNodeWithText(text(R.string.done)).assertDoesNotExist()
    }
}
