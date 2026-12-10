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

    sealed class IndicatorAction {
        class Change(val rebuild: Boolean, val change: (IndicatorTheme) -> IndicatorTheme) : IndicatorAction()
        class Shape(val state: String, val shape: String) : IndicatorAction()
        class PickImage(val state: String) : IndicatorAction()
        class Sequence(val enabled: Boolean) : IndicatorAction()
        class Appearance(val rebuild: Boolean) : IndicatorAction()
    }

    sealed class EffectsAction {
        class Change(val rebuild: Boolean, val change: (LockTheme) -> LockTheme) : EffectsAction()
        class PickSound(val slot: String) : EffectsAction()
        object Test : EffectsAction()
    }

    sealed class ElementAction {
        class Change(val id: Long, val rebuild: Boolean, val change: (ThemeElement) -> ThemeElement) : ElementAction()
        class PickFont(val id: Long) : ElementAction()
        class PickImage(val id: Long) : ElementAction()
        class Layer(val id: Long, val step: Int) : ElementAction()
        class Duplicate(val id: Long) : ElementAction()
        class Delete(val id: Long) : ElementAction()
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

    private fun ThemePanel.choice(
        context: Context, label: String, values: List<String>, names: Map<String, Int>, current: String, onPick: (String) -> Unit
    ) = spinner(label, values.map { context.getString(names.getValue(it)) }, values.indexOf(current).coerceAtLeast(0)) { onPick(values[it]) }

    fun indicator(context: Context, panel: ThemePanel, ind: IndicatorTheme, sequence: Boolean, position: () -> Unit, act: (IndicatorAction) -> Unit) {
        val s: (Int) -> String = { context.getString(it) }
        if (Prefs.lockStyle(context).isPrompt) {
            panel.note(s(R.string.te_prompt_style_note))
            panel.buttons(s(R.string.te_use_dots) to {
                Prefs.setLockStyle(context, LockStyle.DOTS)
                act(IndicatorAction.Appearance(true))
            })
        }
        panel.header(s(R.string.te_item_indicator))
        if (Prefs.hasPasscode(context)) panel.note(s(R.string.te_passcode_count_note))
        panel.slider(s(R.string.te_count), IndicatorTheme.MIN_COUNT.toFloat(), IndicatorTheme.MAX_COUNT.toFloat(), ind.count.toFloat(), { it.roundToInt().toString() }) { v ->
            val count = v.roundToInt()
            if (count != ind.count) act(IndicatorAction.Change(false) { it.copy(count = count) })
        }
        panel.choice(context, s(R.string.te_layout), IndicatorTheme.LAYOUTS, LAYOUT_LABELS, ind.layout) { v ->
            act(IndicatorAction.Change(false) { it.copy(layout = v) })
        }
        panel.slider(s(R.string.appearance_dot_size), 0.3f, 3f, Prefs.dotScale(context), ::decimal) {
            Prefs.setDotScale(context, it)
            act(IndicatorAction.Appearance(false))
        }
        panel.slider(s(R.string.appearance_dot_spacing), 0f, 2f, Prefs.dotSpacing(context), ::decimal) {
            Prefs.setDotSpacing(context, it)
            act(IndicatorAction.Appearance(false))
        }
        position()

        panel.header(s(R.string.te_icons))
        panel.checkbox(s(R.string.te_sequence), sequence) { act(IndicatorAction.Sequence(it)) }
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
        panel.header(s(R.string.te_icon_motion))
        panel.choice(context, s(R.string.te_press_animation), IndicatorTheme.PRESS_ANIMATIONS, PRESS_LABELS, theme.indicator.pressAnimation) { v ->
            indicator { it.copy(pressAnimation = v) }
        }
        panel.choice(context, s(R.string.te_idle_animation), IndicatorTheme.IDLE_ANIMATIONS, IDLE_LABELS, theme.indicator.idleAnimation) { v ->
            indicator { it.copy(idleAnimation = v) }
        }

        val ripple = theme.ripple
        panel.header(s(R.string.te_press_effects))
        panel.choice(context, s(R.string.te_effects_origin), RippleTheme.ORIGINS, ORIGIN_LABELS, ripple.origin) { v -> ripple { it.copy(origin = v) } }

        panel.header(s(R.string.te_ripple))
        panel.checkbox(s(R.string.te_ripple_enabled), ripple.enabled) { v -> ripple(true) { it.copy(enabled = v) } }
        if (ripple.enabled) {
            panel.choice(context, s(R.string.te_ripple_style), RippleTheme.STYLES, RIPPLE_STYLE_LABELS, ripple.style) { v -> ripple { it.copy(style = v) } }
            panel.checkbox(s(R.string.te_ripple_linger), ripple.linger) { v -> ripple { it.copy(linger = v) } }
            panel.slider(s(R.string.te_ripple_duration), 150f, 3000f, ripple.durationMs.toFloat(), { "${it.roundToInt()} ms" }) { v ->
                ripple { it.copy(durationMs = v.roundToInt()) }
            }
            panel.slider(s(R.string.te_ripple_size), 0.05f, 1.5f, ripple.size, ::decimal) { v -> ripple { it.copy(size = v) } }
            panel.swatches(ripple.color) { c -> ripple(true) { it.copy(color = c) } }
        }

        val burst = theme.particles
        panel.header(s(R.string.te_particles))
        panel.choice(context, s(R.string.te_particle_style), ParticleTheme.STYLES, PARTICLE_LABELS, burst.style) { v -> particles(true) { it.copy(style = v) } }
        if (burst.style != ParticleTheme.STYLE_NONE) {
            panel.slider(s(R.string.te_particle_count), ParticleTheme.MIN_COUNT.toFloat(), ParticleTheme.MAX_COUNT.toFloat(), burst.count.toFloat(), { it.roundToInt().toString() }) { v ->
                particles { it.copy(count = v.roundToInt()) }
            }
            panel.slider(s(R.string.te_particle_size), 0.3f, 3f, burst.size, ::decimal) { v -> particles { it.copy(size = v) } }
            panel.checkbox(s(R.string.te_rainbow), burst.rainbow) { v -> particles(true) { it.copy(rainbow = v) } }
            if (!burst.rainbow) panel.swatches(burst.color) { c -> particles(true) { it.copy(color = c) } }
        }

        panel.header(s(R.string.te_sounds))
        if (!Prefs.isSoundEnabled(context)) panel.note(s(R.string.te_sounds_off_note))
        soundSlot(context, panel, s(R.string.te_sound_press), SLOT_PRESS, theme.sounds.press, act)
        soundSlot(context, panel, s(R.string.te_sound_unlock), SLOT_UNLOCK, theme.sounds.unlock, act)
        soundSlot(context, panel, s(R.string.te_sound_wrong), SLOT_WRONG, theme.sounds.wrong, act)

        panel.header(s(R.string.te_exit_animation))
        val animations = listOf(
            Prefs.ANIMATION_SLIDE_DOWN to R.string.animation_slide_down,
            Prefs.ANIMATION_SLIDE_UP to R.string.animation_slide_up,
            Prefs.ANIMATION_FADE to R.string.animation_fade,
            Prefs.ANIMATION_ZOOM_OUT to R.string.animation_zoom_out,
            Prefs.ANIMATION_ZOOM_IN to R.string.animation_zoom_in,
            Prefs.ANIMATION_FADE_SLIDE to R.string.animation_fade_slide
        )
        panel.spinner(s(R.string.animation_type_label), animations.map { s(it.second) }, animations.indexOfFirst { it.first == Prefs.animationType(context) }) {
            Prefs.setAnimationType(context, animations[it].first)
        }
        panel.slider(s(R.string.animation_duration_label), 100f, 1500f, Prefs.animationDuration(context).toFloat(), { "${it.roundToInt()} ms" }) {
            Prefs.setAnimationDuration(context, it.roundToInt())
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

    fun element(context: Context, panel: ThemePanel, element: ThemeElement, position: () -> Unit, act: (ElementAction) -> Unit) {
        val s: (Int) -> String = { context.getString(it) }
        fun change(rebuild: Boolean = false, block: (ThemeElement) -> ThemeElement) =
            act(ElementAction.Change(element.id, rebuild, block))

        panel.header(typeLabel(context, element.type))
        when (element.type) {
            ThemeElement.TYPE_TEXT -> panel.textField(s(R.string.te_text), element.text, s(R.string.theme_text_placeholder)) { v -> change { it.copy(text = v) } }
            ThemeElement.TYPE_CLOCK -> panel.textField(s(R.string.te_format), element.format, s(R.string.te_format_clock_hint)) { v -> change { it.copy(format = v) } }
            ThemeElement.TYPE_DATE -> panel.textField(s(R.string.te_format), element.format, s(R.string.te_format_date_hint)) { v -> change { it.copy(format = v) } }
            ThemeElement.TYPE_BATTERY -> panel.textField(s(R.string.te_format), element.format, s(R.string.te_format_battery_hint)) { v -> change { it.copy(format = v) } }
            ThemeElement.TYPE_IMAGE -> panel.buttons(s(R.string.te_change_image) to { act(ElementAction.PickImage(element.id)) })
        }
        if (element.isImage) {
            panel.slider(s(R.string.te_image_size), 16f, ThemeElement.MAX_SIZE, element.size, { "${it.roundToInt()} dp" }) { v -> change { it.copy(size = v) } }
        } else {
            panel.slider(s(R.string.te_text_size), ThemeElement.MIN_SIZE, 200f, element.size, { "${it.roundToInt()} sp" }) { v -> change { it.copy(size = v) } }
        }
        position()
        panel.slider(s(R.string.te_rotation), -180f, 180f, element.rotation, { "${it.roundToInt()}°" }) { v -> change { it.copy(rotation = v) } }
        panel.slider(s(R.string.appearance_alpha), 0f, 1f, element.alpha, { "${(it * 100).roundToInt()}%" }) { v -> change { it.copy(alpha = v) } }
        panel.choice(context, s(R.string.te_item_animation), ThemeElement.ANIMATIONS, ELEMENT_ANIM_LABELS, element.animation) { v -> change { it.copy(animation = v) } }

        if (element.isImage) {
            panel.checkbox(s(R.string.te_tint_image), element.tint) { v -> change(true) { it.copy(tint = v) } }
            panel.checkbox(s(R.string.te_shadow), element.shadow) { v -> change { it.copy(shadow = v) } }
            if (element.tint) {
                panel.header(s(R.string.te_color))
                panel.swatches(element.color) { c -> change(true) { it.copy(color = c) } }
            }
        } else {
            panel.header(s(R.string.te_font))
            val fonts = ThemeFonts.BUILT_IN.keys.toMutableList()
            val labels = fonts.map { fontLabel(context, it) }.toMutableList()
            if (element.font.startsWith(ThemeIcon.FILE_PREFIX)) {
                fonts += element.font
                labels += s(R.string.te_font_imported)
            }
            panel.spinner(s(R.string.te_font), labels, fonts.indexOf(element.font).coerceAtLeast(0)) { i ->
                change(true) { it.copy(font = fonts[i]) }
            }
            panel.buttons(s(R.string.te_import_font) to { act(ElementAction.PickFont(element.id)) })
            panel.checkbox(s(R.string.te_bold), element.bold) { v -> change { it.copy(bold = v) } }
            panel.checkbox(s(R.string.te_shadow), element.shadow) { v -> change { it.copy(shadow = v) } }
            panel.header(s(R.string.te_color))
            panel.swatches(element.color) { c -> change(true) { it.copy(color = c) } }
        }

        panel.header(s(R.string.te_arrange))
        panel.buttons(
            s(R.string.te_layer_up) to { act(ElementAction.Layer(element.id, 1)) },
            s(R.string.te_layer_down) to { act(ElementAction.Layer(element.id, -1)) },
            s(R.string.te_duplicate) to { act(ElementAction.Duplicate(element.id)) },
            s(R.string.te_delete) to { act(ElementAction.Delete(element.id)) }
        )
    }

    fun typeLabel(context: Context, type: String): String = context.getString(
        when (type) {
            ThemeElement.TYPE_CLOCK -> R.string.te_add_clock
            ThemeElement.TYPE_DATE -> R.string.te_add_date
            ThemeElement.TYPE_BATTERY -> R.string.te_add_battery
            ThemeElement.TYPE_IMAGE -> R.string.te_add_image
            else -> R.string.te_add_text
        }
    ).removePrefix("+ ")

    private fun fontLabel(context: Context, font: String): String =
        if (font == ThemeFonts.DEFAULT) context.getString(R.string.te_font_default) else font.replaceFirstChar { it.uppercase() }

    private fun decimal(value: Float) = "%.2f".format(value)
}
