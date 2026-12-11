package pl.iskri.pocketlock

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout

class SectionColumns @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    var twoColumns = false
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    private val gap = (24 * resources.displayMetrics.density).toInt()
    private val tops = ArrayList<Int>()
    private val lefts = ArrayList<Int>()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (!twoColumns) return super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val columnWidth = (width - paddingLeft - paddingRight - gap) / 2
        val heights = IntArray(childCount)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            val lp = child.layoutParams as LayoutParams
            child.measure(
                MeasureSpec.makeMeasureSpec(columnWidth - lp.leftMargin - lp.rightMargin, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )
            heights[i] = child.measuredHeight + lp.topMargin + lp.bottomMargin
        }
        val groups = groups()
        val groupHeights = groups.map { range -> range.sumOf { heights[it] } }
        val split = splitIndex(groupHeights)
        tops.clear()
        lefts.clear()
        repeat(childCount) {
            tops.add(0)
            lefts.add(0)
        }
        val columnHeights = intArrayOf(paddingTop, paddingTop)
        groups.forEachIndexed { g, range ->
            val column = if (g < split) 0 else 1
            for (i in range) {
                val lp = getChildAt(i).layoutParams as LayoutParams
                tops[i] = columnHeights[column] + lp.topMargin
                lefts[i] = paddingLeft + column * (columnWidth + gap) + lp.leftMargin
                columnHeights[column] += heights[i]
            }
        }
        setMeasuredDimension(width, maxOf(columnHeights[0], columnHeights[1]) + paddingBottom)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        if (!twoColumns || tops.size != childCount) return super.onLayout(changed, l, t, r, b)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            child.layout(lefts[i], tops[i], lefts[i] + child.measuredWidth, tops[i] + child.measuredHeight)
        }
    }

    private fun groups(): List<IntRange> {
        val starts = (0 until childCount).filter { it == 0 || getChildAt(it).getTag(R.id.te_group_start) == true }
        return starts.mapIndexed { n, start -> start until (starts.getOrNull(n + 1) ?: childCount) }
    }

    private fun splitIndex(heights: List<Int>): Int {
        val total = heights.sum()
        var running = 0
        var best = heights.size
        var bestDiff = Int.MAX_VALUE
        for (k in 0..heights.size) {
            val diff = kotlin.math.abs(total - 2 * running)
            if (diff < bestDiff) {
                bestDiff = diff
                best = k
            }
            if (k < heights.size) running += heights[k]
        }
        return best.coerceAtLeast(1)
    }
}
