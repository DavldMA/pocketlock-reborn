package pl.iskri.pocketlock

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.LayoutInflater
import java.io.File

enum class ThemeScreen { MAIN, SECOND }

enum class SecondScreenMode(val id: String, val labelRes: Int) {
    OFF("off", R.string.screens_mode_off),
    SAME("same", R.string.screens_mode_same),
    OWN("own", R.string.screens_mode_own);

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: OFF
    }
}

enum class PromptScreen(val id: String, val labelRes: Int) {
    MAIN("main", R.string.screens_prompt_main),
    SECOND("second", R.string.screens_prompt_second),
    BOTH("both", R.string.screens_prompt_both);

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: MAIN
    }
}

class ScreenContext(base: Context, private val pick: () -> ThemeScreen) : ContextWrapper(base) {

    constructor(base: Context, screen: ThemeScreen) : this(base, { screen })

    val screen: ThemeScreen get() = pick()

    private var inflater: LayoutInflater? = null

    // LayoutInflater.from() would hand back the base context's inflater, and views built by it
    // would read the main screen's theme
    override fun getSystemService(name: String): Any? {
        if (name != LAYOUT_INFLATER_SERVICE) return super.getSystemService(name)
        return inflater ?: LayoutInflater.from(baseContext).cloneInContext(this).also { inflater = it }
    }
}

object DualScreen {

    private const val KEY_SECOND_MODE = "second_screen_mode"
    private const val KEY_PROMPT_SCREEN = "unlock_prompt_screen"
    private const val SECOND_DIR = "screen2"
    private const val SECOND_PREFS = "pocketlock_screen2"

    fun of(context: Context): ThemeScreen {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is ScreenContext) return current.screen
            current = current.baseContext
        }
        return ThemeScreen.MAIN
    }

    fun wrap(context: Context, screen: ThemeScreen): Context =
        if (of(context) == screen) context else ScreenContext(context, screen)

    fun filesDir(context: Context): File = when (of(context)) {
        ThemeScreen.MAIN -> context.filesDir
        ThemeScreen.SECOND -> File(context.filesDir, SECOND_DIR).apply { mkdirs() }
    }

    fun themePrefs(context: Context): SharedPreferences? = when (of(context)) {
        ThemeScreen.MAIN -> null
        ThemeScreen.SECOND -> context.applicationContext.getSharedPreferences(SECOND_PREFS, Context.MODE_PRIVATE)
    }

    fun secondMode(context: Context): SecondScreenMode =
        SecondScreenMode.fromId(Prefs.sp(context).getString(KEY_SECOND_MODE, null))

    fun setSecondMode(context: Context, mode: SecondScreenMode) {
        if (mode == SecondScreenMode.OWN) ensureSecondTheme(context)
        Prefs.sp(context).edit().putString(KEY_SECOND_MODE, mode.id).apply()
    }

    fun promptScreen(context: Context): PromptScreen =
        PromptScreen.fromId(Prefs.sp(context).getString(KEY_PROMPT_SCREEN, null))

    fun setPromptScreen(context: Context, screen: PromptScreen) {
        Prefs.sp(context).edit().putString(KEY_PROMPT_SCREEN, screen.id).apply()
    }

    fun hasCustomSettings(context: Context): Boolean =
        secondMode(context) != SecondScreenMode.OFF || promptScreen(context) != PromptScreen.MAIN

    fun extraDisplays(context: Context): List<Display> =
        context.getSystemService(DisplayManager::class.java).displays.filter {
            it.displayId != Display.DEFAULT_DISPLAY && it.flags and Display.FLAG_PRIVATE == 0
        }

    // Second panels can report a far lower density at the same resolution, which would shrink
    // every dp-sized item there; draw with the main panel's density scaled to this panel's size
    fun mainScaled(context: Context, display: Display): Context {
        val main = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            ?: return context
        val mainMetrics = DisplayMetrics().also { main.getRealMetrics(it) }
        val metrics = DisplayMetrics().also { display.getRealMetrics(it) }
        val mainShort = minOf(mainMetrics.widthPixels, mainMetrics.heightPixels)
        val short = minOf(metrics.widthPixels, metrics.heightPixels)
        if (mainShort <= 0 || short <= 0) return context
        val config = Configuration(context.resources.configuration)
        config.densityDpi = mainMetrics.densityDpi * short / mainShort
        return context.createConfigurationContext(config)
    }

    fun secondThemeExists(context: Context): Boolean =
        File(filesDir(wrap(context, ThemeScreen.SECOND)), LockTheme.THEME_FILE).exists()

    private fun ensureSecondTheme(context: Context) {
        val app = context.applicationContext
        if (secondThemeExists(app)) return
        val second = wrap(app, ThemeScreen.SECOND)
        val target = filesDir(second)
        LockTheme.assetDir(app).copyRecursively(LockTheme.assetDir(second), overwrite = true)
        for (name in LockAppearance.MEDIA_FILES) {
            File(app.filesDir, name).takeIf { it.exists() }?.copyTo(File(target, name), overwrite = true)
        }
        val copy = themePrefs(second)!!.edit().clear()
        for ((key, value) in Prefs.sp(app).all) {
            if (!Prefs.isScreenKey(key)) continue
            when (value) {
                is Boolean -> copy.putBoolean(key, value)
                is Int -> copy.putInt(key, value)
                is Long -> copy.putLong(key, value)
                is Float -> copy.putFloat(key, value)
                is String -> copy.putString(key, value)
            }
        }
        copy.commit()
        LockTheme.save(second, LockTheme.load(app))
        LockAppearance.invalidateCache()
    }
}
