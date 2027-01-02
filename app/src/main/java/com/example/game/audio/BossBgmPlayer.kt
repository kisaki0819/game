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
import kotlin.math.tanh
import kotlin.random.Random

enum class BgmMode {
    NONE,
    LOBBY_CASUAL,
    BATTLE_TENSE,
    BOSS
}

/**
 * Multi-genre acoustic & orchestral procedural Background Music (BGM) player:
 * - 4 Lobby Casual genres: Folk Acoustic Guitar / Celtic Harp Waltz / Soft Grand Piano / Jazz Marimba
 * - 4 Battle Tense genres: Orchestral Strings / Japanese Taiko & Shamisen / Noir Jazz Bass / Celtic War March
 * - 4 Boss Epic genres: Gothic Pipe Organ / Symphonic Blood Moon / Japanese Epic Showdown / Celestial Choir
 *
 * Uses Karplus-Strong plucked strings, filtered vibrato strings, breathy woodwinds, upright piano harmonics,
 * cathedral organ, deep timpani/taiko drums, and a warm low-pass master bus + soft tanh limiter
 * (zero harsh square-wave chiptune buzzing).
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
        "星夜营火·民谣吉他",
        "翡翠酒馆·凯尔特竖琴",
        "月光庭院·柔情钢琴",
        "晨风小镇·爵士木琴"
    )
    private val battleThemeNames = listOf(
        "疾风猎刃·交响弦乐",
        "赤炎战鼓·和风太鼓",
        "暗夜潜行·爵士贝斯",
        "星塔行军·凯尔特战歌"
    )
    private val builtInThemeNames = listOf(
        "圣殿终焉·哥特管风琴",
        "血月狂澜·交响史诗",
        "苍穹裁决·和风决战",
        "星神降临·天界圣咏"
    )

    private fun builtInNamesFor(mode: BgmMode): List<String> = when (mode) {
        BgmMode.LOBBY_CASUAL -> lobbyThemeNames
        BgmMode.BATTLE_TENSE -> battleThemeNames
        BgmMode.BOSS -> builtInThemeNames
        BgmMode.NONE -> emptyList()
    }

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
                val names = builtInNamesFor(mode)
                val idx = (trackIndex ?: Random.nextInt(names.size)).mod(names.size)
                currentTrackIdx = idx
                currentTrackTitle = names[idx]
                startProceduralTheme(mode, idx)
                return
            }
        }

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

    /** Cycles cleanly through every track in the active BGM mode. */
    fun nextTrack() {
        val mode = synchronized(lock) { currentMode }
        val names = builtInNamesFor(mode)
        if (names.isEmpty()) return
        val nextIdx = (currentTrackIdx + 1) % names.size
        playMode(mode, nextIdx)
    }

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
            BgmMode.LOBBY_CASUAL -> synthLobbyTrack(themeIdx.mod(4), sampleRate)
            BgmMode.BATTLE_TENSE -> synthBattleTrack(themeIdx.mod(4), sampleRate)
            else -> synthBossTrack(themeIdx.mod(4), sampleRate)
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
                    BgmMode.LOBBY_CASUAL -> 0.48f
                    BgmMode.BATTLE_TENSE -> 0.54f
                    else -> 0.58f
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

    // ==================== Reusable Acoustic & Orchestral Instrument Primitives ====================

    /** Karplus-Strong plucked string (acoustic guitar, Celtic harp, lute, shamisen). */
    private fun addPluck(
        buf: FloatArray,
        startIdx: Int,
        freq: Float,
        durSec: Float,
        amp: Float,
        sampleRate: Int,
        damp: Float,
        rng: Random,
        wrap: Boolean = true
    ) {
        if (freq <= 30f || amp <= 0.001f) return
        val period = (sampleRate / freq).toInt().coerceIn(4, 1200)
        val line = FloatArray(period) { (rng.nextFloat() * 2f - 1f) * 0.85f }
        // Gentle initial low-pass so nylon/harp plucks sound woody, not buzzy
        var prevInit = 0f
        for (k in line.indices) {
            prevInit += (line[k] - prevInit) * 0.45f
            line[k] = prevInit
        }
        val len = (durSec * sampleRate).toInt()
        var pos = 0
        for (i in 0 until len) {
            val next = (pos + 1) % period
            val sample = line[pos]
            val filtered = (sample + line[next]) * 0.5f * damp
            line[pos] = filtered
            pos = next
            val t = i.toFloat() / sampleRate
            val env = exp(-t * (1.8f / durSec.coerceAtLeast(0.15f)))
            val idx = if (wrap) (startIdx + i) % buf.size else startIdx + i
            if (idx in buf.indices) {
                buf[idx] += sample * amp * env
            }
        }
    }

    /** Upright/grand piano note with soft hammer attack & natural harmonic decay. */
    private fun addPiano(
        buf: FloatArray,
        startIdx: Int,
        freq: Float,
        durSec: Float,
        amp: Float,
        sampleRate: Int
    ) {
        if (freq <= 30f) return
        val len = (durSec * sampleRate).toInt()
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val atk = (t / 0.007f).coerceIn(0f, 1f)
            val e1 = exp(-t * 2.1f)
            val e2 = exp(-t * 4.0f)
            val e3 = exp(-t * 6.5f)
            val w = (sin(2.0 * PI * freq * t) * 0.68 * e1 +
                sin(2.0 * PI * freq * 2.0 * t) * 0.24 * e2 +
                sin(2.0 * PI * freq * 3.0 * t) * 0.09 * e3).toFloat()
            val idx = (startIdx + i) % buf.size
            buf[idx] += w * atk * amp
        }
    }

    /** Warm marimba / wooden vibraphone tone. */
    private fun addMarimba(
        buf: FloatArray,
        startIdx: Int,
        freq: Float,
        durSec: Float,
        amp: Float,
        sampleRate: Int
    ) {
        if (freq <= 30f) return
        val len = (durSec * sampleRate).toInt()
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val atk = (t / 0.004f).coerceIn(0f, 1f)
            val w = (sin(2.0 * PI * freq * t) * 0.85 * exp(-t * 6.8f) +
                sin(2.0 * PI * freq * 3.98 * t) * 0.14 * exp(-t * 22f)).toFloat()
            val idx = (startIdx + i) % buf.size
            buf[idx] += w * atk * amp
        }
    }

    /** Lush detuned orchestral string / cello section pad with slow expressive vibrato. */
    private fun addStrings(
        buf: FloatArray,
        startIdx: Int,
        freq: Float,
        durSec: Float,
        amp: Float,
        sampleRate: Int
    ) {
        if (freq <= 30f) return
        val len = (durSec * sampleRate).toInt()
        val atkSec = (durSec * 0.18f).coerceIn(0.04f, 0.25f)
        val relSec = (durSec * 0.22f).coerceIn(0.05f, 0.30f)
        var phaseA = 0.0
        var phaseB = 0.0
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = when {
                t < atkSec -> t / atkSec
                t > durSec - relSec -> ((durSec - t) / relSec).coerceIn(0f, 1f)
                else -> 1f
            }
            val vib = 1.0 + 0.0035 * sin(2.0 * PI * 5.2 * t)
            phaseA += (2.0 * PI * freq * vib * 0.998) / sampleRate
            phaseB += (2.0 * PI * freq * vib * 1.002) / sampleRate
            val bow = (sin(phaseA) * 0.45 + sin(phaseB) * 0.45 +
                sin(phaseA * 2.0) * 0.16 + sin(phaseB * 3.0) * 0.07).toFloat()
            val idx = (startIdx + i) % buf.size
            buf[idx] += bow * env * amp
        }
    }

    /** Breathy Celtic flute / Japanese shakuhachi woodwind lead. */
    private fun addFlute(
        buf: FloatArray,
        startIdx: Int,
        freq: Float,
        durSec: Float,
        amp: Float,
        sampleRate: Int,
        rng: Random,
        breathAmt: Float = 0.08f
    ) {
        if (freq <= 30f) return
        val len = (durSec * sampleRate).toInt()
        var phase = 0.0
        var lp = 0f
        val atk = 0.035f
        val rel = (durSec * 0.28f).coerceIn(0.04f, 0.18f)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = when {
                t < atk -> t / atk
                t > durSec - rel -> ((durSec - t) / rel).coerceIn(0f, 1f)
                else -> 1f
            }
            val vib = 1.0 + 0.006 * sin(2.0 * PI * 5.4 * t) * (t / 0.12f).coerceIn(0f, 1f)
            phase += (2.0 * PI * freq * vib) / sampleRate
            val rawN = rng.nextFloat() * 2f - 1f
            lp += (rawN - lp) * 0.16f
            val tone = (sin(phase) * 0.80 + sin(phase * 2.0) * 0.14).toFloat() + lp * breathAmt
            val idx = (startIdx + i) % buf.size
            buf[idx] += tone * env * amp
        }
    }

    /** Cathedral Gothic pipe organ (rich harmonic stops, no harsh square wave). */
    private fun addPipeOrgan(
        buf: FloatArray,
        startIdx: Int,
        freq: Float,
        durSec: Float,
        amp: Float,
        sampleRate: Int
    ) {
        if (freq <= 30f) return
        val len = (durSec * sampleRate).toInt()
        val atk = 0.025f
        val rel = 0.075f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = when {
                t < atk -> t / atk
                t > durSec - rel -> ((durSec - t) / rel).coerceIn(0f, 1f)
                else -> 1f
            }
            val w = (sin(2.0 * PI * freq * 0.5 * t) * 0.34 +
                sin(2.0 * PI * freq * t) * 0.52 +
                sin(2.0 * PI * freq * 2.0 * t) * 0.24 +
                sin(2.0 * PI * freq * 3.0 * t) * 0.14 +
                sin(2.0 * PI * freq * 4.0 * t) * 0.07).toFloat()
            val idx = (startIdx + i) % buf.size
            buf[idx] += w * env * amp
        }
    }

    /** Deep resonant Taiko / Timpani war drum. */
    private fun addWarDrum(
        buf: FloatArray,
        startIdx: Int,
        baseHz: Float,
        durSec: Float,
        amp: Float,
        sampleRate: Int,
        rng: Random
    ) {
        val len = (durSec * sampleRate).toInt()
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * (6.2f / durSec.coerceAtLeast(0.18f)))
            val f = baseHz * (1.0f + 0.9f * exp(-t * 22f))
            val head = sin(2.0 * PI * f * t).toFloat()
            val raw = rng.nextFloat() * 2f - 1f
            lp += (raw - lp) * 0.18f
            val mallet = lp * exp(-t * 48f) * 0.55f
            val idx = (startIdx + i) % buf.size
            buf[idx] += (head * 0.90f + mallet) * env * amp
        }
    }

    /** Soft brushed snare / wooden shaker. */
    private fun addBrushPerc(
        buf: FloatArray,
        startIdx: Int,
        amp: Float,
        sampleRate: Int,
        rng: Random,
        cutoff: Float = 0.24f,
        decay: Float = 36f
    ) {
        val len = (0.09f * sampleRate).toInt()
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val raw = rng.nextFloat() * 2f - 1f
            lp += (raw - lp) * cutoff
            val idx = (startIdx + i) % buf.size
            buf[idx] += lp * exp(-t * decay) * amp
        }
    }

    /** Warm plucked upright jazz bass. */
    private fun addUprightBass(
        buf: FloatArray,
        startIdx: Int,
        freq: Float,
        durSec: Float,
        amp: Float,
        sampleRate: Int
    ) {
        val len = (durSec * sampleRate).toInt()
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val atk = (t / 0.010f).coerceIn(0f, 1f)
            val w = (sin(2.0 * PI * freq * t) * 0.85 * exp(-t * 3.8f) +
                sin(2.0 * PI * freq * 2.0 * t) * 0.20 * exp(-t * 9.0f)).toFloat()
            val idx = (startIdx + i) % buf.size
            buf[idx] += w * atk * amp
        }
    }

    /** Soft warm low-pass master bus + tanh limiter for zero clipping/harshness. */
    private fun finalizeMix(buf: FloatArray, lpAlpha: Float = 0.42f, gain: Float = 1.0f): ShortArray {
        var lp = 0f
        return ShortArray(buf.size) { i ->
            lp += (buf[i] - lp) * lpAlpha
            val shaped = tanh((lp * gain).toDouble()).toFloat()
            (shaped * 26500f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    // ==================== 4 Lobby Casual Multi-Genre Tracks ====================

    private fun synthLobbyTrack(idx: Int, sr: Int): ShortArray {
        val rng = Random(2000 + idx * 71)
        return when (idx) {
            0 -> { // 星夜营火·民谣吉他 (Fingerpicked acoustic guitar + warm flute)
                val stepDur = 0.27f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val chords = arrayOf(
                    floatArrayOf(130.81f, 196.00f, 261.63f, 329.63f), // C
                    floatArrayOf(110.00f, 164.81f, 220.00f, 261.63f), // Am
                    floatArrayOf(87.31f, 130.81f, 174.61f, 220.00f),  // F
                    floatArrayOf(98.00f, 146.83f, 196.00f, 246.94f)   // G
                )
                val fluteMel = floatArrayOf(
                    523.25f, 0f, 659.25f, 587.33f, 523.25f, 0f, 392.00f, 0f,
                    440.00f, 0f, 523.25f, 493.88f, 440.00f, 0f, 329.63f, 0f,
                    349.23f, 440.00f, 523.25f, 0f, 440.00f, 0f, 392.00f, 0f,
                    392.00f, 493.88f, 587.33f, 523.25f, 493.88f, 0f, 0f, 0f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val c = chords[(s / 8) % chords.size]
                    val pickIdx = intArrayOf(0, 2, 1, 3, 2, 1, 3, 2)[s % 8]
                    addPluck(buf, start, c[pickIdx] * (if (s % 8 == 0) 1f else 2f), 1.35f, if (s % 8 == 0) 0.42f else 0.24f, sr, 0.996f, rng)
                    if (s % 8 == 0) addStrings(buf, start, c[0], stepDur * 8f, 0.14f, sr)
                    val mf = fluteMel[s % fluteMel.size]
                    if (mf > 0f && s >= 16) addFlute(buf, start, mf, stepDur * 1.85f, 0.24f, sr, rng, breathAmt = 0.10f)
                    if (s % 4 == 2) addBrushPerc(buf, start, 0.05f, sr, rng, cutoff = 0.20f)
                }
                finalizeMix(buf, lpAlpha = 0.36f, gain = 1.05f)
            }
            1 -> { // 翡翠酒馆·凯尔特竖琴 (3/4 Celtic harp & lute waltz)
                val stepDur = 0.24f
                val steps = 48
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val chords = arrayOf(
                    floatArrayOf(146.83f, 220.00f, 293.66f, 369.99f), // D
                    floatArrayOf(123.47f, 185.00f, 246.94f, 293.66f), // Bm
                    floatArrayOf(98.00f, 146.83f, 196.00f, 246.94f),  // G
                    floatArrayOf(110.00f, 164.81f, 220.00f, 277.18f)  // A
                )
                val mel = floatArrayOf(
                    587.33f, 739.99f, 880.00f, 739.99f, 659.25f, 587.33f,
                    493.88f, 587.33f, 659.25f, 587.33f, 493.88f, 0f,
                    392.00f, 493.88f, 587.33f, 659.25f, 587.33f, 493.88f,
                    440.00f, 554.37f, 659.25f, 554.37f, 440.00f, 0f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val c = chords[(s / 6) % chords.size]
                    val beat = s % 6
                    if (beat == 0) {
                        addPluck(buf, start, c[0], 1.5f, 0.36f, sr, 0.9965f, rng)
                    } else if (beat == 2 || beat == 4) {
                        addPluck(buf, start, c[2], 0.9f, 0.20f, sr, 0.995f, rng)
                        addPluck(buf, start, c[3], 0.9f, 0.16f, sr, 0.995f, rng)
                    }
                    val mf = mel[s % mel.size]
                    if (mf > 0f) addFlute(buf, start, mf, stepDur * 1.45f, 0.24f, sr, rng, breathAmt = 0.08f)
                }
                finalizeMix(buf, lpAlpha = 0.40f, gain = 1.05f)
            }
            2 -> { // 月光庭院·柔情钢琴 (Warm grand piano & soft strings)
                val stepDur = 0.29f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val chords = arrayOf(
                    floatArrayOf(220.00f, 261.63f, 329.63f, 392.00f), // Am7
                    floatArrayOf(174.61f, 220.00f, 261.63f, 329.63f), // Fmaj7
                    floatArrayOf(130.81f, 196.00f, 246.94f, 329.63f), // Cmaj7
                    floatArrayOf(196.00f, 246.94f, 293.66f, 392.00f)  // G
                )
                val mel = floatArrayOf(
                    659.25f, 0f, 523.25f, 587.33f, 659.25f, 0f, 783.99f, 0f,
                    698.46f, 0f, 523.25f, 0f, 440.00f, 523.25f, 659.25f, 0f,
                    783.99f, 0f, 659.25f, 0f, 523.25f, 0f, 493.88f, 0f,
                    587.33f, 0f, 493.88f, 440.00f, 392.00f, 0f, 0f, 0f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val c = chords[(s / 8) % chords.size]
                    if (s % 8 == 0) {
                        addPiano(buf, start, c[0] * 0.5f, stepDur * 7.5f, 0.30f, sr)
                        addStrings(buf, start, c[0], stepDur * 8f, 0.16f, sr)
                        addStrings(buf, start, c[2], stepDur * 8f, 0.12f, sr)
                    }
                    if (s % 2 == 0) addPiano(buf, start, c[(s / 2) % c.size], 1.1f, 0.16f, sr)
                    val mf = mel[s % mel.size]
                    if (mf > 0f) addPiano(buf, start, mf, 1.45f, 0.28f, sr)
                }
                finalizeMix(buf, lpAlpha = 0.34f, gain = 1.08f)
            }
            else -> { // 晨风小镇·爵士木琴 (Swung marimba & upright bass)
                val stepDur = 0.22f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val bassLine = floatArrayOf(130.81f, 164.81f, 196.00f, 174.61f, 146.83f, 196.00f, 220.00f, 196.00f)
                val vibes = floatArrayOf(
                    523.25f, 0f, 659.25f, 0f, 783.99f, 739.99f, 659.25f, 0f,
                    587.33f, 0f, 493.88f, 0f, 440.00f, 493.88f, 523.25f, 0f,
                    349.23f, 0f, 440.00f, 0f, 523.25f, 0f, 659.25f, 587.33f,
                    493.88f, 0f, 587.33f, 0f, 523.25f, 0f, 0f, 0f
                )
                for (s in 0 until steps) {
                    val swing = if (s % 2 == 1) (stepDur * 0.14f * sr).toInt() else 0
                    val start = ((s * stepDur * sr).toInt() + swing) % buf.size
                    if (s % 4 == 0) addUprightBass(buf, start, bassLine[(s / 4) % bassLine.size], 0.8f, 0.38f, sr)
                    val mf = vibes[s % vibes.size]
                    if (mf > 0f) addMarimba(buf, start, mf, 0.65f, 0.34f, sr)
                    if (s % 2 == 1) addBrushPerc(buf, start, 0.08f, sr, rng, cutoff = 0.32f, decay = 42f)
                    if (s % 8 == 4) addPiano(buf, start, 329.63f, 0.45f, 0.12f, sr)
                }
                finalizeMix(buf, lpAlpha = 0.40f, gain = 1.1f)
            }
        }
    }

    // ==================== 4 Battle Tense Multi-Genre Tracks ====================

    private fun synthBattleTrack(idx: Int, sr: Int): ShortArray {
        val rng = Random(3000 + idx * 83)
        return when (idx) {
            0 -> { // 疾风猎刃·交响弦乐 (Staccato orchestral strings + timpani)
                val stepDur = 0.175f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val roots = floatArrayOf(110f, 110f, 98f, 98f, 87.31f, 87.31f, 123.47f, 130.81f)
                val ostinato = floatArrayOf(
                    220f, 261.63f, 329.63f, 261.63f, 220f, 329.63f, 392f, 329.63f,
                    196f, 246.94f, 293.66f, 246.94f, 196f, 293.66f, 349.23f, 293.66f
                )
                val melody = floatArrayOf(
                    440f, 0f, 523.25f, 659.25f, 587.33f, 523.25f, 440f, 0f,
                    392f, 0f, 440f, 493.88f, 523.25f, 493.88f, 440f, 392f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val r = roots[(s / 8) % roots.size]
                    if (s % 8 == 0) addStrings(buf, start, r, stepDur * 8f, 0.30f, sr)
                    addPluck(buf, start, ostinato[s % ostinato.size], 0.38f, 0.24f, sr, 0.990f, rng)
                    val mf = melody[(s / 2) % melody.size]
                    if (mf > 0f && s % 2 == 0) addStrings(buf, start, mf, stepDur * 1.9f, 0.24f, sr)
                    if (s % 4 == 0) addWarDrum(buf, start, 68f, 0.34f, 0.48f, sr, rng)
                    else if (s % 4 == 2) addBrushPerc(buf, start, 0.16f, sr, rng, cutoff = 0.28f, decay = 30f)
                }
                finalizeMix(buf, lpAlpha = 0.42f, gain = 1.1f)
            }
            1 -> { // 赤炎战鼓·和风太鼓 (Taiko drums + pentatonic shamisen + shakuhachi)
                val stepDur = 0.165f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                // Japanese In-Sen pentatonic scale (D, Eb, G, A, C)
                val shamisen = floatArrayOf(
                    293.66f, 293.66f, 311.13f, 293.66f, 392.00f, 0f, 440.00f, 392.00f,
                    293.66f, 392.00f, 440.00f, 523.25f, 440.00f, 392.00f, 311.13f, 293.66f
                )
                val flute = floatArrayOf(
                    587.33f, 0f, 0f, 622.25f, 587.33f, 0f, 440.00f, 0f,
                    523.25f, 0f, 587.33f, 0f, 440.00f, 392.00f, 293.66f, 0f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val sh = shamisen[s % shamisen.size]
                    if (sh > 0f) addPluck(buf, start, sh, 0.34f, 0.34f, sr, 0.991f, rng)
                    val ff = flute[(s / 2) % flute.size]
                    if (ff > 0f && s % 2 == 0) addFlute(buf, start, ff, stepDur * 2.2f, 0.25f, sr, rng, breathAmt = 0.16f)
                    when (s % 8) {
                        0, 3, 6 -> addWarDrum(buf, start, if (s % 8 == 0) 62f else 78f, 0.40f, 0.56f, sr, rng)
                        2, 5, 7 -> addBrushPerc(buf, start, 0.14f, sr, rng, cutoff = 0.36f, decay = 48f)
                    }
                }
                finalizeMix(buf, lpAlpha = 0.44f, gain = 1.08f)
            }
            2 -> { // 暗夜潜行·爵士贝斯 (Noir walking upright bass + moody piano + brush kit)
                val stepDur = 0.195f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val walk = floatArrayOf(
                    110f, 130.81f, 146.83f, 155.56f, 164.81f, 146.83f, 130.81f, 123.47f,
                    98f, 116.54f, 130.81f, 146.83f, 130.81f, 123.47f, 110f, 98f
                )
                val leads = floatArrayOf(
                    440f, 0f, 523.25f, 0f, 493.88f, 440f, 392f, 0f,
                    329.63f, 0f, 392f, 440f, 466.16f, 440f, 392f, 0f
                )
                for (s in 0 until steps) {
                    val swing = if (s % 2 == 1) (stepDur * 0.15f * sr).toInt() else 0
                    val start = ((s * stepDur * sr).toInt() + swing) % buf.size
                    if (s % 2 == 0) addUprightBass(buf, start, walk[(s / 2) % walk.size], 0.48f, 0.48f, sr)
                    val lf = leads[s % leads.size]
                    if (lf > 0f) addPiano(buf, start, lf, 0.75f, 0.24f, sr)
                    if (s % 4 == 0) addWarDrum(buf, start, 70f, 0.22f, 0.28f, sr, rng)
                    if (s % 2 == 1) addBrushPerc(buf, start, 0.15f, sr, rng, cutoff = 0.34f, decay = 38f)
                }
                finalizeMix(buf, lpAlpha = 0.38f, gain = 1.12f)
            }
            else -> { // 星塔行军·凯尔特战歌 (Galloping lute + martial drums + soaring flute)
                val stepDur = 0.17f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val roots = floatArrayOf(146.83f, 130.81f, 116.54f, 130.81f)
                val fluteLine = floatArrayOf(
                    587.33f, 523.25f, 587.33f, 698.46f, 659.25f, 587.33f, 523.25f, 440.00f,
                    523.25f, 587.33f, 659.25f, 783.99f, 698.46f, 659.25f, 587.33f, 0f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val r = roots[(s / 16) % roots.size]
                    if (s % 4 == 0 || s % 4 == 2 || s % 4 == 3) {
                        addPluck(buf, start, r * (if (s % 4 == 0) 1f else 1.5f), 0.32f, 0.26f, sr, 0.992f, rng)
                    }
                    val ff = fluteLine[(s / 2) % fluteLine.size]
                    if (ff > 0f && s % 2 == 0) addFlute(buf, start, ff, stepDur * 1.9f, 0.26f, sr, rng, breathAmt = 0.09f)
                    if (s % 8 == 0 || s % 8 == 4 || s % 8 == 6) addWarDrum(buf, start, 72f, 0.32f, 0.44f, sr, rng)
                    if (s % 4 == 2) addBrushPerc(buf, start, 0.14f, sr, rng, cutoff = 0.28f, decay = 32f)
                }
                finalizeMix(buf, lpAlpha = 0.42f, gain = 1.1f)
            }
        }
    }

    // ==================== 4 Epic Boss Multi-Genre Tracks ====================

    private fun synthBossTrack(idx: Int, sr: Int): ShortArray {
        val rng = Random(4000 + idx * 101)
        return when (idx) {
            0 -> { // 圣殿终焉·哥特管风琴 (Gothic pipe organ + choir strings + heavy timpani)
                val stepDur = 0.175f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val roots = floatArrayOf(110f, 116.54f, 146.83f, 103.83f) // A - Bb - Dm - G#
                val organArp = floatArrayOf(
                    220f, 261.63f, 329.63f, 440f, 329.63f, 261.63f, 220f, 329.63f,
                    233.08f, 293.66f, 349.23f, 466.16f, 349.23f, 293.66f, 233.08f, 349.23f
                )
                val melody = floatArrayOf(
                    440f, 0f, 523.25f, 493.88f, 440f, 392f, 415.30f, 0f,
                    440f, 0f, 587.33f, 523.25f, 493.88f, 440f, 659.25f, 0f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val r = roots[(s / 16) % roots.size]
                    if (s % 16 == 0) {
                        addPipeOrgan(buf, start, r, stepDur * 16f, 0.28f, sr)
                        addStrings(buf, start, r * 2f, stepDur * 16f, 0.18f, sr)
                    }
                    addPipeOrgan(buf, start, organArp[s % organArp.size], stepDur * 1.15f, 0.16f, sr)
                    val mf = melody[(s / 2) % melody.size]
                    if (mf > 0f && s % 2 == 0) addPipeOrgan(buf, start, mf, stepDur * 1.9f, 0.22f, sr)
                    if (s % 4 == 0) addWarDrum(buf, start, 56f, 0.44f, 0.56f, sr, rng)
                    if (s % 4 == 2) addBrushPerc(buf, start, 0.18f, sr, rng, cutoff = 0.24f, decay = 26f)
                }
                finalizeMix(buf, lpAlpha = 0.38f, gain = 1.05f)
            }
            1 -> { // 血月狂澜·交响史诗 (Urgent minor orchestral strings + timpani thunder)
                val stepDur = 0.15f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val bassNotes = floatArrayOf(146.83f, 130.81f, 116.54f, 110f)
                val lead = floatArrayOf(
                    587.33f, 698.46f, 880f, 783.99f, 698.46f, 659.25f, 587.33f, 523.25f,
                    587.33f, 783.99f, 880f, 1046.5f, 880f, 783.99f, 698.46f, 659.25f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val b = bassNotes[(s / 16) % bassNotes.size]
                    if (s % 8 == 0) addStrings(buf, start, b, stepDur * 8f, 0.32f, sr)
                    addPluck(buf, start, b * (if (s % 2 == 0) 2f else 3f), 0.28f, 0.22f, sr, 0.990f, rng)
                    val lf = lead[s % lead.size]
                    addStrings(buf, start, lf, stepDur * 1.4f, 0.22f, sr)
                    when (s % 4) {
                        0 -> addWarDrum(buf, start, 60f, 0.36f, 0.56f, sr, rng)
                        2 -> addWarDrum(buf, start, 78f, 0.26f, 0.34f, sr, rng)
                        else -> addBrushPerc(buf, start, 0.11f, sr, rng, cutoff = 0.32f, decay = 42f)
                    }
                }
                finalizeMix(buf, lpAlpha = 0.42f, gain = 1.08f)
            }
            2 -> { // 苍穹裁决·和风决战 (Thunderous taiko + frantic shamisen + soaring shakuhachi)
                val stepDur = 0.148f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val shamisen = floatArrayOf(
                    329.63f, 329.63f, 349.23f, 392.00f, 440.00f, 392.00f, 349.23f, 329.63f,
                    293.66f, 329.63f, 392.00f, 493.88f, 440.00f, 392.00f, 349.23f, 329.63f
                )
                val flute = floatArrayOf(
                    659.25f, 0f, 783.99f, 880.00f, 783.99f, 0f, 659.25f, 587.33f,
                    659.25f, 0f, 987.77f, 880.00f, 783.99f, 659.25f, 587.33f, 0f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    addPluck(buf, start, shamisen[s % shamisen.size], 0.26f, 0.35f, sr, 0.990f, rng)
                    val ff = flute[(s / 2) % flute.size]
                    if (ff > 0f && s % 2 == 0) addFlute(buf, start, ff, stepDur * 2.1f, 0.26f, sr, rng, breathAmt = 0.14f)
                    when (s % 8) {
                        0, 3, 5, 6 -> addWarDrum(buf, start, if (s % 8 == 0) 56f else 74f, 0.38f, 0.54f, sr, rng)
                        2, 4, 7 -> addBrushPerc(buf, start, 0.16f, sr, rng, cutoff = 0.34f, decay = 40f)
                    }
                }
                finalizeMix(buf, lpAlpha = 0.44f, gain = 1.06f)
            }
            else -> { // 星神降临·天界圣咏 (Sovereign Overlord celestial bells + deep cello + heroic march)
                val stepDur = 0.18f
                val steps = 64
                val buf = FloatArray((steps * stepDur * sr).toInt())
                val chords = arrayOf(
                    floatArrayOf(130.81f, 196.00f, 261.63f, 329.63f), // C
                    floatArrayOf(110.00f, 164.81f, 220.00f, 261.63f), // Am
                    floatArrayOf(146.83f, 220.00f, 293.66f, 349.23f), // Dm
                    floatArrayOf(98.00f, 146.83f, 196.00f, 293.66f)   // Gsus/G
                )
                val choirMel = floatArrayOf(
                    523.25f, 0f, 659.25f, 783.99f, 659.25f, 0f, 523.25f, 587.33f,
                    659.25f, 0f, 880.00f, 783.99f, 659.25f, 587.33f, 523.25f, 0f
                )
                for (s in 0 until steps) {
                    val start = (s * stepDur * sr).toInt()
                    val c = chords[(s / 16) % chords.size]
                    if (s % 16 == 0) {
                        addStrings(buf, start, c[0], stepDur * 16f, 0.28f, sr)
                        addStrings(buf, start, c[2], stepDur * 16f, 0.18f, sr)
                        addPipeOrgan(buf, start, c[1], stepDur * 16f, 0.12f, sr)
                    }
                    if (s % 2 == 0) addPiano(buf, start, c[(s / 2) % c.size] * 2f, 0.9f, 0.18f, sr)
                    val mf = choirMel[(s / 2) % choirMel.size]
                    if (mf > 0f && s % 2 == 0) addStrings(buf, start, mf, stepDur * 2.1f, 0.24f, sr)
                    if (s % 4 == 0) addWarDrum(buf, start, 58f, 0.44f, 0.50f, sr, rng)
                    if (s % 8 == 4) addBrushPerc(buf, start, 0.14f, sr, rng, cutoff = 0.26f, decay = 28f)
                }
                finalizeMix(buf, lpAlpha = 0.40f, gain = 1.06f)
            }
        }
    }
}
