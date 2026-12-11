package pl.iskri.pocketlock

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ThemeIcon(val source: String = "circle", val tint: Boolean = true) {
    val imageFile: String? get() = source.removePrefix(FILE_PREFIX).takeIf { source.startsWith(FILE_PREFIX) }

    fun toJson(): JSONObject = JSONObject().put("source", source).put("tint", tint)

    companion object {
        const val FILE_PREFIX = "file:"

        fun fromJson(json: JSONObject?): ThemeIcon? = json?.let {
            ThemeIcon(it.optString("source", "circle"), it.optBoolean("tint", true))
        }
    }
}

data class IndicatorTheme(
    val count: Int = 3,
    val idle: List<ThemeIcon> = listOf(ThemeIcon()),
    val pressed: List<ThemeIcon> = listOf(ThemeIcon()),
    val done: List<ThemeIcon> = emptyList(),
    val pressAnimation: String = PRESS_POP,
    val idleAnimation: String = IDLE_NONE,
    val layout: String = LAYOUT_ROW,
    val visible: Boolean = true,
    val single: Boolean = false,
    val label: String = "",
    val labelColor: Int = 0xFF000000.toInt()
) {
    fun idleIcon(index: Int): ThemeIcon = idle.pick(index)
    fun pressedIcon(index: Int): ThemeIcon = pressed.pick(index)
    fun doneIcon(index: Int): ThemeIcon = if (done.isEmpty()) pressedIcon(index) else done.pick(index)

    private fun List<ThemeIcon>.pick(index: Int) = if (isEmpty()) ThemeIcon() else this[index % size]

    fun toJson(): JSONObject = JSONObject()
        .put("count", count)
        .put("idle", icons(idle))
        .put("pressed", icons(pressed))
        .put("done", icons(done))
        .put("pressAnimation", pressAnimation)
        .put("idleAnimation", idleAnimation)
        .put("layout", layout)
        .put("visible", visible)
        .put("single", single)
        .put("label", label)
        .put("labelColor", labelColor)

    companion object {
        const val MIN_COUNT = 1
        const val MAX_COUNT = 8
        const val PRESS_NONE = "none"
        const val PRESS_POP = "pop"
        const val PRESS_BOUNCE = "bounce"
        const val PRESS_SPIN = "spin"
        const val PRESS_FLIP = "flip"
        const val PRESS_POP_BOUNCE = "popbounce"
        const val PRESS_JELLY = "jelly"
        const val PRESS_SHAKE = "shake"
        const val PRESS_DROP = "drop"
        const val PRESS_ZOOM = "zoom"
        const val PRESS_TADA = "tada"
        const val PRESS_HEARTBEAT = "heartbeat"
        const val PRESS_RING = "ring"
        const val PRESS_FADE = "fade"
        const val IDLE_NONE = "none"
        const val IDLE_BREATHE = "breathe"
        const val IDLE_WAVE = "wave"
        const val IDLE_SPIN = "spin"
        const val IDLE_FLOAT = "float"
        const val IDLE_SWING = "swing"
        const val IDLE_PULSE = "pulse"
        const val IDLE_SHIMMER = "shimmer"
        const val IDLE_JIGGLE = "jiggle"
        const val LAYOUT_ROW = "row"
        const val LAYOUT_COLUMN = "column"
        const val LAYOUT_GRID = "grid"
        const val LAYOUT_ARC = "arc"
        const val LAYOUT_CIRCLE = "circle"
        val PRESS_ANIMATIONS = listOf(
            PRESS_NONE, PRESS_POP, PRESS_POP_BOUNCE, PRESS_BOUNCE, PRESS_JELLY, PRESS_SHAKE, PRESS_DROP,
            PRESS_ZOOM, PRESS_SPIN, PRESS_FLIP, PRESS_TADA, PRESS_HEARTBEAT, PRESS_RING, PRESS_FADE
        )
        val IDLE_ANIMATIONS = listOf(
            IDLE_NONE, IDLE_BREATHE, IDLE_WAVE, IDLE_FLOAT, IDLE_SPIN, IDLE_SWING, IDLE_PULSE, IDLE_SHIMMER, IDLE_JIGGLE
        )
        val LAYOUTS = listOf(LAYOUT_ROW, LAYOUT_COLUMN, LAYOUT_GRID, LAYOUT_ARC, LAYOUT_CIRCLE)

        fun fromJson(json: JSONObject?): IndicatorTheme {
            if (json == null) return IndicatorTheme()
            return IndicatorTheme(
                count = json.optInt("count", 3).coerceIn(MIN_COUNT, MAX_COUNT),
                idle = iconList(json.optJSONArray("idle")).ifEmpty { listOf(ThemeIcon()) },
                pressed = iconList(json.optJSONArray("pressed")).ifEmpty { listOf(ThemeIcon()) },
                done = iconList(json.optJSONArray("done")),
                pressAnimation = json.optString("pressAnimation", PRESS_POP),
                idleAnimation = json.optString("idleAnimation", IDLE_NONE),
                layout = json.optString("layout", LAYOUT_ROW),
                visible = json.optBoolean("visible", true),
                single = json.optBoolean("single", false),
                label = json.optString("label", "").take(MAX_LABEL),
                labelColor = json.optInt("labelColor", 0xFF000000.toInt())
            )
        }

        const val MAX_LABEL = 3
    }
}

