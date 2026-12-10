package pl.iskri.pocketlock

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.roundToInt

class ThemeEditorActivity : Activity() {

    private enum class Tab(val label: Int) {
        TEMPLATES(R.string.te_tab_templates),
        UNLOCK(R.string.te_tab_unlock),
        EFFECTS(R.string.te_tab_effects),
        ITEMS(R.string.te_tab_items),
        SCREEN(R.string.te_tab_screen),
        THEME(R.string.te_tab_theme)
    }

    private sealed class Target {
        object Indicator : Target()
        data class Element(val id: Long) : Target()
    }

    private lateinit var preview: LockOverlayView
    private lateinit var container: FrameLayout
    private lateinit var frame: GuideOverlay
    private lateinit var panel: ThemePanel
    private lateinit var tabBar: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var editorPrefs: SharedPreferences
    private var theme = LockTheme()
    private var tab = Tab.UNLOCK
    private var target: Target = Target.Indicator
    private var previewScale = 1f
    private var screenW = 1
    private var screenH = 1
    private var previewPresses = 1
    private var dragStart: Pair<Float, Float>? = null
    private var dragOrigin: Pair<Float, Float>? = null
    private var guideX: Float? = null
    private var guideY: Float? = null
    private var sequenceMode = false
    private var pendingIconState: String? = null
    private var pendingFontElement: Long? = null
    private var pendingSoundSlot: String? = null
    private var pendingImageElement: Long? = null
    private var pendingImageAdd = false
    private var editingHome = false
    private val thumbnails = HashMap<Int, android.graphics.Bitmap>()
    private var transition: android.animation.ValueAnimator? = null

    private val snapEnabled get() = editorPrefs.getBoolean(KEY_SNAP, true)
    private val gridDivisions get() = editorPrefs.getInt(KEY_GRID, 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_theme_editor)
        editorPrefs = getSharedPreferences(EDITOR_PREFS, MODE_PRIVATE)
        theme = LockTheme.load(this)
        screenW = resources.displayMetrics.widthPixels
        screenH = resources.displayMetrics.heightPixels
        container = findViewById(R.id.editor_preview)
        tabBar = findViewById(R.id.editor_tabs)
        scroll = findViewById(R.id.editor_scroll)
        panel = ThemePanel(this, findViewById(R.id.editor_panel))
        panel.usedColors = ::usedColors
        panel.isSectionOpen = { key, open -> editorPrefs.getBoolean(SECTION_PREFIX + key, open) }
        panel.onSectionToggle = { key ->
            val open = editorPrefs.getBoolean(SECTION_PREFIX + key, false)
            editorPrefs.edit().putBoolean(SECTION_PREFIX + key, !panel.isSectionOpen(key, open)).apply()
            buildPanel()
        }
        panel.usedImages = { (theme.indicator.idle + theme.indicator.pressed + theme.indicator.done).mapNotNull { it.imageFile } }

        preview = LayoutInflater.from(this).inflate(R.layout.activity_lock, container, false) as LockOverlayView
        preview.interactive = false
        preview.pivotX = 0f
        preview.pivotY = 0f
        preview.clipBounds = Rect(0, 0, screenW, screenH)
        container.addView(preview, FrameLayout.LayoutParams(screenW, screenH))
        frame = GuideOverlay()
        container.addView(frame, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        container.setOnTouchListener { _, event -> onPreviewTouch(event) }
        container.setOnKeyListener { _, keyCode, event -> event.action == KeyEvent.ACTION_DOWN && onPreviewKey(keyCode) }

        HintBarView.attach(this, listOf(
            listOf(HintPart.Badge(ControllerButton.L1), HintPart.Badge(ControllerButton.R1), HintPart.Text(getString(R.string.te_hint_tabs))),
            listOf(HintPart.Badge(ControllerButton.L2), HintPart.Badge(ControllerButton.R2), HintPart.Text(getString(R.string.te_hint_size))),
            HintBarView.hint(ControllerButton.Y, getString(R.string.te_hint_next_item)),
            HintBarView.hint(ControllerButton.X, getString(R.string.te_hint_test)),
            HintBarView.hint(ControllerButton.B, getString(R.string.hint_back))
        ))
        buildTabs()
        buildPanel()
        Dpad.install(this, container)
        container.post { layoutPreview() }
    }

    override fun onResume() {
        super.onResume()
        container.post { layoutPreview() }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_L1 -> switchTab(Tab.values()[(tab.ordinal - 1).mod(Tab.values().size)])
            KeyEvent.KEYCODE_BUTTON_R1 -> switchTab(Tab.values()[(tab.ordinal + 1).mod(Tab.values().size)])
            KeyEvent.KEYCODE_BUTTON_L2 -> scale(1f / RESIZE_STEP)
            KeyEvent.KEYCODE_BUTTON_R2 -> scale(RESIZE_STEP)
            KeyEvent.KEYCODE_BUTTON_Y -> nextElement()
            KeyEvent.KEYCODE_BUTTON_X -> testPress()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    private val homeView get() = editingHome && theme.home.enabled && tab == Tab.ITEMS

    private fun switchTab(next: Tab) {
        if (next == tab) return
        tab = next
        refreshPreview()
        when (next) {
            Tab.UNLOCK -> target = Target.Indicator
            Tab.ITEMS -> {
                val visible = screenElements()
                if (visible.none { it.id == (target as? Target.Element)?.id }) visible.lastOrNull()?.let { target = Target.Element(it.id) }
            }
            else -> Unit
        }
        buildTabs()
        buildPanel(resetScroll = true)
        showPreview()
    }

    private fun showPreview() {
        val visible = tab != Tab.THEME
        if ((container.visibility == View.VISIBLE) == visible) return
        container.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) container.post { layoutPreview() }
    }

