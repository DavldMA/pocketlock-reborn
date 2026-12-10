package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class RippleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private class Wave(val x: Float, val y: Float, val start: Long, val calm: Boolean = false)
    private class Emitter(val x: Float, val y: Float, var next: Long)
    private class Particle(
        val x: Float, val y: Float, val vx: Float, val vy: Float,
        val spin: Float, val color: Int, val size: Float, val start: Long, val life: Long
    )

    private var theme = RippleTheme()
    private var particleTheme = ParticleTheme()
    private val waves = ArrayList<Wave>()
    private val emitters = ArrayList<Emitter>()
    private val particles = ArrayList<Particle>()
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val density = resources.displayMetrics.density
    private var ambient: Emitter? = null
    private var ambientRadius = 0f

    init {
        isClickable = false
        isFocusable = false
    }

    fun configure(theme: RippleTheme, particles: ParticleTheme) {
        this.theme = theme
        particleTheme = particles
        if (!theme.enabled) {
            waves.clear()
            emitters.clear()
        }
        if (particles.style == ParticleTheme.STYLE_NONE) this.particles.clear()
        if (!theme.ambient) ambient = null
        invalidate()
    }

    fun stopAmbient() {
        ambient = null
        waves.removeAll { it.calm }
        invalidate()
    }

    fun setAmbient(x: Float, y: Float, radius: Float) {
        if (!theme.ambient) return
        val current = ambient
        ambientRadius = radius
        if (current != null && current.x == x && current.y == y) return
        waves.removeAll { it.calm }
        ambient = Emitter(x, y, SystemClock.uptimeMillis())
        postInvalidateOnAnimation()
    }

    fun ripple(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        if (theme.enabled) {
            waves += Wave(x, y, now)
            if (theme.linger) {
                emitters.removeAll { it.x == x && it.y == y }
                emitters += Emitter(x, y, now + period())
                while (emitters.size > MAX_EMITTERS) emitters.removeAt(0)
            }
        }
        burst(x, y, now)
        postInvalidateOnAnimation()
    }

    fun clear() {
        waves.removeAll { !it.calm }
        emitters.clear()
        particles.clear()
        invalidate()
    }

    private fun burst(x: Float, y: Float, now: Long) {
        val style = particleTheme.style
        if (style == ParticleTheme.STYLE_NONE) return
        val speed = 260f * density * particleTheme.size
        repeat(particleTheme.count) {
            val angle = Random.nextDouble(0.0, 2 * PI)
            val power = Random.nextFloat() * 0.6f + 0.5f
            var vx = (cos(angle) * speed * power).toFloat()
            var vy = (sin(angle) * speed * power).toFloat()
            val life = when (style) {
                ParticleTheme.STYLE_SPARKS -> 450L
                ParticleTheme.STYLE_CONFETTI -> 1300L
                ParticleTheme.STYLE_BUBBLES -> 1500L
                ParticleTheme.STYLE_HEARTS -> 1200L
                else -> 900L
            }
            when (style) {
                ParticleTheme.STYLE_CONFETTI -> vy -= speed * 0.9f
                ParticleTheme.STYLE_HEARTS, ParticleTheme.STYLE_BUBBLES -> {
                    vx *= 0.35f
                    vy = -speed * (0.3f + Random.nextFloat() * 0.4f)
                }
            }
            particles += Particle(
                x, y, vx, vy,
                spin = Random.nextFloat() * 720f - 360f,
                color = particleColor(),
                size = density * particleTheme.size * (if (style == ParticleTheme.STYLE_SPARKS) 3f else 7f) * (0.7f + Random.nextFloat() * 0.6f),
                start = now,
                life = life
            )
        }
        while (particles.size > MAX_PARTICLES) particles.removeAt(0)
    }

    private fun particleColor(): Int {
        if (!particleTheme.rainbow) return particleTheme.color
        val hsv = floatArrayOf(Random.nextFloat() * 360f, 0.65f, 1f)
        return Color.HSVToColor(Color.alpha(particleTheme.color), hsv)
    }

    private fun period() = (theme.durationMs * 0.6f).toLong().coerceAtLeast(120L)

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        for (emitter in emitters) {
            if (now >= emitter.next) {
                waves += Wave(emitter.x, emitter.y, now)
                emitter.next = now + period()
            }
        }
        ambient?.let { emitter ->
            if (now >= emitter.next) {
                waves += Wave(emitter.x, emitter.y, now, calm = true)
                emitter.next = now + AMBIENT_PERIOD_MS
            }
        }
        val duration = theme.durationMs.toFloat()
        waves.removeAll { now - it.start > if (it.calm) AMBIENT_DURATION_MS else duration.toLong() }
        val maxRadius = theme.size * minOf(width, height).coerceAtLeast(1)
        val baseAlpha = Color.alpha(theme.color)
        ring.strokeWidth = density * 3f
        for (wave in waves) {
            if (wave.calm) {
                val p = ((now - wave.start) / AMBIENT_DURATION_MS.toFloat()).coerceIn(0f, 1f)
                val radius = ambientRadius * (0.55f + 0.45f * (1f - (1f - p) * (1f - p)))
                drawWave(canvas, wave, radius, (baseAlpha * AMBIENT_ALPHA * sin(p * PI).toFloat()).toInt())
                continue
            }
            val p = ((now - wave.start) / duration).coerceIn(0f, 1f)
            val eased = 1f - (1f - p) * (1f - p)
            drawWave(canvas, wave, maxRadius * eased, (baseAlpha * (1f - p)).toInt())
        }
        particles.removeAll { now - it.start > it.life }
        for (particle in particles) drawParticle(canvas, particle, now)
        if (waves.isNotEmpty() || emitters.isNotEmpty() || particles.isNotEmpty() || ambient != null) postInvalidateOnAnimation()
    }

    private fun drawWave(canvas: Canvas, wave: Wave, radius: Float, alpha: Int) {
        ring.color = withAlpha(theme.color, alpha)
        glow.color = withAlpha(theme.color, alpha / 4)
        when (theme.style) {
            RippleTheme.STYLE_FILL -> {
                glow.color = withAlpha(theme.color, alpha / 2)
                canvas.drawCircle(wave.x, wave.y, radius, glow)
            }
            RippleTheme.STYLE_DOUBLE -> {
                canvas.drawCircle(wave.x, wave.y, radius, ring)
                canvas.drawCircle(wave.x, wave.y, radius * 0.65f, ring)
            }
            RippleTheme.STYLE_SQUARE -> {
                canvas.save()
                canvas.rotate(45f * radius / (theme.size * minOf(width, height).coerceAtLeast(1)), wave.x, wave.y)
                canvas.drawRect(wave.x - radius, wave.y - radius, wave.x + radius, wave.y + radius, ring)
                canvas.restore()
            }
            else -> {
                canvas.drawCircle(wave.x, wave.y, radius, glow)
                canvas.drawCircle(wave.x, wave.y, radius, ring)
            }
        }
    }

    private fun drawParticle(canvas: Canvas, particle: Particle, now: Long) {
        val t = (now - particle.start) / 1000f
        val p = ((now - particle.start) / particle.life.toFloat()).coerceIn(0f, 1f)
        val gravity = when (particleTheme.style) {
            ParticleTheme.STYLE_CONFETTI -> 900f * density
            ParticleTheme.STYLE_STARS -> 300f * density
            else -> 0f
        }
        val drag = if (particleTheme.style == ParticleTheme.STYLE_SPARKS) 1f - p * 0.5f else 1f
        val x = particle.x + particle.vx * t * drag
        val y = particle.y + particle.vy * t * drag + 0.5f * gravity * t * t
        val fade = 1f - p * p
        dot.color = withAlpha(particle.color, (Color.alpha(particle.color) * fade).toInt())
        val s = particle.size
        when (particleTheme.style) {
            ParticleTheme.STYLE_SPARKS -> {
                dot.style = Paint.Style.STROKE
                dot.strokeWidth = s
                val tail = 0.06f
                canvas.drawLine(x, y, x - particle.vx * tail, y - particle.vy * tail, dot)
            }
            ParticleTheme.STYLE_CONFETTI -> {
                dot.style = Paint.Style.FILL
                canvas.save()
                canvas.rotate(particle.spin * t, x, y)
                canvas.scale(1f, cos(t * 8f + particle.spin), x, y)
                canvas.drawRect(x - s * 0.6f, y - s * 0.35f, x + s * 0.6f, y + s * 0.35f, dot)
                canvas.restore()
            }
            ParticleTheme.STYLE_BUBBLES -> {
                dot.style = Paint.Style.STROKE
                dot.strokeWidth = density * 1.5f
                val wobble = sin(t * 6f + particle.spin) * s
                canvas.drawCircle(x + wobble, y, s * (1f + p), dot)
            }
            else -> {
                dot.style = Paint.Style.FILL
                val shape = if (particleTheme.style == ParticleTheme.STYLE_HEARTS) ThemeShapes.HEART else ThemeShapes.STAR
                canvas.save()
                canvas.translate(x + if (particleTheme.style == ParticleTheme.STYLE_HEARTS) sin(t * 5f + particle.spin) * s else 0f, y)
                canvas.rotate(if (particleTheme.style == ParticleTheme.STYLE_STARS) particle.spin * t else 0f)
                canvas.drawPath(ThemeShapes.path(shape, s * (1f - 0.4f * p)), dot)
                canvas.restore()
            }
        }
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    companion object {
        private const val MAX_EMITTERS = 8
        private const val MAX_PARTICLES = 160
        private const val AMBIENT_PERIOD_MS = 1400L
        private const val AMBIENT_DURATION_MS = 2800L
        private const val AMBIENT_ALPHA = 0.7f
    }
}
