package io.github.beniox.wledalarm.ui

import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.beniox.wledalarm.R
import io.github.beniox.wledalarm.platform.AlarmApp
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.DiagnosticLog
import io.github.beniox.wledalarm.settings.SAMSUNG_CLOCK_PACKAGE
import io.github.beniox.wledalarm.settings.SettingsStorage
import io.github.beniox.wledalarm.wled.WledFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val bedroom = DeviceSettings(address = "192.168.1.40", name = "Bedroom")
    private val installedApps = listOf(
        AlarmApp(SAMSUNG_CLOCK_PACKAGE, "Samsung Clock"),
        AlarmApp("com.example.alarm", "Other Alarm")
    )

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
                        sunrise = SunriseState(),
                        installedAlarmApps = installedApps
                    )
                    MainScreen(state, actions)
                }
            }
        }
    }

    private fun text(@StringRes id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun alarmAppsCanBeChosenAndAMissingChoiceIsShown() {
        val screen = Screen(AppSettings(listOf(bedroom)), hasAccess = true)
        compose.onNodeWithText("Samsung Clock").assertIsDisplayed()

        compose.onNodeWithText(text(R.string.alarm_apps)).performClick()
        compose.onNodeWithText("Other Alarm").performClick()
        compose.onNodeWithText("Samsung Clock", useUnmergedTree = true).performClick()
        compose.onNodeWithText(text(R.string.done)).performClick()

        assertTrue("com.example.alarm" in screen.storage.saved.alarmApps)
        assertFalse(SAMSUNG_CLOCK_PACKAGE in screen.storage.saved.alarmApps)
        compose.onNodeWithText("Other Alarm").assertIsDisplayed()
    }

    @Test
    fun noSelectedAlarmAppIsFlagged() {
        Screen(AppSettings(listOf(bedroom), alarmApps = emptySet()), hasAccess = true)

        compose.onNodeWithText(text(R.string.alarm_apps_none)).assertIsDisplayed()
    }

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
        compose.waitForIdle()
        // Sent to the focused window, which is the sheet's own window; Espresso.pressBack may wait on the
        // activity window instead and time out.
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.done)).assertDoesNotExist()
        assertEquals(null, screen.storage.saved.devices.single().presetId)
    }
}
