package pl.iskri.pocketlock

import android.content.Context
import kotlin.math.roundToInt

object ThemeEditorSections {

    const val STATE_IDLE = "idle"
    const val STATE_PRESSED = "pressed"
    const val STATE_DONE = "done"
    const val SLOT_PRESS = "press"
    const val SLOT_UNLOCK = "unlock"
    const val SLOT_WRONG = "wrong"
    const val PRESET_CLASSIC = 0
    const val PRESET_CALM = 1
    const val PRESET_PICTURE = 2
    const val PRESET_HEARTS = 3
    const val PRESET_PIXEL = 4
    val PRESETS = listOf(
        PRESET_CLASSIC to R.string.te_preset_classic,
        PRESET_CALM to R.string.te_preset_calm,
        PRESET_PICTURE to R.string.te_preset_picture,
        PRESET_HEARTS to R.string.te_preset_hearts,
        PRESET_PIXEL to R.string.te_preset_pixel
    )

    sealed class IndicatorAction {
        class Change(val rebuild: Boolean, val change: (IndicatorTheme) -> IndicatorTheme) : IndicatorAction()
        class Shape(val state: String, val shape: String) : IndicatorAction()
        class PickImage(val state: String) : IndicatorAction()
        class Sequence(val enabled: Boolean) : IndicatorAction()
        class Appearance(val rebuild: Boolean) : IndicatorAction()
        class Preset(val preset: Int) : IndicatorAction()
    }

    sealed class EffectsAction {
        class Change(val rebuild: Boolean, val change: (LockTheme) -> LockTheme) : EffectsAction()
        class PickSound(val slot: String) : EffectsAction()
        object Test : EffectsAction()
    }

    sealed class ElementAction {
        class Change(val id: Long, val rebuild: Boolean, val change: (ThemeElement) -> ThemeElement) : ElementAction()
        class PickFont(val id: Long) : ElementAction()
        class PickImage(val id: Long, val add: Boolean) : ElementAction()
        class PickApp(val id: Long) : ElementAction()
        class Layer(val id: Long, val step: Int) : ElementAction()
        class Duplicate(val id: Long) : ElementAction()
        class Delete(val id: Long) : ElementAction()
        object MediaAccess : ElementAction()
        object BluetoothAccess : ElementAction()
    }

    private val LAYOUT_LABELS = mapOf(
        IndicatorTheme.LAYOUT_ROW to R.string.te_layout_row,
        IndicatorTheme.LAYOUT_COLUMN to R.string.te_layout_column,
        IndicatorTheme.LAYOUT_GRID to R.string.te_layout_grid,
        IndicatorTheme.LAYOUT_ARC to R.string.te_layout_arc,
        IndicatorTheme.LAYOUT_CIRCLE to R.string.te_layout_circle
    )

    private val PRESS_LABELS = mapOf(
        IndicatorTheme.PRESS_NONE to R.string.te_anim_none,
        IndicatorTheme.PRESS_POP to R.string.te_anim_pop,
        IndicatorTheme.PRESS_POP_BOUNCE to R.string.te_anim_pop_bounce,
        IndicatorTheme.PRESS_BOUNCE to R.string.te_anim_bounce,
        IndicatorTheme.PRESS_JELLY to R.string.te_anim_jelly,
        IndicatorTheme.PRESS_SHAKE to R.string.te_anim_shake,
        IndicatorTheme.PRESS_DROP to R.string.te_anim_drop,
        IndicatorTheme.PRESS_ZOOM to R.string.te_anim_zoom,
        IndicatorTheme.PRESS_SPIN to R.string.te_anim_spin,
        IndicatorTheme.PRESS_FLIP to R.string.te_anim_flip,
        IndicatorTheme.PRESS_TADA to R.string.te_anim_tada,
        IndicatorTheme.PRESS_HEARTBEAT to R.string.te_anim_heartbeat,
        IndicatorTheme.PRESS_RING to R.string.te_anim_ring,
        IndicatorTheme.PRESS_FADE to R.string.te_anim_fade_in
    )

    private val IDLE_LABELS = mapOf(
        IndicatorTheme.IDLE_NONE to R.string.te_anim_none,
        IndicatorTheme.IDLE_BREATHE to R.string.te_anim_breathe,
        IndicatorTheme.IDLE_WAVE to R.string.te_anim_wave,
        IndicatorTheme.IDLE_FLOAT to R.string.te_anim_float,
        IndicatorTheme.IDLE_SPIN to R.string.te_anim_spin,
        IndicatorTheme.IDLE_SWING to R.string.te_anim_swing,
        IndicatorTheme.IDLE_PULSE to R.string.te_anim_pulse,
        IndicatorTheme.IDLE_SHIMMER to R.string.te_anim_shimmer,
        IndicatorTheme.IDLE_JIGGLE to R.string.te_anim_jiggle
    )

