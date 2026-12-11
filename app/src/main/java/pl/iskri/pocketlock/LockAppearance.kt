package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

object LockAppearance {

    const val BACKGROUND_FILE = "lock_bg.img"
    private const val LEGACY_BACKGROUND_FILE = "lock_bg.jpg"
    private const val GIF_FILE = "lock_bg.gif"
    private const val VIDEO_FILE = "lock_bg.video"

    val MEDIA_FILES = listOf(BACKGROUND_FILE, LEGACY_BACKGROUND_FILE, GIF_FILE, VIDEO_FILE)
    private val cachedBitmaps = arrayOfNulls<Bitmap>(ThemeScreen.entries.size)
    private var mediaVersion = 0

    fun backgroundFile(context: Context): File = File(DualScreen.filesDir(context), BACKGROUND_FILE)

    private fun existingBackgroundFile(context: Context): File? {
        val file = backgroundFile(context)
        if (file.exists()) return file
        val legacy = File(DualScreen.filesDir(context), LEGACY_BACKGROUND_FILE)
        if (legacy.exists()) return legacy
        return null
    }

    fun gifFile(context: Context): File = File(DualScreen.filesDir(context), GIF_FILE)

    fun videoFile(context: Context): File = File(DualScreen.filesDir(context), VIDEO_FILE)

    fun deleteBackground(context: Context) {
        deleteAnimatedMedia(context)
        for (file in listOf(backgroundFile(context), File(DualScreen.filesDir(context), LEGACY_BACKGROUND_FILE))) {
            try {
                file.delete()
            } catch (_: Exception) {
            }
        }
    }

    fun deleteAnimatedMedia(context: Context) {
        for (file in listOf(gifFile(context), videoFile(context))) {
            try {
                file.delete()
            } catch (_: Exception) {
            }
        }
    }

    fun invalidateCache() {
        cachedBitmaps.fill(null)
        mediaVersion++
    }

    fun apply(root: View, context: Context) {
        val background = root.findViewById<ImageView>(R.id.bg_image)
        val video = root.findViewById<BackgroundVideoView>(R.id.bg_video)
        val dots = root.findViewById<IndicatorView>(R.id.dots_container)
        val topBar = root.findViewById<LockTopBar>(R.id.top_bar)
        val theme = LockTheme.load(context)
        root.findViewById<ThemeElementsView>(R.id.theme_elements)?.configure(theme.elements, theme.home.enabled)
        root.findViewById<RippleView>(R.id.ripple)?.configure(theme.ripple, theme.particles)
        if (background != null) {
            applyBackground(background, video, context, root.width, root.height)
        }
        if (dots != null) {
            applyDots(dots, theme.indicator, context, root.width, root.height)
        }
        topBar?.applyAppearance()
    }

    private fun applyBackground(
        background: ImageView,
        video: BackgroundVideoView?,
        context: Context,
        rootW: Int,
        rootH: Int
    ) {
        val enabled = Prefs.isBackgroundEnabled(context)
        val type = Prefs.backgroundType(context)
        video?.setSource(
            if (enabled && type == Prefs.BG_VIDEO) videoFile(context).takeIf { it.exists() } else null
        )
        val drawable = when {
            !enabled -> null
            type == Prefs.BG_GIF -> showGif(background, context)
            else -> showBitmap(background, context)
        }
        if (drawable == null) {
            background.visibility = View.GONE
            background.setImageDrawable(null)
            background.tag = null
            return
        }
        background.visibility = View.VISIBLE
        if (rootW <= 0 || rootH <= 0) return
        val area = coverArea(context, drawable.intrinsicWidth, drawable.intrinsicHeight, rootW, rootH)
            ?: return
        background.imageMatrix = Matrix().apply {
            setScale(area.width() / drawable.intrinsicWidth, area.height() / drawable.intrinsicHeight)
            postTranslate(area.left, area.top)
        }
        video?.setTransform(Matrix().apply {
            setScale(area.width() / rootW, area.height() / rootH)
            postTranslate(area.left, area.top)
        })
    }

