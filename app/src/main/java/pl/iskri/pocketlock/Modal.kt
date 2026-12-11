package pl.iskri.pocketlock

import android.app.Dialog
import android.content.Context
import android.graphics.Rect
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.min

object Modal {

    private const val MARGIN_DP = 24
    private const val CONFIRM_WIDTH_DP = 440

    fun open(
        anchor: View,
        title: CharSequence,
        body: View,
        hints: List<List<HintPart>>,
        widthDp: Int,
        initialFocus: View?,
        fitToPane: Boolean = true,
        actionLabel: ((View) -> String?)? = null
    ): Dialog {
        val context = anchor.context
        val dialog = Dialog(context, R.style.Pocket_Modal)
        val card = LayoutInflater.from(context).inflate(R.layout.modal_card, null)
        card.findViewById<TextView>(R.id.modal_title).text = title
        card.findViewById<FrameLayout>(R.id.modal_body).addView(body)
        val area = paneOf(anchor)?.takeIf { fitToPane }?.let { pane ->
            val pos = IntArray(2).also { pane.getLocationOnScreen(it) }
            Rect(pos[0], pos[1], pos[0] + pane.width, pos[1] + pane.height)
        }
        val bar = HintBarView(context, hints).apply { setBackgroundColor(context.getColor(R.color.bg)) }
        val frame = ModalFrame(context, card, bar, area, widthDp)
        frame.setOnClickListener { dialog.cancel() }
        actionLabel?.let { label -> bar.followFocus(frame, context.getString(R.string.hint_select), label) }
        frame.isFocusable = false
        card.isClickable = true
        card.isFocusable = false
        dialog.setContentView(frame)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.show()
        initialFocus?.let { target -> target.post { target.requestFocusFromTouch() } }
        return dialog
    }

    fun confirm(
        anchor: View,
        title: CharSequence,
        message: CharSequence,
        confirmLabel: CharSequence,
        onConfirm: () -> Unit
    ): Dialog {
        val context = anchor.context
        val body = LayoutInflater.from(context).inflate(R.layout.modal_confirm, null)
        val cancel = body.findViewById<Button>(R.id.modal_cancel)
        val confirm = body.findViewById<Button>(R.id.modal_confirm)
        confirm.text = confirmLabel
        body.findViewById<TextView>(R.id.modal_message).text = message
        ButtonLook.WARNING.applyTo(confirm)
        val dialog = open(
            anchor = anchor,
            title = title,
            body = body,
            hints = listOf(
                HintBarView.hint(ControllerButton.A, context.getString(R.string.hint_select)),
                HintBarView.hint(ControllerButton.B, context.getString(R.string.hint_cancel))
            ),
            widthDp = CONFIRM_WIDTH_DP,
            initialFocus = cancel,
            fitToPane = false,
            actionLabel = { (it as? Button)?.text?.toString() }
        )
        cancel.setOnClickListener { dialog.cancel() }
        confirm.setOnClickListener {
            dialog.dismiss()
            onConfirm()
        }
        return dialog
    }

    private fun paneOf(view: View): View? {
        var parent = view.parent
        while (parent is View) {
            if (parent is ScrollView) return parent
            parent = parent.parent
        }
        return null
    }

    private class ModalFrame(
        context: Context,
        private val card: View,
        private val bar: HintBarView,
        private val screenArea: Rect?,
        private val widthDp: Int
    ) : ViewGroup(context) {

        private val density = resources.displayMetrics.density
        private val margin = (MARGIN_DP * density).toInt()
        private val region = Rect()

        init {
            setBackgroundColor(context.getColor(R.color.scrim))
            addView(card)
            addView(bar)
        }

        private fun resolveRegion(w: Int, barTop: Int) {
            region.set(0, 0, w, barTop)
            screenArea?.let { area ->
                val self = IntArray(2).also { getLocationOnScreen(it) }
                region.set(area.left - self[0], 0, area.right - self[0], barTop)
                region.intersect(0, 0, w, barTop)
            }
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val w = MeasureSpec.getSize(widthMeasureSpec)
            val h = MeasureSpec.getSize(heightMeasureSpec)
            bar.measure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.AT_MOST)
            )
            resolveRegion(w, h - bar.measuredHeight)
            val cardWidth = min(region.width() - 2 * margin, (widthDp * density).toInt())
            card.measure(
                MeasureSpec.makeMeasureSpec(cardWidth.coerceAtLeast(0), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((region.height() - 2 * margin).coerceAtLeast(0), MeasureSpec.AT_MOST)
            )
            setMeasuredDimension(w, h)
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val h = b - t
            bar.layout(0, h - bar.measuredHeight, r - l, h)
            resolveRegion(r - l, h - bar.measuredHeight)
            val x = region.centerX() - card.measuredWidth / 2
            val y = (region.centerY() - card.measuredHeight / 2).coerceAtLeast(margin)
            card.layout(x, y, x + card.measuredWidth, y + card.measuredHeight)
        }
    }
}
