package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import kotlin.math.roundToInt

class ThemePanel(private val context: Context, private val root: LinearLayout) {

    private val density = context.resources.displayMetrics.density
    private val inflater = LayoutInflater.from(context)
    private var card: LinearLayout? = null
    var usedColors: () -> List<Int> = { emptyList() }
    var usedImages: () -> List<String> = { emptyList() }
    var isSectionOpen: (String, Boolean) -> Boolean = { _, open -> open }
    var onSectionToggle: (String) -> Unit = {}

    fun clear() {
        root.removeAllViews()
        card = null
    }

    fun focusPath(): List<Int>? {
        var view = root.findFocus() ?: return null
        val path = mutableListOf<Int>()
        while (view !== root) {
            val parent = view.parent as? ViewGroup ?: return null
            path.add(0, parent.indexOfChild(view))
            view = parent
        }
        return path
    }

    fun restoreFocus(path: List<Int>?) {
        var view: View = root
        for (index in path ?: return) {
            view = (view as? ViewGroup)?.getChildAt(index) ?: break
        }
        if (view !== root) view.requestFocus()
    }

    fun firstFocusable(): View? = firstFocusable(root)

    private fun firstFocusable(view: View): View? {
        if (view.visibility != View.VISIBLE) return null
        if (view.isFocusable && view !== root) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) firstFocusable(view.getChildAt(i))?.let { return it }
        return null
    }

    private fun body(): LinearLayout = card ?: LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = context.getDrawable(R.drawable.bg_card)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        clipChildren = false
        clipToPadding = false
        root.addView(this, matchWrap().apply { topMargin = dp(4) })
        card = this
    }

    private fun add(view: View, params: ViewGroup.LayoutParams = matchWrap()) = body().addView(view, params)

    private fun shortLabel(label: String) = label.substringBefore(" ·")

    private fun matchWrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun subLabel(text: String) = TextView(context).apply {
        this.text = text
        setTextAppearance(R.style.TextAppearance_Pocket_Secondary)
        setTextColor(context.getColor(R.color.text_primary))
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(16), dp(12), dp(16), dp(4))
    }

    fun header(text: String) {
        if (card != null) {
            add(subLabel(text))
            return
        }
        root.addView(TextView(context).apply {
            setTag(R.id.te_group_start, true)
            this.text = text
            setTextAppearance(R.style.TextAppearance_Pocket_Section)
            setPadding(dp(16), dp(16), dp(16), dp(4))
        })
    }

    fun section(key: String, title: String, defaultOpen: Boolean = false, summary: String? = null): Boolean {
        val open = isSectionOpen(key, defaultOpen)
        val row = topRow(title, summary, R.drawable.ic_chevron_right)
        row.findViewById<View>(R.id.section_chevron).rotation = if (open) 90f else 0f
        row.setTag(R.id.te_hint, context.getString(if (open) R.string.hint_collapse else R.string.hint_expand))
        row.setOnClickListener { onSectionToggle(key) }
        return open
    }

    fun choiceRow(title: String, labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
        val current = selected.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
        val row = topRow(title, labels.getOrNull(current)?.let(::shortLabel), R.drawable.ic_spinner_arrow)
        row.findViewById<TextView>(R.id.section_title).setTextAppearance(R.style.TextAppearance_Pocket_Row)
        row.findViewById<TextView>(R.id.section_summary).apply {
            setTextColor(context.getColor(R.color.text_primary))
            maxWidth = Int.MAX_VALUE
        }
        row.setTag(R.id.te_hint, context.getString(R.string.hint_choose))
        row.setOnClickListener { OptionPicker.show(row, labels, current) { if (it != current) onSelect(it) } }
    }

    fun actionRow(title: String, hint: String, onClick: () -> Unit) {
        val row = topRow(title, null, R.drawable.ic_chevron_right)
        row.findViewById<TextView>(R.id.section_title).setTextAppearance(R.style.TextAppearance_Pocket_Row)
        row.setTag(R.id.te_hint, hint)
        row.setOnClickListener { onClick() }
    }

    private fun topRow(title: String, summary: String?, icon: Int): View {
        card = null
        val row = inflater.inflate(R.layout.te_section, root, false)
        row.setTag(R.id.te_group_start, true)
        row.findViewById<TextView>(R.id.section_title).text = title
        row.findViewById<TextView>(R.id.section_summary).apply {
            text = summary
            visibility = if (summary.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        row.findViewById<ImageView>(R.id.section_chevron).setImageResource(icon)
        root.addView(row)
        return row
    }

    fun card(title: String, description: String, accent: Int, thumbnail: android.graphics.Bitmap?, onClick: () -> Unit) {
        val row = inflater.inflate(R.layout.te_template_row, body(), false)
        row.findViewById<ImageView>(R.id.template_thumb).apply {
            if (thumbnail == null) visibility = View.GONE else setImageBitmap(thumbnail)
            clipToOutline = true
        }
        row.findViewById<TextView>(R.id.template_title).apply {
            text = title
            setTextColor(accent or 0xFF000000.toInt())
        }
        row.findViewById<TextView>(R.id.template_description).text = description
        row.setOnClickListener { onClick() }
        add(row)
    }

    fun note(text: String) {
        add(TextView(context).apply {
            this.text = text
            setTextAppearance(R.style.TextAppearance_Pocket_Secondary)
            setPadding(dp(16), dp(6), dp(16), dp(6))
        })
    }

    fun slider(label: String, min: Float, max: Float, value: Float, format: (Float) -> String, onChange: (Float) -> Unit) {
        val row = inflater.inflate(R.layout.item_slider_row, body(), false)
        row.findViewById<TextView>(R.id.slider_title).text = label
        val shown = row.findViewById<TextView>(R.id.slider_value)
        val bar = row.findViewById<SeekBar>(R.id.slider_bar)
        fun valueAt(progress: Int) = min + (max - min) * progress / STEPS
        bar.max = STEPS
        bar.progress = (((value - min) / (max - min)) * STEPS).roundToInt().coerceIn(0, STEPS)
        shown.text = format(value)
        fun apply(progress: Int) {
            val v = valueAt(progress)
            shown.text = format(v)
            onChange(v)
        }
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) apply(progress)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })
        row.setTag(R.id.te_slider, true)
        row.setOnKeyListener { _, keyCode, event ->
            val direction = when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_DOWN) {
                val step = KEY_STEP * (1 + event.repeatCount / 4).coerceAtMost(5)
                val progress = (bar.progress + direction * step).coerceIn(0, STEPS)
                if (progress != bar.progress) {
                    bar.progress = progress
                    apply(progress)
                }
            }
            true
        }
        add(row)
    }

    fun checkbox(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val row = inflater.inflate(R.layout.te_row_switch, body(), false)
        row.findViewById<TextView>(R.id.row_title).text = label
        val toggle = row.findViewById<Switch>(R.id.row_switch)
        toggle.isChecked = checked
        row.setOnClickListener {
            toggle.toggle()
            onChange(toggle.isChecked)
        }
        add(row)
    }

    fun spinner(label: String, labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
        val row = inflater.inflate(R.layout.te_row_value, body(), false)
        val title = row.findViewById<TextView>(R.id.row_title)
        val value = row.findViewById<TextView>(R.id.row_value)
        title.text = label
        val current = selected.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
        value.text = labels.getOrNull(current)?.let(::shortLabel)
        value.contentDescription = context.getString(R.string.hint_choose)
        row.setOnClickListener {
            OptionPicker.show(row, labels, current) { if (it != current) onSelect(it) }
        }
        add(row)
    }

    fun textField(label: String, value: String, hint: String, onChange: (String) -> Unit) {
        add(subLabel(label))
        add(field(value, hint, onChange).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            isSingleLine = true
        })
    }

    fun multilineField(label: String, value: String, hint: String, onChange: (String) -> Unit) {
        add(subLabel(label))
        add(field(value, hint, onChange).apply {
            typeface = Typeface.MONOSPACE
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = false
            minLines = 3
            maxLines = 10
            gravity = Gravity.TOP or Gravity.START
        })
    }

    private fun field(value: String, hint: String, onChange: (String) -> Unit): EditText =
        (inflater.inflate(R.layout.te_text_field, body(), false) as EditText).apply {
            setText(value)
            this.hint = hint
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) = onChange(s?.toString().orEmpty())
            })
        }

    private fun flow() = FlowLayout(context).apply {
        setPadding(dp(4), dp(4), dp(4), dp(4))
        clipChildren = false
        clipToPadding = false
    }

    private fun tileParams(size: Int) = ViewGroup.MarginLayoutParams(dp(size), dp(size)).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }

    private fun wrapParams() = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        .apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }

    fun buttons(vararg entries: Pair<String, () -> Unit>) {
        val row = flow()
        for ((label, action) in entries) {
            row.addView((inflater.inflate(R.layout.te_button, row, false) as Button).apply {
                text = label
                setOnClickListener { action() }
            }, wrapParams())
        }
        add(row)
    }

    fun swatches(current: Int, onPick: (Int) -> Unit) {
        val row = flow()
        val palette = ColorPalette.COLORS.map { it and 0xFFFFFF }.toSet()
        val custom = (usedColors() + current).map { (it and 0xFFFFFF) or 0xFF000000.toInt() }
            .distinct()
            .filter { (it and 0xFFFFFF) !in palette }
        for (color in ColorPalette.COLORS + custom) {
            val selected = (color and 0xFFFFFF) == (current and 0xFFFFFF)
            row.addView(View(context).apply {
                isFocusable = true
                foreground = context.getDrawable(R.drawable.swatch_ring)
                background = swatch(color, if (selected) Color.WHITE else 0x33FFFFFF, if (selected) 3 else 1)
                setOnClickListener { onPick((color and 0xFFFFFF) or (current and 0xFF000000.toInt())) }
            }, tileParams(SWATCH_DP))
        }
        row.addView(TextView(context).apply {
            isFocusable = true
            text = "+"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 18f
            contentDescription = context.getString(R.string.te_custom_color)
            foreground = context.getDrawable(R.drawable.swatch_ring)
            background = swatch(0, 0x33FFFFFF, 1).apply {
                colors = intArrayOf(0xFFFF5252.toInt(), 0xFFFFEB3B.toInt(), 0xFF4CAF50.toInt(), 0xFF2196F3.toInt(), 0xFFE040FB.toInt())
                gradientType = GradientDrawable.SWEEP_GRADIENT
            }
            setOnClickListener { pickColor(current, onPick) }
        }, tileParams(SWATCH_DP))
        add(row)
        slider(context.getString(R.string.appearance_alpha), 0f, 1f, Color.alpha(current) / 255f, { "${(it * 100).roundToInt()}%" }) {
            onPick((current and 0xFFFFFF) or ((it * 255).roundToInt().coerceIn(0, 255) shl 24))
        }
    }

    private fun swatch(fill: Int, stroke: Int, strokeDp: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        setStroke(dp(strokeDp), stroke)
    }

    fun pickColor(current: Int, onPick: (Int) -> Unit) = ThemeColorDialog.show(context, current, onPick)

    fun chips(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
        val row = flow()
        labels.forEachIndexed { index, label ->
            row.addView((inflater.inflate(R.layout.te_choice_chip, row, false) as Button).apply {
                text = label
                isActivated = index == selected
                setTag(R.id.te_hint, context.getString(R.string.hint_pick))
                setOnClickListener { onPick(index) }
            }, wrapParams())
        }
        add(row)
    }

    fun anchorPad(onPick: (Int, Int) -> Unit) {
        val pad = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            clipChildren = false
        }
        for (row in 0..2) {
            val line = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
            }
            for (column in 0..2) {
                line.addView((inflater.inflate(R.layout.te_button, line, false) as Button).apply {
                    text = ANCHOR_GLYPHS[row * 3 + column]
                    textSize = 18f
                    setOnClickListener { onPick(column, row) }
                }, LinearLayout.LayoutParams(dp(64), dp(44)).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
            }
            pad.addView(line)
        }
        add(pad)
    }

    fun shapePicker(selected: List<ThemeIcon>, onPick: (String) -> Unit) {
        val row = flow()
        for (shape in ThemeShapes.ALL) {
            row.addView(ShapeButton(context, shape, selected.any { it.source == shape }).apply {
                setOnClickListener { onPick(shape) }
            }, tileParams(TILE_DP))
        }
        for (name in usedImages().distinct()) {
            row.addView(thumbnail(name, selected.any { it.imageFile == name }) { onPick(ThemeIcon.FILE_PREFIX + name) }, tileParams(TILE_DP))
        }
        add(row)
    }

    fun imageStrip(names: List<String>, onTap: ((Int) -> Unit)?) {
        val row = flow()
        names.forEachIndexed { index, name ->
            row.addView(thumbnail(name, false, onTap?.let { { it(index) } }), tileParams(56))
        }
        add(row)
    }

    private fun thumbnail(name: String, selected: Boolean, onClick: (() -> Unit)?) = ImageView(context).apply {
        isFocusable = onClick != null
        scaleType = ImageView.ScaleType.CENTER_CROP
        setPadding(dp(5), dp(5), dp(5), dp(5))
        cropToPadding = true
        contentDescription = context.getString(R.string.te_image)
        setImageBitmap(ThemeImages.decode(LockTheme.assetFile(context, name), dp(56)))
        background = tileBackground(context, selected)
        onClick?.let { action -> setOnClickListener { action() } }
    }

    private fun dp(value: Int) = (value * density).roundToInt()

    companion object {
        private const val STEPS = 1000
        private const val KEY_STEP = 20
        private const val SWATCH_DP = 40
        private const val TILE_DP = 48
        private val ANCHOR_GLYPHS = listOf("↖", "↑", "↗", "←", "•", "→", "↙", "↓", "↘")
    }
}