    private val ELEMENT_ANIM_LABELS = mapOf(
        ThemeElement.ANIM_NONE to R.string.te_anim_none,
        ThemeElement.ANIM_FLOAT to R.string.te_anim_float,
        ThemeElement.ANIM_PULSE to R.string.te_anim_pulse,
        ThemeElement.ANIM_FADE to R.string.te_anim_fade_loop,
        ThemeElement.ANIM_SPIN to R.string.te_anim_spin,
        ThemeElement.ANIM_SWING to R.string.te_anim_swing,
        ThemeElement.ANIM_SHAKE to R.string.te_anim_shake
    )

    private val ORIGIN_LABELS = mapOf(
        RippleTheme.ORIGIN_PRESS to R.string.te_origin_press,
        RippleTheme.ORIGIN_INDICATOR to R.string.te_origin_indicator,
        RippleTheme.ORIGIN_BOTTOM to R.string.te_origin_bottom,
        RippleTheme.ORIGIN_CENTER to R.string.te_origin_center
    )

    private val RIPPLE_STYLE_LABELS = mapOf(
        RippleTheme.STYLE_RING to R.string.te_ripple_ring,
        RippleTheme.STYLE_FILL to R.string.te_ripple_fill,
        RippleTheme.STYLE_DOUBLE to R.string.te_ripple_double,
        RippleTheme.STYLE_SQUARE to R.string.te_ripple_square
    )

    private val PARTICLE_LABELS = mapOf(
        ParticleTheme.STYLE_NONE to R.string.te_anim_none,
        ParticleTheme.STYLE_SPARKS to R.string.te_particles_sparks,
        ParticleTheme.STYLE_CONFETTI to R.string.te_particles_confetti,
        ParticleTheme.STYLE_STARS to R.string.te_particles_stars,
        ParticleTheme.STYLE_HEARTS to R.string.te_particles_hearts,
        ParticleTheme.STYLE_BUBBLES to R.string.te_particles_bubbles
    )

    private val CLOCK_STYLE_LABELS = mapOf(
        ThemeElement.CLOCK_DIGITAL to R.string.te_clock_digital,
        ThemeElement.CLOCK_STACKED to R.string.te_clock_stacked,
        ThemeElement.CLOCK_ANALOG to R.string.te_clock_analog
    )

    private val BAR_STYLE_LABELS = mapOf(
        ThemeElement.BAR_LINE to R.string.te_bar_line,
        ThemeElement.BAR_RING to R.string.te_bar_ring,
        ThemeElement.BAR_CELLS to R.string.te_bar_cells,
        ThemeElement.BAR_DOTS to R.string.te_bar_dots
    )

    private val SOURCE_LABELS = mapOf(
        ThemeElement.SOURCE_BATTERY to R.string.te_source_battery,
        ThemeElement.SOURCE_UNLOCK to R.string.te_source_unlock,
        ThemeElement.SOURCE_DAY to R.string.te_source_day,
        ThemeElement.SOURCE_HOUR to R.string.te_source_hour,
        ThemeElement.SOURCE_MINUTE to R.string.te_source_minute,
        ThemeElement.SOURCE_MUSIC to R.string.te_source_music,
        ThemeElement.SOURCE_BLUETOOTH to R.string.te_source_bluetooth
    )

    private val IMAGE_SOURCE_LABELS = mapOf(
        ThemeElement.IMAGE_FILES to R.string.te_image_files,
        ThemeElement.IMAGE_ALBUM_ART to R.string.te_image_album_art
    )

    private val SCREEN_LABELS = mapOf(
        ThemeElement.SCREEN_LOCK to R.string.te_screen_lock,
        ThemeElement.SCREEN_HOME to R.string.te_screen_home,
        ThemeElement.SCREEN_BOTH to R.string.te_screen_both
    )

    private val ENTER_LABELS = mapOf(
        ThemeElement.ENTER_FADE to R.string.te_enter_fade,
        ThemeElement.ENTER_RISE to R.string.te_enter_rise,
        ThemeElement.ENTER_DROP to R.string.te_enter_drop,
        ThemeElement.ENTER_ZOOM to R.string.te_enter_zoom,
        ThemeElement.ENTER_LEFT to R.string.te_enter_left,
        ThemeElement.ENTER_RIGHT to R.string.te_enter_right,
        ThemeElement.ENTER_NONE to R.string.te_anim_none
    )

