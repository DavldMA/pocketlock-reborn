package pl.iskri.pocketlock

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool

class ThemeSounds(private val context: Context) {

    private var pool: SoundPool? = null
    private var pressId = 0
    private var loaded = false

    fun load(sound: String) {
        release()
        if (sound == SoundTheme.SOUND_NONE) return
        val created = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(ATTRIBUTES).build()
        created.setOnLoadCompleteListener { _, sampleId, status ->
            loaded = status == 0
            Prefs.setSoundStatus(context, "status=$status sample=$sampleId")
        }
        pressId = customFile(context, sound)?.let { created.load(it.absolutePath, 1) }
            ?: created.load(context, R.raw.press_click, 1)
        pool = created
    }

    fun playPress() {
        if (loaded) pool?.play(pressId, 1f, 1f, 1, 0, 1f)
    }

    fun release() {
        pool?.release()
        pool = null
        pressId = 0
        loaded = false
    }

    companion object {
        // sonification, not media: the media stream is muted while the lock is up
        private val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        // MediaPlayer outlives the overlay, so the unlock sound is not cut off when the lock is removed
        fun playOnce(context: Context, sound: String) {
            if (sound == SoundTheme.SOUND_NONE || sound == SoundTheme.SOUND_CLICK) {
                if (sound == SoundTheme.SOUND_CLICK) playResource(context)
                return
            }
            val file = customFile(context, sound) ?: return
            try {
                MediaPlayer().apply {
                    setAudioAttributes(ATTRIBUTES)
                    setDataSource(file.absolutePath)
                    setOnCompletionListener { it.release() }
                    setOnErrorListener { player, _, _ -> player.release(); true }
                    prepare()
                    start()
                }
            } catch (_: Exception) {
            }
        }

        private fun customFile(context: Context, sound: String) =
            if (sound.startsWith(ThemeIcon.FILE_PREFIX)) {
                LockTheme.assetFile(context, sound.removePrefix(ThemeIcon.FILE_PREFIX)).takeIf { it.exists() }
            } else null

        private fun playResource(context: Context) {
            try {
                val session = (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).generateAudioSessionId()
                MediaPlayer.create(context, R.raw.press_click, ATTRIBUTES, session)?.apply {
                    setOnCompletionListener { it.release() }
                    start()
                }
            } catch (_: Exception) {
            }
        }
    }
}
