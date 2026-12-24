package com.app.lumio.designsystem

import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TextFieldTest {
    @get:Rule
    val component = ComponentRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private var taps = 0

    @After
    fun backToTouch() = instrumentation.setInTouchMode(true)

    @Test
    fun aPasswordIsMaskedForAccessibilityServices() {
        component.show { TextField(TextFieldState("rahasia"), "Kata sandi", password = true) }

        component.nodes { nodes ->
            assertEquals("•••••••", nodes.field().config[SemanticsProperties.EditableText].text)
            assertTrue(SemanticsProperties.Password in nodes.field().config)
        }
    }

    @Test
    fun aPasswordIsMaskedOnTheScreen() {
        component.show { TextField(TextFieldState("rahasia"), "Kata sandi", password = true) }

        assertEquals("•••••••", component.nodes { it.field().textLayout().layoutInput.text.text })
    }

    @Test
    fun aTapFocusesAFieldThatTakesInput() {
        component.show { TextField(TextFieldState(), "Email") }

        component.tap { it.field() }

        component.nodes { nodes ->
            assertTrue(nodes.field().config[SemanticsProperties.Focused])
            assertTrue(SemanticsActions.SetText in nodes.field().config)
        }
    }

    @Test
    fun aDisabledFieldTakesNoInput() {
        component.show { TextField(TextFieldState(), "Email", enabled = false) }

        component.tap { it.field() }

        component.nodes { nodes ->
            assertTrue(SemanticsProperties.Disabled in nodes.field().config)
            assertFalse(nodes.field().config.getOrNull(SemanticsProperties.Focused) == true)
            assertFalse(SemanticsActions.SetText in nodes.field().config)
        }
    }

    @Test
    fun theFieldCarriesItsLabelAndItsError() {
        component.show { TextField(TextFieldState(), "Email", helper = "Bantuan", error = "Email belum lengkap") }

        component.nodes { nodes ->
            assertEquals(listOf("Email"), nodes.field().config[SemanticsProperties.Text].map { it.text })
            assertEquals("Email belum lengkap", nodes.field().config[SemanticsProperties.Error])
        }
    }

    @Test
    fun theFieldKeepsItsHeightWhenAnErrorReplacesTheHelper() {
        var error by mutableStateOf<String?>(null)
        component.show { TextField(TextFieldState("kopi"), "Email", helper = "Bantuan", error = error) }
        val before = component.nodes { it.field().size }

        instrumentation.runOnMainSync { error = "Salah" }

        component.nodes { nodes ->
            assertTrue(SemanticsProperties.Error in nodes.field().config)
            assertEquals(before, nodes.field().size)
        }
    }

    @Test
    fun theTextIsNotCutOffWithLargeText() {
        component.show(fontScale = 2f) { TextField(TextFieldState("kopi"), "Email", Modifier.width(240.dp)) }

        assertFalse(component.nodes { it.field().textLayout().hasVisualOverflow })
    }

    @Test
    fun theEyeShowsAndHidesThePassword() {
        component.show { PasswordField() }
        assertPasswordHidden()

        component.tap { it.button() }
        assertPasswordShown()

        component.tap { it.button() }
        assertPasswordHidden()
    }

    @Test
    fun aShownPasswordStaysMaskedForAccessibilityServices() {
        component.show { PasswordField() }

        component.tap { it.button() }

        assertPasswordShown()
        component.nodes { nodes ->
            assertEquals("•••••••", nodes.field().config[SemanticsProperties.EditableText].text)
            assertTrue(SemanticsProperties.Password in nodes.field().config)
        }
    }

    @Test
    fun aShownPasswordIsHiddenAfterTheBackground() {
        val screen = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        instrumentation.runOnMainSync { screen.lifecycle.currentState = Lifecycle.State.RESUMED }
        component.show {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) { PasswordField() }
        }
        component.tap { it.button() }
        assertPasswordShown()

        instrumentation.runOnMainSync {
            screen.lifecycle.currentState = Lifecycle.State.CREATED
            screen.lifecycle.currentState = Lifecycle.State.RESUMED
        }

        assertPasswordHidden()
    }

    @Test
    fun aShownPasswordIsHiddenWhenTheScreenIsRestored() {
        val state = TextFieldState("rahasia")
        var onScreen by mutableStateOf(true)
        component.show {
            val holder = rememberSaveableStateHolder()
            if (onScreen) holder.SaveableStateProvider("sign-in") { PasswordField(state) }
        }
        component.tap { it.button() }
        assertPasswordShown()

        instrumentation.runOnMainSync { onScreen = false }
        assertTrue(component.nodes { nodes -> nodes.none { SemanticsProperties.EditableText in it.config } })
        instrumentation.runOnMainSync { onScreen = true }

        assertPasswordHidden()
    }

    @Test
    fun theEyeKeepsTheFocusInTheField() {
        component.show { PasswordField() }
        component.tap { it.field() }

        component.tap { it.button() }

        assertPasswordShown()
        assertTrue(component.nodes { it.field().config[SemanticsProperties.Focused] })
    }

    @Test
    fun aDisabledFieldHasADisabledEye() {
        component.show { PasswordField(enabled = false) }

        component.tap { it.button() }

        assertPasswordHidden()
        assertTrue(component.nodes { SemanticsProperties.Disabled in it.button().config })
    }

    @Test
    fun aShownPasswordIsHiddenWhileTheFieldIsDisabled() {
        var enabled by mutableStateOf(true)
        component.show { PasswordField(enabled = enabled) }
        component.tap { it.button() }
        assertPasswordShown()

        instrumentation.runOnMainSync { enabled = false }
        assertPasswordHidden()

        instrumentation.runOnMainSync { enabled = true }
        assertPasswordHidden()
    }

    @Test
    fun aShownPasswordIsHiddenWithoutTheEye() {
        val state = TextFieldState("rahasia")
        var eye by mutableStateOf(true)
        component.show { TextField(state, "Kata sandi", password = true, passwordToggle = eye) }
        component.tap { it.button() }
        assertPasswordShown()

        instrumentation.runOnMainSync { eye = false }

        assertEquals("•••••••", component.nodes { it.field().textLayout().layoutInput.text.text })
    }

    @Test
    fun anotherPasswordStartsHidden() {
        var state by mutableStateOf(TextFieldState("rahasia"))
        component.show { PasswordField(state) }
        component.tap { it.button() }
        assertPasswordShown()

        instrumentation.runOnMainSync { state = TextFieldState("rahasia") }

        assertPasswordHidden()
    }

    @Test
    fun keysOnTheEyeDoNotReachTheField() {
        instrumentation.setInTouchMode(false)
        val state = TextFieldState("rahasia")
        var submits = 0
        component.show {
            TextField(state, "Kata sandi", password = true, onKeyboardAction = { submits++ }, passwordToggle = true)
        }
        focus { it.button() }

        press(KeyEvent.KEYCODE_SPACE, repeats = 3)
        assertPasswordShown()
        press(KeyEvent.KEYCODE_ENTER, repeats = 3)
        assertPasswordHidden()
        press(KeyEvent.KEYCODE_DEL)
        press(KeyEvent.KEYCODE_A)

        assertEquals("rahasia", state.text.toString())
        assertEquals(0, submits)
        assertFalse("The volume key belongs to the system", press(KeyEvent.KEYCODE_VOLUME_UP))
    }

    @Test
    fun tabAndArrowKeysMoveTheFocusOffTheEye() {
        instrumentation.setInTouchMode(false)
        component.show {
            Column {
                PasswordField()
                TextFieldPicker("Hari ini", "Periode", {})
            }
        }

        for (key in listOf(KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_DPAD_DOWN)) {
            focus { it.buttons().first() }

            press(key)

            val name = KeyEvent.keyCodeToString(key)
            assertTrue(name, component.nodes { it.buttons().last().config[SemanticsProperties.Focused] })
        }
    }

    @Test
    fun theLeftArrowGoesFromTheEyeBackToTheField() {
        instrumentation.setInTouchMode(false)
        component.show { PasswordField() }
        focus { it.button() }

        press(KeyEvent.KEYCODE_DPAD_LEFT)

        assertTrue(component.nodes { it.field().config[SemanticsProperties.Focused] })
    }

    @Test
    fun theEyeHasATouchAreaOf48InBothSizes() {
        var size by mutableStateOf(TextFieldSize.Medium)
        component.show { PasswordField(size = size) }

        for (entry in TextFieldSize.entries) {
            instrumentation.runOnMainSync { size = entry }

            component.nodes { nodes ->
                val eye = nodes.button()
                assertEquals("$entry", 48f, eye.inDp(eye.boundsInRoot.width), 1f)
                assertEquals("$entry", 48f, eye.inDp(eye.boundsInRoot.height), 1f)
            }
        }
    }

    @Test
    fun aPasswordFieldHasNoEyeByDefault() {
        component.show { TextField(TextFieldState("rahasia"), "Kata sandi", password = true) }

        assertTrue(component.nodes { it.buttons().isEmpty() })
    }

    @Test
    fun aTapOnThePickerCallsTheAction() {
        component.show { TextFieldPicker("Hari ini", "Periode", { taps++ }) }

        component.tap { it.button() }
        assertEquals(1, taps)

        // The caret: 16 from the edge and 20 wide, in the middle of the 48 field below the label.
        touchButton { bounds, dp -> Offset(bounds.right - 26 * dp, bounds.bottom - 24 * dp) }
        assertEquals(2, taps)
    }

    @Test
    fun thePickerIsAButtonWithItsLabelAndValue() {
        component.show { TextFieldPicker("Hari ini", "Periode", {}) }

        component.nodes { nodes ->
            val picker = nodes.button().config
            assertEquals(listOf("Periode", "Hari ini"), picker[SemanticsProperties.Text].map { it.text })
            assertFalse(SemanticsProperties.EditableText in picker)
            assertFalse(SemanticsActions.SetText in picker)
        }
    }

    @Test
    fun aDisabledPickerIgnoresATap() {
        component.show { TextFieldPicker("Hari ini", "Periode", { taps++ }, enabled = false) }

        component.tap { it.button() }

        assertEquals(0, taps)
        assertTrue(component.nodes { SemanticsProperties.Disabled in it.button().config })
    }

    @Test
    fun thePickerCarriesItsError() {
        component.show { TextFieldPicker("Hari ini", "Periode", {}, error = "Pilih periode") }

        assertEquals("Pilih periode", component.nodes { it.button().config[SemanticsProperties.Error] })
    }

    @Test
    fun thePickerTakesTheKeyboardFocus() {
        instrumentation.setInTouchMode(false)
        component.show { TextFieldPicker("Hari ini", "Periode", {}) }

        focus { it.button() }
    }

    @Test
    fun aPickerInErrorShowsTheKeyboardFocusWithARing() {
        instrumentation.setInTouchMode(false)
        var error by mutableStateOf<String?>("Pilih periode")
        component.show {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp)) {
                // Android may focus the first button by itself.
                TextFieldPicker("Bintaro", "Outlet", {}, labelVisible = false)
                TextFieldPicker("Hari ini", "Periode", {}, error = error, labelVisible = false)
            }
        }
        focus { it.buttons().first() }
        assertFalse(ringIsVisible())

        focus { it.buttons().last() }
        assertTrue(ringIsVisible())

        instrumentation.runOnMainSync { error = null }
        assertFalse(ringIsVisible())
    }

    @Test
    fun aHiddenLabelIsStillRead() {
        component.show {
            Column {
                for (size in TextFieldSize.entries) {
                    TextField(TextFieldState("kopi"), "Cari $size", size = size, labelVisible = false)
                    TextFieldPicker("Hari ini", "Periode $size", {}, size = size, labelVisible = false)
                }
            }
        }

        component.nodes { nodes ->
            val fields = nodes.filter { SemanticsProperties.EditableText in it.config }
            assertEquals(listOf(listOf("Cari Medium"), listOf("Cari Large")), fields.map { it.texts() })
            assertEquals(listOf("kopi", "kopi"), fields.map { it.config[SemanticsProperties.EditableText].text })
            assertEquals(
                listOf(listOf("Periode Medium", "Hari ini"), listOf("Periode Large", "Hari ini")),
                nodes.buttons().map { it.texts() },
            )
            for ((medium, large) in listOf(fields, nodes.buttons())) {
                assertEquals(48f, medium.inDp(medium.size.height.toFloat()), 1f)
                assertEquals(56f, large.inDp(large.size.height.toFloat()), 1f)
            }
        }
    }

    @Test
    fun aLongPickerValueStaysOnOneLine() {
        component.show {
            TextFieldPicker("Kopi Lumio Senopati Raya", "Outlet", {}, Modifier.width(192.dp), labelVisible = false)
        }

        assertEquals(1, component.nodes { it.button().textLayout().lineCount })
    }

    @Test
    fun thePickerValueIsNotCutOffWithLargeText() {
        component.show(fontScale = 2f) {
            TextFieldPicker("Hari ini", "Periode", {}, Modifier.width(128.dp), labelVisible = false)
        }

        assertFalse(component.nodes { it.button().textLayout().hasVisualOverflow })
    }

    @Composable
    private fun PasswordField(
        state: TextFieldState = remember { TextFieldState("rahasia") },
        size: TextFieldSize = TextFieldSize.Medium,
        enabled: Boolean = true,
    ) = TextField(state, "Kata sandi", size = size, enabled = enabled, password = true, passwordToggle = true)

    private fun assertPasswordShown() = assertPassword("rahasia", "Sembunyikan kata sandi")

    private fun assertPasswordHidden() = assertPassword("•••••••", "Tampilkan kata sandi")

    private fun assertPassword(onScreen: String, eye: String) = component.nodes { nodes ->
        assertEquals(onScreen, nodes.field().textLayout().layoutInput.text.text)
        assertEquals(listOf(eye), nodes.button().config[SemanticsProperties.ContentDescription])
    }

    /** A real touch at a [point] of the only button, because [ComponentRule.tap] hits the center. */
    private fun touchButton(point: (bounds: Rect, dp: Float) -> Offset) {
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            component.nodes { nodes ->
                val button = nodes.button()
                val target = point(button.boundsInRoot, button.layoutInfo.density.density)
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, target.x, target.y, 0)
                (button.root as ViewRootForTest).view.dispatchTouchEvent(event)
                event.recycle()
            }
        }
        instrumentation.waitForIdleSync()
    }

    private fun focus(find: (List<SemanticsNode>) -> SemanticsNode) {
        component.nodes { find(it).config[SemanticsActions.RequestFocus].action?.invoke() }
        assertTrue(component.nodes { find(it).config[SemanticsProperties.Focused] })
    }

    /** Holds a key for a number of [repeats] and says whether the component took it. */
    private fun press(key: Int, repeats: Int = 0): Boolean {
        val down = SystemClock.uptimeMillis()
        val events = (0..repeats).map { KeyEvent.ACTION_DOWN to it } + (KeyEvent.ACTION_UP to 0)
        return events.map { (action, repeat) ->
            component.nodes { nodes ->
                val event = KeyEvent(
                    down, SystemClock.uptimeMillis(), action, key, repeat, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                )
                nodes.view().dispatchKeyEvent(event)
            }
        }.any { it }
    }

    /** The ring of the last button lies between 2 and 4 outside its edge. */
    private fun ringIsVisible() = component.nodes { nodes ->
        val picker = nodes.buttons().last()
        val bounds = picker.boundsInRoot
        val dp = picker.layoutInfo.density.density
        val pixel = nodes.view().drawToBitmap().getPixel((bounds.left - 3 * dp).toInt(), (bounds.top + 24 * dp).toInt())
        pixel == LumioColors.borderFocus.toArgb()
    }

    private fun List<SemanticsNode>.view() = (first().root as ViewRootForTest).view

    private fun SemanticsNode.inDp(pixels: Float) = pixels / layoutInfo.density.density

    private fun SemanticsNode.texts() = config[SemanticsProperties.Text].map { it.text }

    private fun List<SemanticsNode>.buttons() =
        filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }

    private fun List<SemanticsNode>.button() = buttons().single()

    private fun List<SemanticsNode>.field() = single { SemanticsProperties.EditableText in it.config }
}