    private val FONT_LABELS = mapOf(
        ThemeFonts.GLYPH_PIXEL to R.string.te_font_pixel,
        ThemeFonts.GLYPH_DOTS to R.string.te_font_dots,
        ThemeFonts.GLYPH_LED to R.string.te_font_led,
        ThemeFonts.GLYPH_SEGMENT to R.string.te_font_segment
    )

    private fun ThemePanel.choice(
        context: Context, label: String, values: List<String>, names: Map<String, Int>, current: String, onPick: (String) -> Unit
    ) = spinner(label, values.map { context.getString(names.getValue(it)) }, values.indexOf(current).coerceAtLeast(0)) { onPick(values[it]) }

    fun indicator(context: Context, panel: ThemePanel, ind: IndicatorTheme, sequence: Boolean, position: () -> Unit, act: (IndicatorAction) -> Unit) {
        val s: (Int) -> String = { context.getString(it) }
        val style = Prefs.lockStyle(context)
        if (panel.section("unlock.style", s(R.string.te_lock_style), true, s(style.labelRes).substringBefore(" ·"))) {
            panel.spinner(s(R.string.te_lock_style), LockStyle.entries.map { s(it.labelRes) }, style.ordinal) {
                Prefs.setLockStyle(context, LockStyle.entries[it])
                act(IndicatorAction.Appearance(true))
            }
            if (style.isPrompt) {
                panel.note(s(R.string.style_layout_note))
                panel.note(s(R.string.te_prompt_style_note))
            }
        }
        if (style.isPrompt) {
            if (panel.section("unlock.position", s(R.string.te_position))) position()
            return
        }
        if (panel.section("unlock.presets", s(R.string.te_presets))) {
            panel.note(s(R.string.te_presets_note))
            panel.buttons(*PRESETS.map { (id, label) -> s(label) to { act(IndicatorAction.Preset(id)) } }.toTypedArray())
        }

        val indicatorSummary = when {
            !ind.visible -> s(R.string.te_hidden)
            ind.single -> context.getString(R.string.te_summary_single, ind.count)
            else -> context.getString(R.string.te_summary_presses, ind.count)
        }
        if (panel.section("unlock.indicator", s(R.string.te_item_indicator), true, indicatorSummary)) {
            if (Prefs.hasPasscode(context)) panel.note(s(R.string.te_passcode_count_note))
            panel.slider(s(R.string.te_count), IndicatorTheme.MIN_COUNT.toFloat(), IndicatorTheme.MAX_COUNT.toFloat(), ind.count.toFloat(), { it.roundToInt().toString() }) { v ->
                val count = v.roundToInt()
                if (count != ind.count) act(IndicatorAction.Change(false) { it.copy(count = count) })
            }
            panel.checkbox(s(R.string.te_indicator_visible), ind.visible) { v -> act(IndicatorAction.Change(true) { it.copy(visible = v) }) }
            if (!ind.visible) panel.note(s(R.string.te_indicator_hidden_note))
            else {
                panel.checkbox(s(R.string.te_single), ind.single) { v -> act(IndicatorAction.Change(true) { it.copy(single = v) }) }
                if (!ind.single) {
                    panel.choice(context, s(R.string.te_layout), IndicatorTheme.LAYOUTS, LAYOUT_LABELS, ind.layout) { v ->
                        act(IndicatorAction.Change(false) { it.copy(layout = v) })
                    }
                }
                panel.slider(s(R.string.appearance_dot_size), 0.3f, 3f, Prefs.dotScale(context), ::decimal) {
                    Prefs.setDotScale(context, it)
                    act(IndicatorAction.Appearance(false))
                }
                if (!ind.single) {
                    panel.slider(s(R.string.appearance_dot_spacing), 0f, 2f, Prefs.dotSpacing(context), ::decimal) {
                        Prefs.setDotSpacing(context, it)
                        act(IndicatorAction.Appearance(false))
                    }
                }
            }
        }
        if (!ind.visible) return
        if (panel.section("unlock.position", s(R.string.te_position))) position()

        if (panel.section("unlock.colors", s(R.string.te_section_colors))) {
            panel.header(s(R.string.te_color_pressed))
            panel.swatches(Prefs.dotActiveColor(context)) {
                Prefs.setDotActiveColor(context, it)
                act(IndicatorAction.Appearance(true))
            }
            panel.header(s(R.string.te_color_idle))
            panel.swatches(Prefs.dotInactiveColor(context)) {
                Prefs.setDotInactiveColor(context, it)
                act(IndicatorAction.Appearance(true))
            }
        }

        if (panel.section("unlock.icons", s(R.string.te_icons))) {
            panel.checkbox(s(R.string.te_sequence), sequence) { act(IndicatorAction.Sequence(it)) }
            if (sequence) panel.note(s(R.string.te_sequence_note))
            iconState(context, panel, s(R.string.te_state_idle), STATE_IDLE, ind.idle, act)
            iconState(context, panel, s(R.string.te_state_pressed), STATE_PRESSED, ind.pressed, act)
            iconState(context, panel, s(R.string.te_state_done), STATE_DONE, ind.done, act)
            val images = (ind.idle + ind.pressed + ind.done).filter { it.imageFile != null }
            if (images.isNotEmpty()) {
                panel.checkbox(s(R.string.te_tint_images), images.all { it.tint }) { tint ->
                    act(IndicatorAction.Change(false) { theme ->
                        fun List<ThemeIcon>.tinted() = map { if (it.imageFile != null) it.copy(tint = tint) else it }
                        theme.copy(idle = theme.idle.tinted(), pressed = theme.pressed.tinted(), done = theme.done.tinted())
                    })
                }
            }
        }

        if (panel.section("unlock.label", s(R.string.te_label), summary = ind.label)) {
            panel.textField(s(R.string.te_label_text), ind.label, "A") { v ->
                act(IndicatorAction.Change(false) { it.copy(label = v.take(IndicatorTheme.MAX_LABEL)) })
            }
            if (ind.label.isNotEmpty()) panel.swatches(ind.labelColor) { c -> act(IndicatorAction.Change(true) { it.copy(labelColor = c) }) }
        }
    }

