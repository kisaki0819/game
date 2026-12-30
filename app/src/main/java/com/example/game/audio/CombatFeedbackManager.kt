package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

interface CombatFeedbackListener {
    fun onAttack(isMelee: Boolean)
    fun onHit(isCrit: Boolean)
    fun onKill(isBoss: Boolean)
    fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean)
}

/**
 * Lightweight procedural arcade impact SFX + Android tactile haptic feedback manager.
 * Synthesizes crisp punchy hit/slash/crit/kill/hurt waveforms in memory with zero external assets
 * and safely guards every hardware call so headless tests and muted devices never crash.
 */
class CombatFeedbackManager(context: Context) : CombatFeedbackListener {
    private val appContext = context.applicationContext
    private val audioExecutor = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050

    @Volatile var sfxEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true

    private var lastAttackMs = 0L
    private var lastHitMs = 0L
    private var lastHapticMs = 0L

    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = appContext.getSystemService(VibratorManager::class.java)
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    // Pre-synthesized crisp 16-bit PCM clips
    private val slashClip: ShortArray by lazy { synthSlash() }
    private val shotClip: ShortArray by lazy { synthShot() }
    private val hitClip: ShortArray by lazy { synthHit(isCrit = false) }
    private val critClip: ShortArray by lazy { synthHit(isCrit = true) }
    private val killClip: ShortArray by lazy { synthKill(isBoss = false) }
    private val bossKillClip: ShortArray by lazy { synthKill(isBoss = true) }
    private val hurtClip: ShortArray by lazy { synthHurt(shieldBreak = false) }
    private val shieldBreakClip: ShortArray by lazy { synthHurt(shieldBreak = true) }

    override fun onAttack(isMelee: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastAttackMs < 65L) return
        lastAttackMs = now
        if (sfxEnabled) playClip(if (isMelee) slashClip else shotClip, if (isMelee) 0.52f else 0.34f)
        if (isMelee) vibrate(12L, 55)
    }

    override fun onHit(isCrit: Boolean) {
        val now = System.currentTimeMillis()
        if (!isCrit && now - lastHitMs < 55L) return
        lastHitMs = now
        if (sfxEnabled) playClip(if (isCrit) critClip else hitClip, if (isCrit) 0.72f else 0.48f)
        if (isCrit) {
            vibrate(22L, 120)
        } else {
            vibrate(10L, 45)
        }
    }

    override fun onKill(isBoss: Boolean) {
        if (sfxEnabled) playClip(if (isBoss) bossKillClip else killClip, if (isBoss) 0.85f else 0.65f)
        vibrate(if (isBoss) 75L else 28L, if (isBoss) 210 else 135)
    }

    override fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean) {
        if (sfxEnabled) playClip(if (shieldBroken) shieldBreakClip else hurtClip, 0.82f)
        vibrate(if (tookHpDamage) 58L else 28L, if (tookHpDamage) 200 else 120)
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        val now = System.currentTimeMillis()
        if (durationMs <= 14L && now - lastHapticMs < 60L) return
        lastHapticMs = now
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        }
    }

    private fun playClip(pcm: ShortArray, volume: Float) {
        audioExecutor.execute {
            runCatching {
                val bufferBytes = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(bufferBytes)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(volume)
                track.play()
                val durationMs = (pcm.size * 1000L / sampleRate).coerceAtLeast(30L)
                Thread.sleep(durationMs + 15L)
                track.stop()
                track.release()
            }
        }
    }

    fun release() {
        runCatching { audioExecutor.shutdownNow() }
    }

    private fun synthSlash(): ShortArray {
        val len = (sampleRate * 0.095f).toInt()
        val rng = Random(101)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 28f)
            val sweepFreq = 980f - t * 6200f
            val tone = sin(2.0 * PI * sweepFreq.coerceAtLeast(180f) * t).toFloat()
            val noise = (rng.nextFloat() * 2f - 1f) * 0.55f
            ((tone * 0.5f + noise) * env * 22000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthShot(): ShortArray {
        val len = (sampleRate * 0.065f).toInt()
        val rng = Random(202)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 46f)
            val freq = 720f * exp(-t * 24f) + 140f
            val punch = sin(2.0 * PI * freq * t).toFloat()
            val snap = (rng.nextFloat() * 2f - 1f) * exp(-t * 70f) * 0.6f
            ((punch * 0.65f + snap) * env * 20000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthHit(isCrit: Boolean): ShortArray {
        val dur = if (isCrit) 0.13f else 0.075f
        val len = (sampleRate * dur).toInt()
        val rng = Random(if (isCrit) 303 else 404)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * if (isCrit) 22f else 38f)
            val bass = sin(2.0 * PI * (185f * exp(-t * 16f) + 65f) * t).toFloat()
            val metal = if (isCrit) {
                (sin(2.0 * PI * 1480f * t) + 0.5 * sin(2.0 * PI * 2210f * t)).toFloat() * exp(-t * 18f) * 0.45f
            } else 0f
            val crunch = (rng.nextFloat() * 2f - 1f) * exp(-t * 60f) * 0.55f
            ((bass * 0.7f + metal + crunch) * env * 25000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthKill(isBoss: Boolean): ShortArray {
        val dur = if (isBoss) 0.30f else 0.15f
        val len = (sampleRate * dur).toInt()
        val rng = Random(505)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * if (isBoss) 8.5f else 18f)
            val boom = sin(2.0 * PI * (130f * exp(-t * 8f) + 42f) * t).toFloat()
            val chime = sin(2.0 * PI * (880f + t * 1200f) * t).toFloat() * exp(-t * 22f) * 0.35f
            val burst = (rng.nextFloat() * 2f - 1f) * exp(-t * 28f) * 0.5f
            ((boom * 0.75f + chime + burst) * env * 26000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthHurt(shieldBreak: Boolean): ShortArray {
        val len = (sampleRate * 0.18f).toInt()
        val rng = Random(606)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 15f)
            val lowThud = sin(2.0 * PI * (115f * exp(-t * 10f) + 45f) * t).toFloat()
            val shatter = if (shieldBreak) {
                sin(2.0 * PI * (1900f - t * 4000f).coerceAtLeast(300f) * t).toFloat() * 0.5f
            } else {
                sin(2.0 * PI * 240f * t).toFloat() * 0.3f
            }
            val grit = (rng.nextFloat() * 2f - 1f) * exp(-t * 32f) * 0.5f
            ((lowThud * 0.75f + shatter + grit) * env * 27000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
