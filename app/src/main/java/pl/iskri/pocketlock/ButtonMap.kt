package pl.iskri.pocketlock

import android.view.KeyEvent
import kotlin.math.abs

/**
 * Friendly names for the gamepad/console key codes that can appear on the lock screen. Any key
 * code without a dedicated name falls back to its platform name.
 */
object ButtonMap {

    /**
     * Maps the D-pad, which many handhelds report only as the analog HAT axes (no DPAD key
     * events), to the matching DPAD key code so it can be handled like any other button.
     */
    fun hatKey(hatX: Float, hatY: Float): Int? {
        if (abs(hatX) < 0.5f && abs(hatY) < 0.5f) return null
        return if (abs(hatX) >= abs(hatY)) {
            if (hatX > 0f) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        } else {
            if (hatY > 0f) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP
        }
    }

    private val names = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to "A",
        KeyEvent.KEYCODE_BUTTON_B to "B",
        KeyEvent.KEYCODE_BUTTON_X to "X",
        KeyEvent.KEYCODE_BUTTON_Y to "Y",
        KeyEvent.KEYCODE_BUTTON_L1 to "L1",
        KeyEvent.KEYCODE_BUTTON_R1 to "R1",
        KeyEvent.KEYCODE_BUTTON_L2 to "L2 (digital)",
        KeyEvent.KEYCODE_BUTTON_R2 to "R2 (digital)",
        KeyEvent.KEYCODE_BUTTON_THUMBL to "Left stick press (L3)",
        KeyEvent.KEYCODE_BUTTON_THUMBR to "Right stick press (R3)",
        KeyEvent.KEYCODE_BUTTON_START to "Start",
        KeyEvent.KEYCODE_BUTTON_SELECT to "Select",
        KeyEvent.KEYCODE_BUTTON_MODE to "Mode / Home",
        KeyEvent.KEYCODE_DPAD_UP to "D-pad Up",
        KeyEvent.KEYCODE_DPAD_DOWN to "D-pad Down",
        KeyEvent.KEYCODE_DPAD_LEFT to "D-pad Left",
        KeyEvent.KEYCODE_DPAD_RIGHT to "D-pad Right",
        KeyEvent.KEYCODE_DPAD_CENTER to "D-pad Center",
        KeyEvent.KEYCODE_VOLUME_UP to "Volume +",
        KeyEvent.KEYCODE_VOLUME_DOWN to "Volume -",
        KeyEvent.KEYCODE_BACK to "Back",
        KeyEvent.KEYCODE_MENU to "Menu",
        KeyEvent.KEYCODE_HOME to "Home"
    )

    private val badges = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to HintPart.Badge(ControllerButton.A),
        KeyEvent.KEYCODE_BUTTON_B to HintPart.Badge(ControllerButton.B),
        KeyEvent.KEYCODE_BUTTON_X to HintPart.Badge(ControllerButton.X),
        KeyEvent.KEYCODE_BUTTON_Y to HintPart.Badge(ControllerButton.Y),
        KeyEvent.KEYCODE_BUTTON_L1 to HintPart.Badge(ControllerButton.L1),
        KeyEvent.KEYCODE_BUTTON_R1 to HintPart.Badge(ControllerButton.R1),
        KeyEvent.KEYCODE_BUTTON_L2 to HintPart.Badge(ControllerButton.L2),
        KeyEvent.KEYCODE_BUTTON_R2 to HintPart.Badge(ControllerButton.R2),
        KeyEvent.KEYCODE_BUTTON_THUMBL to HintPart.Badge(ControllerButton.L3),
        KeyEvent.KEYCODE_BUTTON_THUMBR to HintPart.Badge(ControllerButton.R3),
        KeyEvent.KEYCODE_BUTTON_START to HintPart.Badge(ControllerButton.START),
        KeyEvent.KEYCODE_BUTTON_SELECT to HintPart.Badge(ControllerButton.SELECT),
        KeyEvent.KEYCODE_DPAD_UP to HintPart.Dpad(DpadDir.UP),
        KeyEvent.KEYCODE_DPAD_DOWN to HintPart.Dpad(DpadDir.DOWN),
        KeyEvent.KEYCODE_DPAD_LEFT to HintPart.Dpad(DpadDir.LEFT),
        KeyEvent.KEYCODE_DPAD_RIGHT to HintPart.Dpad(DpadDir.RIGHT)
    )

    fun badge(keyCode: Int): HintPart? = badges[keyCode]

    fun name(keyCode: Int): String = names[keyCode] ?: platformName(keyCode)

    fun label(keyCode: Int): String = "${name(keyCode)} (keyCode $keyCode)"

    private fun platformName(keyCode: Int): String =
        KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_").replace('_', ' ')

    private val shortNames = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to "A",
        KeyEvent.KEYCODE_BUTTON_B to "B",
        KeyEvent.KEYCODE_BUTTON_X to "X",
        KeyEvent.KEYCODE_BUTTON_Y to "Y",
        KeyEvent.KEYCODE_BUTTON_L1 to "L1",
        KeyEvent.KEYCODE_BUTTON_R1 to "R1",
        KeyEvent.KEYCODE_BUTTON_L2 to "L2",
        KeyEvent.KEYCODE_BUTTON_R2 to "R2",
        KeyEvent.KEYCODE_BUTTON_THUMBL to "L3",
        KeyEvent.KEYCODE_BUTTON_THUMBR to "R3",
        KeyEvent.KEYCODE_BUTTON_START to "Start",
        KeyEvent.KEYCODE_BUTTON_SELECT to "Select",
        KeyEvent.KEYCODE_BUTTON_MODE to "Mode",
        KeyEvent.KEYCODE_DPAD_UP to "↑",
        KeyEvent.KEYCODE_DPAD_DOWN to "↓",
        KeyEvent.KEYCODE_DPAD_LEFT to "←",
        KeyEvent.KEYCODE_DPAD_RIGHT to "→",
        KeyEvent.KEYCODE_DPAD_CENTER to "●"
    )

    fun shortName(keyCode: Int): String = shortNames[keyCode] ?: platformName(keyCode)

    // Retro and Xbox layouts swap A/B and X/Y, so a code must match in either layout
    private val layoutTwins = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_BUTTON_B to KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_BUTTON_X to KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BUTTON_Y to KeyEvent.KEYCODE_BUTTON_X
    )

    private fun layoutTwin(keyCode: Int): Int = layoutTwins[keyCode] ?: keyCode

    fun codeMatches(entered: List<Int>, code: List<Int>): Boolean =
        entered.size == code.size && (entered == code || entered == code.map(::layoutTwin))

    fun isCodeKey(keyCode: Int): Boolean =
        KeyEvent.isGamepadButton(keyCode) || keyCode in dpadKeys

    private val dpadKeys = setOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER
    )

    val confirmKeys: Set<Int> = setOf(
        KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER
    )

    val startKeys: Set<Int> = setOf(
        KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER
    )
}