    private fun iconState(context: Context, panel: ThemePanel, title: String, state: String, icons: List<ThemeIcon>, act: (IndicatorAction) -> Unit) {
        panel.header(title)
        val summary = if (icons.isEmpty()) context.getString(R.string.te_same_as_pressed)
        else icons.joinToString(" → ") { if (it.imageFile != null) context.getString(R.string.te_image) else it.source }
        panel.note(summary)
        panel.shapePicker(icons) { act(IndicatorAction.Shape(state, it)) }
        val buttons = mutableListOf(context.getString(R.string.te_pick_image) to { act(IndicatorAction.PickImage(state)) })
        if (state == STATE_DONE && icons.isNotEmpty()) {
            buttons += context.getString(R.string.te_same_as_pressed) to { act(IndicatorAction.Change(true) { it.copy(done = emptyList()) }) }
        }
        panel.buttons(*buttons.toTypedArray())
    }

    fun effects(context: Context, panel: ThemePanel, theme: LockTheme, act: (EffectsAction) -> Unit) {
        val s: (Int) -> String = { context.getString(it) }
        fun indicator(change: (IndicatorTheme) -> IndicatorTheme) = act(EffectsAction.Change(false) { it.copy(indicator = change(it.indicator)) })
        fun ripple(rebuild: Boolean = false, change: (RippleTheme) -> RippleTheme) =
            act(EffectsAction.Change(rebuild) { it.copy(ripple = change(it.ripple)) })
        fun particles(rebuild: Boolean = false, change: (ParticleTheme) -> ParticleTheme) =
            act(EffectsAction.Change(rebuild) { it.copy(particles = change(it.particles)) })

        panel.buttons(s(R.string.te_test_press) to { act(EffectsAction.Test) })
        if (panel.section("effects.motion", s(R.string.te_icon_motion), true, s(PRESS_LABELS.getValue(theme.indicator.pressAnimation)))) {
            panel.choice(context, s(R.string.te_press_animation), IndicatorTheme.PRESS_ANIMATIONS, PRESS_LABELS, theme.indicator.pressAnimation) { v ->
                indicator { it.copy(pressAnimation = v) }
            }
            panel.choice(context, s(R.string.te_idle_animation), IndicatorTheme.IDLE_ANIMATIONS, IDLE_LABELS, theme.indicator.idleAnimation) { v ->
                indicator { it.copy(idleAnimation = v) }
            }
        }

        val ripple = theme.ripple
        val rippleSummary = when {
            ripple.enabled && ripple.ambient -> s(R.string.te_summary_press_calm)
            ripple.enabled -> s(R.string.te_summary_on_press)
            ripple.ambient -> s(R.string.te_summary_calm)
            else -> s(R.string.te_off)
        }
        if (panel.section("effects.ripple", s(R.string.te_ripple), summary = rippleSummary)) {
            panel.checkbox(s(R.string.te_ripple_enabled), ripple.enabled) { v -> ripple(true) { it.copy(enabled = v) } }
            panel.checkbox(s(R.string.te_ripple_ambient), ripple.ambient) { v -> ripple(true) { it.copy(ambient = v) } }
            if (ripple.enabled || ripple.ambient) {
                panel.choice(context, s(R.string.te_ripple_style), RippleTheme.STYLES, RIPPLE_STYLE_LABELS, ripple.style) { v -> ripple { it.copy(style = v) } }
            }
            if (ripple.enabled) {
                panel.choice(context, s(R.string.te_effects_origin), RippleTheme.ORIGINS, ORIGIN_LABELS, ripple.origin) { v -> ripple { it.copy(origin = v) } }
                panel.checkbox(s(R.string.te_ripple_linger), ripple.linger) { v -> ripple { it.copy(linger = v) } }
                panel.slider(s(R.string.te_ripple_duration), 150f, 3000f, ripple.durationMs.toFloat(), { "${it.roundToInt()} ms" }) { v ->
                    ripple { it.copy(durationMs = v.roundToInt()) }
                }
                panel.slider(s(R.string.te_ripple_size), 0.05f, 1.5f, ripple.size, ::decimal) { v -> ripple { it.copy(size = v) } }
            }
            if (ripple.enabled || ripple.ambient) panel.swatches(ripple.color) { c -> ripple(true) { it.copy(color = c) } }
        }

        val burst = theme.particles
        if (panel.section("effects.particles", s(R.string.te_particles), summary = s(PARTICLE_LABELS.getValue(burst.style)))) {
            panel.choice(context, s(R.string.te_particle_style), ParticleTheme.STYLES, PARTICLE_LABELS, burst.style) { v -> particles(true) { it.copy(style = v) } }
            if (burst.style != ParticleTheme.STYLE_NONE) {
                panel.choice(context, s(R.string.te_effects_origin), RippleTheme.ORIGINS, ORIGIN_LABELS, ripple.origin) { v -> ripple { it.copy(origin = v) } }
                panel.slider(s(R.string.te_particle_count), ParticleTheme.MIN_COUNT.toFloat(), ParticleTheme.MAX_COUNT.toFloat(), burst.count.toFloat(), { it.roundToInt().toString() }) { v ->
                    particles { it.copy(count = v.roundToInt()) }
                }
                panel.slider(s(R.string.te_particle_size), 0.3f, 3f, burst.size, ::decimal) { v -> particles { it.copy(size = v) } }
                panel.checkbox(s(R.string.te_rainbow), burst.rainbow) { v -> particles(true) { it.copy(rainbow = v) } }
                if (!burst.rainbow) panel.swatches(burst.color) { c -> particles(true) { it.copy(color = c) } }
            }
        }

        if (panel.section("effects.sounds", s(R.string.te_sounds), summary = if (Prefs.isSoundEnabled(context)) null else s(R.string.te_off))) {
            if (!Prefs.isSoundEnabled(context)) panel.note(s(R.string.te_sounds_off_note))
            soundSlot(context, panel, s(R.string.te_sound_press), SLOT_PRESS, theme.sounds.press, act)
            soundSlot(context, panel, s(R.string.te_sound_unlock), SLOT_UNLOCK, theme.sounds.unlock, act)
            soundSlot(context, panel, s(R.string.te_sound_wrong), SLOT_WRONG, theme.sounds.wrong, act)
        }

        val animations = listOf(
            Prefs.ANIMATION_SLIDE_DOWN to R.string.animation_slide_down,
            Prefs.ANIMATION_SLIDE_UP to R.string.animation_slide_up,
            Prefs.ANIMATION_FADE to R.string.animation_fade,
            Prefs.ANIMATION_ZOOM_OUT to R.string.animation_zoom_out,
            Prefs.ANIMATION_ZOOM_IN to R.string.animation_zoom_in,
            Prefs.ANIMATION_FADE_SLIDE to R.string.animation_fade_slide
        )
        val currentAnimation = animations.indexOfFirst { it.first == Prefs.animationType(context) }
        if (panel.section("effects.exit", s(R.string.te_exit_animation), summary = animations.getOrNull(currentAnimation)?.let { s(it.second) })) {
            panel.spinner(s(R.string.animation_type_label), animations.map { s(it.second) }, currentAnimation) {
                Prefs.setAnimationType(context, animations[it].first)
            }
            panel.slider(s(R.string.animation_duration_label), 100f, 1500f, Prefs.animationDuration(context).toFloat(), { "${it.roundToInt()} ms" }) {
                Prefs.setAnimationDuration(context, it.roundToInt())
            }
        }
    }