data class RippleTheme(
    val enabled: Boolean = false,
    val color: Int = 0x80FFFFFF.toInt(),
    val origin: String = ORIGIN_PRESS,
    val linger: Boolean = false,
    val durationMs: Int = 700,
    val size: Float = 0.35f,
    val style: String = STYLE_RING,
    val ambient: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("style", style)
        .put("color", color)
        .put("origin", origin)
        .put("linger", linger)
        .put("durationMs", durationMs)
        .put("size", size.toDouble())
        .put("ambient", ambient)

    companion object {
        const val ORIGIN_PRESS = "press"
        const val ORIGIN_INDICATOR = "indicator"
        const val ORIGIN_BOTTOM = "bottom"
        const val ORIGIN_CENTER = "center"
        val ORIGINS = listOf(ORIGIN_PRESS, ORIGIN_INDICATOR, ORIGIN_BOTTOM, ORIGIN_CENTER)
        const val STYLE_RING = "ring"
        const val STYLE_FILL = "fill"
        const val STYLE_DOUBLE = "double"
        const val STYLE_SQUARE = "square"
        val STYLES = listOf(STYLE_RING, STYLE_FILL, STYLE_DOUBLE, STYLE_SQUARE)

        fun fromJson(json: JSONObject?): RippleTheme {
            if (json == null) return RippleTheme()
            return RippleTheme(
                enabled = json.optBoolean("enabled", false),
                color = json.optInt("color", 0x80FFFFFF.toInt()),
                origin = json.optString("origin", ORIGIN_PRESS),
                linger = json.optBoolean("linger", false),
                durationMs = json.optInt("durationMs", 700).coerceIn(150, 3000),
                size = json.optDouble("size", 0.35).toFloat().coerceIn(0.05f, 1.5f),
                style = json.optString("style", STYLE_RING),
                ambient = json.optBoolean("ambient", false)
            )
        }
    }
}

data class ParticleTheme(
    val style: String = STYLE_NONE,
    val color: Int = 0xFFFFFFFF.toInt(),
    val rainbow: Boolean = true,
    val count: Int = 14,
    val size: Float = 1f
) {
    fun toJson(): JSONObject = JSONObject()
        .put("style", style)
        .put("color", color)
        .put("rainbow", rainbow)
        .put("count", count)
        .put("size", size.toDouble())

    companion object {
        const val STYLE_NONE = "none"
        const val STYLE_SPARKS = "sparks"
        const val STYLE_CONFETTI = "confetti"
        const val STYLE_STARS = "stars"
        const val STYLE_HEARTS = "hearts"
        const val STYLE_BUBBLES = "bubbles"
        val STYLES = listOf(STYLE_NONE, STYLE_SPARKS, STYLE_CONFETTI, STYLE_STARS, STYLE_HEARTS, STYLE_BUBBLES)
        const val MIN_COUNT = 3
        const val MAX_COUNT = 40

        fun fromJson(json: JSONObject?): ParticleTheme {
            if (json == null) return ParticleTheme()
            return ParticleTheme(
                style = json.optString("style", STYLE_NONE),
                color = json.optInt("color", 0xFFFFFFFF.toInt()),
                rainbow = json.optBoolean("rainbow", true),
                count = json.optInt("count", 14).coerceIn(MIN_COUNT, MAX_COUNT),
                size = json.optDouble("size", 1.0).toFloat().coerceIn(0.3f, 3f)
            )
        }
    }
}

