package pl.iskri.pocketlock

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.PowerManager
import android.util.AttributeSet
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.View
import java.io.File

// video track only, so no audio player trips the "app still playing behind the lock" check
class BackgroundVideoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TextureView(context, attrs), TextureView.SurfaceTextureListener {

    private var source: File? = null
    private var sourceStamp = 0L
    private var surface: Surface? = null
    private var loop: VideoLoop? = null
    private var screenOn = true

    init {
        surfaceTextureListener = this
        isOpaque = false
    }

    fun setSource(file: File?) {
        visibility = if (file == null) View.GONE else View.VISIBLE
        val stamp = file?.lastModified() ?: 0L
        if (file?.path == source?.path && stamp == sourceStamp) return
        source = file
        sourceStamp = stamp
        restart()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        screenOn = (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        updatePlayback()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        screenOn = screenState == SCREEN_STATE_ON
        updatePlayback()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updatePlayback()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updatePlayback()
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        surface = Surface(texture)
        restart()
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        stopLoop()
        surface?.release()
        surface = null
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {
    }

    private fun shouldPlay(): Boolean =
        isAttachedToWindow && screenOn && isShown && windowVisibility == View.VISIBLE

    private fun updatePlayback() {
        loop?.setPlaying(shouldPlay())
    }

    private fun restart() {
        stopLoop()
        val target = surface ?: return
        val file = source ?: return
        loop = VideoLoop(file, target).also {
            it.setPlaying(shouldPlay())
            it.start()
        }
    }

    private fun stopLoop() {
        val current = loop ?: return
        loop = null
        current.shutdown()
    }

    private class VideoLoop(private val file: File, private val surface: Surface) :
        Thread("PocketLockVideo") {

        private val lock = Object()
        private var playing = false
        private var stopped = false

        fun setPlaying(value: Boolean) {
            synchronized(lock) {
                playing = value
                lock.notifyAll()
            }
        }

        fun shutdown() {
            synchronized(lock) {
                stopped = true
                lock.notifyAll()
            }
            try {
                join(JOIN_TIMEOUT_MS)
            } catch (_: InterruptedException) {
            }
        }

        override fun run() {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(file.absolutePath)
                val track = (0 until extractor.trackCount).firstOrNull {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)
                        ?.startsWith("video/") == true
                } ?: return
                extractor.selectTrack(track)
                val format = extractor.getTrackFormat(track)
                val decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
                codec = decoder
                decoder.configure(format, surface, null, 0)
                decoder.start()
                decode(extractor, decoder)
            } catch (t: Throwable) {
                Log.w(TAG, "video background stopped: ${t.javaClass.simpleName}")
            } finally {
                try {
                    codec?.stop()
                } catch (_: Throwable) {
                }
                try {
                    codec?.release()
                } catch (_: Throwable) {
                }
                extractor.release()
            }
        }

        // loop via timestamp offset instead of EOS + flush so the decoder sees one stream and the loop is seamless
        private fun decode(extractor: MediaExtractor, decoder: MediaCodec) {
            val info = MediaCodec.BufferInfo()
            var offsetUs = 0L
            var lastPtsUs = 0L
            var frameGapUs = DEFAULT_FRAME_GAP_US
            var baseNs = -1L
            var firstFrameShown = false
            while (!isStopped()) {
                val inIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                if (inIndex >= 0) {
                    val buffer = decoder.getInputBuffer(inIndex)!!
                    var size = extractor.readSampleData(buffer, 0)
                    if (size < 0) {
                        extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        offsetUs = lastPtsUs + frameGapUs
                        size = extractor.readSampleData(buffer, 0)
                    }
                    if (size < 0) {
                        decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        return
                    }
                    val ptsUs = extractor.sampleTime + offsetUs
                    val gap = ptsUs - lastPtsUs
                    if (gap in 1 until MAX_FRAME_GAP_US) frameGapUs = gap
                    if (ptsUs > lastPtsUs) lastPtsUs = ptsUs
                    decoder.queueInputBuffer(inIndex, 0, size, ptsUs, 0)
                    extractor.advance()
                }
                val outIndex = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
                if (outIndex < 0) continue
                val render = info.size > 0
                if (render && firstFrameShown && waitWhilePaused()) baseNs = -1L
                if (isStopped()) {
                    decoder.releaseOutputBuffer(outIndex, false)
                    return
                }
                if (render) {
                    val now = System.nanoTime()
                    if (baseNs < 0) baseNs = now - info.presentationTimeUs * 1000
                    val delayMs = (baseNs + info.presentationTimeUs * 1000 - now) / 1_000_000
                    if (delayMs > MAX_DELAY_MS) baseNs = now - info.presentationTimeUs * 1000
                    else if (delayMs > 0) sleepUnlessStopped(delayMs)
                }
                decoder.releaseOutputBuffer(outIndex, render)
                if (render) firstFrameShown = true
            }
        }

        private fun isStopped(): Boolean = synchronized(lock) { stopped }

        private fun waitWhilePaused(): Boolean = synchronized(lock) {
            var waited = false
            while (!playing && !stopped) {
                lock.wait()
                waited = true
            }
            waited
        }

        private fun sleepUnlessStopped(ms: Long) {
            synchronized(lock) {
                if (!stopped) lock.wait(ms)
            }
        }
    }

    private companion object {
        const val TAG = "PocketLock"
        const val TIMEOUT_US = 10_000L
        const val DEFAULT_FRAME_GAP_US = 33_333L
        const val MAX_FRAME_GAP_US = 200_000L
        const val MAX_DELAY_MS = 1_000L
        const val JOIN_TIMEOUT_MS = 300L
    }
}