    private fun soundSlot(context: Context, panel: ThemePanel, title: String, slot: String, value: String, act: (EffectsAction) -> Unit) {
        val custom = value.startsWith(ThemeIcon.FILE_PREFIX)
        val labels = mutableListOf(context.getString(R.string.te_sound_none), context.getString(R.string.te_sound_click))
        if (custom) labels += context.getString(R.string.te_sound_custom)
        val selected = when {
            custom -> 2
            value == SoundTheme.SOUND_CLICK -> 1
            else -> 0
        }
        fun set(sound: String) = act(EffectsAction.Change(true) { t ->
            t.copy(sounds = when (slot) {
                SLOT_UNLOCK -> t.sounds.copy(unlock = sound)
                SLOT_WRONG -> t.sounds.copy(wrong = sound)
                else -> t.sounds.copy(press = sound)
            })
        })
        panel.spinner(title, labels, selected) { i ->
            when (i) {
                0 -> set(SoundTheme.SOUND_NONE)
                1 -> set(SoundTheme.SOUND_CLICK)
            }
        }
        panel.buttons(context.getString(R.string.te_pick_sound) to { act(EffectsAction.PickSound(slot)) })
    }

    fun element(
        context: Context, panel: ThemePanel, element: ThemeElement, home: Boolean, fonts: List<String>,
        position: () -> Unit, act: (ElementAction) -> Unit
    ) {
        val s: (Int) -> String = { context.getString(it) }
        fun change(rebuild: Boolean = false, block: (ThemeElement) -> ThemeElement) =
            act(ElementAction.Change(element.id, rebuild, block))
        val analog = element.type == ThemeElement.TYPE_CLOCK && element.style == ThemeElement.CLOCK_ANALOG

        if (panel.section("item.content", s(R.string.te_section_content), true, typeLabel(context, element.type))) {
            when (element.type) {
                ThemeElement.TYPE_TEXT -> {
                    panel.textField(s(R.string.te_text), element.text, s(R.string.theme_text_placeholder)) { v -> change { it.copy(text = v) } }
                    panel.note(s(R.string.te_tokens_note))
                }
                ThemeElement.TYPE_CLOCK -> {
                    panel.choice(context, s(R.string.te_clock_style), ThemeElement.CLOCK_STYLES, CLOCK_STYLE_LABELS, element.style) { v ->
                        change(true) { it.copy(style = v, size = if (v == ThemeElement.CLOCK_ANALOG) it.size.coerceAtLeast(120f) else it.size.coerceAtMost(200f)) }
                    }
                    if (!analog) panel.textField(s(R.string.te_format), element.format, s(R.string.te_format_clock_hint)) { v -> change { it.copy(format = v) } }
                }
                ThemeElement.TYPE_DATE -> panel.textField(s(R.string.te_format), element.format, s(R.string.te_format_date_hint)) { v -> change { it.copy(format = v) } }
                ThemeElement.TYPE_BATTERY -> panel.textField(s(R.string.te_format), element.format, s(R.string.te_format_battery_hint)) { v -> change { it.copy(format = v) } }
                ThemeElement.TYPE_IMAGE -> imageOptions(context, panel, element, act)
                ThemeElement.TYPE_PROGRESS -> {
                    panel.choice(context, s(R.string.te_progress_source), ThemeElement.PROGRESS_SOURCES, SOURCE_LABELS, element.source) { v ->
                        change(true) { it.copy(source = v) }
                        if (v == ThemeElement.SOURCE_MUSIC) act(ElementAction.MediaAccess)
                        if (v == ThemeElement.SOURCE_BLUETOOTH) act(ElementAction.BluetoothAccess)
                    }
                    panel.choice(context, s(R.string.te_progress_style), ThemeElement.BAR_STYLES, BAR_STYLE_LABELS, element.style) { v -> change(true) { it.copy(style = v) } }
                    panel.slider(s(R.string.te_thickness), 2f, 60f, element.thickness, { "${it.roundToInt()} dp" }) { v -> change { it.copy(thickness = v) } }
                }
                ThemeElement.TYPE_SHORTCUT -> {
                    panel.note(appName(context, element.app) ?: s(R.string.te_no_app))
                    panel.buttons(s(R.string.te_pick_app) to { act(ElementAction.PickApp(element.id)) })
                    panel.note(s(R.string.te_shortcut_note))
                }
            }
            val range = sizeRange(element)
            panel.slider(s(range.label), range.min, range.max, element.size, { "${it.roundToInt()} ${range.unit}" }) { v -> change { it.copy(size = v) } }
        }

        if (panel.section("item.position", s(R.string.te_position))) position()

        if (panel.section("item.look", s(R.string.te_section_look))) {
            when {
                element.isImage -> {
                    panel.checkbox(s(R.string.te_tint_image), element.tint) { v -> change(true) { it.copy(tint = v) } }
                    panel.checkbox(s(R.string.te_shadow), element.shadow) { v -> change(true) { it.copy(shadow = v) } }
                    if (element.tint) {
                        panel.header(s(R.string.te_color))
                        panel.swatches(element.color) { c -> change(true) { it.copy(color = c) } }
                    }
                }
                element.type == ThemeElement.TYPE_SHORTCUT -> panel.checkbox(s(R.string.te_shadow), element.shadow) { v -> change(true) { it.copy(shadow = v) } }
                element.type == ThemeElement.TYPE_PROGRESS -> {
                    panel.header(s(R.string.te_color))
                    panel.swatches(element.color) { c -> change(true) { it.copy(color = c) } }
                    panel.header(s(R.string.te_track_color))
                    panel.swatches(element.color2) { c -> change(true) { it.copy(color2 = c) } }
                }
                analog -> {
                    panel.checkbox(s(R.string.te_shadow), element.shadow) { v -> change(true) { it.copy(shadow = v) } }
                    panel.header(s(R.string.te_hands_color))
                    panel.swatches(element.color) { c -> change(true) { it.copy(color = c) } }
                    panel.header(s(R.string.te_face_color))
                    panel.swatches(element.color2) { c -> change(true) { it.copy(color2 = c) } }
                }
                else -> {
                    val choices = ThemeFonts.BUILT_IN.keys.toList() + ThemeFonts.GLYPHS + fonts
                    val labels = choices.map { fontLabel(context, it, fonts) }
                    panel.spinner(s(R.string.te_font), labels, choices.indexOf(element.font).coerceAtLeast(0)) { i ->
                        change(true) { it.copy(font = choices[i]) }
                    }
                    panel.buttons(s(R.string.te_import_font) to { act(ElementAction.PickFont(element.id)) })
                    panel.checkbox(s(R.string.te_bold), element.bold) { v -> change(true) { it.copy(bold = v) } }
                    panel.checkbox(s(R.string.te_shadow), element.shadow) { v -> change(true) { it.copy(shadow = v) } }
                    panel.header(s(R.string.te_color))
                    panel.swatches(element.color) { c -> change(true) { it.copy(color = c) } }
                }
            }
            panel.slider(s(R.string.te_opacity), 0f, 1f, element.alpha, { "${(it * 100).roundToInt()}%" }) { v -> change { it.copy(alpha = v) } }
            panel.slider(s(R.string.te_rotation), -180f, 180f, element.rotation, { "${it.roundToInt()}°" }) { v -> change { it.copy(rotation = v) } }
            panel.choice(context, s(R.string.te_item_animation), ThemeElement.ANIMATIONS, ELEMENT_ANIM_LABELS, element.animation) { v -> change { it.copy(animation = v) } }
        }

        if (element.type != ThemeElement.TYPE_SHORTCUT &&
            panel.section("item.tap", s(R.string.te_tap_action), summary = appName(context, element.app) ?: s(R.string.te_off))
        ) {
            panel.note(appName(context, element.app)?.let { context.getString(R.string.te_opens_app, it) } ?: s(R.string.te_tap_none))
            val buttons = mutableListOf(s(R.string.te_pick_app) to { act(ElementAction.PickApp(element.id)) })
            if (element.app.isNotEmpty()) buttons += s(R.string.te_remove) to { change(true) { it.copy(app = "") } }
            panel.buttons(*buttons.toTypedArray())
        }

        if (panel.section("item.rules", s(R.string.te_script), summary = if (element.script.isBlank()) s(R.string.te_off) else s(R.string.te_on))) {
            panel.note(s(if (element.isImage) R.string.te_script_image_note else R.string.te_script_note))
            panel.multilineField(s(R.string.te_script_rules), element.script, s(R.string.te_script_hint)) { v -> change { it.copy(script = v.take(ThemeElement.MAX_SCRIPT)) } }
        }

        if (home && panel.section("item.screens", s(R.string.te_shown_on), summary = s(SCREEN_LABELS.getValue(element.screen)))) {
            panel.chips(ThemeElement.SCREENS.map { s(SCREEN_LABELS.getValue(it)) }, ThemeElement.SCREENS.indexOf(element.screen)) { i ->
                change(true) { it.copy(screen = ThemeElement.SCREENS[i]) }
            }
            if (element.screen == ThemeElement.SCREEN_BOTH) panel.note(s(R.string.te_both_note))
            else panel.choice(context, s(R.string.te_transition), ThemeElement.ENTERS, ENTER_LABELS, element.enter) { v -> change { it.copy(enter = v) } }
        }

        if (panel.section("item.arrange", s(R.string.te_arrange))) {
            panel.buttons(
                s(R.string.te_layer_up) to { act(ElementAction.Layer(element.id, 1)) },
                s(R.string.te_layer_down) to { act(ElementAction.Layer(element.id, -1)) },
                s(R.string.te_duplicate) to { act(ElementAction.Duplicate(element.id)) },
                s(R.string.te_delete) to { act(ElementAction.Delete(element.id)) }
            )
        }
    }