data class SoundTheme(
    val press: String = SOUND_CLICK,
    val unlock: String = SOUND_NONE,
    val wrong: String = SOUND_NONE
) {
    fun toJson(): JSONObject = JSONObject().put("press", press).put("unlock", unlock).put("wrong", wrong)

    companion object {
        const val SOUND_NONE = "none"
        const val SOUND_CLICK = "click"

        fun fromJson(json: JSONObject?): SoundTheme {
            if (json == null) return SoundTheme()
            return SoundTheme(
                json.optString("press", SOUND_CLICK),
                json.optString("unlock", SOUND_NONE),
                json.optString("wrong", SOUND_NONE)
            )
        }
    }
}

data class HomeTheme(val enabled: Boolean = false, val durationMs: Int = 700) {
    fun toJson(): JSONObject = JSONObject().put("enabled", enabled).put("durationMs", durationMs)

    companion object {
        fun fromJson(json: JSONObject?): HomeTheme {
            if (json == null) return HomeTheme()
            return HomeTheme(json.optBoolean("enabled", false), json.optInt("durationMs", 700).coerceIn(150, 3000))
        }
    }
}

data class ThemeElement(
    val id: Long = System.nanoTime(),
    val type: String = TYPE_TEXT,
    val text: String = "",
    val format: String = "",
    val x: Float = 0.5f,
    val y: Float = 0.25f,
    val size: Float = 32f,
    val color: Int = 0xFFFFFFFF.toInt(),
    val font: String = ThemeFonts.DEFAULT,
    val bold: Boolean = false,
    val shadow: Boolean = true,
    val images: List<String> = emptyList(),
    val tint: Boolean = false,
    val alpha: Float = 1f,
    val rotation: Float = 0f,
    val animation: String = ANIM_NONE,
    val style: String = "",
    val source: String = "",
    val script: String = "",
    val cycle: Boolean = false,
    val color2: Int = 0x40FFFFFF,
    val thickness: Float = 10f,
    val app: String = "",
    val screen: String = SCREEN_LOCK,
    val homeX: Float? = null,
    val homeY: Float? = null,
    val homeSize: Float? = null,
    val enter: String = ENTER_FADE
) {
    val isImage: Boolean get() = type == TYPE_IMAGE
    val image: String get() = images.firstOrNull().orEmpty()
    val onLock: Boolean get() = screen != SCREEN_HOME
    val onHome: Boolean get() = screen != SCREEN_LOCK
    val isTextual: Boolean get() = type == TYPE_TEXT || type == TYPE_DATE || type == TYPE_BATTERY ||
        (type == TYPE_CLOCK && style != CLOCK_ANALOG)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("type", type)
        .put("text", text)
        .put("format", format)
        .put("x", x.toDouble())
        .put("y", y.toDouble())
        .put("size", size.toDouble())
        .put("color", color)
        .put("font", font)
        .put("bold", bold)
        .put("shadow", shadow)
        .put("image", image)
        .put("images", JSONArray(images))
        .put("tint", tint)
        .put("alpha", alpha.toDouble())
        .put("rotation", rotation.toDouble())
        .put("animation", animation)
        .put("style", style)
        .put("source", source)
        .put("script", script)
        .put("cycle", cycle)
        .put("color2", color2)
        .put("thickness", thickness.toDouble())
        .put("app", app)
        .put("screen", screen)
        .put("enter", enter)
        .apply {
            homeX?.let { put("homeX", it.toDouble()) }
            homeY?.let { put("homeY", it.toDouble()) }
            homeSize?.let { put("homeSize", it.toDouble()) }
        }

    companion object {
        const val TYPE_TEXT = "text"
        const val TYPE_CLOCK = "clock"
        const val TYPE_DATE = "date"
        const val TYPE_BATTERY = "battery"
        const val TYPE_IMAGE = "image"
        const val TYPE_PROGRESS = "progress"
        const val TYPE_SHORTCUT = "shortcut"
        const val MIN_SIZE = 6f
        const val MAX_SIZE = 600f
        const val MAX_IMAGES = 12
        const val ANIM_NONE = "none"
        const val ANIM_FLOAT = "float"
        const val ANIM_PULSE = "pulse"
        const val ANIM_FADE = "fade"
        const val ANIM_SPIN = "spin"
        const val ANIM_SWING = "swing"
        const val ANIM_SHAKE = "shake"
        val ANIMATIONS = listOf(ANIM_NONE, ANIM_FLOAT, ANIM_PULSE, ANIM_FADE, ANIM_SPIN, ANIM_SWING, ANIM_SHAKE)
        const val CLOCK_DIGITAL = ""
        const val CLOCK_STACKED = "stacked"
        const val CLOCK_ANALOG = "analog"
        val CLOCK_STYLES = listOf(CLOCK_DIGITAL, CLOCK_STACKED, CLOCK_ANALOG)
        const val BAR_LINE = ""
        const val BAR_RING = "ring"
        const val BAR_CELLS = "cells"
        const val BAR_DOTS = "dots"
        val BAR_STYLES = listOf(BAR_LINE, BAR_RING, BAR_CELLS, BAR_DOTS)
        const val SOURCE_BATTERY = ""
        const val SOURCE_UNLOCK = "unlock"
        const val SOURCE_DAY = "day"
        const val SOURCE_HOUR = "hour"
        const val SOURCE_MINUTE = "minute"
        const val SOURCE_MUSIC = "music"
        const val SOURCE_BLUETOOTH = "bluetooth"
        val PROGRESS_SOURCES = listOf(SOURCE_BATTERY, SOURCE_UNLOCK, SOURCE_DAY, SOURCE_HOUR, SOURCE_MINUTE, SOURCE_MUSIC, SOURCE_BLUETOOTH)
        const val IMAGE_FILES = ""
        const val IMAGE_ALBUM_ART = "music"
        const val SCREEN_LOCK = "lock"
        const val SCREEN_HOME = "home"
        const val SCREEN_BOTH = "both"
        val SCREENS = listOf(SCREEN_LOCK, SCREEN_HOME, SCREEN_BOTH)
        const val ENTER_NONE = "none"
        const val ENTER_FADE = "fade"
        const val ENTER_RISE = "rise"
        const val ENTER_DROP = "drop"
        const val ENTER_ZOOM = "zoom"
        const val ENTER_LEFT = "left"
        const val ENTER_RIGHT = "right"
        val ENTERS = listOf(ENTER_FADE, ENTER_RISE, ENTER_DROP, ENTER_ZOOM, ENTER_LEFT, ENTER_RIGHT, ENTER_NONE)

        fun fromJson(json: JSONObject): ThemeElement {
            val listed = json.optJSONArray("images")?.let { array ->
                (0 until array.length()).map { File(array.optString(it)).name }.filter { it.isNotEmpty() }
            }.orEmpty()
            val single = File(json.optString("image", "")).name
            return ThemeElement(
                id = json.optLong("id", System.nanoTime()),
                type = json.optString("type", TYPE_TEXT),
                text = json.optString("text", ""),
                format = json.optString("format", ""),
                x = json.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f),
                y = json.optDouble("y", 0.25).toFloat().coerceIn(0f, 1f),
                size = json.optDouble("size", 32.0).toFloat().coerceIn(MIN_SIZE, MAX_SIZE),
                color = json.optInt("color", 0xFFFFFFFF.toInt()),
                font = json.optString("font", ThemeFonts.DEFAULT),
                bold = json.optBoolean("bold", false),
                shadow = json.optBoolean("shadow", true),
                images = listed.ifEmpty { listOfNotNull(single.takeIf { it.isNotEmpty() }) }.take(MAX_IMAGES),
                tint = json.optBoolean("tint", false),
                alpha = json.optDouble("alpha", 1.0).toFloat().coerceIn(0f, 1f),
                rotation = json.optDouble("rotation", 0.0).toFloat().coerceIn(-180f, 180f),
                animation = json.optString("animation", ANIM_NONE),
                style = json.optString("style", ""),
                source = json.optString("source", ""),
                script = json.optString("script", "").take(MAX_SCRIPT),
                cycle = json.optBoolean("cycle", false),
                color2 = json.optInt("color2", 0x40FFFFFF),
                thickness = json.optDouble("thickness", 10.0).toFloat().coerceIn(1f, 80f),
                app = json.optString("app", ""),
                screen = json.optString("screen", SCREEN_LOCK).takeIf { it in SCREENS } ?: SCREEN_LOCK,
                homeX = optFloat(json, "homeX")?.coerceIn(0f, 1f),
                homeY = optFloat(json, "homeY")?.coerceIn(0f, 1f),
                homeSize = optFloat(json, "homeSize")?.coerceIn(MIN_SIZE, MAX_SIZE),
                enter = json.optString("enter", ENTER_FADE)
            )
        }

        const val MAX_SCRIPT = 4000

        private fun optFloat(json: JSONObject, key: String): Float? =
            if (json.has(key)) json.optDouble(key).takeIf { !it.isNaN() }?.toFloat() else null
    }
}

