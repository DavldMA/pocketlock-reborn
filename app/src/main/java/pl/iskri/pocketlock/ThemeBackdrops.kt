package pl.iskri.pocketlock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

object ThemeBackdrops {

    fun interface Painter {
        fun paint(canvas: Canvas, w: Float, h: Float)
    }

    fun render(painter: Painter, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        painter.paint(Canvas(bitmap), width.toFloat(), height.toFloat())
        return bitmap
    }

    val AURORA = Painter { c, w, h ->
        vertical(c, w, h, 0xFF0E0B1F.toInt(), 0xFF1B1540.toInt())
        glow(c, w * 0.18f, h * 0.2f, h * 0.9f, 0x669D7BFF)
        glow(c, w * 0.85f, h * 0.35f, h * 0.8f, 0x554E7BFF)
        glow(c, w * 0.55f, h * 1.05f, h * 0.7f, 0x44FF4F9A)
    }

    val DUSK = Painter { c, w, h ->
        vertical(c, w, h, 0xFF08121F.toInt(), 0xFF1D3B5A.toInt())
        glow(c, w * 0.5f, h * 0.15f, h * 0.6f, 0x338FD3FF)
        val colors = intArrayOf(0x3354A7D8, 0x443A7FB0, 0x66204E75)
        colors.forEachIndexed { i, color ->
            wave(c, w, h, h * (0.62f + i * 0.1f), h * (0.04f - i * 0.008f), 1.2f + i * 0.5f, i * 1.7f, color)
        }
    }