    class SizeRange(val label: Int, val min: Float, val max: Float, val unit: String)

    fun sizeRange(element: ThemeElement): SizeRange = when {
        element.isImage || element.type == ThemeElement.TYPE_SHORTCUT -> SizeRange(R.string.te_image_size, 16f, ThemeElement.MAX_SIZE, "dp")
        element.type == ThemeElement.TYPE_PROGRESS -> SizeRange(R.string.te_length, 20f, ThemeElement.MAX_SIZE, "dp")
        element.type == ThemeElement.TYPE_CLOCK && element.style == ThemeElement.CLOCK_ANALOG -> SizeRange(R.string.te_image_size, 40f, ThemeElement.MAX_SIZE, "dp")
        else -> SizeRange(R.string.te_text_size, ThemeElement.MIN_SIZE, 200f, "sp")
    }

    private fun imageOptions(context: Context, panel: ThemePanel, element: ThemeElement, act: (ElementAction) -> Unit) {
        val s: (Int) -> String = { context.getString(it) }
        fun change(rebuild: Boolean = true, block: (ThemeElement) -> ThemeElement) = act(ElementAction.Change(element.id, rebuild, block))
        panel.choice(context, s(R.string.te_image_source), listOf(ThemeElement.IMAGE_FILES, ThemeElement.IMAGE_ALBUM_ART), IMAGE_SOURCE_LABELS, element.source) { v ->
            change { it.copy(source = v) }
            if (v == ThemeElement.IMAGE_ALBUM_ART) act(ElementAction.MediaAccess)
        }
        if (element.source == ThemeElement.IMAGE_ALBUM_ART) return
        panel.note(context.getString(R.string.te_image_count, element.images.size))
        val removable = element.images.size > 1
        panel.imageStrip(element.images, if (removable) { index -> change { it.copy(images = it.images.filterIndexed { i, _ -> i != index }) } } else null)
        if (removable) panel.note(s(R.string.te_image_tap_remove))
        panel.buttons(
            s(R.string.te_change_image) to { act(ElementAction.PickImage(element.id, add = false)) },
            s(R.string.te_add_images) to { act(ElementAction.PickImage(element.id, add = true)) }
        )
        if (element.images.size > 1) {
            panel.checkbox(s(R.string.te_cycle_images), element.cycle) { v -> change { it.copy(cycle = v) } }
        }
    }

