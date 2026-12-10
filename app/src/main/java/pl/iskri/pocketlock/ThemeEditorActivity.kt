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
        UNLOCK(R.string.te_tab_unlock),
        EFFECTS(R.string.te_tab_effects),
        ITEMS(R.string.te_tab_items),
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
            KeyEvent.KEYCODE_BUTTON_L2 -> resizeTarget(1f / RESIZE_STEP)
            KeyEvent.KEYCODE_BUTTON_R2 -> resizeTarget(RESIZE_STEP)
            KeyEvent.KEYCODE_BUTTON_Y -> nextElement()
            KeyEvent.KEYCODE_BUTTON_X -> testPress()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    private fun switchTab(next: Tab) {
        if (next == tab) return
        tab = next
        when (next) {
            Tab.UNLOCK -> target = Target.Indicator
            Tab.ITEMS -> if (target !is Target.Element) theme.elements.lastOrNull()?.let { target = Target.Element(it.id) }
            else -> Unit
        }
        buildTabs()
        buildPanel(resetScroll = true)
    }

    private fun nextElement() {
        val elements = theme.elements
        if (elements.isEmpty()) {
            switchTab(Tab.ITEMS)
            return
        }
        val index = elements.indexOfFirst { (target as? Target.Element)?.id == it.id }
        select(Target.Element(elements[(index + 1).mod(elements.size)].id))
    }

    private fun select(next: Target) {
        val nextTab = if (next is Target.Element) Tab.ITEMS else Tab.UNLOCK
        if (next == target && nextTab == tab) return
        val tabChanged = nextTab != tab
        target = next
        tab = nextTab
        if (tabChanged) buildTabs()
        buildPanel(resetScroll = tabChanged)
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
                hitTest(lx, ly)?.let { select(it) }
                dragStart = lx to ly
                dragOrigin = centerOf(target)
            }
            MotionEvent.ACTION_MOVE -> {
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
        is Target.Element -> theme.elements.firstOrNull { it.id == t.id }?.let { it.x to it.y } ?: (0.5f to 0.5f)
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
            is Target.Element -> updateElement(t.id) { it.copy(x = x, y = y) }
        }
    }

    private fun clampAxis(value: Float, half: Float) = if (half >= 0.5f) 0.5f else value.coerceIn(half, 1f - half)

    private fun snapAxis(value: Float, half: Float, threshold: Float): Pair<Float, Float?> {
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
        val best = candidates.minByOrNull { abs(it.first - value) } ?: return value to null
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

    private fun onPreviewKey(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> nudge(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> nudge(1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> nudge(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> nudge(0, 1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                findViewById<LinearLayout>(R.id.editor_panel).requestFocus()
            else -> return false
        }
        return true
    }

    private fun nudge(dx: Int, dy: Int) {
        val (x, y) = centerOf(target)
        val (hw, hh) = halfExtent(target)
        val grid = gridDivisions
        fun step(value: Float, dir: Int): Float = when {
            dir == 0 -> value
            grid > 0 -> ((value * grid).roundToInt() + dir) / grid.toFloat()
            else -> value + dir * MOVE_STEP
        }
        setCenter(target, clampAxis(step(x, dx), hw), clampAxis(step(y, dy), hh))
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
                it.copy(size = (it.size * factor).coerceIn(ThemeElement.MIN_SIZE, if (it.isImage) ThemeElement.MAX_SIZE else 200f))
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
            Tab.UNLOCK -> ThemeEditorSections.indicator(this, panel, theme.indicator, sequenceMode, ::positionTools, ::onIndicatorAction)
            Tab.EFFECTS -> ThemeEditorSections.effects(this, panel, theme, ::onEffectsAction)
            Tab.ITEMS -> itemsTab()
            Tab.THEME -> themeTab()
        }
        panel.restoreFocus(focus)
        if (resetScroll) scroll.scrollTo(0, 0)
        frame.invalidate()
    }

    private fun positionTools() {
        val (x, y) = centerOf(target)
        panel.header(getString(R.string.te_position))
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
        panel.buttons(
            getString(R.string.te_add_text) to { addElement(ThemeElement.TYPE_TEXT) },
            getString(R.string.te_add_clock) to { addElement(ThemeElement.TYPE_CLOCK) },
            getString(R.string.te_add_date) to { addElement(ThemeElement.TYPE_DATE) },
            getString(R.string.te_add_battery) to { addElement(ThemeElement.TYPE_BATTERY) },
            getString(R.string.te_add_image) to { pickImageElement(null) }
        )
        val elements = theme.elements
        if (elements.isEmpty()) {
            panel.note(getString(R.string.te_no_items))
            return
        }
        panel.header(getString(R.string.te_items))
        val selected = elements.indexOfFirst { (target as? Target.Element)?.id == it.id }
        panel.chips(elements.map(::label), selected) { select(Target.Element(elements[it].id)) }
        elements.getOrNull(selected)?.let {
            ThemeEditorSections.element(this, panel, it, ::positionTools, ::onElementAction)
        }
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

    private fun label(element: ThemeElement): String {
        val type = ThemeEditorSections.typeLabel(this, element.type)
        return if (element.type == ThemeElement.TYPE_TEXT && element.text.isNotBlank()) "$type · ${element.text.take(14)}" else type
    }

    private fun addElement(type: String, image: String = "") {
        val element = ThemeElement(
            type = type,
            image = image,
            y = 0.2f + 0.08f * (theme.elements.size % 6),
            size = when (type) {
                ThemeElement.TYPE_CLOCK -> 72f
                ThemeElement.TYPE_IMAGE -> 120f
                else -> 28f
            }
        )
        target = Target.Element(element.id)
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
                val icon = ThemeIcon(action.shape)
                ind.withState(action.state, if (sequenceMode) (ind.state(action.state) + icon).takeLast(IndicatorTheme.MAX_COUNT) else listOf(icon))
            }
            is ThemeEditorSections.IndicatorAction.PickImage -> {
                pendingIconState = action.state
                openDocument(PICK_ICON, "image/*")
            }
            is ThemeEditorSections.IndicatorAction.Sequence -> {
                sequenceMode = action.enabled
                buildPanel()
            }
            is ThemeEditorSections.IndicatorAction.Appearance -> {
                refreshPreview()
                if (action.rebuild) buildPanel()
            }
        }
    }

    private fun onEffectsAction(action: ThemeEditorSections.EffectsAction) {
        when (action) {
            is ThemeEditorSections.EffectsAction.Change -> update(action.rebuild, action.change)
            is ThemeEditorSections.EffectsAction.PickSound -> {
                pendingSoundSlot = action.slot
                openDocument(PICK_SOUND, "audio/*")
            }
            ThemeEditorSections.EffectsAction.Test -> testPress()
        }
    }

    private fun onElementAction(action: ThemeEditorSections.ElementAction) {
        when (action) {
            is ThemeEditorSections.ElementAction.Change -> updateElement(action.id, action.rebuild, action.change)
            is ThemeEditorSections.ElementAction.PickFont -> {
                pendingFontElement = action.id
                openDocument(PICK_FONT, "*/*")
            }
            is ThemeEditorSections.ElementAction.PickImage -> pickImageElement(action.id)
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
                target = remaining.lastOrNull()?.let { Target.Element(it.id) } ?: Target.Indicator
                update(rebuild = true) { it.copy(elements = remaining) }
            }
        }
    }

    private fun pickImageElement(id: Long?) {
        pendingImageElement = id ?: NEW_ELEMENT
        openDocument(PICK_ELEMENT_IMAGE, "image/*")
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

    private fun openDocument(request: Int, vararg mimes: String) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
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
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        when (requestCode) {
            PICK_ICON -> pendingIconState?.let { state -> importIcon(uri, state) }
            PICK_ELEMENT_IMAGE -> pendingImageElement?.let { id -> importElementImage(uri, id) }
            PICK_FONT -> pendingFontElement?.let { id -> importFont(uri, id) }
            PICK_SOUND -> pendingSoundSlot?.let { slot -> importSound(uri, slot) }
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

    private fun importIcon(uri: Uri, state: String) = background({ saveImage(uri, ICON_MAX_PX) }) { name ->
        if (name == null) {
            toast(R.string.appearance_import_failed)
            return@background
        }
        updateIndicator { ind ->
            val icon = ThemeIcon(ThemeIcon.FILE_PREFIX + name, tint = false)
            ind.withState(state, if (sequenceMode) (ind.state(state) + icon).takeLast(IndicatorTheme.MAX_COUNT) else listOf(icon))
        }
    }

    private fun importElementImage(uri: Uri, id: Long) = background({ saveImage(uri, ELEMENT_IMAGE_MAX_PX) }) { name ->
        if (name == null) {
            toast(R.string.appearance_import_failed)
            return@background
        }
        if (id == NEW_ELEMENT) addElement(ThemeElement.TYPE_IMAGE, name)
        else updateElement(id, rebuild = true) { it.copy(image = name) }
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
            val name = "image_${System.currentTimeMillis()}.png"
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
            val grid = gridDivisions
            if (grid > 0) {
                for (k in 1 until grid) {
                    canvas.drawLine(left + w * k / grid, top, left + w * k / grid, top + h, gridPaint)
                    canvas.drawLine(left, top + h * k / grid, left + w, top + h * k / grid, gridPaint)
                }
            }
            guideX?.let { canvas.drawLine(left + w * it, top, left + w * it, top + h, guidePaint) }
            guideY?.let { canvas.drawLine(left, top + h * it, left + w, top + h * it, guidePaint) }
            val shown = (tab == Tab.UNLOCK && target == Target.Indicator) || (tab == Tab.ITEMS && target is Target.Element)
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
        private const val NEW_ELEMENT = -1L
        private const val MOVE_STEP = 0.01f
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
