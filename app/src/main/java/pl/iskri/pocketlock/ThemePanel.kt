package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import kotlin.math.roundToInt

class ThemePanel(private val context: Context, private val root: LinearLayout) {

    private val density = context.resources.displayMetrics.density
    var usedColors: () -> List<Int> = { emptyList() }
    var usedImages: () -> List<String> = { emptyList() }
    var isSectionOpen: (String, Boolean) -> Boolean = { _, open -> open }
    var onSectionToggle: (String) -> Unit = {}

    fun clear() = root.removeAllViews()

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

    fun header(text: String) {
        root.addView(TextView(context).apply {
            this.text = text
            setTextColor(0xFFE2E2EA.toInt())
            textSize = 16f
            paint.isFakeBoldText = true
            setPadding(0, dp(14), 0, dp(4))
        })
    }

    fun section(key: String, title: String, defaultOpen: Boolean = false, summary: String? = null): Boolean {
        val open = isSectionOpen(key, defaultOpen)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), sectionBackground(0xFF3A3150.toInt(), 0xFF9D7BFF.toInt()))
                addState(intArrayOf(), sectionBackground(if (open) 0xFF2C2840.toInt() else 0xFF22222C.toInt(), 0x22FFFFFF))
            }
            setOnClickListener { onSectionToggle(key) }
        }
        row.addView(TextView(context).apply {
            text = if (open) "▾" else "▸"
            setTextColor(0xFF9D7BFF.toInt())
            textSize = 16f
            setPadding(0, 0, dp(10), 0)
        })
        row.addView(TextView(context).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 17f
            paint.isFakeBoldText = true
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (!summary.isNullOrBlank()) {
            row.addView(TextView(context).apply {
                text = summary
                setTextColor(0xFF9A9AA8.toInt())
                textSize = 13f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                maxWidth = dp(180)
                setPadding(dp(8), 0, 0, 0)
            })
        }
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })
        return open
    }

    fun card(title: String, description: String, accent: Int, thumbnail: android.graphics.Bitmap?, onClick: () -> Unit) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), sectionBackground(0xFF3A3150.toInt(), 0xFF9D7BFF.toInt()))
                addState(intArrayOf(), sectionBackground(0xFF22222C.toInt(), accent))
            }
            setOnClickListener { onClick() }
        }
        if (thumbnail != null) {
            row.addView(ImageView(context).apply {
                setImageBitmap(thumbnail)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: android.graphics.Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dp(8).toFloat())
                    }
                }
            }, LinearLayout.LayoutParams(dp(112), dp(63)).apply { marginEnd = dp(14) })
        }
        val card = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        row.addView(card, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(TextView(context).apply {
            text = title
            setTextColor(accent or 0xFF000000.toInt())
            textSize = 17f
            paint.isFakeBoldText = true
        })
        card.addView(TextView(context).apply {
            text = description
            setTextColor(0xFFB8B8C4.toInt())
            textSize = 13f
            setPadding(0, dp(2), 0, 0)
        })
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })
    }

    private fun sectionBackground(fill: Int, stroke: Int) = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        setColor(fill)
        setStroke(dp(1), stroke)
    }

    fun note(text: String) {
        root.addView(TextView(context).apply {
            this.text = text
            setTextColor(0xFF9A9AA8.toInt())
            textSize = 13f
            setPadding(0, dp(2), 0, dp(4))
        })
    }

    fun slider(label: String, min: Float, max: Float, value: Float, format: (Float) -> String, onChange: (Float) -> Unit) {
        val title = TextView(context).apply {
            setTextColor(0xFFCCCCCC.toInt())
            textSize = 14f
            setPadding(0, dp(10), 0, 0)
            text = "$label: ${format(value)}"
        }
        val bar = SeekBar(context).apply {
            this.max = STEPS
            progress = (((value - min) / (max - min)) * STEPS).roundToInt().coerceIn(0, STEPS)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val v = min + (max - min) * progress / STEPS
                    title.text = "$label: ${format(v)}"
                    onChange(v)
                }

                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }
        root.addView(title)
        root.addView(bar)
    }

    fun checkbox(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        root.addView(CheckBox(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 15f
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onChange(value) }
        })
    }

    fun spinner(label: String, labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
        root.addView(TextView(context).apply {
            text = label
            setTextColor(0xFFCCCCCC.toInt())
            textSize = 14f
            setPadding(0, dp(10), 0, dp(4))
        })
        root.addView(Spinner(context).apply {
            setBackgroundResource(R.drawable.bg_spinner)
            setPopupBackgroundResource(R.drawable.bg_spinner_popup)
            adapter = ArrayAdapter(context, R.layout.spinner_item, labels).apply {
                setDropDownViewResource(R.layout.spinner_dropdown_item)
            }
            setSelection(selected.coerceIn(0, (labels.size - 1).coerceAtLeast(0)), false)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                var first = true
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (first) {
                        first = false
                        if (position == selected) return
                    }
                    onSelect(position)
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun textField(label: String, value: String, hint: String, onChange: (String) -> Unit) {
        root.addView(TextView(context).apply {
            text = label
            setTextColor(0xFFCCCCCC.toInt())
            textSize = 14f
            setPadding(0, dp(10), 0, 0)
        })
        root.addView(EditText(context).apply {
            setText(value)
            this.hint = hint
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF6A6A78.toInt())
            inputType = InputType.TYPE_CLASS_TEXT
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) = onChange(s?.toString().orEmpty())
            })
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun buttons(vararg entries: Pair<String, () -> Unit>) {
        val row = FlowLayout(context)
        for ((label, action) in entries) {
            row.addView(Button(context).apply {
                text = label
                isAllCaps = false
                setOnClickListener { action() }
            })
        }
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun swatches(current: Int, onPick: (Int) -> Unit) {
        val row = FlowLayout(context)
        val palette = ColorPalette.COLORS.map { it and 0xFFFFFF }.toSet()
        val custom = (usedColors() + current).map { (it and 0xFFFFFF) or 0xFF000000.toInt() }
            .distinct()
            .filter { (it and 0xFFFFFF) !in palette }
        for (color in ColorPalette.COLORS + custom) {
            val selected = (color and 0xFFFFFF) == (current and 0xFFFFFF)
            row.addView(View(context).apply {
                isFocusable = true
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke(if (selected) dp(3) else dp(1), if (selected) Color.WHITE else 0x33FFFFFF)
                }
                setOnClickListener { onPick((color and 0xFFFFFF) or (current and 0xFF000000.toInt())) }
            }, ViewGroup.MarginLayoutParams(dp(34), dp(34)).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        row.addView(TextView(context).apply {
            isFocusable = true
            text = "+"
            gravity = android.view.Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 18f
            contentDescription = context.getString(R.string.te_custom_color)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(0xFFFF5252.toInt(), 0xFFFFEB3B.toInt(), 0xFF4CAF50.toInt(), 0xFF2196F3.toInt(), 0xFFE040FB.toInt())
                gradientType = GradientDrawable.SWEEP_GRADIENT
                setStroke(dp(1), 0x33FFFFFF)
            }
            setOnClickListener { pickColor(current, onPick) }
        }, ViewGroup.MarginLayoutParams(dp(34), dp(34)).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        slider(context.getString(R.string.appearance_alpha), 0f, 1f, Color.alpha(current) / 255f, { "${(it * 100).roundToInt()}%" }) {
            onPick((current and 0xFFFFFF) or ((it * 255).roundToInt().coerceIn(0, 255) shl 24))
        }
    }

    fun pickColor(current: Int, onPick: (Int) -> Unit) {
        val hsv = FloatArray(3).also { Color.colorToHSV(current, it) }
        var alpha = Color.alpha(current)
        val swatch = View(context)
        val hex = EditText(context).apply {
            setTextColor(Color.WHITE)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), 0)
        }
        fun color() = Color.HSVToColor(alpha, hsv)
        var syncing = false
        fun refresh(fromHex: Boolean = false) {
            swatch.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(color())
                setStroke(dp(1), 0x55FFFFFF)
            }
            if (!fromHex) {
                syncing = true
                hex.setText("#%08X".format(color()))
                syncing = false
            }
        }
        val bars = mutableListOf<Pair<SeekBar, () -> Int>>()
        fun bar(label: Int, max: Int, value: () -> Int, set: (Int) -> Unit) {
            layout.addView(TextView(context).apply {
                setText(label)
                setTextColor(0xFFCCCCCC.toInt())
                setPadding(0, dp(8), 0, 0)
            })
            layout.addView(SeekBar(context).apply {
                this.max = max
                progress = value()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (!fromUser) return
                        set(progress)
                        refresh()
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) {}
                    override fun onStopTrackingTouch(bar: SeekBar?) {}
                })
            }.also { bars += it to value })
        }
        layout.addView(swatch, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)))
        bar(R.string.te_hue, 360, { hsv[0].roundToInt() }) { hsv[0] = it.toFloat() }
        bar(R.string.te_saturation, 100, { (hsv[1] * 100).roundToInt() }) { hsv[1] = it / 100f }
        bar(R.string.te_brightness, 100, { (hsv[2] * 100).roundToInt() }) { hsv[2] = it / 100f }
        bar(R.string.te_transparency, 255, { 255 - alpha }) { alpha = 255 - it }
        layout.addView(hex)
        hex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (syncing) return
                val parsed = try {
                    Color.parseColor(s.toString().trim().let { if (it.startsWith("#")) it else "#$it" })
                } catch (_: Exception) {
                    return
                }
                Color.colorToHSV(parsed, hsv)
                alpha = Color.alpha(parsed)
                bars.forEach { (bar, value) -> bar.progress = value() }
                refresh(fromHex = true)
            }
        })
        refresh()
        android.app.AlertDialog.Builder(context)
            .setTitle(R.string.te_custom_color)
            .setView(android.widget.ScrollView(context).apply { addView(layout) })
            .setPositiveButton(android.R.string.ok) { _, _ -> onPick(color()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    fun multilineField(label: String, value: String, hint: String, onChange: (String) -> Unit) {
        root.addView(TextView(context).apply {
            text = label
            setTextColor(0xFFCCCCCC.toInt())
            textSize = 14f
            setPadding(0, dp(10), 0, 0)
        })
        root.addView(EditText(context).apply {
            setText(value)
            this.hint = hint
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF6A6A78.toInt())
            typeface = android.graphics.Typeface.MONOSPACE
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = false
            minLines = 3
            maxLines = 10
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) = onChange(s?.toString().orEmpty())
            })
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun chips(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
        val row = FlowLayout(context)
        labels.forEachIndexed { index, label ->
            row.addView(chip(label, index == selected).apply { setOnClickListener { onPick(index) } })
        }
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun chip(label: String, selected: Boolean): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(if (selected) 0xFF5B3BCC.toInt() else 0xFF2A2A36.toInt())
            setStroke(dp(1), if (selected) 0xFF9D7BFF.toInt() else 0x33FFFFFF)
        }
        minHeight = dp(40)
        minimumHeight = dp(40)
        setPadding(dp(14), 0, dp(14), 0)
        layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
    }

    fun anchorPad(onPick: (Int, Int) -> Unit) {
        val pad = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        for (row in 0..2) {
            val line = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (column in 0..2) {
                line.addView(Button(context).apply {
                    text = ANCHOR_GLYPHS[row * 3 + column]
                    textSize = 18f
                    setOnClickListener { onPick(column, row) }
                }, LinearLayout.LayoutParams(dp(64), dp(52)))
            }
            pad.addView(line)
        }
        root.addView(pad)
    }

    fun shapePicker(selected: List<ThemeIcon>, onPick: (String) -> Unit) {
        val row = FlowLayout(context)
        for (shape in ThemeShapes.ALL) {
            row.addView(ShapeButton(context, shape, selected.any { it.source == shape }).apply {
                setOnClickListener { onPick(shape) }
            }, ViewGroup.MarginLayoutParams(dp(44), dp(44)).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        for (name in usedImages().distinct()) {
            row.addView(thumbnail(name, selected.any { it.imageFile == name }) { onPick(ThemeIcon.FILE_PREFIX + name) },
                ViewGroup.MarginLayoutParams(dp(44), dp(44)).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun imageStrip(names: List<String>, onTap: ((Int) -> Unit)?) {
        val row = FlowLayout(context)
        names.forEachIndexed { index, name ->
            row.addView(thumbnail(name, false, onTap?.let { { it(index) } }),
                ViewGroup.MarginLayoutParams(dp(56), dp(56)).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun thumbnail(name: String, selected: Boolean, onClick: (() -> Unit)?) = android.widget.ImageView(context).apply {
        isFocusable = onClick != null
        scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
        setPadding(dp(5), dp(5), dp(5), dp(5))
        cropToPadding = true
        contentDescription = context.getString(R.string.te_image)
        setImageBitmap(ThemeImages.decode(LockTheme.assetFile(context, name), dp(56)))
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(if (selected) 0xFF3A3150.toInt() else 0xFF22222C.toInt())
            setStroke(if (selected) dp(2) else dp(1), if (selected) 0xFF7C4DFF.toInt() else 0x33FFFFFF)
        }
        onClick?.let { action -> setOnClickListener { action() } }
    }

    private fun dp(value: Int) = (value * density).roundToInt()

    private class FlowLayout(context: Context) : ViewGroup(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val maxWidth = MeasureSpec.getSize(widthMeasureSpec)
            var x = 0
            var y = 0
            var lineHeight = 0
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0)
                val lp = child.layoutParams as MarginLayoutParams
                val w = child.measuredWidth + lp.leftMargin + lp.rightMargin
                val h = child.measuredHeight + lp.topMargin + lp.bottomMargin
                if (x > 0 && x + w > maxWidth) {
                    x = 0
                    y += lineHeight
                    lineHeight = 0
                }
                x += w
                lineHeight = maxOf(lineHeight, h)
            }
            setMeasuredDimension(maxWidth, y + lineHeight)
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            var x = 0
            var y = 0
            var lineHeight = 0
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                val lp = child.layoutParams as MarginLayoutParams
                val w = child.measuredWidth + lp.leftMargin + lp.rightMargin
                val h = child.measuredHeight + lp.topMargin + lp.bottomMargin
                if (x > 0 && x + w > r - l) {
                    x = 0
                    y += lineHeight
                    lineHeight = 0
                }
                child.layout(x + lp.leftMargin, y + lp.topMargin, x + lp.leftMargin + child.measuredWidth, y + lp.topMargin + child.measuredHeight)
                x += w
                lineHeight = maxOf(lineHeight, h)
            }
        }

        override fun generateDefaultLayoutParams() = MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        override fun generateLayoutParams(p: LayoutParams) = MarginLayoutParams(p)
        override fun checkLayoutParams(p: LayoutParams) = p is MarginLayoutParams
    }

    private class ShapeButton(context: Context, private val shape: String, private val selected: Boolean) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            isFocusable = true
            contentDescription = shape
            background = GradientDrawable().apply {
                cornerRadius = 8 * resources.displayMetrics.density
                setColor(if (selected) 0xFF3A3150.toInt() else 0xFF22222C.toInt())
                setStroke((if (selected) 2 else 1) * resources.displayMetrics.density.toInt(), if (selected) 0xFF7C4DFF.toInt() else 0x33FFFFFF)
            }
        }

        override fun onDraw(canvas: Canvas) {
            val r = minOf(width, height) * 0.3f
            canvas.save()
            canvas.translate(width / 2f, height / 2f)
            paint.color = Color.WHITE
            paint.style = if (ThemeShapes.isStroked(shape)) Paint.Style.STROKE else Paint.Style.FILL
            paint.strokeWidth = r * 0.28f
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawPath(ThemeShapes.path(shape, r), paint)
            canvas.restore()
        }
    }

    companion object {
        private const val STEPS = 1000
        private val ANCHOR_GLYPHS = listOf("↖", "↑", "↗", "←", "•", "→", "↙", "↓", "↘")
    }
}
