package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.io.File

object BackgroundMedia {

    private const val MAX_DIMENSION = 4096

    fun import(context: Context, uri: Uri, done: (Boolean) -> Unit) {
        val app = DualScreen.wrap(context.applicationContext, DualScreen.of(context))
        val mime = app.contentResolver.getType(uri).orEmpty()
        Thread {
            val type = when {
                mime.startsWith("video/") -> if (importVideo(app, uri)) Prefs.BG_VIDEO else null
                mime == "image/gif" -> if (importGif(app, uri)) Prefs.BG_GIF else null
                else -> if (importStill(app, uri)) Prefs.BG_IMAGE else null
            }
            Handler(Looper.getMainLooper()).post {
                if (type != null) {
                    when (type) {
                        Prefs.BG_IMAGE -> LockAppearance.deleteAnimatedMedia(app)
                        Prefs.BG_GIF -> LockAppearance.videoFile(app).delete()
                        else -> LockAppearance.gifFile(app).delete()
                    }
                    Prefs.setBackgroundType(app, type)
                    Prefs.setBackgroundEnabled(app, true)
                    Prefs.setBackgroundScale(app, 1f)
                    Prefs.setBackgroundOffset(app, 0f, 0f)
                    LockAppearance.invalidateCache()
                }
                done(type != null)
            }
        }.start()
    }

    fun useBitmap(context: Context, bitmap: Bitmap, done: () -> Unit) {
        val app = DualScreen.wrap(context.applicationContext, DualScreen.of(context))
        Thread {
            val saved = saveBackground(app, bitmap)
            bitmap.recycle()
            Handler(Looper.getMainLooper()).post {
                if (saved) {
                    LockAppearance.deleteAnimatedMedia(app)
                    Prefs.setBackgroundType(app, Prefs.BG_IMAGE)
                    Prefs.setBackgroundEnabled(app, true)
                    Prefs.setBackgroundScale(app, 1f)
                    Prefs.setBackgroundOffset(app, 0f, 0f)
                    LockAppearance.invalidateCache()
                }
                done()
            }
        }.start()
    }

    fun remove(context: Context) {
        Prefs.setBackgroundEnabled(context, false)
        Prefs.setBackgroundType(context, Prefs.BG_IMAGE)
        LockAppearance.deleteBackground(context)
        LockAppearance.invalidateCache()
    }

    private fun importStill(context: Context, uri: Uri): Boolean {
        val bitmap = prepareBitmap(context, uri) ?: return false
        val saved = saveBackground(context, bitmap)
        bitmap.recycle()
        return saved
    }

    private fun importGif(context: Context, uri: Uri): Boolean {
        val target = LockAppearance.gifFile(context)
        if (!copyToFile(context, uri, target)) return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(target.absolutePath, bounds)
        if (bounds.outWidth > 0 && bounds.outHeight > 0) return true
        target.delete()
        return false
    }

    // first frame saved as the still bg so something shows before the video decodes
    private fun importVideo(context: Context, uri: Uri): Boolean {
        val target = LockAppearance.videoFile(context)
        val temp = File(target.path + ".tmp")
        if (!copyToFile(context, uri, temp)) return false
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(temp.absolutePath)
            if (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != "yes") {
                temp.delete()
                return false
            }
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: run {
                    temp.delete()
                    return false
                }
            val poster = uprightFrame(frame, rotation, retriever)
            val saved = saveBackground(context, poster)
            poster.recycle()
            if (!saved || !temp.renameTo(target)) {
                temp.delete()
                return false
            }
            return true
        } catch (_: Throwable) {
            temp.delete()
            return false
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    // some decoders return the frame unrotated
    private fun uprightFrame(frame: Bitmap, rotation: Int, retriever: MediaMetadataRetriever): Bitmap {
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: return frame
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: return frame
        val quarterTurn = rotation == 90 || rotation == 270
        val displayLandscape = if (quarterTurn) height > width else width > height
        if ((frame.width > frame.height) == displayLandscape || width == height) return frame
        return rotateBitmap(
            frame,
            if (rotation == 270) ExifInterface.ORIENTATION_ROTATE_270 else ExifInterface.ORIENTATION_ROTATE_90
        )
    }

    private fun copyToFile(context: Context, uri: Uri, target: File): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            input.use { source -> target.outputStream().use { source.copyTo(it) } }
            true
        } catch (_: Throwable) {
            target.delete()
            false
        }
    }

    private fun prepareBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > MAX_DIMENSION || bounds.outHeight / sample > MAX_DIMENSION) {
                sample *= 2
            }

            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return null

            val orientation = try {
                resolver.openInputStream(uri)?.use { input ->
                    ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            rotateBitmap(bitmap, orientation)
        } catch (_: Throwable) {
            null
        }
    }

    private fun rotateBitmap(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return source
        }
        return try {
            val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            if (rotated != source) source.recycle()
            rotated
        } catch (_: Throwable) {
            source
        }
    }

    private fun saveBackground(context: Context, bitmap: Bitmap): Boolean {
        return try {
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSLESS
            } else {
                Bitmap.CompressFormat.PNG
            }
            LockAppearance.backgroundFile(context).outputStream().use { out -> bitmap.compress(format, 100, out) }
            true
        } catch (_: Exception) {
            false
        }
    }
}