    private fun showBitmap(background: ImageView, context: Context): Drawable? {
        val bitmap = loadBackground(context) ?: return null
        if ((background.drawable as? BitmapDrawable)?.bitmap !== bitmap) {
            background.setImageBitmap(bitmap)
            background.tag = null
        }
        return background.drawable
    }

    // decoded per view since an animated drawable can only drive one view
    private fun showGif(background: ImageView, context: Context): Drawable? {
        val key = "gif:$mediaVersion"
        if (background.tag == key && background.drawable != null) return background.drawable
        val file = gifFile(context)
        if (!file.exists()) return null
        val drawable = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(file))
            } else {
                BitmapFactory.decodeFile(file.absolutePath)?.let {
                    BitmapDrawable(context.resources, it)
                }
            }
        } catch (_: Throwable) {
            null
        } ?: return null
        background.setImageDrawable(drawable)
        background.tag = key
        return drawable
    }

    private fun coverArea(context: Context, mediaW: Int, mediaH: Int, rootW: Int, rootH: Int): RectF? {
        if (mediaW <= 0 || mediaH <= 0) return null
        val cover = max(rootW / mediaW.toFloat(), rootH / mediaH.toFloat())
        val scale = cover * Prefs.backgroundScale(context)
        val drawnW = mediaW * scale
        val drawnH = mediaH * scale
        val overflowX = max(0f, (drawnW - rootW) / 2f)
        val overflowY = max(0f, (drawnH - rootH) / 2f)
        val left = (rootW - drawnW) / 2f + Prefs.backgroundOffsetX(context) * overflowX
        val top = (rootH - drawnH) / 2f + Prefs.backgroundOffsetY(context) * overflowY
        return RectF(left, top, left + drawnW, top + drawnH)
    }

    fun backgroundPanRangePx(root: View, context: Context): Pair<Float, Float> {
        val background = root.findViewById<ImageView>(R.id.bg_image) ?: return 0f to 0f
        return backgroundPanRangePx(background, context, root.width, root.height)
    }

    private fun backgroundPanRangePx(
        background: ImageView,
        context: Context,
        rootW: Int,
        rootH: Int
    ): Pair<Float, Float> {
        val drawable = background.drawable ?: return 0f to 0f
        val imageW = drawable.intrinsicWidth.toFloat()
        val imageH = drawable.intrinsicHeight.toFloat()
        if (rootW <= 0 || rootH <= 0 || imageW <= 0f || imageH <= 0f) return 0f to 0f
        val userScale = Prefs.backgroundScale(context)
        val cover = max(rootW / imageW, rootH / imageH)
        val drawnW = imageW * cover * userScale
        val drawnH = imageH * cover * userScale
        return max(0f, (drawnW - rootW) / 2f) to max(0f, (drawnH - rootH) / 2f)
    }

    private fun applyDots(dots: IndicatorView, theme: IndicatorTheme, context: Context, rootW: Int, rootH: Int) {
        val dotScale = Prefs.dotScale(context)
        val spacing = Prefs.dotSpacing(context)
        dots.configure(
            theme,
            Prefs.dotActiveColor(context),
            Prefs.dotInactiveColor(context),
            dp(context, 30f * dotScale).toFloat(),
            dp(context, 16f * dotScale * spacing).toFloat()
        )
        if (rootW > 0 && rootH > 0) {
            dots.translationX = (Prefs.dotCenterX(context) - 0.5f) * rootW
            dots.translationY = (Prefs.dotCenterY(context) - 0.5f) * rootH
        }
    }

    fun loadBackground(context: Context): Bitmap? {
        val slot = DualScreen.of(context).ordinal
        cachedBitmaps[slot]?.let { if (!it.isRecycled) return it }
        val file = if (Prefs.isBackgroundEnabled(context)) existingBackgroundFile(context) else null
        val bitmap = if (file != null) decodeFile(context, file) else null
        cachedBitmaps[slot] = bitmap
        return bitmap
    }

    private fun decodeFile(context: Context, file: File): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > MAX_DIMENSION ||
                bounds.outHeight / sample > MAX_DIMENSION) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: Throwable) {
            null
        }
    }

    private fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        ).roundToInt()

    private const val MAX_DIMENSION = 4096
}