    fun appName(context: Context, app: String): String? {
        if (app.isEmpty()) return null
        return try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString()
        } catch (_: Exception) {
            app
        }
    }

    fun typeLabel(context: Context, type: String): String = context.getString(
        when (type) {
            ThemeElement.TYPE_CLOCK -> R.string.te_add_clock
            ThemeElement.TYPE_DATE -> R.string.te_add_date
            ThemeElement.TYPE_BATTERY -> R.string.te_add_battery
            ThemeElement.TYPE_IMAGE -> R.string.te_add_image
            ThemeElement.TYPE_PROGRESS -> R.string.te_add_progress
            ThemeElement.TYPE_SHORTCUT -> R.string.te_add_shortcut
            else -> R.string.te_add_text
        }
    ).removePrefix("+ ")

    private fun fontLabel(context: Context, font: String, imported: List<String>): String = when {
        font == ThemeFonts.DEFAULT -> context.getString(R.string.te_font_default)
        font in FONT_LABELS -> context.getString(FONT_LABELS.getValue(font))
        font.startsWith(ThemeIcon.FILE_PREFIX) -> context.getString(R.string.te_font_imported_n, imported.indexOf(font) + 1)
        else -> font.split('-').joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
    }

    private fun decimal(value: Float) = "%.2f".format(value)
}
