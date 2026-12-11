package pl.iskri.pocketlock

import android.Manifest
import android.app.AlarmManager
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.text.format.DateFormat
import java.util.Calendar
import java.util.Date

data class MediaInfo(
    val title: String,
    val artist: String,
    val album: String,
    val art: Bitmap?,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long
)

data class BluetoothInfo(val name: String, val battery: Int)

class LiveState(
    val now: Calendar,
    val battery: Int,
    val charging: Boolean,
    val presses: Int,
    val required: Int,
    val media: MediaInfo?,
    val bluetooth: List<BluetoothInfo>,
    val alarm: String,
    val notifications: Int,
    private val clockFormat: String,
    private val dateFormat: String
) {
    private val device: BluetoothInfo? get() = bluetooth.firstOrNull { it.battery >= 0 } ?: bluetooth.firstOrNull()

    fun variables(): Map<String, Any> = mapOf(
        "battery" to battery,
        "charging" to charging,
        "hour" to now.get(Calendar.HOUR_OF_DAY),
        "minute" to now.get(Calendar.MINUTE),
        "second" to now.get(Calendar.SECOND),
        "weekday" to (now.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1,
        "day" to now.get(Calendar.DAY_OF_MONTH),
        "month" to now.get(Calendar.MONTH) + 1,
        "year" to now.get(Calendar.YEAR),
        "presses" to presses,
        "left" to (required - presses).coerceAtLeast(0),
        "total" to required,
        "playing" to (media?.playing == true),
        "music" to (media != null),
        "title" to media?.title.orEmpty(),
        "artist" to media?.artist.orEmpty(),
        "album" to media?.album.orEmpty(),
        "bt" to bluetooth.size,
        "bt_name" to device?.name.orEmpty(),
        "bt_battery" to (device?.battery ?: -1),
        "notifications" to notifications,
        "alarm" to alarm
    )

    fun format(template: String): String {
        if ('{' !in template) return template
        val vars = variables()
        return TOKEN.replace(template) { match ->
            val key = match.groupValues[1].lowercase()
            when (key) {
                "time" -> DateFormat.format(clockFormat, now).toString()
                "date" -> DateFormat.format(dateFormat, now).toString()
                "level" -> battery.toString()
                "charging" -> if (charging) "⚡" else ""
                "bt_battery" -> device?.battery?.takeIf { it >= 0 }?.toString() ?: "?"
                "playing" -> if (media?.playing == true) "▶" else "⏸"
                "minute", "second" -> "%02d".format(vars[key] as Int)
                else -> vars[key]?.let { if (it is Boolean) (if (it) "1" else "0") else it.toString() } ?: match.value
            }
        }
    }

    fun progress(source: String): Float = when (source) {
        ThemeElement.SOURCE_UNLOCK -> if (required > 0) presses / required.toFloat() else 0f
        ThemeElement.SOURCE_DAY -> (now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)) / 1440f
        ThemeElement.SOURCE_HOUR -> (now.get(Calendar.MINUTE) * 60 + now.get(Calendar.SECOND)) / 3600f
        ThemeElement.SOURCE_MINUTE -> now.get(Calendar.SECOND) / 60f
        ThemeElement.SOURCE_MUSIC -> media?.takeIf { it.durationMs > 0 }?.let { it.positionMs / it.durationMs.toFloat() } ?: 0f
        ThemeElement.SOURCE_BLUETOOTH -> (device?.battery ?: 0).coerceAtLeast(0) / 100f
        else -> battery / 100f
    }.coerceIn(0f, 1f)

    companion object {
        private val TOKEN = Regex("\\{([a-zA-Z_]+)\\}")
    }
}

object ThemeLive {

    private var bluetoothCache: List<BluetoothInfo> = emptyList()
    private var bluetoothAt = 0L
    private var mediaCache: MediaInfo? = null
    private var mediaAt = 0L

    fun snapshot(context: Context, presses: Int, required: Int, clockFormat: String, dateFormat: String): LiveState {
        val (battery, charging) = battery(context)
        return LiveState(
            now = Calendar.getInstance(),
            battery = battery,
            charging = charging,
            presses = presses,
            required = required,
            media = media(context),
            bluetooth = bluetooth(context),
            alarm = alarm(context),
            notifications = MediaListener.notificationCount(),
            clockFormat = clockFormat,
            dateFormat = dateFormat
        )
    }

    fun canReadMedia(context: Context): Boolean =
        android.provider.Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?.contains(context.packageName) == true

    fun canReadBluetooth(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun battery(context: Context): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return 0 to false
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return (level * 100 / scale) to charging
    }

    private fun media(context: Context): MediaInfo? {
        val now = SystemClock.uptimeMillis()
        if (now - mediaAt < MEDIA_REFRESH_MS) return mediaCache?.let(::advance)
        mediaAt = now
        mediaCache = try {
            val manager = context.getSystemService(MediaSessionManager::class.java)
            val sessions = manager.getActiveSessions(ComponentName(context, MediaListener::class.java))
            val controller = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
            controller?.let(::info)
        } catch (_: Exception) {
            null
        }
        return mediaCache
    }

    private fun info(controller: MediaController): MediaInfo? {
        val meta = controller.metadata ?: return null
        val state = controller.playbackState
        return MediaInfo(
            title = meta.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            artist = (meta.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)).orEmpty(),
            album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
            art = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
            playing = state?.state == PlaybackState.STATE_PLAYING,
            positionMs = state?.let { position(it) } ?: 0L,
            durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION)
        )
    }

    private fun position(state: PlaybackState): Long {
        if (state.state != PlaybackState.STATE_PLAYING) return state.position
        return state.position + ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
    }

    private fun advance(info: MediaInfo): MediaInfo =
        if (!info.playing) info
        else info.copy(positionMs = (info.positionMs + (SystemClock.uptimeMillis() - mediaAt)).coerceAtMost(info.durationMs.coerceAtLeast(0L)))

    private fun bluetooth(context: Context): List<BluetoothInfo> {
        val now = SystemClock.uptimeMillis()
        if (now - bluetoothAt < BLUETOOTH_REFRESH_MS) return bluetoothCache
        bluetoothAt = now
        bluetoothCache = if (!canReadBluetooth(context)) emptyList() else try {
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            adapter?.takeIf { it.isEnabled }?.bondedDevices.orEmpty()
                .filter { hidden(it, "isConnected") as? Boolean == true }
                .map { BluetoothInfo(it.name ?: it.address, (hidden(it, "getBatteryLevel") as? Int) ?: -1) }
        } catch (_: Exception) {
            emptyList()
        }
        return bluetoothCache
    }

    // Connection state and battery level exist only as hidden BluetoothDevice methods
    private fun hidden(device: BluetoothDevice, method: String): Any? = try {
        BluetoothDevice::class.java.getMethod(method).invoke(device)
    } catch (_: Exception) {
        null
    }

    private fun alarm(context: Context): String {
        val next = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return ""
        val pattern = if (DateFormat.is24HourFormat(context)) "EEE HH:mm" else "EEE h:mm a"
        return DateFormat.format(pattern, Date(next.triggerTime)).toString()
    }

    private const val BLUETOOTH_REFRESH_MS = 10_000L
    private const val MEDIA_REFRESH_MS = 2_000L
}
