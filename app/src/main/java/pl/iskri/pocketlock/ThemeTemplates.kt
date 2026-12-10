package pl.iskri.pocketlock

import android.content.Context

object ThemeTemplates {

    class Template(
        val name: Int,
        val description: Int,
        val accent: Int,
        val dots: Dots,
        val backdrop: ThemeBackdrops.Painter?,
        val exit: Exit,
        val build: (sounds: SoundTheme) -> LockTheme
    )

    class Exit(val style: String, val duration: Int)

    class Dots(
        val active: Int,
        val inactive: Int,
        val scale: Float,
        val x: Float = 0.5f,
        val y: Float = 0.75f,
        val spacing: Float = 1f
    )

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val NOTHING_RED = 0xFFD71921.toInt()
    private const val GAMEBOY = 0xFF9BBC0F.toInt()
    private const val AMBER = 0xFFFFC400.toInt()
    private const val ARCADE_RED = 0xFFFF3B30.toInt()
    private const val PINK = 0xFFFF4F9A.toInt()
    private const val MINT = 0xFF4CD99A.toInt()

    val ALL: List<Template> = listOf(
        Template(R.string.tpl_classic, R.string.tpl_classic_desc, 0xFF9D7BFF.toInt(), Dots(WHITE, 0x55FFFFFF, 1.2f), ThemeBackdrops.AURORA, Exit(Prefs.ANIMATION_FADE_SLIDE, 450)) { sounds ->
            LockTheme(
                sounds = sounds,
                elements = items(
                    ThemeElement(type = ThemeElement.TYPE_CLOCK, x = 0.09f, y = 0.08f, size = 26f, font = "light", shadow = false),
                    ThemeElement(type = ThemeElement.TYPE_BATTERY, x = 0.92f, y = 0.08f, size = 22f, font = "light", shadow = false)
                )
            )
        },
        Template(R.string.tpl_calm, R.string.tpl_calm_desc, 0xFF8FD3FF.toInt(), Dots(WHITE, 0xCCFFFFFF.toInt(), 1.6f, y = 0.68f), ThemeBackdrops.DUSK, Exit(Prefs.ANIMATION_SLIDE_UP, 450)) { sounds ->
            LockTheme(
                indicator = IndicatorTheme(
                    single = true, label = "A",
                    pressAnimation = IndicatorTheme.PRESS_POP_BOUNCE, idleAnimation = IndicatorTheme.IDLE_BREATHE
                ),
                ripple = RippleTheme(enabled = true, ambient = true, origin = RippleTheme.ORIGIN_INDICATOR, color = 0x66FFFFFF, durationMs = 900, size = 0.25f),
                home = HomeTheme(enabled = true, durationMs = 800),
                sounds = sounds,
                elements = items(
                    ThemeElement(
                        type = ThemeElement.TYPE_CLOCK, font = "thin", x = 0.5f, y = 0.2f, size = 56f, shadow = false,
                        screen = ThemeElement.SCREEN_BOTH, homeX = 0.5f, homeY = 0.42f, homeSize = 130f
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_DATE, format = "EEEE, d MMMM", font = "light", x = 0.5f, y = 0.33f, size = 20f, shadow = false,
                        screen = ThemeElement.SCREEN_BOTH, homeX = 0.5f, homeY = 0.66f, homeSize = 26f
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "press any button", font = "light", x = 0.5f, y = 0.88f, size = 18f,
                        alpha = 0.6f, animation = ThemeElement.ANIM_FADE, shadow = false, screen = ThemeElement.SCREEN_HOME
                    )
                )
            )
        },
        Template(R.string.tpl_dots, R.string.tpl_dots_desc, NOTHING_RED, Dots(NOTHING_RED, 0x40FFFFFF, 0.8f, y = 0.9f), ThemeBackdrops.DOT_GRID, Exit(Prefs.ANIMATION_SHRINK, 400)) { sounds ->
            LockTheme(
                indicator = IndicatorTheme(pressAnimation = IndicatorTheme.PRESS_FADE),
                sounds = sounds,
                elements = items(
                    ThemeElement(
                        type = ThemeElement.TYPE_CLOCK, style = ThemeElement.CLOCK_STACKED, font = ThemeFonts.GLYPH_DOTS,
                        x = 0.5f, y = 0.4f, size = 80f, shadow = false
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_DATE, format = "EEE dd", font = ThemeFonts.GLYPH_DOTS,
                        x = 0.5f, y = 0.72f, size = 20f, shadow = false, color = 0xB3FFFFFF.toInt()
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_PROGRESS, style = ThemeElement.BAR_DOTS, x = 0.85f, y = 0.08f, size = 120f,
                        thickness = 8f, color = NOTHING_RED, color2 = 0x33FFFFFF
                    ),
                    ThemeElement(type = ThemeElement.TYPE_TEXT, text = "{battery}", font = ThemeFonts.GLYPH_DOTS, x = 0.96f, y = 0.08f, size = 14f, shadow = false)
                )
            )
        },
        Template(R.string.tpl_retro, R.string.tpl_retro_desc, GAMEBOY, Dots(GAMEBOY, 0x449BBC0F, 1f, y = 0.8f), ThemeBackdrops.PIXEL_HILLS, Exit(Prefs.ANIMATION_CRT, 500)) { sounds ->
            LockTheme(
                indicator = IndicatorTheme(
                    idle = listOf(ThemeIcon(ThemeShapes.SQUARE)), pressed = listOf(ThemeIcon(ThemeShapes.SQUARE)),
                    pressAnimation = IndicatorTheme.PRESS_DROP
                ),
                particles = ParticleTheme(style = ParticleTheme.STYLE_STARS, rainbow = false, color = GAMEBOY, count = 10),
                sounds = sounds,
                elements = items(
                    ThemeElement(type = ThemeElement.TYPE_CLOCK, font = ThemeFonts.GLYPH_PIXEL, x = 0.5f, y = 0.32f, size = 64f, color = GAMEBOY, shadow = false),
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "PRESS ANY BUTTON", font = ThemeFonts.GLYPH_PIXEL, x = 0.5f, y = 0.6f, size = 20f,
                        color = GAMEBOY, animation = ThemeElement.ANIM_FADE, shadow = false
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_PROGRESS, style = ThemeElement.BAR_CELLS, x = 0.9f, y = 0.08f, size = 90f,
                        thickness = 18f, color = GAMEBOY, color2 = 0x339BBC0F
                    )
                )
            )
        },
        Template(R.string.tpl_arcade, R.string.tpl_arcade_desc, AMBER, Dots(AMBER, 0x77FFC400, 1.1f, y = 0.74f), ThemeBackdrops.SYNTHWAVE, Exit(Prefs.ANIMATION_CRT, 550)) { sounds ->
            LockTheme(
                indicator = IndicatorTheme(
                    idle = listOf(ThemeIcon(ThemeShapes.STAR)), pressed = listOf(ThemeIcon(ThemeShapes.STAR)),
                    pressAnimation = IndicatorTheme.PRESS_TADA, idleAnimation = IndicatorTheme.IDLE_SHIMMER
                ),
                particles = ParticleTheme(style = ParticleTheme.STYLE_CONFETTI),
                sounds = sounds,
                elements = items(
                    ThemeElement(type = ThemeElement.TYPE_CLOCK, font = ThemeFonts.GLYPH_SEGMENT, x = 0.5f, y = 0.14f, size = 36f, color = ARCADE_RED, shadow = false),
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "INSERT COIN", font = ThemeFonts.GLYPH_LED, x = 0.5f, y = 0.29f, size = 44f,
                        color = AMBER, animation = ThemeElement.ANIM_PULSE, shadow = false
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "1UP {presses}/{total}", font = ThemeFonts.GLYPH_LED, x = 0.1f, y = 0.08f, size = 18f,
                        color = ARCADE_RED, shadow = false
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "BAT {battery}", font = ThemeFonts.GLYPH_LED, x = 0.9f, y = 0.08f, size = 18f,
                        color = ARCADE_RED, shadow = false
                    )
                )
            )
        },
        Template(R.string.tpl_dashboard, R.string.tpl_dashboard_desc, MINT, Dots(WHITE, 0x55FFFFFF, 0.9f, x = 0.68f, y = 0.82f), ThemeBackdrops.GLASS, Exit(Prefs.ANIMATION_SPLIT, 500)) { sounds ->
            LockTheme(
                sounds = sounds,
                elements = items(
                    ThemeElement(
                        type = ThemeElement.TYPE_CLOCK, style = ThemeElement.CLOCK_ANALOG, x = 0.25f, y = 0.47f, size = 240f,
                        color = WHITE, color2 = 0x26FFFFFF
                    ),
                    ThemeElement(type = ThemeElement.TYPE_DATE, format = "EEEE", font = "light", x = 0.68f, y = 0.2f, size = 40f, shadow = false),
                    ThemeElement(type = ThemeElement.TYPE_DATE, format = "d MMMM", font = "light", x = 0.68f, y = 0.32f, size = 24f, alpha = 0.7f, shadow = false),
                    ThemeElement(
                        type = ThemeElement.TYPE_PROGRESS, style = ThemeElement.BAR_RING, x = 0.58f, y = 0.55f, size = 80f,
                        thickness = 8f, color = MINT, color2 = 0x33FFFFFF
                    ),
                    ThemeElement(type = ThemeElement.TYPE_TEXT, text = "{battery}%", font = "medium", x = 0.58f, y = 0.55f, size = 16f, shadow = false),
                    ThemeElement(
                        type = ThemeElement.TYPE_PROGRESS, source = ThemeElement.SOURCE_DAY, style = ThemeElement.BAR_LINE, x = 0.8f, y = 0.58f,
                        size = 130f, thickness = 6f, color = 0xFF8FD3FF.toInt(), color2 = 0x33FFFFFF
                    ),
                    ThemeElement(type = ThemeElement.TYPE_TEXT, text = "day", font = "light", x = 0.8f, y = 0.51f, size = 14f, alpha = 0.6f, shadow = false),
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "{playing} {artist} — {title}", font = "light", x = 0.5f, y = 0.94f, size = 16f,
                        alpha = 0.75f, shadow = false, script = "not music: hide"
                    )
                )
            )
        },
        Template(R.string.tpl_mood, R.string.tpl_mood_desc, PINK, Dots(PINK, 0x55FF4F9A, 1.2f, y = 0.82f), ThemeBackdrops.BLOBS, Exit(Prefs.ANIMATION_IRIS, 500)) { sounds ->
            LockTheme(
                indicator = IndicatorTheme(
                    idle = listOf(ThemeIcon(ThemeShapes.HEART)), pressed = listOf(ThemeIcon(ThemeShapes.HEART)),
                    pressAnimation = IndicatorTheme.PRESS_HEARTBEAT
                ),
                ripple = RippleTheme(enabled = true, color = 0x66FF4F9A, origin = RippleTheme.ORIGIN_INDICATOR),
                sounds = sounds,
                elements = items(
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "{battery}%", font = "black", x = 0.5f, y = 0.3f, size = 44f,
                        script = """
                            charging: charging {battery}% ⚡
                            battery > 80: full power
                            battery > 60: im good
                            battery > 20: getting tired
                            else: im dyinggg
                        """.trimIndent()
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_PROGRESS, style = ThemeElement.BAR_CELLS, x = 0.5f, y = 0.5f, size = 180f,
                        thickness = 30f, color = PINK, color2 = 0x33FFFFFF
                    ),
                    ThemeElement(type = ThemeElement.TYPE_CLOCK, font = "light", x = 0.5f, y = 0.64f, size = 22f, alpha = 0.7f)
                )
            )
        },
        Template(R.string.tpl_hearts, R.string.tpl_hearts_desc, 0xFFFF80AB.toInt(), Dots(0xFFFF80AB.toInt(), 0x66FFFFFF, 1.3f, y = 0.78f), ThemeBackdrops.BOKEH, Exit(Prefs.ANIMATION_IRIS, 600)) { sounds ->
            LockTheme(
                indicator = IndicatorTheme(
                    idle = listOf(ThemeIcon(ThemeShapes.HEART)), pressed = listOf(ThemeIcon(ThemeShapes.HEART)),
                    pressAnimation = IndicatorTheme.PRESS_HEARTBEAT, idleAnimation = IndicatorTheme.IDLE_WAVE
                ),
                particles = ParticleTheme(style = ParticleTheme.STYLE_HEARTS, rainbow = false, color = 0xFFFF80AB.toInt()),
                sounds = sounds,
                elements = items(
                    ThemeElement(type = ThemeElement.TYPE_CLOCK, font = "cursive", x = 0.5f, y = 0.3f, size = 80f, color = 0xFFFF80AB.toInt()),
                    ThemeElement(type = ThemeElement.TYPE_DATE, format = "EEEE", font = "cursive", x = 0.5f, y = 0.5f, size = 28f),
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "♥", x = 0.16f, y = 0.2f, size = 48f, color = 0xFFFF80AB.toInt(),
                        rotation = -15f, animation = ThemeElement.ANIM_FLOAT
                    ),
                    ThemeElement(
                        type = ThemeElement.TYPE_TEXT, text = "♥", x = 0.85f, y = 0.62f, size = 34f, color = 0xCCFF4F9A.toInt(),
                        rotation = 12f, animation = ThemeElement.ANIM_FLOAT
                    )
                )
            )
        },
        Template(R.string.tpl_picture, R.string.tpl_picture_desc, 0xFFB8B8C4.toInt(), Dots(WHITE, 0x55FFFFFF, 1.2f), null, Exit(Prefs.ANIMATION_FADE, 350)) { sounds ->
            LockTheme(indicator = IndicatorTheme(count = 1, visible = false), sounds = sounds)
        }
    )

    fun apply(context: Context, template: Template, current: LockTheme): LockTheme {
        Prefs.setLockStyle(context, LockStyle.DOTS)
        Prefs.setDotActiveColor(context, template.dots.active)
        Prefs.setDotInactiveColor(context, template.dots.inactive)
        Prefs.setDotScale(context, template.dots.scale)
        Prefs.setDotSpacing(context, template.dots.spacing)
        Prefs.setDotCenter(context, template.dots.x, template.dots.y)
        Prefs.setAnimationType(context, template.exit.style)
        Prefs.setAnimationDuration(context, template.exit.duration)
        return template.build(current.sounds)
    }

    private fun items(vararg elements: ThemeElement): List<ThemeElement> {
        val base = System.nanoTime()
        return elements.mapIndexed { index, element -> element.copy(id = base + index) }
    }
}
