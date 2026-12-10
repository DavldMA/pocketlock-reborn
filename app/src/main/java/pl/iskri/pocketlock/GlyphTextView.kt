package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import java.text.Normalizer

class GlyphTextView(context: Context) : View(context) {

    var text: String = ""
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            invalidate()
        }

    private var style = ThemeFonts.GLYPH_PIXEL
    private var heightPx = 40f
    private var color = 0xFFFFFFFF.toInt()
    private var bold = false
    private val lit = Paint(Paint.ANTI_ALIAS_FLAG)
    private val unlit = Paint(Paint.ANTI_ALIAS_FLAG)
    private val segment = Path()

    fun configure(style: String, heightPx: Float, color: Int, bold: Boolean, shadow: Boolean) {
        this.style = style
        this.heightPx = heightPx.coerceAtLeast(4f)
        this.color = color
        this.bold = bold
        lit.color = color
        unlit.color = (color and 0x00FFFFFF) or (((color ushr 24) * UNLIT_ALPHA).toInt() shl 24)
        if (shadow) lit.setShadowLayer(heightPx * 0.06f, 0f, heightPx * 0.02f, SHADOW) else lit.clearShadowLayer()
        requestLayout()
        invalidate()
    }

    private val isSegment get() = style == ThemeFonts.GLYPH_SEGMENT
    private val cell get() = heightPx / ROWS
    private val lineHeight get() = heightPx * 1.25f

    private fun advance(c: Char): Float = when {
        isSegment && (c == ':' || c == '.') -> heightPx * 0.25f
        isSegment -> heightPx * 0.62f
        else -> cell * (COLUMNS + 1)
    }

    private fun lineWidth(line: String) = line.fold(0f) { width, c -> width + advance(c) }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val lines = text.split('\n')
        val width = lines.maxOf { lineWidth(it) }
        setMeasuredDimension((width + heightPx * 0.1f).toInt().coerceAtLeast(1), (lineHeight * lines.size).toInt().coerceAtLeast(1))
    }

    override fun onDraw(canvas: Canvas) {
        val lines = text.split('\n')
        lines.forEachIndexed { row, line ->
            var x = (width - lineWidth(line)) / 2f
            val top = row * lineHeight + (lineHeight - heightPx) / 2f
            for (c in line) {
                if (isSegment) drawSegment(canvas, c, x, top) else drawDots(canvas, c, x, top)
                x += advance(c)
            }
        }
    }

    private fun drawDots(canvas: Canvas, c: Char, left: Float, top: Float) {
        val rows = GlyphFont.rows(c)
        val size = cell
        val dot = size * (if (bold) 0.5f else 0.4f)
        for (r in 0 until ROWS) {
            val bits = rows[r]
            for (col in 0 until COLUMNS) {
                val on = bits shr (COLUMNS - 1 - col) and 1 == 1
                val cx = left + col * size + size / 2f
                val cy = top + r * size + size / 2f
                when (style) {
                    ThemeFonts.GLYPH_DOTS -> if (on) canvas.drawCircle(cx, cy, dot, lit)
                    ThemeFonts.GLYPH_LED -> canvas.drawCircle(cx, cy, dot, if (on) lit else unlit)
                    else -> if (on) {
                        val inset = if (bold) 0f else size * 0.04f
                        canvas.drawRect(cx - size / 2f + inset, cy - size / 2f + inset, cx + size / 2f - inset, cy + size / 2f - inset, lit)
                    }
                }
            }
        }
    }

    private fun drawSegment(canvas: Canvas, c: Char, left: Float, top: Float) {
        val h = heightPx
        val w = h * 0.5f
        val t = h * (if (bold) 0.13f else 0.1f)
        if (c == ':' || c == '.') {
            val cx = left + h * 0.1f
            if (c == ':') canvas.drawCircle(cx, top + h * 0.3f, t * 0.6f, lit)
            canvas.drawCircle(cx, top + h * (if (c == ':') 0.7f else 0.95f), t * 0.6f, lit)
            return
        }
        val mask = GlyphFont.segments(c)
        if (mask == null) {
            drawDots(canvas, c, left, top)
            return
        }
        val half = h / 2f
        for (i in 0 until 7) {
            val on = mask shr i and 1 == 1
            segmentPath(i, left, top, w, half, t)
            canvas.drawPath(segment, if (on) lit else unlit)
        }
    }

    private fun segmentPath(index: Int, left: Float, top: Float, w: Float, half: Float, t: Float) {
        segment.reset()
        val g = t * 0.15f
        when (index) {
            0 -> horizontal(left, top, w, t, g)
            3 -> horizontal(left, top + 2 * half - t, w, t, g)
            6 -> horizontal(left, top + half - t / 2f, w, t, g)
            1 -> vertical(left + w - t, top, half, t, g)
            2 -> vertical(left + w - t, top + half, half, t, g)
            4 -> vertical(left, top + half, half, t, g)
            5 -> vertical(left, top, half, t, g)
        }
    }

    private fun horizontal(x: Float, y: Float, w: Float, t: Float, g: Float) {
        val m = y + t / 2f
        segment.moveTo(x + g, m)
        segment.lineTo(x + t / 2f + g, y)
        segment.lineTo(x + w - t / 2f - g, y)
        segment.lineTo(x + w - g, m)
        segment.lineTo(x + w - t / 2f - g, y + t)
        segment.lineTo(x + t / 2f + g, y + t)
        segment.close()
    }

    private fun vertical(x: Float, y: Float, h: Float, t: Float, g: Float) {
        val m = x + t / 2f
        segment.moveTo(m, y + g)
        segment.lineTo(x + t, y + t / 2f + g)
        segment.lineTo(x + t, y + h - t / 2f - g)
        segment.lineTo(m, y + h - g)
        segment.lineTo(x, y + h - t / 2f - g)
        segment.lineTo(x, y + t / 2f + g)
        segment.close()
    }

    companion object {
        const val ROWS = 7
        const val COLUMNS = 5
        private const val UNLIT_ALPHA = 0.13f
        private const val SHADOW = 0x99000000.toInt()
    }
}