    private fun nextElement() {
        val elements = screenElements()
        if (elements.isEmpty()) {
            switchTab(Tab.ITEMS)
            return
        }
        val index = elements.indexOfFirst { (target as? Target.Element)?.id == it.id }
        select(Target.Element(elements[(index + 1).mod(elements.size)].id))
    }

    private fun select(next: Target) {
        if (next is Target.Element) {
            val element = theme.elements.firstOrNull { it.id == next.id }
            if (element != null && theme.home.enabled && (if (editingHome) !element.onHome else !element.onLock)) {
                editingHome = !editingHome
                refreshPreview()
            }
        }
        val nextTab = if (next is Target.Element) Tab.ITEMS else Tab.UNLOCK
        if (next == target && nextTab == tab) return
        val tabChanged = nextTab != tab
        target = next
        tab = nextTab
        if (tabChanged) buildTabs()
        buildPanel(resetScroll = tabChanged)
        if (tabChanged) showPreview()
    }

    private fun buildTabs() {
        tabBar.removeAllViews()
        val margin = (3 * resources.displayMetrics.density).toInt()
        for (entry in Tab.values()) {
            val chip = panel.chip(getString(entry.label), entry == tab)
            chip.setOnClickListener { switchTab(entry) }
            tabBar.addView(chip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(margin, margin, margin, margin)
            })
        }
    }

    private fun layoutPreview() {
        val availableW = container.width
        val availableH = container.height
        if (availableW <= 0 || availableH <= 0) return
        previewScale = minOf(availableW / screenW.toFloat(), availableH / screenH.toFloat())
        preview.scaleX = previewScale
        preview.scaleY = previewScale
        preview.translationX = (availableW - screenW * previewScale) / 2f
        preview.translationY = (availableH - screenH * previewScale) / 2f
        refreshPreview()
    }

    private fun refreshPreview() {
        preview.applyAppearance()
        if (transition == null) preview.setPreviewStage(if (homeView) 0f else 1f)
        preview.setPreviewState(previewPresses)
        frame.invalidate()
        preview.post(::keepOnScreen)
    }

    private fun keepOnScreen() {
        if (dragStart != null) return
        val (x, y) = centerOf(target)
        val (hw, hh) = halfExtent(target)
        val cx = clampAxis(x, hw)
        val cy = clampAxis(y, hh)
        if (abs(cx - x) > 0.0005f || abs(cy - y) > 0.0005f) setCenter(target, cx, cy)
    }

    private fun update(rebuild: Boolean = false, change: (LockTheme) -> LockTheme) {
        theme = change(theme)
        LockTheme.save(this, theme)
        refreshPreview()
        if (rebuild) buildPanel()
    }

    private fun updateElement(id: Long, rebuild: Boolean = false, change: (ThemeElement) -> ThemeElement) =
        update(rebuild) { t -> t.copy(elements = t.elements.map { if (it.id == id) change(it) else it }) }

    private fun updateIndicator(rebuild: Boolean = true, change: (IndicatorTheme) -> IndicatorTheme) =
        update(rebuild) { it.copy(indicator = change(it.indicator)) }

    private fun onPreviewTouch(event: MotionEvent): Boolean {
        val lx = (event.x - preview.translationX) / previewScale
        val ly = (event.y - preview.translationY) / previewScale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                container.parent?.requestDisallowInterceptTouchEvent(true)
                if (tab == Tab.SCREEN) {
                    dragStart = lx to ly
                    return true
                }
                hitTest(lx, ly)?.let { select(it) }
                dragStart = lx to ly
                dragOrigin = centerOf(target)
            }
            MotionEvent.ACTION_MOVE -> {
                if (tab == Tab.SCREEN) {
                    val start = dragStart ?: return true
                    panBackground(lx - start.first, ly - start.second)
                    dragStart = lx to ly
                    return true
                }
                val start = dragStart ?: return true
                val origin = dragOrigin ?: return true
                dragTo(origin.first + (lx - start.first) / screenW, origin.second + (ly - start.second) / screenH)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragStart = null
                dragOrigin = null
                guideX = null
                guideY = null
                buildPanel()
            }
        }
        return true
    }

    private fun hitTest(x: Float, y: Float): Target? {
        preview.findViewById<ThemeElementsView>(R.id.theme_elements).elementAt(x, y)?.let { return Target.Element(it) }
        if (homeView) return null
        val rect = indicatorRect() ?: return null
        return if (rect.contains(x.toInt(), y.toInt())) Target.Indicator else null
    }

    private fun indicatorRect(): Rect? = preview.findViewById<View>(R.id.dots_container)
        .takeIf { it.visibility == View.VISIBLE }
        ?.let { view -> Rect().also { view.getHitRect(it) } }

    private fun targetRect(t: Target): Rect? = when (t) {
        is Target.Element -> preview.findViewById<ThemeElementsView>(R.id.theme_elements).boundsOf(t.id)
        Target.Indicator -> indicatorRect()
    }

    private fun centerOf(t: Target): Pair<Float, Float> = when (t) {
        Target.Indicator -> Prefs.dotCenterX(this) to Prefs.dotCenterY(this)
        is Target.Element -> theme.elements.firstOrNull { it.id == t.id }?.let {
            if (editsHomePlacement(it)) (it.homeX ?: it.x) to (it.homeY ?: it.y) else it.x to it.y
        } ?: (0.5f to 0.5f)
    }

    private fun editsHomePlacement(element: ThemeElement) = homeView && element.screen == ThemeElement.SCREEN_BOTH

    private fun screenElements(): List<ThemeElement> = when {
        !theme.home.enabled -> theme.elements
        editingHome -> theme.elements.filter { it.onHome }
        else -> theme.elements.filter { it.onLock }
    }

    private fun halfExtent(t: Target): Pair<Float, Float> {
        val rect = targetRect(t) ?: return 0f to 0f
        return rect.width() / 2f / screenW to rect.height() / 2f / screenH
    }

    private fun setCenter(t: Target, x: Float, y: Float) {
        when (t) {
            Target.Indicator -> {
                Prefs.setDotCenter(this, x, y)
                refreshPreview()
            }
            is Target.Element -> updateElement(t.id) {
                if (editsHomePlacement(it)) it.copy(homeX = x, homeY = y) else it.copy(x = x, y = y)
            }
        }
    }

    private fun clampAxis(value: Float, half: Float) = if (half >= 0.5f) 0.5f else value.coerceIn(half, 1f - half)

    private fun snapCandidates(half: Float): List<Pair<Float, Float>> {
        val candidates = mutableListOf(0.5f to 0.5f, EDGE + half to EDGE, 1f - EDGE - half to 1f - EDGE)
        val grid = gridDivisions
        if (grid > 0) {
            for (k in 0..grid) {
                val line = k / grid.toFloat()
                candidates += line to line
                candidates += line + half to line
                candidates += line - half to line
            }
        }
        return candidates.filter { clampAxis(it.first, half) == it.first }
    }

    private fun snapAxis(value: Float, half: Float, threshold: Float): Pair<Float, Float?> {
        val best = snapCandidates(half).minByOrNull { abs(it.first - value) } ?: return value to null
        return if (abs(best.first - value) <= threshold) best.first to best.second else value to null
    }

    private fun dragTo(rawX: Float, rawY: Float) {
        val (hw, hh) = halfExtent(target)
        var x = rawX
        var y = rawY
        guideX = null
        guideY = null
        if (snapEnabled) {
            val px = SNAP_DP * resources.displayMetrics.density / previewScale
            snapAxis(rawX, hw, px / screenW).let { (value, guide) -> x = value; guideX = guide }
            snapAxis(rawY, hh, px / screenH).let { (value, guide) -> y = value; guideY = guide }
        }
        setCenter(target, clampAxis(x, hw), clampAxis(y, hh))
    }

    private fun panBackground(dxPx: Float, dyPx: Float) {
        val (rangeX, rangeY) = LockAppearance.backgroundPanRangePx(preview, this)
        val x = if (rangeX > 0f) (Prefs.backgroundOffsetX(this) + dxPx / rangeX).coerceIn(-1f, 1f) else Prefs.backgroundOffsetX(this)
        val y = if (rangeY > 0f) (Prefs.backgroundOffsetY(this) + dyPx / rangeY).coerceIn(-1f, 1f) else Prefs.backgroundOffsetY(this)
        Prefs.setBackgroundOffset(this, x, y)
        refreshPreview()
    }

    private fun zoomBackground(factor: Float) {
        if (!Prefs.isBackgroundEnabled(this)) return
        Prefs.setBackgroundScale(this, (Prefs.backgroundScale(this) * factor).coerceIn(0.5f, 3f))
        refreshPreview()
        buildPanel()
    }

    private val placesTarget get() = tab == Tab.UNLOCK || tab == Tab.ITEMS

    private fun scale(factor: Float) {
        if (tab == Tab.SCREEN) zoomBackground(factor) else if (placesTarget) resizeTarget(factor)
    }

    private fun onPreviewKey(keyCode: Int): Boolean {
        if (tab != Tab.SCREEN && !placesTarget) return onPreviewSelect(keyCode)
        if (tab == Tab.SCREEN) {
            val step = screenW * MOVE_STEP * 4
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> panBackground(-step, 0f)
                KeyEvent.KEYCODE_DPAD_RIGHT -> panBackground(step, 0f)
                KeyEvent.KEYCODE_DPAD_UP -> panBackground(0f, -step)
                KeyEvent.KEYCODE_DPAD_DOWN -> panBackground(0f, step)
                else -> return onPreviewSelect(keyCode)
            }
            return true
        }
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> nudge(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> nudge(1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> nudge(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> nudge(0, 1)
            else -> return onPreviewSelect(keyCode)
        }
        return true
    }

    private fun onPreviewSelect(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
            findViewById<LinearLayout>(R.id.editor_panel).requestFocus()
        else -> false
    }

    private fun nudge(dx: Int, dy: Int) {
        val (x, y) = centerOf(target)
        val (hw, hh) = halfExtent(target)
        val (nx, gx) = if (dx == 0) x to null else stepAxis(x, hw, dx)
        val (ny, gy) = if (dy == 0) y to null else stepAxis(y, hh, dy)
        guideX = gx
        guideY = gy
        setCenter(target, clampAxis(nx, hw), clampAxis(ny, hh))
        frame.removeCallbacks(clearGuides)
        frame.postDelayed(clearGuides, GUIDE_MS)
    }

    private val clearGuides = Runnable {
        if (dragStart == null) {
            guideX = null
            guideY = null
            frame.invalidate()
        }
    }

    private fun stepAxis(value: Float, half: Float, dir: Int): Pair<Float, Float?> {
        val grid = gridDivisions
        val raw = value + dir * MOVE_STEP
        if (!snapEnabled) {
            return (if (grid > 0) ((value * grid).roundToInt() + dir) / grid.toFloat() else raw) to null
        }
        val ahead = snapCandidates(half).filter { dir * (it.first - value) > MIN_STEP }
        val next = (if (grid > 0) ahead else ahead.filter { dir * (raw - it.first) >= 0f }).minByOrNull { abs(it.first - value) }
        return next ?: (raw to null)
    }

    private fun anchorTarget(column: Int, row: Int) {
        val (hw, hh) = halfExtent(target)
        fun place(index: Int, half: Float) = when (index) {
            0 -> EDGE + half
            2 -> 1f - EDGE - half
            else -> 0.5f
        }
        setCenter(target, clampAxis(place(column, hw), hw), clampAxis(place(row, hh), hh))
        buildPanel()
    }

    private fun resizeTarget(factor: Float) {
        when (val t = target) {
            is Target.Element -> updateElement(t.id, rebuild = true) {
                val range = ThemeEditorSections.sizeRange(it)
                if (editsHomePlacement(it)) it.copy(homeSize = ((it.homeSize ?: it.size) * factor).coerceIn(range.min, range.max))
                else it.copy(size = (it.size * factor).coerceIn(range.min, range.max))
            }
            Target.Indicator -> {
                Prefs.setDotScale(this, (Prefs.dotScale(this) * factor).coerceIn(0.3f, 3f))
                refreshPreview()
                buildPanel()
            }
        }
    }

    private fun buildPanel(resetScroll: Boolean = false) {
        val focus = if (resetScroll) null else panel.focusPath()
        panel.clear()
        when (tab) {
            Tab.TEMPLATES -> templatesTab()
            Tab.UNLOCK -> ThemeEditorSections.indicator(this, panel, theme.indicator, sequenceMode, ::positionTools, ::onIndicatorAction)
            Tab.EFFECTS -> ThemeEditorSections.effects(this, panel, theme, ::onEffectsAction)
            Tab.ITEMS -> itemsTab()
            Tab.SCREEN -> screenTab()
            Tab.THEME -> themeTab()
        }
        panel.restoreFocus(focus)
        if (resetScroll) scroll.scrollTo(0, 0)
        frame.invalidate()
    }

    private fun positionTools() {
        val (x, y) = centerOf(target)
        panel.note(getString(R.string.te_move_note))
        panel.anchorPad { column, row -> anchorTarget(column, row) }
        panel.slider(getString(R.string.appearance_dot_x), 0f, 1f, x, { "%.2f".format(it) }) { v ->
            setCenter(target, clampAxis(v, halfExtent(target).first), centerOf(target).second)
        }
        panel.slider(getString(R.string.appearance_dot_y), 0f, 1f, y, { "%.2f".format(it) }) { v ->
            setCenter(target, centerOf(target).first, clampAxis(v, halfExtent(target).second))
        }
        panel.checkbox(getString(R.string.te_snap), snapEnabled) { editorPrefs.edit().putBoolean(KEY_SNAP, it).apply() }
        val grids = listOf(0, 4, 6, 8, 12, 16)
        val labels = grids.map { if (it == 0) getString(R.string.te_grid_off) else getString(R.string.te_grid_size, it) }
        panel.spinner(getString(R.string.te_grid), labels, grids.indexOf(gridDivisions).coerceAtLeast(0)) {
            editorPrefs.edit().putInt(KEY_GRID, grids[it]).apply()
            frame.invalidate()
        }
    }

    private fun itemsTab() {
        homeSection()
        val elements = screenElements()
        if (panel.section("items.add", getString(R.string.te_add), elements.isEmpty())) {
            panel.header(getString(R.string.te_add_group_text))
            panel.buttons(
                getString(R.string.te_add_text) to { addElement(ThemeElement.TYPE_TEXT) },
                getString(R.string.te_add_clock) to { addElement(ThemeElement.TYPE_CLOCK) },
                getString(R.string.te_add_date) to { addElement(ThemeElement.TYPE_DATE) },
                getString(R.string.te_add_battery) to { addElement(ThemeElement.TYPE_BATTERY) }
            )
            panel.header(getString(R.string.te_add_group_widgets))
            panel.buttons(
                getString(R.string.te_add_progress) to { addElement(ThemeElement.TYPE_PROGRESS) },
                getString(R.string.te_add_music) to { addMusic() },
                getString(R.string.te_add_bluetooth) to { addBluetooth() }
            )
            panel.header(getString(R.string.te_add_group_media))
            panel.buttons(
                getString(R.string.te_add_image) to { pickImageElement(null, add = false) },
                getString(R.string.te_add_shortcut) to { pickApp(null) }
            )
        }
        if (elements.isEmpty()) {
            panel.note(getString(R.string.te_no_items))
            return
        }
        panel.header(getString(if (homeView) R.string.te_items_home else R.string.te_items))
        val selected = elements.indexOfFirst { (target as? Target.Element)?.id == it.id }
        panel.chips(elements.map(::label), selected) { select(Target.Element(elements[it].id)) }
        elements.getOrNull(selected)?.let {
            ThemeEditorSections.element(this, panel, it, theme.home.enabled, importedFonts(), ::positionTools, ::onElementAction)
        }
    }

    private fun homeSection() {
        val enabled = theme.home.enabled
        if (panel.section("items.home", getString(R.string.te_home_screen), summary = getString(if (enabled) R.string.te_on else R.string.te_off))) {
            panel.checkbox(getString(R.string.te_home_enabled), enabled) { v ->
                editingHome = v
                update(rebuild = true) { it.copy(home = it.home.copy(enabled = v)) }
            }
            if (!enabled) panel.note(getString(R.string.te_home_note))
            else {
                panel.slider(getString(R.string.te_transition_duration), 150f, 3000f, theme.home.durationMs.toFloat(), { "${it.roundToInt()} ms" }) { v ->
                    update { it.copy(home = it.home.copy(durationMs = v.roundToInt())) }
                }
                panel.buttons(getString(R.string.te_play_transition) to { playTransition() })
            }
        }
        if (!enabled) return
        panel.header(getString(R.string.te_editing_screen))
        panel.chips(listOf(getString(R.string.te_screen_home), getString(R.string.te_screen_lock)), if (editingHome) 0 else 1) {
            editingHome = it == 0
            screenElements().lastOrNull()?.let { element -> target = Target.Element(element.id) }
            refreshPreview()
            buildPanel()
        }
    }

    private fun playTransition() {
        transition?.cancel()
        val forward = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = theme.home.durationMs.toLong()
            addUpdateListener { preview.setPreviewStage(it.animatedValue as Float) }
        }
        val back = android.animation.ValueAnimator.ofFloat(1f, 0f).apply {
            duration = theme.home.durationMs.toLong()
            startDelay = TRANSITION_HOLD_MS
            addUpdateListener { preview.setPreviewStage(it.animatedValue as Float) }
        }
        transition = forward
        forward.addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                if (transition !== forward) return
                transition = back
                back.addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (transition === back) transition = null
                        refreshPreview()
                    }
                })
                back.start()
            }
        })
        forward.start()
    }

    private fun importedFonts(): List<String> =
        theme.elements.map { it.font }.filter { it.startsWith(ThemeIcon.FILE_PREFIX) }.distinct()

    private fun addMusic() {
        addElement(ThemeElement.TYPE_TEXT, text = "{artist} — {title}")
        requestMediaAccess()
    }

    private fun addBluetooth() {
        addElement(ThemeElement.TYPE_TEXT, text = "{bt_name} {bt_battery}%")
        requestBluetoothAccess()
    }

    private fun requestMediaAccess() {
        if (ThemeLive.canReadMedia(this)) return
        AlertDialog.Builder(this)
            .setMessage(R.string.te_media_access)
            .setPositiveButton(R.string.te_open_settings) { _, _ ->
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                } catch (_: Exception) {
                    toast(R.string.te_picker_missing)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun requestBluetoothAccess() {
        if (ThemeLive.canReadBluetooth(this)) return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            requestPermissions(arrayOf(android.Manifest.permission.BLUETOOTH_CONNECT), BLUETOOTH_REQUEST)
        }
    }

    private fun pickApp(id: Long?) {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        if (apps.isEmpty()) {
            toast(R.string.te_picker_missing)
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.te_pick_app)
            .setItems(apps.map { it.second }.toTypedArray()) { _, which ->
                val app = apps[which].first
                if (id == null) addElement(ThemeElement.TYPE_SHORTCUT, app = app)
                else updateElement(id, rebuild = true) { it.copy(app = app) }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun themeTab() {
        panel.header(getString(R.string.te_theme_file))
        panel.note(getString(R.string.te_theme_note))
        panel.buttons(
            getString(R.string.te_export) to { createDocument() },
            getString(R.string.te_import) to { openDocument(PICK_THEME, "application/zip", "application/octet-stream") },
            getString(R.string.te_reset) to { confirmReset() }
        )
    }

    private fun templatesTab() {
        panel.header(getString(R.string.te_templates))
        panel.note(getString(R.string.te_templates_note))
        for (template in ThemeTemplates.ALL) {
            val thumbnail = template.backdrop?.let { painter ->
                thumbnails.getOrPut(template.name) { ThemeBackdrops.render(painter, THUMB_W, THUMB_H) }
            }
            panel.card(getString(template.name), getString(template.description), template.accent, thumbnail) { confirmTemplate(template) }
        }
    }

    private fun confirmTemplate(template: ThemeTemplates.Template) {
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle(template.name)
            .setNegativeButton(android.R.string.cancel, null)
        if (template.backdrop == null) {
            dialog.setMessage(R.string.te_template_confirm)
                .setPositiveButton(R.string.te_template_use) { _, _ -> applyTemplate(template, withBackdrop = false) }
        } else {
            dialog.setMessage(R.string.te_template_confirm_backdrop)
                .setPositiveButton(R.string.te_template_use) { _, _ -> applyTemplate(template, withBackdrop = true) }
            if (Prefs.isBackgroundEnabled(this)) {
                dialog.setNeutralButton(R.string.te_template_keep_background) { _, _ -> applyTemplate(template, withBackdrop = false) }
            }
        }
        dialog.show()
    }

    private fun applyTemplate(template: ThemeTemplates.Template, withBackdrop: Boolean) {
        transition?.cancel()
        editingHome = false
        target = Target.Indicator
        update(rebuild = true) { ThemeTemplates.apply(this, template, it) }
        val painter = template.backdrop
        if (withBackdrop && painter != null) {
            val metrics = resources.displayMetrics
            val width = maxOf(metrics.widthPixels, metrics.heightPixels)
            val height = minOf(metrics.widthPixels, metrics.heightPixels)
            BackgroundMedia.useBitmap(this, ThemeBackdrops.render(painter, width, height)) {
                refreshPreview()
                buildPanel()
            }
        } else if (template.name == R.string.tpl_picture && !Prefs.isBackgroundEnabled(this)) {
            toast(R.string.te_picture_hint)
        }
    }

    private fun screenTab() {
        val changed: (Boolean) -> Unit = { rebuild ->
            refreshPreview()
            if (rebuild) buildPanel()
        }
        ScreenSections.background(this, panel, { openDocument(PICK_BACKGROUND, "image/*", "video/*") }, changed)
        ScreenSections.topBar(this, panel, changed)
    }

    private fun usedColors(): List<Int> = listOf(
        Prefs.dotActiveColor(this),
        Prefs.dotInactiveColor(this),
        Prefs.topBarBackgroundColor(this),
        Prefs.topBarTextColor(this),
        theme.indicator.labelColor,
        theme.ripple.color,
        theme.particles.color
    ) + theme.elements.flatMap { listOf(it.color, it.color2) }

    private fun label(element: ThemeElement): String {
        val type = ThemeEditorSections.typeLabel(this, element.type)
        return when {
            element.type == ThemeElement.TYPE_TEXT && element.text.isNotBlank() -> "$type · ${element.text.take(14)}"
            element.type == ThemeElement.TYPE_SHORTCUT -> ThemeEditorSections.appName(this, element.app) ?: type
            else -> type
        }
    }

    private fun addElement(type: String, images: List<String> = emptyList(), app: String = "", text: String = "") {
        val element = ThemeElement(
            type = type,
            images = images,
            app = app,
            text = text,
            y = 0.2f + 0.08f * (theme.elements.size % 6),
            screen = if (homeView) ThemeElement.SCREEN_HOME else ThemeElement.SCREEN_LOCK,
            size = when (type) {
                ThemeElement.TYPE_CLOCK -> 72f
                ThemeElement.TYPE_IMAGE -> 120f
                ThemeElement.TYPE_PROGRESS -> 220f
                ThemeElement.TYPE_SHORTCUT -> 56f
                else -> 28f
            }
        )
        target = Target.Element(element.id)
        if (tab != Tab.ITEMS) {
            tab = Tab.ITEMS
            buildTabs()
        }
        update(rebuild = true) { it.copy(elements = it.elements + element) }
    }

    private fun testPress() {
        val count = Prefs.passcode(this).size.takeIf { it > 0 } ?: theme.indicator.count
        previewPresses = (previewPresses + 1) % (count + 1)
        refreshPreview()
        preview.rippleFrom(null)
        if (Prefs.isSoundEnabled(this)) {
            ThemeSounds.playOnce(this, if (previewPresses == count) theme.sounds.unlock.takeIf { it != SoundTheme.SOUND_NONE } ?: theme.sounds.press else theme.sounds.press)
        }
    }

    private fun onIndicatorAction(action: ThemeEditorSections.IndicatorAction) {
        when (action) {
            is ThemeEditorSections.IndicatorAction.Change -> updateIndicator(action.rebuild, action.change)
            is ThemeEditorSections.IndicatorAction.Shape -> updateIndicator { ind ->
                val existing = (ind.idle + ind.pressed + ind.done).firstOrNull { it.source == action.shape }
                val icon = existing ?: ThemeIcon(action.shape)
                ind.withState(action.state, if (sequenceMode) (ind.state(action.state) + icon).takeLast(IndicatorTheme.MAX_COUNT) else listOf(icon))
            }
            is ThemeEditorSections.IndicatorAction.PickImage -> {
                pendingIconState = action.state
                openDocument(PICK_ICON, "image/*", multiple = sequenceMode)
            }
            is ThemeEditorSections.IndicatorAction.Sequence -> {
                sequenceMode = action.enabled
                buildPanel()
            }
            is ThemeEditorSections.IndicatorAction.Appearance -> {
                refreshPreview()
                if (action.rebuild) buildPanel()
            }
            is ThemeEditorSections.IndicatorAction.Preset -> applyPreset(action.preset)
        }
    }

    private fun applyPreset(preset: Int) {
        val count = theme.indicator.count
        val calm = preset == ThemeEditorSections.PRESET_CALM
        Prefs.setDotActiveColor(this, 0xFFFFFFFF.toInt())
        Prefs.setDotInactiveColor(this, if (calm) 0xCCFFFFFF.toInt() else 0x55FFFFFF)
        Prefs.setDotScale(this, if (calm) 1.6f else 1.2f)
        val indicator = when (preset) {
            ThemeEditorSections.PRESET_CALM -> IndicatorTheme(
                count = count, single = true, label = "A", labelColor = 0xFF000000.toInt(),
                pressAnimation = IndicatorTheme.PRESS_POP_BOUNCE, idleAnimation = IndicatorTheme.IDLE_BREATHE
            )
            ThemeEditorSections.PRESET_PICTURE -> IndicatorTheme(count = 1, visible = false)
            ThemeEditorSections.PRESET_HEARTS -> IndicatorTheme(
                count = count, idle = listOf(ThemeIcon(ThemeShapes.HEART)), pressed = listOf(ThemeIcon(ThemeShapes.HEART)),
                pressAnimation = IndicatorTheme.PRESS_HEARTBEAT, idleAnimation = IndicatorTheme.IDLE_WAVE
            )
            ThemeEditorSections.PRESET_PIXEL -> IndicatorTheme(
                count = count, idle = listOf(ThemeIcon(ThemeShapes.SQUARE)), pressed = listOf(ThemeIcon(ThemeShapes.SQUARE)),
                pressAnimation = IndicatorTheme.PRESS_DROP
            )
            else -> IndicatorTheme(count = count)
        }
        val ripple = if (calm) {
            RippleTheme(ambient = true, enabled = true, origin = RippleTheme.ORIGIN_INDICATOR, color = 0x66FFFFFF, durationMs = 900, size = 0.25f)
        } else {
            theme.ripple.copy(ambient = false)
        }
        update(rebuild = true) { it.copy(indicator = indicator, ripple = ripple) }
        if (preset == ThemeEditorSections.PRESET_PICTURE && !Prefs.isBackgroundEnabled(this)) toast(R.string.te_picture_hint)
    }

    private fun onEffectsAction(action: ThemeEditorSections.EffectsAction) {
        when (action) {
            is ThemeEditorSections.EffectsAction.Change -> update(action.rebuild, action.change)
            is ThemeEditorSections.EffectsAction.PickSound -> {
                pendingSoundSlot = action.slot
                openDocument(PICK_SOUND, "audio/*")
            }
            ThemeEditorSections.EffectsAction.Test -> testPress()
            ThemeEditorSections.EffectsAction.PlayExit -> preview.previewExit()
        }
    }

    private fun onElementAction(action: ThemeEditorSections.ElementAction) {
        when (action) {
            is ThemeEditorSections.ElementAction.Change -> updateElement(action.id, action.rebuild, action.change)
            is ThemeEditorSections.ElementAction.PickFont -> {
                pendingFontElement = action.id
                openDocument(PICK_FONT, "*/*")
            }
            is ThemeEditorSections.ElementAction.PickImage -> pickImageElement(action.id, action.add)
            is ThemeEditorSections.ElementAction.PickApp -> pickApp(action.id)
            ThemeEditorSections.ElementAction.MediaAccess -> requestMediaAccess()
            ThemeEditorSections.ElementAction.BluetoothAccess -> requestBluetoothAccess()
            is ThemeEditorSections.ElementAction.Layer -> update(rebuild = true) { t ->
                val list = t.elements.toMutableList()
                val from = list.indexOfFirst { it.id == action.id }
                val to = (from + action.step).coerceIn(0, list.size - 1)
                if (from >= 0 && from != to) list.add(to, list.removeAt(from))
                t.copy(elements = list)
            }
            is ThemeEditorSections.ElementAction.Duplicate -> theme.elements.firstOrNull { it.id == action.id }?.let { source ->
                val copy = source.copy(id = System.nanoTime(), x = (source.x + 0.03f).coerceAtMost(1f), y = (source.y + 0.03f).coerceAtMost(1f))
                target = Target.Element(copy.id)
                update(rebuild = true) { it.copy(elements = it.elements + copy) }
            }
            is ThemeEditorSections.ElementAction.Delete -> {
                val remaining = theme.elements.filterNot { it.id == action.id }
                target = screenElements().lastOrNull { it.id != action.id }?.let { Target.Element(it.id) } ?: Target.Indicator
                update(rebuild = true) { it.copy(elements = remaining) }
            }
        }
    }

    private fun pickImageElement(id: Long?, add: Boolean) {
        pendingImageElement = id ?: NEW_ELEMENT
        pendingImageAdd = add
        openDocument(PICK_ELEMENT_IMAGE, "image/*", multiple = id == null || add)
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setMessage(R.string.te_reset_confirm)
            .setPositiveButton(R.string.te_reset) { _, _ -> resetTheme() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun resetTheme() {
        target = Target.Indicator
        previewPresses = 1
        update(rebuild = true) { LockTheme() }
    }

    private fun openDocument(request: Int, vararg mimes: String, multiple: Boolean = false) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            if (multiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            type = if (mimes.size == 1) mimes[0] else "*/*"
            if (mimes.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, mimes)
        }
        try {
            startActivityForResult(intent, request)
        } catch (_: Exception) {
            toast(R.string.te_picker_missing)
        }
    }

    private fun createDocument() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
            putExtra(Intent.EXTRA_TITLE, "PocketLock-theme.zip")
        }
        try {
            startActivityForResult(intent, EXPORT_THEME)
        } catch (_: Exception) {
            toast(R.string.te_picker_missing)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        val uris = data.clipData?.let { clip -> (0 until clip.itemCount).map { clip.getItemAt(it).uri } }
            ?: listOfNotNull(data.data)
        val uri = uris.firstOrNull() ?: return
        when (requestCode) {
            PICK_ICON -> pendingIconState?.let { state -> importIcons(uris, state) }
            PICK_ELEMENT_IMAGE -> pendingImageElement?.let { id -> importElementImages(uris.take(ThemeElement.MAX_IMAGES), id) }
            PICK_FONT -> pendingFontElement?.let { id -> importFont(uri, id) }
            PICK_SOUND -> pendingSoundSlot?.let { slot -> importSound(uri, slot) }
            PICK_BACKGROUND -> {
                toast(R.string.appearance_processing)
                BackgroundMedia.import(this, uri) { ok ->
                    if (!ok) toast(R.string.appearance_import_failed)
                    refreshPreview()
                    if (tab == Tab.SCREEN) buildPanel()
                }
            }
            EXPORT_THEME -> background({ ThemeArchive.export(this, uri) }) { ok ->
                toast(if (ok) R.string.te_exported else R.string.te_export_failed)
            }
            PICK_THEME -> background({ ThemeArchive.import(this, uri) }) { ok ->
                if (ok) {
                    theme = LockTheme.load(this)
                    target = Target.Indicator
                    tab = Tab.UNLOCK
                    refreshPreview()
                    buildTabs()
                    buildPanel(resetScroll = true)
                }
                toast(if (ok) R.string.te_imported else R.string.te_import_failed)
            }
        }
    }

    private fun importIcons(uris: List<Uri>, state: String) = background({ uris.take(IndicatorTheme.MAX_COUNT).mapNotNull { saveImage(it, ICON_MAX_PX) } }) { names ->
        if (names.isEmpty()) {
            toast(R.string.appearance_import_failed)
            return@background
        }
        updateIndicator { ind ->
            val icons = names.map { ThemeIcon(ThemeIcon.FILE_PREFIX + it, tint = false) }
            ind.withState(state, if (sequenceMode) (ind.state(state) + icons).takeLast(IndicatorTheme.MAX_COUNT) else icons)
        }
    }

    private fun importElementImages(uris: List<Uri>, id: Long) = background({ uris.mapNotNull { saveImage(it, ELEMENT_IMAGE_MAX_PX) } }) { names ->
        if (names.isEmpty()) {
            toast(R.string.appearance_import_failed)
            return@background
        }
        when {
            id == NEW_ELEMENT -> addElement(ThemeElement.TYPE_IMAGE, names).also {
                if (names.size > 1) updateElement((target as Target.Element).id, rebuild = true) { it.copy(cycle = true) }
            }
            pendingImageAdd -> updateElement(id, rebuild = true) { it.copy(images = (it.images + names).take(ThemeElement.MAX_IMAGES)) }
            else -> updateElement(id, rebuild = true) { it.copy(images = names) }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == BLUETOOTH_REQUEST) refreshPreview()
    }

    private fun saveImage(uri: Uri, maxPx: Int): String? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) sample *= 2
        val bitmap = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        bitmap?.let {
            val name = "image_${System.nanoTime()}.png"
            LockTheme.assetFile(this, name).outputStream().use { out -> it.compress(Bitmap.CompressFormat.PNG, 100, out) }
            it.recycle()
            name
        }
    } catch (_: Exception) {
        null
    }

    private fun importFont(uri: Uri, id: Long) = background({ copyAsset(uri, "font", FONT_MAX_BYTES) }) { name ->
        val valid = name != null && try {
            android.graphics.Typeface.createFromFile(LockTheme.assetFile(this, name)) != null
        } catch (_: Exception) {
            false
        }
        if (!valid) {
            name?.let { LockTheme.assetFile(this, it).delete() }
            toast(R.string.te_font_failed)
            return@background
        }
        updateElement(id, rebuild = true) { it.copy(font = ThemeIcon.FILE_PREFIX + name) }
    }

    private fun importSound(uri: Uri, slot: String) = background({ copyAsset(uri, "sound", SOUND_MAX_BYTES) }) { name ->
        if (name == null) {
            toast(R.string.te_sound_failed)
            return@background
        }
        val value = ThemeIcon.FILE_PREFIX + name
        update(rebuild = true) { t ->
            t.copy(sounds = when (slot) {
                ThemeEditorSections.SLOT_UNLOCK -> t.sounds.copy(unlock = value)
                ThemeEditorSections.SLOT_WRONG -> t.sounds.copy(wrong = value)
                else -> t.sounds.copy(press = value)
            })
        }
    }

    private fun copyAsset(uri: Uri, prefix: String, limit: Long): String? = try {
        val name = "${prefix}_${System.currentTimeMillis()}"
        val target = LockTheme.assetFile(this, name)
        var total = 0L
        contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { out ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > limit) throw IllegalStateException("too large")
                    out.write(buffer, 0, read)
                }
            }
        }
        name.takeIf { total > 0 }
    } catch (_: Exception) {
        null
    }

    private fun <T> background(work: () -> T, done: (T) -> Unit) {
        Thread {
            val result = work()
            runOnUiThread { if (!isDestroyed) done(result) }
        }.start()
    }

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    private inner class GuideOverlay : View(this@ThemeEditorActivity) {
        private val density = resources.displayMetrics.density
        private val selection = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2 * density
            color = 0xFF7C4DFF.toInt()
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        private val gridPaint = Paint().apply {
            strokeWidth = density
            color = 0x33FFFFFF
        }
        private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.5f * density
            color = 0xFFFF4FD8.toInt()
        }

        override fun onDraw(canvas: Canvas) {
            val left = preview.translationX
            val top = preview.translationY
            val w = screenW * previewScale
            val h = screenH * previewScale
            val grid = if (tab == Tab.UNLOCK || tab == Tab.ITEMS) gridDivisions else 0
            if (grid > 0) {
                for (k in 1 until grid) {
                    canvas.drawLine(left + w * k / grid, top, left + w * k / grid, top + h, gridPaint)
                    canvas.drawLine(left, top + h * k / grid, left + w, top + h * k / grid, gridPaint)
                }
            }
            guideX?.let { canvas.drawLine(left + w * it, top, left + w * it, top + h, guidePaint) }
            guideY?.let { canvas.drawLine(left, top + h * it, left + w, top + h * it, guidePaint) }
            val shown = (tab == Tab.UNLOCK && target == Target.Indicator) ||
                (tab == Tab.ITEMS && (target as? Target.Element)?.let { t -> screenElements().any { it.id == t.id } } == true)
            if (!shown) return
            val rect = targetRect(target) ?: return
            val pad = 6 * density
            canvas.drawRoundRect(
                RectF(
                    rect.left * previewScale + left - pad,
                    rect.top * previewScale + top - pad,
                    rect.right * previewScale + left + pad,
                    rect.bottom * previewScale + top + pad
                ),
                pad, pad, selection
            )
        }
    }

    companion object {
        private const val PICK_ICON = 11
        private const val PICK_FONT = 12
        private const val PICK_SOUND = 13
        private const val PICK_THEME = 14
        private const val EXPORT_THEME = 15
        private const val PICK_ELEMENT_IMAGE = 16
        private const val PICK_BACKGROUND = 17
        private const val NEW_ELEMENT = -1L
        private const val MOVE_STEP = 0.01f
        private const val MIN_STEP = 0.0005f
        private const val GUIDE_MS = 700L
        private const val TRANSITION_HOLD_MS = 900L
        private const val BLUETOOTH_REQUEST = 21
        private const val RESIZE_STEP = 1.08f
        private const val EDGE = 0.04f
        private const val SNAP_DP = 10f
        private const val ICON_MAX_PX = 512
        private const val ELEMENT_IMAGE_MAX_PX = 1024
        private const val FONT_MAX_BYTES = 10L * 1024 * 1024
        private const val SOUND_MAX_BYTES = 5L * 1024 * 1024
        private const val EDITOR_PREFS = "theme_editor"
        private const val KEY_SNAP = "snap"
        private const val KEY_GRID = "grid"
        private const val SECTION_PREFIX = "section."
        private const val THUMB_W = 224
        private const val THUMB_H = 126
    }
}

private fun IndicatorTheme.state(state: String): List<ThemeIcon> = when (state) {
    ThemeEditorSections.STATE_PRESSED -> pressed
    ThemeEditorSections.STATE_DONE -> done
    else -> idle
}

private fun IndicatorTheme.withState(state: String, icons: List<ThemeIcon>): IndicatorTheme = when (state) {
    ThemeEditorSections.STATE_PRESSED -> copy(pressed = icons)
    ThemeEditorSections.STATE_DONE -> copy(done = icons)
    else -> copy(idle = icons)
}