    val DOT_GRID = Painter { c, w, h ->
        c.drawColor(0xFF080808.toInt())
        val step = h / 38f
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF }
        var y = step / 2
        while (y < h) {
            var x = step / 2
            while (x < w) {
                c.drawCircle(x, y, step * 0.09f, dot)
                x += step
            }
            y += step
        }
        glow(c, w * 0.95f, h * 1.0f, h * 0.7f, 0x44D71921)
    }

    val PIXEL_HILLS = Painter { c, w, h ->
        c.drawColor(0xFF0B160B.toInt())
        val p = h / 54f
        val fill = Paint()
        val layers = listOf(
            Triple(0.72f, 0xFF162B12.toInt(), 0f),
            Triple(0.82f, 0xFF1D3A17.toInt(), 2.1f),
            Triple(0.92f, 0xFF25491B.toInt(), 4.3f)
        )
        for ((base, color, phase) in layers) {
            fill.color = color
            var x = 0f
            while (x < w) {
                val t = x / w
                val bump = sin(t * 2.3f * PI.toFloat() + phase) * 0.06f + sin(t * 5.1f * PI.toFloat() + phase * 2) * 0.025f
                val top = ((base - bump) * h / p).toInt() * p
                c.drawRect(x, top, x + p, h, fill)
                x += p
            }
        }
        val star = Paint().apply { color = 0x669BBC0F }
        val random = Random(7)
        repeat(40) {
            val x = (random.nextFloat() * w / p).toInt() * p
            val y = (random.nextFloat() * h * 0.6f / p).toInt() * p
            c.drawRect(x, y, x + p * 0.5f, y + p * 0.5f, star)
        }
        val line = Paint().apply { color = 0x26000000 }
        var y = 0f
        while (y < h) {
            c.drawRect(0f, y, w, y + p * 0.25f, line)
            y += p * 0.5f
        }
    }

    val SYNTHWAVE = Painter { c, w, h ->
        val horizon = h * 0.62f
        c.drawRect(0f, 0f, w, horizon, Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, horizon, intArrayOf(0xFF0B0020.toInt(), 0xFF2E0545.toInt(), 0xFF7A1150.toInt()), null, Shader.TileMode.CLAMP)
        })
        val random = Random(3)
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99FFFFFF.toInt() }
        repeat(70) { c.drawCircle(random.nextFloat() * w, random.nextFloat() * horizon * 0.7f, h * 0.0015f + random.nextFloat() * h * 0.002f, star) }

        val radius = h * 0.19f
        val cx = w * 0.5f
        val cy = horizon - radius * 0.35f
        c.save()
        var stripe = cy + radius * 0.1f
        var gap = radius * 0.03f
        while (stripe < cy + radius) {
            c.clipOutRect(cx - radius, stripe, cx + radius, stripe + gap)
            stripe += gap * 3f
            gap *= 1.35f
        }
        c.clipRect(0f, 0f, w, horizon)
        c.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, cy - radius, 0f, cy + radius, 0xFFFFD34D.toInt(), 0xFFFF2E88.toInt(), Shader.TileMode.CLAMP)
        })
        c.restore()
        glow(c, cx, cy, radius * 2.2f, 0x33FF2E88)

        c.drawRect(0f, horizon, w, h, Paint().apply { color = 0xFF0A0014.toInt() })
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xAAFF2BD6.toInt()
            strokeWidth = h / 540f
        }
        for (i in 0..10) {
            val y = horizon + (h - horizon) * (i / 10f).pow(2)
            c.drawLine(0f, y, w, y, grid)
        }
        for (k in -14..14) c.drawLine(cx + k * w * 0.02f, horizon, cx + k * w * 0.16f, h, grid)
        c.drawRect(0f, horizon - h * 0.004f, w, horizon + h * 0.004f, Paint().apply { color = 0xFFFF6EC7.toInt() })
    }

    val GLASS = Painter { c, w, h ->
        vertical(c, w, h, 0xFF0B0F14.toInt(), 0xFF111A22.toInt())
        glow(c, w * 0.1f, h * 0.0f, h * 0.9f, 0x334CD99A)
        glow(c, w * 0.95f, h * 1.0f, h * 0.8f, 0x268FD3FF)
        val band = Paint(Paint.ANTI_ALIAS_FLAG)
        val widths = floatArrayOf(0.08f, 0.16f, 0.05f, 0.12f)
        var start = w * 0.15f
        widths.forEachIndexed { i, width ->
            band.color = if (i % 2 == 0) 0x0E4CD99A else 0x0C8FD3FF
            val path = Path().apply {
                moveTo(start, 0f)
                lineTo(start + w * width, 0f)
                lineTo(start + w * width - h * 0.6f, h)
                lineTo(start - h * 0.6f, h)
                close()
            }
            c.drawPath(path, band)
            start += w * (width + 0.14f)
        }
    }

    val BLOBS = Painter { c, w, h ->
        c.drawColor(0xFF140A18.toInt())
        glow(c, w * 0.2f, h * 0.75f, h * 0.75f, 0x88FF4F9A.toInt())
        glow(c, w * 0.78f, h * 0.25f, h * 0.7f, 0x77FF8A3D)
        glow(c, w * 0.6f, h * 0.95f, h * 0.6f, 0x667B4DFF)
        glow(c, w * 0.45f, h * 0.4f, h * 0.5f, 0x22FFFFFF)
        c.drawColor(0x40000000)
    }

    val BOKEH = Painter { c, w, h ->
        vertical(c, w, h, 0xFF1A0614.toInt(), 0xFF380C26.toInt())
        val random = Random(11)
        repeat(26) {
            val r = h * (0.02f + random.nextFloat() * 0.08f)
            val alpha = 0x0C + random.nextInt(0x20)
            val tint = if (random.nextBoolean()) 0xFF80AB else 0xFFC4D8
            glow(c, random.nextFloat() * w, random.nextFloat() * h, r, (alpha shl 24) or tint, solid = true)
        }
    }

    private fun vertical(c: Canvas, w: Float, h: Float, top: Int, bottom: Int) {
        c.drawRect(0f, 0f, w, h, Paint().apply { shader = LinearGradient(0f, 0f, 0f, h, top, bottom, Shader.TileMode.CLAMP) })
    }

    private fun glow(c: Canvas, x: Float, y: Float, radius: Float, color: Int, solid: Boolean = false) {
        val clear = color and 0x00FFFFFF
        val shader = if (solid) {
            RadialGradient(x, y, radius, intArrayOf(color, color, clear), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
        } else {
            RadialGradient(x, y, radius, color, clear, Shader.TileMode.CLAMP)
        }
        c.drawCircle(x, y, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
    }

    private fun wave(c: Canvas, w: Float, h: Float, base: Float, amplitude: Float, cycles: Float, phase: Float, color: Int) {
        val path = Path().apply {
            moveTo(0f, h)
            val steps = 64
            for (i in 0..steps) {
                val x = w * i / steps
                lineTo(x, base + amplitude * sin(i / steps.toFloat() * cycles * 2 * PI.toFloat() + phase))
            }
            lineTo(w, h)
            close()
        }
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }
}
