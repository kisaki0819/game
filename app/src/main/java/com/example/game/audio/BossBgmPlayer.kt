package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dedicated Boss Fight Background Music (BGM) player.
 *
 * Priority order when a Boss appears:
 * 1. If the player has imported custom Boss BGM audio files (via Settings SAF zero-permission picker),
 *    picks one at random and loops it via Android MediaPlayer.
 * 2. Otherwise (or if a custom URI cannot be opened), seamlessly plays one of 3 built-in high-energy
 *    procedural chiptune-rock Boss themes on a low-overhead looping AudioTrack with dead-track recovery.
 */
class BossBgmPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val released = AtomicBoolean(false)
    private val playingBoss = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)

    @Volatile var masterVolume: Float = 0.85f
    @Volatile var bgmVolume: Float = 0.72f
    @Volatile var customTrackUris: List<String> = emptyList()
    @Volatile var currentTrackTitle: String? = null
        private set

    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var synthThread: Thread? = null
    private var activeSynthStopToken: AtomicBoolean? = null
    private val sessionToken = AtomicInteger(0)

    private val builtInThemeNames = listOf(
        "血月狂想曲",
        "星界终焉曲",
        "虚空机甲交响"
    )

    private fun effectiveVolume(): Float {
        if (released.get() || paused.get()) return 0f
        return (masterVolume.coerceIn(0f, 1f) * bgmVolume.coerceIn(0f, 1f)).coerceIn(0f, 1f)
    }

    fun updateVolume(master: Float, bgm: Float) {
        masterVolume = master.coerceIn(0f, 1f)
        bgmVolume = bgm.coerceIn(0f, 1f)
        val vol = effectiveVolume()
        synchronized(lock) {
            runCatching { mediaPlayer?.setVolume(vol, vol) }
        }
    }

    /** Starts a randomly selected Boss BGM if not already active. */
    fun startBossBgm() {
        val urisToTry: List<String>
        val myToken: Int
        synchronized(lock) {
            if (released.get()) return
            if (!playingBoss.compareAndSet(false, true)) return
            myToken = sessionToken.incrementAndGet()
            urisToTry = customTrackUris.shuffled(Random.Default)
            if (urisToTry.isEmpty()) {
                val themeIdx = Random.nextInt(builtInThemeNames.size)
                currentTrackTitle = builtInThemeNames[themeIdx]
                startProceduralTheme(themeIdx)
                return
            }
            currentTrackTitle = "自定义 Boss BGM"
        }

        // Load and prepare MediaPlayer off the Main thread to prevent UI jank/ANR.
        Thread({
            for (rawUri in urisToTry) {
                if (released.get() || sessionToken.get() != myToken || !playingBoss.get()) return@Thread
                if (tryStartMediaPlayerAsync(rawUri, myToken)) {
                    return@Thread
                }
            }
            synchronized(lock) {
                if (released.get() || sessionToken.get() != myToken || !playingBoss.get()) return@synchronized
                val themeIdx = Random.nextInt(builtInThemeNames.size)
                currentTrackTitle = builtInThemeNames[themeIdx]
                startProceduralTheme(themeIdx)
            }
        }, "spire-boss-bgm-loader").apply { isDaemon = true }.start()
    }

    fun pauseBgm() {
        synchronized(lock) {
            paused.set(true)
            runCatching {
                if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
            }
        }
    }

    fun resumeBgm() {
        synchronized(lock) {
            if (released.get() || !playingBoss.get()) return
            paused.set(false)
            val vol = effectiveVolume()
            runCatching {
                mediaPlayer?.let { mp ->
                    mp.setVolume(vol, vol)
                    if (!mp.isPlaying) mp.start()
                }
            }
        }
    }

    fun stopBossBgm() {
        synchronized(lock) {
            if (!playingBoss.compareAndSet(true, false)) return
            currentTrackTitle = null
            stopInternalLocked()
        }
    }

    fun release() {
        synchronized(lock) {
            if (!released.compareAndSet(false, true)) return
            playingBoss.set(false)
            currentTrackTitle = null
            stopInternalLocked()
        }
    }

    private fun stopInternalLocked() {
        sessionToken.incrementAndGet()
        activeSynthStopToken?.set(true)
        activeSynthStopToken = null
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        synthThread?.interrupt()
        synthThread = null
    }

    private fun tryStartMediaPlayerAsync(rawUri: String, token: Int): Boolean {
        var mp: MediaPlayer? = null
        return try {
            val uri = Uri.parse(rawUri)
            val created = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(appContext, uri)
                isLooping = true
                prepare()
            }
            mp = created
            synchronized(lock) {
                if (released.get() || sessionToken.get() != token || !playingBoss.get()) {
                    runCatching { created.release() }
                    return true
                }
                mediaPlayer = created
                val vol = effectiveVolume()
                runCatching { created.setVolume(vol, vol) }
                if (!paused.get()) {
                    runCatching { created.start() }
                }
            }
            true
        } catch (_: Throwable) {
            runCatching { mp?.release() }
            false
        }
    }

    private fun startProceduralTheme(themeIdx: Int) {
        activeSynthStopToken?.set(true)
        val token = AtomicBoolean(false)
        activeSynthStopToken = token
        val t = Thread({ runProceduralLoop(themeIdx, token) }, "spire-boss-bgm").apply {
            isDaemon = true
        }
        synthThread = t
        t.start()
    }

    private fun runProceduralLoop(themeIdx: Int, stopToken: AtomicBoolean) {
        val sampleRate = 22050
        val loopPcm = synthBossThemeLoop(themeIdx, sampleRate)
        val chunkSamples = 1024
        val outBuf = ShortArray(chunkSamples)
        var cursor = 0
        var track: AudioTrack? = null
        var consecutiveZeroWrites = 0

        try {
            val minBuf = runCatching {
                AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }.getOrDefault(-1)
            if (minBuf <= 0) return
            val bufferBytes = maxOf(minBuf * 2, chunkSamples * 8)

            while (!released.get() && !stopToken.get() && playingBoss.get()) {
                if (paused.get() || effectiveVolume() <= 0.005f) {
                    runCatching {
                        val t = track
                        if (t != null && t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            t.pause()
                            t.flush()
                        }
                    }
                    runCatching { Thread.sleep(80L) }
                    continue
                }

                val existing = track
                if (existing == null || runCatching { existing.state != AudioTrack.STATE_INITIALIZED }.getOrDefault(true)) {
                    runCatching { existing?.release() }
                    track = runCatching {
                        AudioTrack.Builder()
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            .setAudioFormat(
                                AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(sampleRate)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build()
                            )
                            .setTransferMode(AudioTrack.MODE_STREAM)
                            .setBufferSizeInBytes(bufferBytes)
                            .build()
                    }.getOrNull()
                    val created = track
                    if (created == null || created.state != AudioTrack.STATE_INITIALIZED) {
                        runCatching { created?.release() }
                        track = null
                        runCatching { Thread.sleep(150L) }
                        continue
                    }
                }

                val activeTrack = track ?: continue
                if (runCatching { activeTrack.playState != AudioTrack.PLAYSTATE_PLAYING }.getOrDefault(true)) {
                    val ok = runCatching { activeTrack.play() }.isSuccess
                    if (!ok) {
                        runCatching { activeTrack.release() }
                        track = null
                        runCatching { Thread.sleep(100L) }
                        continue
                    }
                }

                val vol = effectiveVolume() * 0.55f
                var nextCursor = cursor
                for (i in 0 until chunkSamples) {
                    outBuf[i] = (loopPcm[nextCursor] * vol).toInt().coerceIn(-32767, 32767).toShort()
                    nextCursor++
                    if (nextCursor >= loopPcm.size) nextCursor = 0
                }

                val written = runCatching { activeTrack.write(outBuf, 0, chunkSamples) }.getOrDefault(-1)
                if (written < 0) {
                    runCatching { activeTrack.release() }
                    track = null
                    consecutiveZeroWrites = 0
                    runCatching { Thread.sleep(60L) }
                } else if (written == 0) {
                    consecutiveZeroWrites++
                    if (consecutiveZeroWrites >= 8) {
                        runCatching { activeTrack.release() }
                        track = null
                        consecutiveZeroWrites = 0
                    }
                    runCatching { Thread.sleep(16L) }
                } else {
                    consecutiveZeroWrites = 0
                    cursor = nextCursor
                }
            }
        } catch (_: Throwable) {
            // Safe in headless/Robolectric environments
        } finally {
            val t = track
            if (t != null) {
                runCatching {
                    if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        t.pause()
                        t.flush()
                        t.stop()
                    }
                }
                runCatching { t.release() }
            }
        }
    }

    /**
     * Synthesizes a tight, high-energy 16-bit chiptune-rock Boss BGM loop (~5.3s seamless 16-beat bar)
     * with driving bassline, arpeggiated anime-action lead, and kick/snare pulse.
     */
    private fun synthBossThemeLoop(themeIdx: Int, sampleRate: Int): ShortArray {
        val stepDur = when (themeIdx) {
            0 -> 0.145f // 155 BPM urgent crimson rhythm
            1 -> 0.135f // 166 BPM astral speed
            else -> 0.155f // 145 BPM heavy mecha march
        }
        val totalSteps = 32
        val totalSamples = (totalSteps * stepDur * sampleRate).toInt()

        val bassNotes = when (themeIdx) {
            0 -> floatArrayOf(110f, 110f, 130.81f, 110f, 98f, 98f, 116.54f, 130.81f) // A minor
            1 -> floatArrayOf(146.83f, 146.83f, 174.61f, 164.81f, 130.81f, 130.81f, 146.83f, 196f) // D minor
            else -> floatArrayOf(82.41f, 82.41f, 98f, 110f, 92.5f, 92.5f, 110f, 123.47f) // E phrygian
        }
        val leadPattern = when (themeIdx) {
            0 -> floatArrayOf(
                440f, 523.25f, 659.25f, 587.33f, 523.25f, 659.25f, 783.99f, 659.25f,
                392f, 493.88f, 587.33f, 523.25f, 440f, 523.25f, 659.25f, 880f
            )
            1 -> floatArrayOf(
                587.33f, 698.46f, 880f, 783.99f, 698.46f, 659.25f, 587.33f, 523.25f,
                587.33f, 783.99f, 880f, 1046.5f, 880f, 783.99f, 698.46f, 659.25f
            )
            else -> floatArrayOf(
                329.63f, 392f, 493.88f, 440f, 392f, 329.63f, 349.23f, 392f,
                493.88f, 587.33f, 659.25f, 587.33f, 493.88f, 440f, 392f, 329.63f
            )
        }
        val rng = Random(themeIdx * 77 + 13)
        return ShortArray(totalSamples) { i ->
            val t = i.toFloat() / sampleRate
            val step = ((t / stepDur).toInt()).coerceIn(0, totalSteps - 1)
            val localT = t - step * stepDur

            val bassFreq = bassNotes[(step / 2) % bassNotes.size]
            val leadFreq = leadPattern[step % leadPattern.size]

            // Punchy square-ish chiptune bass
            val bassPhase = sin(2.0 * PI * bassFreq * t).toFloat()
            val bass = (if (bassPhase >= 0f) 0.65f else -0.65f) * exp(-localT * 6.5f) * 0.42f

            // Crisp anime-synth lead with harmonic overtone
            val leadEnv = exp(-localT * 8.0f)
            val leadWave = (sin(2.0 * PI * leadFreq * t) * 0.65 + sin(2.0 * PI * leadFreq * 2.0 * t) * 0.28).toFloat()
            val lead = leadWave * leadEnv * 0.38f

            // Kick on even beats, crisp hi-hat/snare on odd beats
            val drum = when {
                step % 4 == 0 -> sin(2.0 * PI * (125f * exp(-localT * 28f) + 42f) * localT).toFloat() * exp(-localT * 18f) * 0.55f
                step % 4 == 2 -> (rng.nextFloat() * 2f - 1f) * exp(-localT * 32f) * 0.32f
                else -> (rng.nextFloat() * 2f - 1f) * exp(-localT * 58f) * 0.14f
            }

            ((bass + lead + drum) * 23000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
