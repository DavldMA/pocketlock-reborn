package pl.iskri.pocketlock

import android.content.Context
import android.net.Uri
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ThemeArchive {

    private const val TAG = "PocketLock"
    private const val THEME_ENTRY = "theme.json"
    private const val APPEARANCE_ENTRY = "appearance.json"
    private const val ASSET_PREFIX = "assets/"
    private const val BACKGROUND_PREFIX = "background/"
    private const val MAX_ENTRY_BYTES = 200L * 1024 * 1024

    fun export(context: Context, uri: Uri): Boolean = try {
        val theme = LockTheme.load(context)
        val output = context.contentResolver.openOutputStream(uri) ?: throw IllegalStateException("no output stream")
        output.use { raw ->
            ZipOutputStream(raw).use { zip ->
                zip.putNextEntry(ZipEntry(THEME_ENTRY))
                zip.write(theme.toJson().toString(2).toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(APPEARANCE_ENTRY))
                zip.write(appearanceJson(context).toString(2).toByteArray())
                zip.closeEntry()
                for (name in theme.referencedFiles()) {
                    val file = LockTheme.assetFile(context, name)
                    if (file.exists()) putFile(zip, ASSET_PREFIX + name, file)
                }
                backgroundFile(context)?.let { putFile(zip, BACKGROUND_PREFIX + Prefs.backgroundType(context), it) }
            }
        }
        true
    } catch (e: Exception) {
        Log.w(TAG, "theme export failed", e)
        false
    }

    fun import(context: Context, uri: Uri): Boolean {
        val staging = File(context.cacheDir, "theme_import").apply { deleteRecursively(); mkdirs() }
        try {
            var themeJson: JSONObject? = null
            var appearance: JSONObject? = null
            var backgroundType: String? = null
            context.contentResolver.openInputStream(uri)?.use { raw ->
                ZipInputStream(raw).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val name = entry.name
                        when {
                            name == THEME_ENTRY -> themeJson = JSONObject(readLimited(zip).decodeToString())
                            name == APPEARANCE_ENTRY -> appearance = JSONObject(readLimited(zip).decodeToString())
                            name.startsWith(ASSET_PREFIX) ->
                                copyLimited(zip, File(staging, File(name).name))
                            name.startsWith(BACKGROUND_PREFIX) -> {
                                backgroundType = File(name).name.takeIf {
                                    it in setOf(Prefs.BG_IMAGE, Prefs.BG_GIF, Prefs.BG_VIDEO)
                                } ?: continue
                                copyLimited(zip, File(staging, "background"))
                            }
                        }
                    }
                }
            } ?: return false
            val theme = LockTheme.fromJson(themeJson ?: return false)
            val assets = LockTheme.assetDir(context)
            for (name in theme.referencedFiles()) {
                File(staging, name).takeIf { it.exists() }?.copyTo(File(assets, name), overwrite = true)
            }
            LockTheme.save(context, theme)
            appearance?.let { applyAppearance(context, it) }
            backgroundType?.let { installBackground(context, it, File(staging, "background")) }
            return true
        } catch (e: Exception) {
            Log.w(TAG, "theme import failed", e)
            return false
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun appearanceJson(context: Context) = JSONObject()
        .put("dotScale", Prefs.dotScale(context).toDouble())
        .put("dotSpacing", Prefs.dotSpacing(context).toDouble())
        .put("dotCenterX", Prefs.dotCenterX(context).toDouble())
        .put("dotCenterY", Prefs.dotCenterY(context).toDouble())
        .put("dotActiveColor", Prefs.dotActiveColor(context))
        .put("dotInactiveColor", Prefs.dotInactiveColor(context))
        .put("lockStyle", Prefs.lockStyle(context).id)
        .put("bgScale", Prefs.backgroundScale(context).toDouble())
        .put("bgOffsetX", Prefs.backgroundOffsetX(context).toDouble())
        .put("bgOffsetY", Prefs.backgroundOffsetY(context).toDouble())

    private fun applyAppearance(context: Context, json: JSONObject) {
        Prefs.setDotScale(context, json.optDouble("dotScale", 1.2).toFloat().coerceIn(0.3f, 3f))
        Prefs.setDotSpacing(context, json.optDouble("dotSpacing", 1.0).toFloat().coerceIn(0f, 2f))
        Prefs.setDotCenter(
            context,
            json.optDouble("dotCenterX", 0.5).toFloat().coerceIn(0f, 1f),
            json.optDouble("dotCenterY", 0.5).toFloat().coerceIn(0f, 1f)
        )
        Prefs.setDotActiveColor(context, json.optInt("dotActiveColor", Prefs.dotActiveColor(context)))
        Prefs.setDotInactiveColor(context, json.optInt("dotInactiveColor", Prefs.dotInactiveColor(context)))
        Prefs.setLockStyle(context, LockStyle.fromId(json.optString("lockStyle")))
        Prefs.setBackgroundScale(context, json.optDouble("bgScale", 1.0).toFloat().coerceIn(0.5f, 3f))
        Prefs.setBackgroundOffset(
            context,
            json.optDouble("bgOffsetX", 0.0).toFloat().coerceIn(-1f, 1f),
            json.optDouble("bgOffsetY", 0.0).toFloat().coerceIn(-1f, 1f)
        )
    }

    private fun backgroundFile(context: Context): File? {
        if (!Prefs.isBackgroundEnabled(context)) return null
        val file = when (Prefs.backgroundType(context)) {
            Prefs.BG_GIF -> LockAppearance.gifFile(context)
            Prefs.BG_VIDEO -> LockAppearance.videoFile(context)
            else -> LockAppearance.backgroundFile(context)
        }
        return file.takeIf { it.exists() }
    }

    private fun installBackground(context: Context, type: String, source: File) {
        if (!source.exists()) return
        LockAppearance.deleteBackground(context)
        val target = when (type) {
            Prefs.BG_GIF -> LockAppearance.gifFile(context)
            Prefs.BG_VIDEO -> LockAppearance.videoFile(context)
            else -> LockAppearance.backgroundFile(context)
        }
        source.copyTo(target, overwrite = true)
        Prefs.setBackgroundType(context, type)
        Prefs.setBackgroundEnabled(context, true)
        LockAppearance.invalidateCache()
    }

    private fun putFile(zip: ZipOutputStream, name: String, file: File) {
        zip.putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun readLimited(zip: ZipInputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        copyBounded(zip, out, 1024 * 1024)
        return out.toByteArray()
    }

    private fun copyLimited(zip: ZipInputStream, target: File) {
        target.outputStream().use { copyBounded(zip, it, MAX_ENTRY_BYTES) }
    }

    // archives come from untrusted sources, so entries are size-capped against zip bombs
    private fun copyBounded(input: ZipInputStream, out: java.io.OutputStream, limit: Long) {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw IllegalStateException("entry too large")
            out.write(buffer, 0, read)
        }
    }
}
