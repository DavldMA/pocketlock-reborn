package pl.iskri.pocketlock

import android.content.Context
import android.content.SharedPreferences

object Prefs {

    private const val FILE = "pocketlock"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_KEY = "last_key"
    private const val KEY_ANIMATION_TYPE = "animation_type"
    private const val KEY_ANIMATION_DURATION = "animation_duration"
    private const val DEFAULT_ANIMATION_DURATION = 350
    private const val KEY_BARS_VISIBLE = "bars_visible"
    private const val KEY_SYSTEM_KEYGUARD = "system_keyguard_seen"

    const val ANIMATION_SLIDE_DOWN = "slide_down"
    const val ANIMATION_SLIDE_UP = "slide_up"
    const val ANIMATION_FADE = "fade"
    const val ANIMATION_ZOOM_OUT = "zoom_out"
    const val ANIMATION_ZOOM_IN = "zoom_in"
    const val ANIMATION_FADE_SLIDE = "fade_slide"
    const val ANIMATION_IRIS = "iris"
    const val ANIMATION_SPLIT = "split"
    const val ANIMATION_CRT = "crt"
    const val ANIMATION_SHRINK = "shrink"
    const val CLOCK_FORMAT_SYSTEM = "system"
    const val CLOCK_FORMAT_24 = "24"
    const val CLOCK_FORMAT_12 = "12"
    private const val KEY_SOUND = "sound_status"
    private const val KEY_SOUND_ENABLED = "sound_enabled"
    private const val KEY_MEDIA_MUTED = "media_muted"
    private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
    private const val KEY_NOTIFICATION_ENABLED = "notification_enabled"
    private const val KEY_SCREEN_OFF_SECONDS = "screen_off_seconds"
    private const val KEY_LOCK_DELAY_SECONDS = "lock_delay_seconds"
    private const val DEFAULT_SCREEN_OFF_SECONDS = 10
    private const val KEY_REMEMBER_PRESSES = "remember_presses"
    private const val KEY_TOUCH_ENABLED = "touch_enabled"
    private const val KEY_TRIGGERS_ENABLED = "triggers_enabled"
    private const val KEY_BUTTONS_KNOWN = "buttons_known"
    private const val KEY_BUTTONS_REMOVED = "buttons_removed"
    private const val KEY_PRESS_COUNT = "press_count"
    private const val KEY_WIZARD_DONE = "wizard_done"
    private const val KEY_BUTTON_STYLE = "button_style"

    private const val KEY_BG_ENABLED = "bg_enabled"
    private const val KEY_BG_SCALE = "bg_scale"
    private const val KEY_BG_OFFSET_X = "bg_offset_x"
    private const val KEY_BG_OFFSET_Y = "bg_offset_y"
    private const val KEY_DOT_SCALE = "dot_scale"
    private const val KEY_DOT_SPACING = "dot_spacing"
    private const val KEY_DOT_CENTER_X = "dot_center_x"
    private const val KEY_DOT_CENTER_Y = "dot_center_y"
    private const val KEY_DOT_ACTIVE_COLOR = "dot_active_color"
    private const val KEY_DOT_INACTIVE_COLOR = "dot_inactive_color"
    private const val KEY_TOPBAR_ENABLED = "topbar_enabled"
    private const val KEY_TOPBAR_BG_COLOR = "topbar_bg_color"
    private const val KEY_TOPBAR_TEXT_COLOR = "topbar_text_color"
    private const val KEY_TOPBAR_SCALE = "topbar_scale"
    private const val KEY_TOPBAR_CLOCK_ENABLED = "topbar_clock_enabled"
    private const val KEY_TOPBAR_CLOCK_FORMAT = "topbar_clock_format"
    private const val KEY_TOPBAR_MARGIN_TOP = "topbar_margin_top"
    private const val KEY_TOPBAR_MARGIN_RIGHT = "topbar_margin_right"
    private const val KEY_TOPBAR_MARGIN_LEFT = "topbar_margin_left"
    private const val KEY_TOPBAR_DEFAULTS_VERSION = "topbar_defaults_version"

