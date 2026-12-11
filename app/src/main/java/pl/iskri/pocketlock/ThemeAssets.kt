package pl.iskri.pocketlock

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

object ThemeAssets {

    fun saveImage(activity: Activity, uri: Uri, maxPx: Int): String? = try {
        val resolver = activity.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) sample *= 2
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        bitmap?.let {
            val name = "image_${System.nanoTime()}.png"
            LockTheme.assetFile(activity, name).outputStream().use { out -> it.compress(Bitmap.CompressFormat.PNG, 100, out) }
            it.recycle()
            name
        }
    } catch (_: Exception) {
        null
    }

    fun copy(activity: Activity, uri: Uri, prefix: String, limit: Long): String? = try {
        val name = "${prefix}_${System.currentTimeMillis()}"
        val target = LockTheme.assetFile(activity, name)
        var total = 0L
        activity.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { out ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > limit) throw IllegalStateException("too large")
                    out.write(buffer, 0, read)
                }
            }
        }
        name.takeIf { total > 0 }
    } catch (_: Exception) {
        null
    }

    fun <T> inBackground(activity: Activity, work: () -> T, done: (T) -> Unit) {
        Thread {
            val result = work()
            activity.runOnUiThread { if (!activity.isDestroyed) done(result) }
        }.start()
    }
}