data class LockTheme(
    val indicator: IndicatorTheme = IndicatorTheme(),
    val ripple: RippleTheme = RippleTheme(),
    val sounds: SoundTheme = SoundTheme(),
    val particles: ParticleTheme = ParticleTheme(),
    val home: HomeTheme = HomeTheme(),
    val elements: List<ThemeElement> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("version", VERSION)
        .put("indicator", indicator.toJson())
        .put("ripple", ripple.toJson())
        .put("sounds", sounds.toJson())
        .put("particles", particles.toJson())
        .put("home", home.toJson())
        .put("elements", JSONArray().apply { elements.forEach { put(it.toJson()) } })

    fun referencedFiles(): Set<String> {
        val icons = indicator.idle + indicator.pressed + indicator.done
        val sounds = listOf(sounds.press, sounds.unlock, sounds.wrong)
            .filter { it.startsWith(ThemeIcon.FILE_PREFIX) }
            .map { it.removePrefix(ThemeIcon.FILE_PREFIX) }
        val fonts = elements.map { it.font }
            .filter { it.startsWith(ThemeIcon.FILE_PREFIX) }
            .map { it.removePrefix(ThemeIcon.FILE_PREFIX) }
        val images = elements.flatMap { it.images }
        return (icons.mapNotNull { it.imageFile } + sounds + fonts + images).map { File(it).name }.toSet()
    }

    companion object {
        const val VERSION = 1
        const val THEME_FILE = "theme.json"
        private const val ASSET_DIR = "theme"

        private val cached = arrayOfNulls<LockTheme>(ThemeScreen.entries.size)

        fun assetDir(context: Context): File = File(DualScreen.filesDir(context), ASSET_DIR).apply { mkdirs() }

        fun assetFile(context: Context, name: String): File = File(assetDir(context), File(name).name)

        fun load(context: Context): LockTheme {
            val slot = DualScreen.of(context).ordinal
            cached[slot]?.let { return it }
            val file = File(DualScreen.filesDir(context), THEME_FILE)
            val theme = try {
                if (file.exists()) fromJson(JSONObject(file.readText())) else LockTheme()
            } catch (_: Exception) {
                LockTheme()
            }
            cached[slot] = theme
            return theme
        }

        fun save(context: Context, theme: LockTheme) {
            cached[DualScreen.of(context).ordinal] = theme
            val dir = DualScreen.filesDir(context)
            val file = File(dir, THEME_FILE)
            val temp = File(dir, "$THEME_FILE.tmp")
            temp.writeText(theme.toJson().toString(2))
            temp.renameTo(file)
            pruneAssets(context, theme)
        }

        private fun pruneAssets(context: Context, theme: LockTheme) {
            val keep = theme.referencedFiles()
            assetDir(context).listFiles()?.forEach { if (it.name !in keep) it.delete() }
        }

        fun fromJson(json: JSONObject): LockTheme = LockTheme(
            indicator = IndicatorTheme.fromJson(json.optJSONObject("indicator")),
            ripple = RippleTheme.fromJson(json.optJSONObject("ripple")),
            sounds = SoundTheme.fromJson(json.optJSONObject("sounds")),
            particles = ParticleTheme.fromJson(json.optJSONObject("particles")),
            home = HomeTheme.fromJson(json.optJSONObject("home")),
            elements = json.optJSONArray("elements")?.let { array ->
                (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(ThemeElement::fromJson) }
            } ?: emptyList()
        )
    }
}

private fun icons(list: List<ThemeIcon>) = JSONArray().apply { list.forEach { put(it.toJson()) } }

private fun iconList(array: JSONArray?): List<ThemeIcon> =
    if (array == null) emptyList()
    else (0 until array.length()).mapNotNull { ThemeIcon.fromJson(array.optJSONObject(it)) }
