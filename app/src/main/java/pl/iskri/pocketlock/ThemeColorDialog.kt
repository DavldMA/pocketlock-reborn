package pl.iskri.pocketlock

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.roundToInt

object ThemeColorDialog {

    fun show(context: Context, current: Int, onPick: (Int) -> Unit) {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).roundToInt()
        val hsv = FloatArray(3).also { Color.colorToHSV(current, it) }
        var alpha = Color.alpha(current)
        val swatch = View(context)
        val hex = (LayoutInflater.from(context).inflate(R.layout.te_text_field, null) as EditText).apply {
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
                setStroke(dp(1), context.getColor(R.color.outline))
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
                setTextAppearance(R.style.TextAppearance_Pocket_Secondary)
                setPadding(0, dp(8), 0, 0)
            })
            layout.addView(SeekBar(context).apply {
                this.max = max
                progress = value()
                progressTintList = ColorStateList.valueOf(context.getColor(R.color.accent))
                thumbTintList = context.getColorStateList(R.color.slider_thumb)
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
        layout.addView(hex, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(12)
        })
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
        AlertDialog.Builder(context)
            .setTitle(R.string.te_custom_color)
            .setView(ScrollView(context).apply { addView(layout) })
            .setPositiveButton(android.R.string.ok) { _, _ -> onPick(color()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
