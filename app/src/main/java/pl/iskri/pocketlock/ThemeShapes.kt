package pl.iskri.pocketlock

import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object ThemeShapes {

    const val CIRCLE = "circle"
    const val RING = "ring"
    const val SQUARE = "square"
    const val ROUNDED = "rounded"
    const val DIAMOND = "diamond"
    const val TRIANGLE = "triangle"
    const val STAR = "star"
    const val HEART = "heart"
    const val PLUS = "plus"
    const val CROSS = "cross"
    const val HEXAGON = "hexagon"
    const val BOLT = "bolt"
    const val CHECK = "check"
    const val LOCK = "lock"

    val ALL = listOf(CIRCLE, RING, SQUARE, ROUNDED, DIAMOND, TRIANGLE, STAR, HEART, PLUS, CROSS, HEXAGON, BOLT, CHECK, LOCK)

    fun isStroked(shape: String) = shape == RING || shape == CHECK

    fun path(shape: String, radius: Float): Path {
        val r = radius
        val path = Path()
        when (shape) {
            RING -> path.addCircle(0f, 0f, r * 0.78f, Path.Direction.CW)
            SQUARE -> path.addRect(-r * 0.85f, -r * 0.85f, r * 0.85f, r * 0.85f, Path.Direction.CW)
            ROUNDED -> path.addRoundRect(RectF(-r * 0.9f, -r * 0.9f, r * 0.9f, r * 0.9f), r * 0.35f, r * 0.35f, Path.Direction.CW)
            DIAMOND -> polygon(path, r, 4, -PI / 2)
            TRIANGLE -> {
                polygon(path, r * 1.05f, 3, -PI / 2)
                path.offset(0f, r * 0.15f)
            }
            HEXAGON -> polygon(path, r, 6, 0.0)
            STAR -> star(path, r, r * 0.45f, 5)
            HEART -> heart(path, r)
            PLUS -> plus(path, r, 0.32f)
            CROSS -> {
                plus(path, r, 0.3f)
                path.transform(android.graphics.Matrix().apply { setRotate(45f) })
            }
            BOLT -> {
                path.moveTo(r * 0.15f, -r)
                path.lineTo(-r * 0.6f, r * 0.12f)
                path.lineTo(-r * 0.05f, r * 0.12f)
                path.lineTo(-r * 0.2f, r)
                path.lineTo(r * 0.6f, -r * 0.18f)
                path.lineTo(r * 0.05f, -r * 0.18f)
                path.close()
            }
            CHECK -> {
                path.moveTo(-r * 0.7f, 0f)
                path.lineTo(-r * 0.2f, r * 0.5f)
                path.lineTo(r * 0.75f, -r * 0.55f)
            }
            LOCK -> {
                path.addRoundRect(RectF(-r * 0.75f, -r * 0.1f, r * 0.75f, r * 0.9f), r * 0.15f, r * 0.15f, Path.Direction.CW)
                val shackle = Path().apply {
                    addRoundRect(RectF(-r * 0.5f, -r * 0.95f, r * 0.5f, r * 0.2f), r * 0.5f, r * 0.5f, Path.Direction.CW)
                    op(Path().apply {
                        addRoundRect(RectF(-r * 0.28f, -r * 0.72f, r * 0.28f, r * 0.2f), r * 0.28f, r * 0.28f, Path.Direction.CW)
                    }, Path.Op.DIFFERENCE)
                }
                path.op(shackle, Path.Op.UNION)
            }
            else -> path.addCircle(0f, 0f, r, Path.Direction.CW)
        }
        return path
    }

    private fun polygon(path: Path, r: Float, sides: Int, start: Double) {
        for (i in 0 until sides) {
            val a = start + 2 * PI * i / sides
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun star(path: Path, outer: Float, inner: Float, points: Int) {
        for (i in 0 until points * 2) {
            val a = -PI / 2 + PI * i / points
            val r = if (i % 2 == 0) outer else inner
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun heart(path: Path, r: Float) {
        path.moveTo(0f, r * 0.9f)
        path.cubicTo(-r * 1.3f, r * 0.05f, -r * 0.75f, -r * 1.05f, 0f, -r * 0.45f)
        path.cubicTo(r * 0.75f, -r * 1.05f, r * 1.3f, r * 0.05f, 0f, r * 0.9f)
        path.close()
    }

    private fun plus(path: Path, r: Float, thickness: Float) {
        val t = r * thickness
        path.addRect(-r, -t, r, t, Path.Direction.CW)
        path.addRect(-t, -r, t, r, Path.Direction.CW)
        path.fillType = Path.FillType.WINDING
    }
}
