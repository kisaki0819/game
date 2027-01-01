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

enum class BgmMode {
    NONE,
    LOBBY_CASUAL,
    BATTLE_TENSE,
    BOSS
}

/**
 * Unified crash-proof Background Music (BGM) player supporting:
 * - 3 cozy melodic chiptune/music-box Lobby Casual themes (星夜营火 / 像素酒馆微风 / 水晶圣所小夜曲)
 * - 3 driving urgent dungeon synth Normal Battle themes (幽影回廊突袭 / 霓虹废墟追击 / 星塔深处警戒)
 * - 3 high-energy Boss chiptune-rock themes (or player-imported SAF custom Boss audio files)
 */
class BossBgmPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val released = AtomicBoolean(false)
    private val playing = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    @Volatile var currentMode: BgmMode = BgmMode.NONE
        private set
    @Volatile private var currentTrackIdx: Int = 0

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

    private val lobbyThemeNames = listOf(
        "星夜营火",
        "像素酒馆微风",
        "水晶圣所小夜曲"
    )
    private val battleThemeNames = listOf(
        "幽影回廊突袭",
        "霓虹废墟追击",
        "星塔深处警戒"
    )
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

    /** Switches cleanly to any BgmMode (LOBBY_CASUAL / BATTLE_TENSE / BOSS) or stops on NONE. */
    fun playMode(mode: BgmMode, trackIndex: Int? = null) {
        if (mode == BgmMode.NONE) {
            stopBgm()
            return
        }
        val urisToTry: List<String>
        val myToken: Int
        synchronized(lock) {
            if (released.get()) return
            if (currentMode == mode && playing.get() && trackIndex == null) {
                paused.set(false)
                val vol = effectiveVolume()
                runCatching {
                    mediaPlayer?.let { mp ->
                        mp.setVolume(vol, vol)
                        if (!mp.isPlaying) mp.start()
                    }
                }
                return
            }
            stopInternalLocked()
            currentMode = mode
            playing.set(true)
            paused.set(false)
            myToken = sessionToken.incrementAndGet()

            if (mode == BgmMode.BOSS) {
                urisToTry = customTrackUris.shuffled(Random.Default)
                if (urisToTry.isEmpty()) {
                    val idx = (trackIndex ?: Random.nextInt(builtInThemeNames.size)).mod(builtInThemeNames.size)
                    currentTrackIdx = idx
                    currentTrackTitle = builtInThemeNames[idx]
                    startProceduralTheme(mode, idx)
                    return
                }
                currentTrackTitle = "自定义 Boss BGM"
            } else {
                val names = if (mode == BgmMode.LOBBY_CASUAL) lobbyThemeNames else battleThemeNames
                val idx = (trackIndex ?: Random.nextInt(names.size)).mod(names.size)
                currentTrackIdx = idx
                currentTrackTitle = names[idx]
                startProceduralTheme(mode, idx)
                return
            }
        }

        // Load and prepare MediaPlayer off the Main thread to prevent UI jank/ANR.
        Thread({
            for (rawUri in urisToTry) {
                if (released.get() || sessionToken.get() != myToken || !playing.get()) return@Thread
                if (tryStartMediaPlayerAsync(rawUri, myToken)) {
                    return@Thread
                }
            }
            synchronized(lock) {
                if (released.get() || sessionToken.get() != myToken || !playing.get()) return@synchronized
                val idx = Random.nextInt(builtInThemeNames.size)
                currentTrackIdx = idx
                currentTrackTitle = builtInThemeNames[idx]
                startProceduralTheme(BgmMode.BOSS, idx)
            }
        }, "spire-boss-bgm-loader").apply { isDaemon = true }.start()
    }

    /** Cycles to the next track inside the active BGM mode. */
    fun nextTrack() {
        val mode = synchronized(lock) { currentMode }
        if (mode == BgmMode.NONE) return
        val nextIdx = (currentTrackIdx + 1) % 3
        playMode(mode, nextIdx)
    }

    /** Starts a randomly selected Boss BGM if not already active. */
    fun startBossBgm() {
        playMode(BgmMode.BOSS)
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
            if (released.get() || !playing.get()) return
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
        stopBgm()
    }

    fun stopBgm() {
        synchronized(lock) {
            if (!playing.compareAndSet(true, false) && currentMode == BgmMode.NONE) return
            currentMode = BgmMode.NONE
            currentTrackTitle = null
            stopInternalLocked()
        }
    }

    fun release() {
        synchronized(lock) {
            if (!released.compareAndSet(false, true)) return
            playing.set(false)
            currentMode = BgmMode.NONE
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
                if (released.get() || sessionToken.get() != token || !playing.get()) {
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

    private fun startProceduralTheme(mode: BgmMode, themeIdx: Int) {
        activeSynthStopToken?.set(true)
        val token = AtomicBoolean(false)
        activeSynthStopToken = token
        val t = Thread({ runProceduralLoop(mode, themeIdx, token) }, "spire-bgm-synth").apply {
            isDaemon = true
        }
        synthThread = t
        t.start()
    }

    private fun runProceduralLoop(mode: BgmMode, themeIdx: Int, stopToken: AtomicBoolean) {
        val sampleRate = 22050
        val loopPcm = when (mode) {
            BgmMode.LOBBY_CASUAL -> synthLobbyCasualLoop(themeIdx, sampleRate)
            BgmMode.BATTLE_TENSE -> synthBattleTenseLoop(themeIdx, sampleRate)
            else -> synthBossThemeLoop(themeIdx, sampleRate)
        }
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

            while (!released.get() && !stopToken.get() && playing.get()) {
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

                val modeGain = when (mode) {
                    BgmMode.LOBBY_CASUAL -> 0.44f
                    BgmMode.BATTLE_TENSE -> 0.50f
                    else -> 0.55f
                }
                val vol = effectiveVolume() * modeGain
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
     * Warm, cozy, melodic 8-bar music-box/chiptune casual loops for the out-of-run Spire Camp Lobby.
     */
    private fun synthLobbyCasualLoop(themeIdx: Int, sampleRate: Int): ShortArray {
        val stepDur = when (themeIdx) {
            0 -> 0.245f // ~92 BPM campfire lullaby
            1 -> 0.220f // ~102 BPM pixel tavern breeze
            else -> 0.265f // ~86 BPM crystal sanctum serenade
        }
        val totalSteps = 64
        val totalSamples = (totalSteps * stepDur * sampleRate).toInt()
        val chords = when (themeIdx) {
            0 -> arrayOf(
                floatArrayOf(261.63f, 329.63f, 392.00f), // C
                floatArrayOf(220.00f, 261.63f, 329.63f), // Am
                floatArrayOf(174.61f, 220.00f, 261.63f), // F
                floatArrayOf(196.00f, 246.94f, 293.66f)  // G
            )
            1 -> arrayOf(
                floatArrayOf(293.66f, 369.99f, 440.00f), // D
                floatArrayOf(246.94f, 293.66f, 369.99f), // Bm
                floatArrayOf(196.00f, 246.94f, 293.66f), // G
                floatArrayOf(220.00f, 277.18f, 329.63f)  // A
            )
            else -> arrayOf(
                floatArrayOf(220.00f, 261.63f, 329.63f), // Am
                floatArrayOf(174.61f, 220.00f, 261.63f), // F
                floatArrayOf(261.63f, 329.63f, 392.00f), // C
                floatArrayOf(196.00f, 246.94f, 293.66f)  // G
            )
        }
        val melody = when (themeIdx) {
            0 -> floatArrayOf(
                523.25f, 0f, 659.25f, 587.33f, 523.25f, 0f, 392.00f, 0f,
                440.00f, 0f, 523.25f, 493.88f, 440.00f, 0f, 329.63f, 0f,
                349.23f, 440.00f, 523.25f, 0f, 440.00f, 0f, 392.00f, 0f,
                392.00f, 493.88f, 587.33f, 523.25f, 493.88f, 0f, 0f, 0f
            )
            1 -> floatArrayOf(
                587.33f, 659.25f, 739.99f, 0f, 880.00f, 0f, 739.99f, 659.25f,
                587.33f, 0f, 493.88f, 0f, 587.33f, 659.25f, 587.33f, 0f,
                392.00f, 493.88f, 587.33f, 0f, 659.25f, 0f, 587.33f, 493.88f,
                440.00f, 554.37f, 659.25f, 0f, 554.37f, 0f, 440.00f, 0f
            )
            else -> floatArrayOf(
                659.25f, 0f, 523.25f, 0f, 440.00f, 523.25f, 659.25f, 0f,
                698.46f, 0f, 523.25f, 0f, 440.00f, 0f, 349.23f, 0f,
                783.99f, 0f, 659.25f, 0f, 523.25f, 659.25f, 783.99f, 0f,
                587.33f, 0f, 493.88f, 440.00f, 392.00f, 0f, 0f, 0f
            )
        }
        return ShortArray(totalSamples) { i ->
            val t = i.toFloat() / sampleRate
            val step = ((t / stepDur).toInt()).coerceIn(0, totalSteps - 1)
            val localT = t - step * stepDur
            val barIdx = (step / 8) % chords.size
            val chord = chords[barIdx]
            val chordPos = step % 8

            // Warm plucked harp arpeggio
            val harpFreq = chord[chordPos % chord.size] * 2f
            val harpEnv = exp(-localT * 5.2f)
            val harp = (sin(2.0 * PI * harpFreq * t) * 0.65 + sin(2.0 * PI * harpFreq * 2.0 * t) * 0.14).toFloat() * harpEnv * 0.28f

            // Soft sustained warm bass pad
            val barLocal = t - (step / 8) * 8 * stepDur
            val padFreq = chord[0] * 0.5f
            val pad = (sin(2.0 * PI * padFreq * t) * 0.72 + sin(2.0 * PI * chord[2] * 0.5f * t) * 0.28).toFloat() * exp(-barLocal * 0.85f) * 0.34f

            // Gentle music-box bell melody
            val melFreq = melody[step % melody.size]
            val mel = if (melFreq > 0f) {
                (sin(2.0 * PI * melFreq * t) * 0.70 + sin(2.0 * PI * melFreq * 2.0 * t) * 0.22 + sin(2.0 * PI * melFreq * 3.0 * t) * 0.08).toFloat() *
                    exp(-localT * 4.5f) * 0.38f
            } else 0f

            ((harp + pad + mel) * 21000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /**
     * Driving, tense dungeon-combat synth loops for normal non-boss combat waves (128–140 BPM).
     */
    private fun synthBattleTenseLoop(themeIdx: Int, sampleRate: Int): ShortArray {
        val stepDur = when (themeIdx) {
            0 -> 0.175f // ~132 BPM stealth corridor dash
            1 -> 0.165f // ~140 BPM neon ruins pursuit
            else -> 0.185f // ~128 BPM deep spire alert
        }
        val totalSteps = 32
        val totalSamples = (totalSteps * stepDur * sampleRate).toInt()
        val bass = when (themeIdx) {
            0 -> floatArrayOf(110f, 110f, 123.47f, 110f, 98f, 98f, 130.81f, 110f)
            1 -> floatArrayOf(130.81f, 130.81f, 146.83f, 130.81f, 116.54f, 116.54f, 155.56f, 146.83f)
            else -> floatArrayOf(98f, 98f, 110f, 98f, 87.31f, 98f, 116.54f, 110f)
        }
        val lead = when (themeIdx) {
            0 -> floatArrayOf(
                329.63f, 0f, 392f, 440f, 392f, 329.63f, 293.66f, 329.63f,
                440f, 0f, 523.25f, 493.88f, 440f, 392f, 329.63f, 293.66f
            )
            1 -> floatArrayOf(
                392f, 466.16f, 523.25f, 0f, 587.33f, 523.25f, 466.16f, 392f,
                523.25f, 587.33f, 622.25f, 587.33f, 523.25f, 466.16f, 392f, 349.23f
            )
            else -> floatArrayOf(
                293.66f, 349.23f, 440f, 392f, 349.23f, 329.63f, 293.66f, 0f,
                392f, 440f, 466.16f, 440f, 392f, 349.23f, 329.63f, 293.66f
            )
        }
        val rng = Random(themeIdx * 131 + 29)
        return ShortArray(totalSamples) { i ->
            val t = i.toFloat() / sampleRate
            val step = ((t / stepDur).toInt()).coerceIn(0, totalSteps - 1)
            val localT = t - step * stepDur

            val bFreq = bass[(step / 2) % bass.size]
            val bPulse = if (sin(2.0 * PI * bFreq * t) >= 0.0) 0.55f else -0.55f
            val bassEnv = if (step % 2 == 0) exp(-localT * 7.5f) else exp(-localT * 11f) * 0.72f
            val bassSig = bPulse * bassEnv * 0.42f

            val lFreq = lead[step % lead.size]
            val leadSig = if (lFreq > 0f) {
                (sin(2.0 * PI * lFreq * t) * 0.62 + sin(2.0 * PI * lFreq * 2.0 * t) * 0.24).toFloat() *
                    exp(-localT * 9.5f) * 0.34f
            } else 0f

            val perc = when {
                step % 4 == 0 -> sin(2.0 * PI * (110f * exp(-localT * 26f) + 46f) * localT).toFloat() * exp(-localT * 19f) * 0.46f
                step % 4 == 2 -> (rng.nextFloat() * 2f - 1f) * exp(-localT * 42f) * 0.22f
                step % 2 == 1 -> (rng.nextFloat() * 2f - 1f) * exp(-localT * 68f) * 0.12f
                else -> 0f
            }

            ((bassSig + leadSig + perc) * 21500f).toInt().coerceIn(-32767, 32767).toShort()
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
