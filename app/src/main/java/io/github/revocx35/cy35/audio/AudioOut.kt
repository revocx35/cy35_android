package io.github.revocx35.cy35.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * The listening sink: int16 PCM at the server's 24 kHz mono rate, written through one AudioTrack and a jitter
 * buffer thread. The web client keeps a 0.3 s jitter buffer before it starts scheduling (audio.js); this does the
 * same and drops the backlog past 2 s instead of letting latency spiral.
 */
class AudioOut(private val level: Float) {

    private companion object {
        const val RATE = 24_000
        const val MAX_BUFFERED = RATE * 2
        const val PREBUFFER = (RATE * 0.3).toInt()
    }

    private var track: AudioTrack? = null
    private val queue = ConcurrentLinkedQueue<ByteArray>()
    private val queued = AtomicInteger(0)
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null

    fun start(): Boolean {
        if (running.get()) return true
        val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return false
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(min, 8192) * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        if (t.state != AudioTrack.STATE_INITIALIZED) {
            t.release()
            return false
        }
        t.setVolume(level)
        t.play()
        track = t
        queue.clear()
        queued.set(0)
        running.set(true)
        thread = Thread({ pump(t) }, "cy35-audio").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
        return true
    }

    private fun pump(t: AudioTrack) {
        while (running.get()) {
            val block = queue.poll()
            if (block == null) {
                Thread.sleep(8)
                continue
            }
            queued.addAndGet(-block.size)
            try {
                t.write(block, 0, block.size)
            } catch (_: IllegalStateException) {
                break
            }
        }
    }

    /** Feeds one PCM block from the stream; the prebuffer decides when playback begins. */
    fun feed(pcm: ByteArray) {
        if (!running.get()) return
        if (queued.get() + pcm.size > MAX_BUFFERED) {
            // Stall recovery: drop everything already queued and re-prebuffer.
            queue.clear()
            queued.set(0)
        }
        queue.add(pcm)
        queued.addAndGet(pcm.size)
    }

    fun setLevel(v: Float) = track?.setVolume(v.coerceIn(0f, 1f))

    fun bufferedMs(): Int = queued.get() / 2 * 1000 / RATE

    fun ready(): Boolean = running.get() && queued.get() >= PREBUFFER

    fun stop() {
        running.set(false)
        thread?.join(400)
        thread = null
        track?.let {
            runCatching { it.stop() }
            it.release()
        }
        track = null
        queue.clear()
        queued.set(0)
    }
}