object GlyphFont {

    private val glyphs: Map<Char, IntArray> by lazy {
        DATA.lineSequence().filter { it.length == 16 }.associate { line ->
            line[0] to IntArray(GlyphTextView.ROWS) { line.substring(2 + it * 2, 4 + it * 2).toInt(16) }
        }
    }

    fun rows(c: Char): IntArray {
        glyphs[c]?.let { return it }
        val plain = Normalizer.normalize(c.toString(), Normalizer.Form.NFD).firstOrNull()
        return plain?.let { glyphs[it] } ?: glyphs[c.uppercaseChar()] ?: glyphs.getValue('?')
    }

    fun segments(c: Char): Int? = SEGMENTS[c] ?: SEGMENTS[c.lowercaseChar()]?.takeIf { c.isLetter() }

    private val SEGMENTS = mapOf(
        '0' to 0x3F, '1' to 0x06, '2' to 0x5B, '3' to 0x4F, '4' to 0x66, '5' to 0x6D, '6' to 0x7D, '7' to 0x07,
        '8' to 0x7F, '9' to 0x6F, ' ' to 0x00, '-' to 0x40, '_' to 0x08, 'a' to 0x77, 'b' to 0x7C, 'c' to 0x39,
        'd' to 0x5E, 'e' to 0x79, 'f' to 0x71, 'g' to 0x3D, 'h' to 0x76, 'i' to 0x06, 'j' to 0x1E, 'l' to 0x38,
        'n' to 0x54, 'o' to 0x5C, 'p' to 0x73, 'q' to 0x67, 'r' to 0x50, 's' to 0x6D, 't' to 0x78, 'u' to 0x3E,
        'y' to 0x6E, '°' to 0x63
    )

    private val DATA = """
        |  00000000000000
        |! 04040404040004
        |" 0A0A0A00000000
        |# 0A0A1F0A1F0A0A
        |${'$'} 040F140E051E04
        |% 18190204081303
        |& 0C12140815120D
        |' 04040800000000
        |( 02040808080402
        |) 08040202020408
        |* 0004150E150400
        |+ 0004041F040400
        |, 000000000C0408
        |- 0000001F000000
        |. 00000000000C0C
        |/ 00010204081000
        |0 0E11131519110E
        |1 040C040404040E
        |2 0E11010204081F
        |3 1F02040201110E
        |4 02060A121F0202
        |5 1F101E0101110E
        |6 0608101E11110E
        |7 1F010204080808
        |8 0E11110E11110E
        |9 0E11110F01020C
        |: 000C0C000C0C00
        |; 000C0C000C0408
        |< 02040810080402
        |= 00001F001F0000
        |> 08040201020408
        |? 0E110102040004
        |@ 0E11010D15150E
        |A 0E1111111F1111
        |B 1E11111E11111E
        |C 0E11101010110E
        |D 1C12111111121C
        |E 1F10101E10101F
        |F 1F10101E101010
        |G 0E11101711110F
        |H 1111111F111111
        |I 0E04040404040E
        |J 0702020202120C
        |K 11121418141211
        |L 1010101010101F
        |M 111B1515111111
        |N 11111915131111
        |O 0E11111111110E
        |P 1E11111E101010
        |Q 0E11111115120D
        |R 1E11111E141211
        |S 0F10100E01011E
        |T 1F040404040404
        |U 1111111111110E
        |V 11111111110A04
        |W 1111111515150A
        |X 11110A040A1111
        |Y 1111110A040404
        |Z 1F01020408101F
        |[ 0E08080808080E
        |\ 00100804020100
        |] 0E02020202020E
        |^ 040A1100000000
        |_ 0000000000001F
        |` 08040200000000
        |a 00000E010F110F
        |b 1010161911111E
        |c 00000E1010110E
        |d 01010D1311110F
        |e 00000E111F100E
        |f 0609081C080808
        |g 000F11110F010E
        |h 10101619111111
        |i 04000C0404040E
        |j 0200060202120C
        |k 10101214181412
        |l 0C04040404040E
        |m 00001A15151111
        |n 00001619111111
        |o 00000E1111110E
        |p 00001E111E1010
        |q 00000D130F0101
        |r 00001619101010
        |s 00000E100E011E
        |t 08081C08080906
        |u 0000111111130D
        |v 00001111110A04
        |w 0000111115150A
        |x 0000110A040A11
        |y 000011110F010E
        |z 00001F0204081F
        |{ 02040408040402
        || 04040404040404
        |} 08040402040408
        |~ 00000815020000
        |° 0C12120C000000
        |♥ 000A1F1F0E0400
        |⚡ 0204081F020408
        |▶ 080C0E0F0E0C08
        |⏸ 1B1B1B1B1B1B1B
    """.trimMargin()
}