    private const val KEY_LOCK_STYLE = "lock_style"
    private const val KEY_PASSCODE = "passcode"
    private const val KEY_BG_TYPE = "bg_type"
    private const val KEY_BG_MEDIA_W = "bg_media_w"
    private const val KEY_BG_MEDIA_H = "bg_media_h"

    const val BG_IMAGE = "image"
    const val BG_GIF = "gif"
    const val BG_VIDEO = "video"

    fun sp(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun look(context: Context): SharedPreferences = DualScreen.themePrefs(context) ?: sp(context)

    fun isScreenKey(key: String): Boolean = SCREEN_KEY_PREFIXES.any { key.startsWith(it) }

    private val SCREEN_KEY_PREFIXES = listOf("bg_", "dot_", "topbar_")

    fun isEnabled(context: Context): Boolean = sp(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun buttonStyle(context: Context): ButtonStyle =
        sp(context).getString(KEY_BUTTON_STYLE, null)
            ?.let { name -> ButtonStyle.entries.firstOrNull { it.name == name } }
            ?: ButtonStyle.XBOX

    fun setButtonStyle(context: Context, style: ButtonStyle) {
        sp(context).edit().putString(KEY_BUTTON_STYLE, style.name).apply()
    }

    fun isWizardDone(context: Context): Boolean =
        sp(context).getBoolean(KEY_WIZARD_DONE, false)

    fun setWizardDone(context: Context, done: Boolean) {
        sp(context).edit().putBoolean(KEY_WIZARD_DONE, done).apply()
    }

    fun isSoundEnabled(context: Context): Boolean =
        sp(context).getBoolean(KEY_SOUND_ENABLED, true)

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun isVibrationEnabled(context: Context): Boolean =
        sp(context).getBoolean(KEY_VIBRATION_ENABLED, true)

    fun setVibrationEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply()
    }

    fun isNotificationEnabled(context: Context): Boolean =
        sp(context).getBoolean(KEY_NOTIFICATION_ENABLED, true)

    fun setNotificationEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_NOTIFICATION_ENABLED, enabled).apply()
    }

    fun screenOffSeconds(context: Context): Int =
        sp(context).getInt(KEY_SCREEN_OFF_SECONDS, DEFAULT_SCREEN_OFF_SECONDS)

    fun setScreenOffSeconds(context: Context, seconds: Int) {
        sp(context).edit().putInt(KEY_SCREEN_OFF_SECONDS, seconds).apply()
    }

    fun lockDelaySeconds(context: Context): Int = sp(context).getInt(KEY_LOCK_DELAY_SECONDS, 0)

    fun setLockDelaySeconds(context: Context, seconds: Int) {
        sp(context).edit().putInt(KEY_LOCK_DELAY_SECONDS, seconds).apply()
    }

    /** Whether the already-pressed dots are kept when the screen turns off again. */
    fun rememberPresses(context: Context): Boolean =
        sp(context).getBoolean(KEY_REMEMBER_PRESSES, false)

    fun setRememberPresses(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_REMEMBER_PRESSES, enabled).apply()
    }

    /** Whether tapping the screen counts as an unlock press. */
    fun isTouchEnabled(context: Context): Boolean =
        sp(context).getBoolean(KEY_TOUCH_ENABLED, true)

    fun setTouchEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_TOUCH_ENABLED, enabled).apply()
    }

    /** Whether the analog L2/R2 triggers count as unlock presses. */
    fun isTriggersEnabled(context: Context): Boolean =
        sp(context).getBoolean(KEY_TRIGGERS_ENABLED, true)

    fun setTriggersEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean(KEY_TRIGGERS_ENABLED, enabled).apply()
    }

    /** Every button/key code ever seen on the lock screen; used to populate the buttons list. */
    fun capturedButtons(context: Context): Set<Int> =
        sp(context).getStringSet(KEY_BUTTONS_KNOWN, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()

    fun captureButton(context: Context, keyCode: Int) {
        val sp = sp(context)
        val current = sp.getStringSet(KEY_BUTTONS_KNOWN, emptySet()) ?: emptySet()
        val value = keyCode.toString()
        if (value in current) return
        val next = HashSet(current)
        next.add(value)
        sp.edit().putStringSet(KEY_BUTTONS_KNOWN, next).apply()
    }

    /**
     * Buttons the user removed from the unlock list. A key code that is not here is allowed, so
     * every button the app detects works by default and only explicit removals restrict it.
     */
    fun removedButtons(context: Context): Set<Int> =
        sp(context).getStringSet(KEY_BUTTONS_REMOVED, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()

    fun removeButton(context: Context, keyCode: Int) {
        val sp = sp(context)
        val next = HashSet(sp.getStringSet(KEY_BUTTONS_REMOVED, emptySet()) ?: emptySet())
        if (!next.add(keyCode.toString())) return
        sp.edit().putStringSet(KEY_BUTTONS_REMOVED, next).apply()
    }

    fun restoreButton(context: Context, keyCode: Int) {
        val sp = sp(context)
        val current = sp.getStringSet(KEY_BUTTONS_REMOVED, emptySet()) ?: emptySet()
        val value = keyCode.toString()
        if (value !in current) return
        val next = HashSet(current)
        next.remove(value)
        sp.edit().putStringSet(KEY_BUTTONS_REMOVED, next).apply()
    }

    /** Removes every detected button from the unlock list. */
    fun removeAllButtons(context: Context) {
        val removed = capturedButtons(context).map { it.toString() }.toSet()
        sp(context).edit().putStringSet(KEY_BUTTONS_REMOVED, removed).apply()
    }

    /** A detected button that is not removed; the unlock fallback uses the lowest one. */
    fun fallbackButton(context: Context): Int? =
        (capturedButtons(context) - removedButtons(context)).minOrNull()
            ?: capturedButtons(context).minOrNull()

    /**
     * Whether at least one unlock method is currently enabled. Used as a safety net: if the
     * user turned everything off (touch, triggers and every detected button), taps and one
     * detected button keep working so the screen can never be locked for good.
     */
    fun hasUnlockMethod(context: Context): Boolean =
        isTouchEnabled(context) ||
            isTriggersEnabled(context) ||
            (capturedButtons(context) - removedButtons(context)).isNotEmpty()

    fun isButtonAllowed(context: Context, keyCode: Int): Boolean {
        if (keyCode !in removedButtons(context)) return true
        return !hasUnlockMethod(context) && keyCode == fallbackButton(context)
    }

    fun pressCount(context: Context): Int = sp(context).getInt(KEY_PRESS_COUNT, 0)

    fun setPressCount(context: Context, count: Int) {
        sp(context).edit().putInt(KEY_PRESS_COUNT, count).apply()
    }

    /** Whether the system bars were visible before the screen was locked; null if unknown. */
    fun barsVisible(context: Context): Boolean? =
        if (sp(context).contains(KEY_BARS_VISIBLE)) {
            sp(context).getBoolean(KEY_BARS_VISIBLE, false)
        } else {
            null
        }

    fun setBarsVisible(context: Context, visible: Boolean) {
        sp(context).edit().putBoolean(KEY_BARS_VISIBLE, visible).apply()
    }

    fun systemKeyguardSeen(context: Context): Boolean? =
        if (sp(context).contains(KEY_SYSTEM_KEYGUARD)) {
            sp(context).getBoolean(KEY_SYSTEM_KEYGUARD, false)
        } else {
            null
        }

    fun setSystemKeyguardSeen(context: Context, seen: Boolean) {
        sp(context).edit().putBoolean(KEY_SYSTEM_KEYGUARD, seen).apply()
    }

    fun clearSystemKeyguardSeen(context: Context) {
        sp(context).edit().remove(KEY_SYSTEM_KEYGUARD).apply()
    }

    fun animationType(context: Context): String =
        sp(context).getString(KEY_ANIMATION_TYPE, ANIMATION_SLIDE_DOWN)
            ?: ANIMATION_SLIDE_DOWN

    fun setAnimationType(context: Context, value: String) {
        sp(context).edit().putString(KEY_ANIMATION_TYPE, value).apply()
    }

    fun animationDuration(context: Context): Int =
        sp(context).getInt(KEY_ANIMATION_DURATION, DEFAULT_ANIMATION_DURATION)

    fun setAnimationDuration(context: Context, value: Int) {
        sp(context).edit().putInt(KEY_ANIMATION_DURATION, value).apply()
    }

    fun lastKey(context: Context): String =
        sp(context).getString(KEY_LAST_KEY, "-") ?: "-"

    fun setLastKey(context: Context, value: String) {
        sp(context).edit().putString(KEY_LAST_KEY, value).apply()
    }

    fun soundStatus(context: Context): String =
        sp(context).getString(KEY_SOUND, "-") ?: "-"

    fun setSoundStatus(context: Context, value: String) {
        sp(context).edit().putString(KEY_SOUND, value).apply()
    }

    /** Whether the media stream was muted by the lock and still has to be restored. */
    fun mediaMuted(context: Context): Boolean =
        sp(context).getBoolean(KEY_MEDIA_MUTED, false)

    fun setMediaMuted(context: Context, muted: Boolean) {
        sp(context).edit().putBoolean(KEY_MEDIA_MUTED, muted).apply()
    }

    fun isBackgroundEnabled(context: Context): Boolean =
        look(context).getBoolean(KEY_BG_ENABLED, false)

    fun setBackgroundEnabled(context: Context, enabled: Boolean) {
        look(context).edit().putBoolean(KEY_BG_ENABLED, enabled).apply()
    }

    fun lockStyle(context: Context): LockStyle =
        LockStyle.fromId(sp(context).getString(KEY_LOCK_STYLE, null))

    fun setLockStyle(context: Context, style: LockStyle) {
        sp(context).edit().putString(KEY_LOCK_STYLE, style.id).apply()
    }

    fun passcode(context: Context): List<Int> =
        sp(context).getString(KEY_PASSCODE, "")
            ?.split(',')
            ?.mapNotNull { it.toIntOrNull() }
            ?: emptyList()

    fun setPasscode(context: Context, code: List<Int>) {
        sp(context).edit().putString(KEY_PASSCODE, code.joinToString(",")).apply()
    }

    fun hasPasscode(context: Context): Boolean = passcode(context).isNotEmpty()

    fun backgroundType(context: Context): String =
        look(context).getString(KEY_BG_TYPE, BG_IMAGE) ?: BG_IMAGE

    fun setBackgroundType(context: Context, type: String) {
        look(context).edit().putString(KEY_BG_TYPE, type).apply()
    }

    fun backgroundMediaWidth(context: Context): Int = look(context).getInt(KEY_BG_MEDIA_W, 0)

    fun backgroundMediaHeight(context: Context): Int = look(context).getInt(KEY_BG_MEDIA_H, 0)

    fun setBackgroundMediaSize(context: Context, width: Int, height: Int) {
        look(context).edit().putInt(KEY_BG_MEDIA_W, width).putInt(KEY_BG_MEDIA_H, height).apply()
    }

    fun backgroundScale(context: Context): Float = look(context).getFloat(KEY_BG_SCALE, 1f)

    fun setBackgroundScale(context: Context, value: Float) {
        look(context).edit().putFloat(KEY_BG_SCALE, value).apply()
    }

    fun backgroundOffsetX(context: Context): Float = look(context).getFloat(KEY_BG_OFFSET_X, 0f)

    fun backgroundOffsetY(context: Context): Float = look(context).getFloat(KEY_BG_OFFSET_Y, 0f)

    fun setBackgroundOffset(context: Context, x: Float, y: Float) {
        look(context).edit().putFloat(KEY_BG_OFFSET_X, x).putFloat(KEY_BG_OFFSET_Y, y).apply()
    }

    fun dotScale(context: Context): Float = look(context).getFloat(KEY_DOT_SCALE, 1.2f)

    fun setDotScale(context: Context, value: Float) {
        look(context).edit().putFloat(KEY_DOT_SCALE, value).apply()
    }

    fun dotSpacing(context: Context): Float = look(context).getFloat(KEY_DOT_SPACING, 1f)

    fun setDotSpacing(context: Context, value: Float) {
        look(context).edit().putFloat(KEY_DOT_SPACING, value).apply()
    }

    fun dotCenterX(context: Context): Float = look(context).getFloat(KEY_DOT_CENTER_X, 0.5f)

    fun dotCenterY(context: Context): Float = look(context).getFloat(KEY_DOT_CENTER_Y, 0.5f)

    fun setDotCenter(context: Context, x: Float, y: Float) {
        look(context).edit().putFloat(KEY_DOT_CENTER_X, x).putFloat(KEY_DOT_CENTER_Y, y).apply()
    }

    fun dotActiveColor(context: Context): Int =
        look(context).getInt(KEY_DOT_ACTIVE_COLOR, 0xFFFFFFFF.toInt())

    fun setDotActiveColor(context: Context, color: Int) {
        look(context).edit().putInt(KEY_DOT_ACTIVE_COLOR, color).apply()
    }

    fun dotInactiveColor(context: Context): Int =
        look(context).getInt(KEY_DOT_INACTIVE_COLOR, 0x26FFFFFF)

    fun setDotInactiveColor(context: Context, color: Int) {
        look(context).edit().putInt(KEY_DOT_INACTIVE_COLOR, color).apply()
    }

    /** Whether the custom top bar (time + battery) is shown on the lock screen. */
    fun isTopBarEnabled(context: Context): Boolean =
        look(context).getBoolean(KEY_TOPBAR_ENABLED, false)

    /** Apply the requested top-bar defaults once when upgrading an existing installation. */
    fun applyTopBarDefaultsAfterUpdate(context: Context) {
        val prefs = look(context)
        if (prefs.getInt(KEY_TOPBAR_DEFAULTS_VERSION, 0) >= 1) return
        prefs.edit()
            .putInt(KEY_TOPBAR_DEFAULTS_VERSION, 1)
            .putBoolean(KEY_TOPBAR_ENABLED, false)
            .putInt(KEY_TOPBAR_BG_COLOR, 0x00000000)
            .putInt(KEY_TOPBAR_TEXT_COLOR, 0xFFFFFFFF.toInt())
            .putFloat(KEY_TOPBAR_SCALE, 0.9f)
            .putFloat(KEY_TOPBAR_MARGIN_TOP, 10f)
            .putFloat(KEY_TOPBAR_MARGIN_RIGHT, 10f)
            .putFloat(KEY_TOPBAR_MARGIN_LEFT, 10f)
            .apply()
    }

    fun setTopBarEnabled(context: Context, enabled: Boolean) {
        look(context).edit().putBoolean(KEY_TOPBAR_ENABLED, enabled).apply()
    }

    /** Background colour of the top bar; fully transparent by default (alpha 0). */
    fun topBarBackgroundColor(context: Context): Int =
        look(context).getInt(KEY_TOPBAR_BG_COLOR, 0x00000000)

    fun setTopBarBackgroundColor(context: Context, color: Int) {
        look(context).edit().putInt(KEY_TOPBAR_BG_COLOR, color).apply()
    }

    fun topBarTextColor(context: Context): Int =
        look(context).getInt(KEY_TOPBAR_TEXT_COLOR, 0xFFFFFFFF.toInt())

    fun setTopBarTextColor(context: Context, color: Int) {
        look(context).edit().putInt(KEY_TOPBAR_TEXT_COLOR, color).apply()
    }

    fun topBarScale(context: Context): Float = look(context).getFloat(KEY_TOPBAR_SCALE, 0.9f)

    fun setTopBarScale(context: Context, value: Float) {
        look(context).edit().putFloat(KEY_TOPBAR_SCALE, value).apply()
    }

    fun isTopBarClockEnabled(context: Context): Boolean =
        look(context).getBoolean(KEY_TOPBAR_CLOCK_ENABLED, true)

    fun setTopBarClockEnabled(context: Context, enabled: Boolean) {
        look(context).edit().putBoolean(KEY_TOPBAR_CLOCK_ENABLED, enabled).apply()
    }

    fun topBarClockFormat(context: Context): String =
        look(context).getString(KEY_TOPBAR_CLOCK_FORMAT, CLOCK_FORMAT_SYSTEM)
            ?: CLOCK_FORMAT_SYSTEM

    fun setTopBarClockFormat(context: Context, format: String) {
        look(context).edit().putString(KEY_TOPBAR_CLOCK_FORMAT, format).apply()
    }

    fun topBarMarginTop(context: Context): Float =
        look(context).getFloat(KEY_TOPBAR_MARGIN_TOP, 10f)

    fun setTopBarMarginTop(context: Context, value: Float) {
        look(context).edit().putFloat(KEY_TOPBAR_MARGIN_TOP, value).apply()
    }

    fun topBarMarginRight(context: Context): Float =
        look(context).getFloat(KEY_TOPBAR_MARGIN_RIGHT, 10f)

    fun setTopBarMarginRight(context: Context, value: Float) {
        look(context).edit().putFloat(KEY_TOPBAR_MARGIN_RIGHT, value).apply()
    }

    fun topBarMarginLeft(context: Context): Float =
        look(context).getFloat(KEY_TOPBAR_MARGIN_LEFT, 10f)

    fun setTopBarMarginLeft(context: Context, value: Float) {
        look(context).edit().putFloat(KEY_TOPBAR_MARGIN_LEFT, value).apply()
    }

    fun resetTopBar(context: Context) {
        look(context).edit()
            .remove(KEY_TOPBAR_ENABLED)
            .remove(KEY_TOPBAR_BG_COLOR)
            .remove(KEY_TOPBAR_TEXT_COLOR)
            .remove(KEY_TOPBAR_SCALE)
            .remove(KEY_TOPBAR_CLOCK_ENABLED)
            .remove(KEY_TOPBAR_CLOCK_FORMAT)
            .remove(KEY_TOPBAR_MARGIN_TOP)
            .remove(KEY_TOPBAR_MARGIN_RIGHT)
            .remove(KEY_TOPBAR_MARGIN_LEFT)
            .apply()
    }

    fun resetAppearance(context: Context) {
        look(context).edit()
            .remove(KEY_BG_SCALE)
            .remove(KEY_BG_OFFSET_X)
            .remove(KEY_BG_OFFSET_Y)
            .remove(KEY_DOT_SCALE)
            .remove(KEY_DOT_SPACING)
            .remove(KEY_DOT_CENTER_X)
            .remove(KEY_DOT_CENTER_Y)
            .remove(KEY_DOT_ACTIVE_COLOR)
            .remove(KEY_DOT_INACTIVE_COLOR)
            .remove(KEY_TOPBAR_ENABLED)
            .remove(KEY_TOPBAR_BG_COLOR)
            .remove(KEY_TOPBAR_TEXT_COLOR)
            .remove(KEY_TOPBAR_SCALE)
            .remove(KEY_TOPBAR_CLOCK_ENABLED)
            .remove(KEY_TOPBAR_CLOCK_FORMAT)
            .remove(KEY_TOPBAR_MARGIN_TOP)
            .remove(KEY_TOPBAR_MARGIN_RIGHT)
            .remove(KEY_TOPBAR_MARGIN_LEFT)
            .apply()
    }

    fun resetBackgroundTransform(context: Context) {
        look(context).edit()
            .remove(KEY_BG_SCALE)
            .remove(KEY_BG_OFFSET_X)
            .remove(KEY_BG_OFFSET_Y)
            .apply()
    }

    fun resetDotTransform(context: Context) {
        look(context).edit()
            .remove(KEY_DOT_SCALE)
            .remove(KEY_DOT_SPACING)
            .remove(KEY_DOT_CENTER_X)
            .remove(KEY_DOT_CENTER_Y)
            .apply()
    }
}
