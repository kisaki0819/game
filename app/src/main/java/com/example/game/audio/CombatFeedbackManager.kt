package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

interface CombatFeedbackListener {
    fun onAttack(isMelee: Boolean)
    fun onHit(isCrit: Boolean)
    fun onKill(isBoss: Boolean)
    fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean)
    fun onSkillCast(isUltimate: Boolean = false) {}
    fun onStopAttacking() {}
    fun onUpgradeSuccess() {}
    fun onForgeSuccess(isMythic: Boolean = false) {}
    fun onForgeFail() {}
    fun onAffixReroll(hasGodRoll: Boolean = false) {}
    fun onUnlockOrPurchase(isHighRarity: Boolean = false) {}
    fun onHeavyAttack(style: String) {}
    fun onBulletParry() {}
    fun onDash() {}
    fun onChestOpen() {}
    fun onPickup(isEnergy: Boolean = false) {}
    fun onUiClick(kind: String = "tap") {}
}

/**
 * Crash-proof, low-latency single-stream software-mixed procedural SFX + Android haptic manager.
 *
 * Architecture guarantees:
 * - Uses ONE persistent MODE_STREAM AudioTrack owned exclusively by a single daemon mixer thread
 *   (zero concurrent AudioTrack.release() native crashes, zero AudioFlinger track handle exhaustion).
 * - Mixes up to 8 concurrent 16-bit PCM voices in pure Kotlin with instant zero-latency attack-voice
 *   cutoff when the player stops firing.
 * - Includes rich harmonic UI SFX for forging, upgrading, affix rerolling, mystery boxes, and unlocks.
 */
class CombatFeedbackManager(context: Context) : CombatFeedbackListener {
    private val appContext = context.applicationContext
    private val sampleRate = 22050
    private val released = AtomicBoolean(false)
    private val mixerLock = Any()

    private class ActiveVoice(
        val pcm: ShortArray,
        var cursor: Int = 0,
        val volume: Float,
        val isAttackVoice: Boolean
    )

    private val voices = ArrayList<ActiveVoice>(MAX_MIX_VOICES)
    private val needsTrackRevalidate = AtomicBoolean(false)
    private val forcePause = AtomicBoolean(false)
    private var mixerThread: Thread? = null

    @Volatile var sfxEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true
    @Volatile var masterVolume: Float = 0.85f
    @Volatile var sfxVolume: Float = 0.85f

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

    // Combat PCM clips
    private val slashClip: ShortArray by lazy { synthSlash() }
    private val shotClip: ShortArray by lazy { synthShot() }
    private val hitClip: ShortArray by lazy { synthHit(isCrit = false) }
    private val critClip: ShortArray by lazy { synthHit(isCrit = true) }
    private val killClip: ShortArray by lazy { synthKill(isBoss = false) }
    private val bossKillClip: ShortArray by lazy { synthKill(isBoss = true) }
    private val hurtClip: ShortArray by lazy { synthHurt(shieldBreak = false) }
    private val shieldBreakClip: ShortArray by lazy { synthHurt(shieldBreak = true) }
    private val skillClip: ShortArray by lazy { synthSkillBurst(isUltimate = false) }
    private val ultimateClip: ShortArray by lazy { synthSkillBurst(isUltimate = true) }

    // Dazzling UI & Forge harmonic PCM clips
    private val upgradeClip: ShortArray by lazy { synthUpgradeChime() }
    private val forgeSuccessClip: ShortArray by lazy { synthForgeFanfare(isMythic = false) }
    private val forgeMythicClip: ShortArray by lazy { synthForgeFanfare(isMythic = true) }
    private val forgeFailClip: ShortArray by lazy { synthForgeShatter() }
    private val rerollClip: ShortArray by lazy { synthRerollShimmer(godRoll = false) }
    private val godRollClip: ShortArray by lazy { synthRerollShimmer(godRoll = true) }
    private val purchaseClip: ShortArray by lazy { synthPurchaseBell(highRarity = false) }
    private val jackpotClip: ShortArray by lazy { synthPurchaseBell(highRarity = true) }

    // Extra tactile combat & UI SFX clips
    private val heavySlashClip: ShortArray by lazy { synthHeavySlash() }
    private val laserShotClip: ShortArray by lazy { synthLaserShot() }
    private val magicShotClip: ShortArray by lazy { synthMagicShot() }
    private val parryClip: ShortArray by lazy { synthParryClang() }
    private val dashClip: ShortArray by lazy { synthDashWhoosh() }
    private val chestOpenClip: ShortArray by lazy { synthChestFanfare() }
    private val coinPickupClip: ShortArray by lazy { synthPickupDing(isEnergy = false) }
    private val energyPickupClip: ShortArray by lazy { synthPickupDing(isEnergy = true) }
    private val uiTapClip: ShortArray by lazy { synthUiClick("tap") }
    private val uiTabClip: ShortArray by lazy { synthUiClick("tab") }
    private val uiEquipClip: ShortArray by lazy { synthUiClick("equip") }
    private val uiErrorClip: ShortArray by lazy { synthUiClick("error") }
    private val uiRefreshClip: ShortArray by lazy { synthUiClick("refresh") }

    private fun effectiveVolume(base: Float): Float {
        if (!sfxEnabled || released.get()) return 0f
        return (base * masterVolume.coerceIn(0f, 1f) * sfxVolume.coerceIn(0f, 1f)).coerceIn(0f, 1f)
    }

    override fun onAttack(isMelee: Boolean) {
        val now = System.nanoTime() / 1_000_000L
        if (now - lastAttackMs < 75L) return
        lastAttackMs = now
        val vol = effectiveVolume(if (isMelee) 0.54f else 0.36f)
        if (vol > 0.005f) enqueueVoice(if (isMelee) slashClip else shotClip, vol, isAttackVoice = true)
        if (isMelee) vibrate(12L, 55)
    }

    override fun onStopAttacking() {
        stopAttackVoice()
    }

    override fun onHit(isCrit: Boolean) {
        val now = System.nanoTime() / 1_000_000L
        if (!isCrit && now - lastHitMs < 65L) return
        lastHitMs = now
        val vol = effectiveVolume(if (isCrit) 0.72f else 0.46f)
        if (vol > 0.005f) enqueueVoice(if (isCrit) critClip else hitClip, vol, isAttackVoice = false)
        if (isCrit) vibrate(22L, 120) else vibrate(10L, 45)
    }

    override fun onKill(isBoss: Boolean) {
        val vol = effectiveVolume(if (isBoss) 0.85f else 0.65f)
        if (vol > 0.005f) enqueueVoice(if (isBoss) bossKillClip else killClip, vol, isAttackVoice = false)
        vibrate(if (isBoss) 75L else 28L, if (isBoss) 210 else 135)
    }

    override fun onPlayerHurt(tookHpDamage: Boolean, shieldBroken: Boolean) {
        val vol = effectiveVolume(0.82f)
        if (vol > 0.005f) enqueueVoice(if (shieldBroken) shieldBreakClip else hurtClip, vol, isAttackVoice = false)
        vibrate(if (tookHpDamage) 58L else 28L, if (tookHpDamage) 200 else 120)
    }

    override fun onSkillCast(isUltimate: Boolean) {
        val vol = effectiveVolume(if (isUltimate) 0.88f else 0.74f)
        if (vol > 0.005f) enqueueVoice(if (isUltimate) ultimateClip else skillClip, vol, isAttackVoice = false)
        vibrate(if (isUltimate) 48L else 24L, if (isUltimate) 195 else 130)
    }

    override fun onUpgradeSuccess() {
        val vol = effectiveVolume(0.76f)
        if (vol > 0.005f) enqueueVoice(upgradeClip, vol, isAttackVoice = false)
        vibrate(24L, 130)
    }

    override fun onForgeSuccess(isMythic: Boolean) {
        val vol = effectiveVolume(if (isMythic) 0.90f else 0.80f)
        if (vol > 0.005f) enqueueVoice(if (isMythic) forgeMythicClip else forgeSuccessClip, vol, isAttackVoice = false)
        vibrate(if (isMythic) 80L else 42L, if (isMythic) 225 else 165)
    }

    override fun onForgeFail() {
        val vol = effectiveVolume(0.78f)
        if (vol > 0.005f) enqueueVoice(forgeFailClip, vol, isAttackVoice = false)
        vibrate(52L, 185)
    }

    override fun onAffixReroll(hasGodRoll: Boolean) {
        val vol = effectiveVolume(if (hasGodRoll) 0.86f else 0.70f)
        if (vol > 0.005f) enqueueVoice(if (hasGodRoll) godRollClip else rerollClip, vol, isAttackVoice = false)
        vibrate(if (hasGodRoll) 46L else 18L, if (hasGodRoll) 185 else 95)
    }

    override fun onUnlockOrPurchase(isHighRarity: Boolean) {
        val vol = effectiveVolume(if (isHighRarity) 0.85f else 0.72f)
        if (vol > 0.005f) enqueueVoice(if (isHighRarity) jackpotClip else purchaseClip, vol, isAttackVoice = false)
        vibrate(if (isHighRarity) 50L else 22L, if (isHighRarity) 190 else 115)
    }

    override fun onHeavyAttack(style: String) {
        val now = System.nanoTime() / 1_000_000L
        if (now - lastAttackMs < 95L) return
        lastAttackMs = now
        val clip = when (style) {
            "heavy_melee" -> heavySlashClip
            "laser" -> laserShotClip
            else -> magicShotClip
        }
        val vol = effectiveVolume(if (style == "heavy_melee") 0.68f else 0.56f)
        if (vol > 0.005f) enqueueVoice(clip, vol, isAttackVoice = true)
        vibrate(if (style == "heavy_melee") 18L else 12L, if (style == "heavy_melee") 90 else 60)
    }

    override fun onBulletParry() {
        val vol = effectiveVolume(0.68f)
        if (vol > 0.005f) enqueueVoice(parryClip, vol, isAttackVoice = false)
        vibrate(18L, 110)
    }

    override fun onDash() {
        val vol = effectiveVolume(0.55f)
        if (vol > 0.005f) enqueueVoice(dashClip, vol, isAttackVoice = false)
        vibrate(14L, 70)
    }

    override fun onChestOpen() {
        val vol = effectiveVolume(0.84f)
        if (vol > 0.005f) enqueueVoice(chestOpenClip, vol, isAttackVoice = false)
        vibrate(46L, 175)
    }

    override fun onPickup(isEnergy: Boolean) {
        val vol = effectiveVolume(0.38f)
        if (vol > 0.005f) enqueueVoice(if (isEnergy) energyPickupClip else coinPickupClip, vol, isAttackVoice = false)
    }

    override fun onUiClick(kind: String) {
        val clip = when (kind) {
            "tab" -> uiTabClip
            "equip" -> uiEquipClip
            "error" -> uiErrorClip
            "refresh" -> uiRefreshClip
            else -> uiTapClip
        }
        val vol = effectiveVolume(if (kind == "error") 0.60f else 0.45f)
        if (vol > 0.005f) enqueueVoice(clip, vol, isAttackVoice = false)
        if (kind == "error") vibrate(32L, 130) else if (kind == "equip" || kind == "refresh") vibrate(14L, 65)
    }

    fun stopAttackVoice() {
        synchronized(mixerLock) {
            voices.removeAll { it.isAttackVoice }
        }
    }

    fun stopAll() {
        forcePause.set(true)
        synchronized(mixerLock) {
            voices.clear()
            (mixerLock as Object).notifyAll()
        }
    }

    /**
     * Called when returning to gameplay after backgrounding/pausing so any AudioTrack
     * reclaimed by Android AudioFlinger is seamlessly validated and recreated.
     */
    fun resumeAudio() {
        if (released.get()) return
        forcePause.set(false)
        needsTrackRevalidate.set(true)
        synchronized(mixerLock) {
            (mixerLock as Object).notifyAll()
        }
    }

    private fun enqueueVoice(pcm: ShortArray, volume: Float, isAttackVoice: Boolean) {
        if (released.get()) return
        forcePause.set(false)
        synchronized(mixerLock) {
            if (isAttackVoice) {
                voices.removeAll { it.isAttackVoice }
            }
            if (voices.size >= MAX_MIX_VOICES) {
                voices.removeAt(0)
            }
            voices.add(ActiveVoice(pcm = pcm, volume = volume, isAttackVoice = isAttackVoice))
            ensureMixerThreadStartedLocked()
            (mixerLock as Object).notifyAll()
        }
    }

    private fun ensureMixerThreadStartedLocked() {
        if (mixerThread != null || released.get()) return
        val thread = Thread({ runMixerLoop() }, "spire-audio-mixer").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY
        }
        mixerThread = thread
        thread.start()
    }

    private fun createAudioTrack(bufferBytes: Int): AudioTrack? {
        return runCatching {
            val built = AudioTrack.Builder()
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
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
            if (built.state == AudioTrack.STATE_INITIALIZED) {
                built
            } else {
                runCatching { built.release() }
                null
            }
        }.getOrNull()
    }

    private fun safeReleaseTrack(t: AudioTrack?) {
        if (t == null) return
        runCatching {
            if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                t.pause()
                t.flush()
                t.stop()
            }
        }
        runCatching { t.release() }
    }

    private fun runMixerLoop() {
        var track: AudioTrack? = null
        val chunkSamples = 512
        val mixBuffer = ShortArray(chunkSamples)
        var idleChunks = 0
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

            // Generous buffer prevents underruns & AudioFlinger stalls under heavy frame spikes
            val bufferBytes = maxOf(minBuf * 2, chunkSamples * 8)
            var playing = false

            while (!released.get()) {
                var hasAudio = false
                var shouldPauseAndWait = false

                synchronized(mixerLock) {
                    if (forcePause.compareAndSet(true, false)) {
                        shouldPauseAndWait = true
                    } else if (voices.isEmpty()) {
                        if (!playing) {
                            shouldPauseAndWait = true
                        } else {
                            idleChunks++
                            if (idleChunks > IDLE_CHUNKS_BEFORE_PAUSE) {
                                shouldPauseAndWait = true
                            }
                        }
                    } else {
                        idleChunks = 0
                    }

                    mixBuffer.fill(0)
                    if (voices.isNotEmpty()) {
                        hasAudio = true
                        for (i in 0 until chunkSamples) {
                            var acc = 0f
                            var vIdx = 0
                            while (vIdx < voices.size) {
                                val v = voices[vIdx]
                                val c = v.cursor
                                if (c < v.pcm.size) {
                                    acc += v.pcm[c] * v.volume
                                    v.cursor = c + 1
                                    vIdx++
                                } else {
                                    voices.removeAt(vIdx)
                                }
                            }
                            mixBuffer[i] = acc.toInt().coerceIn(-32767, 32767).toShort()
                        }
                    }
                }

                if (released.get()) break

                // Pause/sleep OUTSIDE mixerLock so game thread never stalls on AudioFlinger IPC!
                if (shouldPauseAndWait) {
                    val curTrack = track
                    if (playing && curTrack != null) {
                        val pauseOk = runCatching {
                            curTrack.pause()
                            curTrack.flush()
                        }.isSuccess
                        playing = false
                        if (!pauseOk) {
                            safeReleaseTrack(curTrack)
                            track = null
                        }
                    }
                    synchronized(mixerLock) {
                        while (voices.isEmpty() && !released.get() && !needsTrackRevalidate.get()) {
                            runCatching { (mixerLock as Object).wait(500L) }
                        }
                        idleChunks = 0
                    }
                    if (released.get()) break
                    if (needsTrackRevalidate.compareAndSet(true, false)) {
                        // Force clean AudioTrack recreation on resume if system reclaimed audio session
                        val t = track
                        val unhealthy = t == null ||
                            runCatching { t.state != AudioTrack.STATE_INITIALIZED }.getOrDefault(true)
                        if (unhealthy) {
                            safeReleaseTrack(t)
                            track = null
                            playing = false
                        }
                    }
                    continue
                }

                if (needsTrackRevalidate.compareAndSet(true, false)) {
                    val t = track
                    val unhealthy = t == null ||
                        runCatching { t.state != AudioTrack.STATE_INITIALIZED }.getOrDefault(true)
                    if (unhealthy) {
                        safeReleaseTrack(t)
                        track = null
                        playing = false
                    }
                }

                if (hasAudio || playing) {
                    // Ensure we always have a live, initialized AudioTrack (auto-recreate if dead!)
                    val existing = track
                    if (existing == null || runCatching { existing.state != AudioTrack.STATE_INITIALIZED }.getOrDefault(true)) {
                        safeReleaseTrack(existing)
                        track = createAudioTrack(bufferBytes)
                        playing = false
                        consecutiveZeroWrites = 0
                        if (track == null) {
                            runCatching { Thread.sleep(120L) }
                            continue
                        }
                    }

                    val activeTrack = track ?: continue
                    val isCurrentlyPlaying = runCatching {
                        activeTrack.playState == AudioTrack.PLAYSTATE_PLAYING
                    }.getOrDefault(false)

                    if (!playing || !isCurrentlyPlaying) {
                        val started = runCatching {
                            activeTrack.play()
                            activeTrack.playState == AudioTrack.PLAYSTATE_PLAYING
                        }.getOrDefault(false)
                        if (!started) {
                            // AudioTrack died or failed to enter PLAYSTATE_PLAYING — recreate immediately!
                            safeReleaseTrack(activeTrack)
                            track = null
                            playing = false
                            runCatching { Thread.sleep(80L) }
                            continue
                        }
                        playing = true
                    }

                    val written = runCatching {
                        activeTrack.write(mixBuffer, 0, chunkSamples)
                    }.getOrDefault(AudioTrack.ERROR_DEAD_OBJECT)

                    if (written < 0) {
                        // Dead object / route change / AudioFlinger reclaim -> discard & recreate automatically!
                        safeReleaseTrack(activeTrack)
                        track = null
                        playing = false
                        consecutiveZeroWrites = 0
                        runCatching { Thread.sleep(40L) }
                    } else if (written == 0) {
                        consecutiveZeroWrites++
                        if (consecutiveZeroWrites >= 8) {
                            safeReleaseTrack(activeTrack)
                            track = null
                            playing = false
                            consecutiveZeroWrites = 0
                        }
                        runCatching { Thread.sleep(16L) }
                    } else {
                        consecutiveZeroWrites = 0
                    }
                }
            }
        } catch (_: Throwable) {
            // Gracefully handle headless/Robolectric or device audio interruptions without crashing
        } finally {
            safeReleaseTrack(track)
            synchronized(mixerLock) {
                mixerThread = null
            }
        }
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled || released.get()) return
        val now = System.nanoTime() / 1_000_000L
        if (durationMs <= 14L && now - lastHapticMs < 65L) return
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

    fun release() {
        if (!released.compareAndSet(false, true)) return
        synchronized(mixerLock) {
            voices.clear()
            (mixerLock as Object).notifyAll()
        }
    }

    private fun synthSlash(): ShortArray {
        val len = (sampleRate * 0.085f).toInt()
        val rng = Random(101)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 32f)
            val sweepFreq = 980f - t * 6200f
            val tone = sin(2.0 * PI * sweepFreq.coerceAtLeast(180f) * t).toFloat()
            val noise = (rng.nextFloat() * 2f - 1f) * 0.55f
            ((tone * 0.5f + noise) * env * 22000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthShot(): ShortArray {
        val len = (sampleRate * 0.055f).toInt()
        val rng = Random(202)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 52f)
            val freq = 720f * exp(-t * 24f) + 140f
            val punch = sin(2.0 * PI * freq * t).toFloat()
            val snap = (rng.nextFloat() * 2f - 1f) * exp(-t * 75f) * 0.6f
            ((punch * 0.65f + snap) * env * 20000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthHit(isCrit: Boolean): ShortArray {
        val dur = if (isCrit) 0.125f else 0.075f
        val len = (sampleRate * dur).toInt()
        val rng = Random(if (isCrit) 303 else 404)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * if (isCrit) 21f else 36f)
            val subPunch = sin(2.0 * PI * (120f * exp(-t * 22f) + 46f) * t).toFloat() * 0.55f
            val bass = sin(2.0 * PI * (210f * exp(-t * 18f) + 72f) * t).toFloat()
            val metal = if (isCrit) {
                (sin(2.0 * PI * 1560f * t) + 0.55 * sin(2.0 * PI * 2340f * t)).toFloat() * exp(-t * 17f) * 0.52f
            } else {
                sin(2.0 * PI * 980f * t).toFloat() * exp(-t * 48f) * 0.22f
            }
            val crunch = (rng.nextFloat() * 2f - 1f) * exp(-t * 52f) * 0.65f
            ((subPunch + bass * 0.75f + metal + crunch) * env * 23500f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthKill(isBoss: Boolean): ShortArray {
        val dur = if (isBoss) 0.28f else 0.13f
        val len = (sampleRate * dur).toInt()
        val rng = Random(505)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * if (isBoss) 9f else 20f)
            val boom = sin(2.0 * PI * (130f * exp(-t * 8f) + 42f) * t).toFloat()
            val chime = sin(2.0 * PI * (880f + t * 1200f) * t).toFloat() * exp(-t * 22f) * 0.35f
            val burst = (rng.nextFloat() * 2f - 1f) * exp(-t * 28f) * 0.5f
            ((boom * 0.75f + chime + burst) * env * 26000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthHurt(shieldBreak: Boolean): ShortArray {
        val len = (sampleRate * 0.16f).toInt()
        val rng = Random(606)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 16f)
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

    /** Crisp 3-note ascending crystal harp arpeggio for talent upgrades & gear enhancements */
    private fun synthUpgradeChime(): ShortArray {
        val dur = 0.36f
        val len = (sampleRate * dur).toInt()
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f) // C5 E5 G5 C6
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            var sample = 0f
            for (n in notes.indices) {
                val start = n * 0.055f
                if (t >= start) {
                    val lt = t - start
                    val env = exp(-lt * 11f)
                    val f = notes[n]
                    sample += (sin(2.0 * PI * f * lt) * 0.55 + sin(2.0 * PI * f * 2.0 * lt) * 0.25).toFloat() * env
                }
            }
            (sample * 11000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Anvil hammer clang + triumphant radiant harmonic fanfare for forging success */
    private fun synthForgeFanfare(isMythic: Boolean): ShortArray {
        val dur = if (isMythic) 0.62f else 0.46f
        val len = (sampleRate * dur).toInt()
        val chord = if (isMythic) {
            floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f, 1318.5f, 1567.98f)
        } else {
            floatArrayOf(440f, 554.37f, 659.25f, 880f)
        }
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            // Crisp anvil metallic clang at t = 0..0.12s
            val clangEnv = exp(-t * 26f)
            val clang = (sin(2.0 * PI * 1420.0 * t) + 0.6 * sin(2.0 * PI * 2380.0 * t) + 0.4 * sin(2.0 * PI * 3190.0 * t)).toFloat() * clangEnv * 0.5f
            var fanfare = 0f
            for (idx in chord.indices) {
                val st = 0.06f + idx * 0.048f
                if (t >= st) {
                    val lt = t - st
                    val env = exp(-lt * if (isMythic) 5.5f else 8.0f)
                    fanfare += (sin(2.0 * PI * chord[idx] * lt) * 0.6 + sin(2.0 * PI * chord[idx] * 2.0 * lt) * 0.2).toFloat() * env
                }
            }
            ((clang + fanfare * 0.52f) * 14000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Metallic crack + descending dark ember shatter for forging failure */
    private fun synthForgeShatter(): ShortArray {
        val dur = 0.34f
        val len = (sampleRate * dur).toInt()
        val rng = Random(707)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 10f)
            val crack = (rng.nextFloat() * 2f - 1f) * exp(-t * 24f) * 0.7f
            val dropTone = sin(2.0 * PI * (340f * exp(-t * 5.5f) + 62f) * t).toFloat() * 0.65f
            val shardRing = sin(2.0 * PI * (1850f - t * 2400f).coerceAtLeast(380f) * t).toFloat() * exp(-t * 18f) * 0.4f
            ((crack + dropTone + shardRing) * env * 22000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Sparkling arcane swirl + golden high bell when a T4 god-roll affix lands */
    private fun synthRerollShimmer(godRoll: Boolean): ShortArray {
        val dur = if (godRoll) 0.48f else 0.28f
        val len = (sampleRate * dur).toInt()
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val sweep = 600f + t * 2200f
            val shimmer = sin(2.0 * PI * sweep * t).toFloat() * exp(-t * 11f) * 0.45f
            val bell = if (godRoll && t >= 0.12f) {
                val lt = t - 0.12f
                (sin(2.0 * PI * 1174.66 * lt) + 0.55 * sin(2.0 * PI * 1760.0 * lt) + 0.3 * sin(2.0 * PI * 2349.32 * lt)).toFloat() * exp(-lt * 6.5f) * 0.7f
            } else {
                sin(2.0 * PI * 987.77 * t).toFloat() * exp(-t * 14f) * 0.35f
            }
            ((shimmer + bell) * 18000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Bright coin/treasure chime for unlocks, purchases, and mystery boxes */
    private fun synthPurchaseBell(highRarity: Boolean): ShortArray {
        val dur = if (highRarity) 0.45f else 0.26f
        val len = (sampleRate * dur).toInt()
        val notes = if (highRarity) floatArrayOf(659.25f, 880f, 1174.66f, 1567.98f) else floatArrayOf(783.99f, 1174.66f)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            var s = 0f
            for (n in notes.indices) {
                val st = n * 0.06f
                if (t >= st) {
                    val lt = t - st
                    s += (sin(2.0 * PI * notes[n] * lt) * 0.7 + sin(2.0 * PI * notes[n] * 2.0 * lt) * 0.22).toFloat() * exp(-lt * 9.5f)
                }
            }
            (s * 13500f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Energetic anime-action power surge for Skill 1 & Ultimate Skill 2 */
    private fun synthSkillBurst(isUltimate: Boolean): ShortArray {
        val dur = if (isUltimate) 0.42f else 0.24f
        val len = (sampleRate * dur).toInt()
        val rng = Random(if (isUltimate) 808 else 809)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * if (isUltimate) 7.5f else 13f)
            val sweep = if (isUltimate) 320f + t * 1850f else 480f + t * 1400f
            val subBass = sin(2.0 * PI * (120f * exp(-t * 6f) + 52f) * t).toFloat() * 0.55f
            val lead = (sin(2.0 * PI * sweep * t) * 0.55 + sin(2.0 * PI * sweep * 1.5 * t) * 0.28).toFloat()
            val whoosh = (rng.nextFloat() * 2f - 1f) * exp(-t * 18f) * 0.35f
            ((subBass + lead + whoosh) * env * 22000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthHeavySlash(): ShortArray {
        val len = (sampleRate * 0.14f).toInt()
        val rng = Random(901)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 18f)
            val lowBody = sin(2.0 * PI * (240f * exp(-t * 14f) + 62f) * t).toFloat() * 0.65f
            val air = (rng.nextFloat() * 2f - 1f) * exp(-t * 24f) * 0.55f
            val edge = sin(2.0 * PI * (1280f - t * 6500f).coerceAtLeast(240f) * t).toFloat() * 0.35f
            ((lowBody + air + edge) * env * 24000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthLaserShot(): ShortArray {
        val len = (sampleRate * 0.12f).toInt()
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 22f)
            val f = 1920f * exp(-t * 18f) + 190f
            val beam = (sin(2.0 * PI * f * t) * 0.65 + sin(2.0 * PI * f * 1.5 * t) * 0.25).toFloat()
            val kick = sin(2.0 * PI * 140f * exp(-t * 20f) * t).toFloat() * 0.4f
            ((beam + kick) * env * 21000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthMagicShot(): ShortArray {
        val len = (sampleRate * 0.10f).toInt()
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 24f)
            val f = 540f + sin(2.0 * PI * 28f * t).toFloat() * 110f + t * 1800f
            val chime = (sin(2.0 * PI * f * t) * 0.6 + sin(2.0 * PI * f * 2.0 * t) * 0.28).toFloat()
            (chime * env * 18000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthParryClang(): ShortArray {
        val len = (sampleRate * 0.14f).toInt()
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 20f)
            val ring = (sin(2.0 * PI * 1760.0 * t) * 0.55 + sin(2.0 * PI * 2637.0 * t) * 0.35 + sin(2.0 * PI * 3520.0 * t) * 0.2).toFloat()
            (ring * env * 21000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthDashWhoosh(): ShortArray {
        val len = (sampleRate * 0.13f).toInt()
        val rng = Random(905)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val env = sin((t / 0.13f).coerceIn(0f, 1f) * PI).toFloat() * exp(-t * 9f)
            val wind = (rng.nextFloat() * 2f - 1f) * 0.62f
            val sweep = sin(2.0 * PI * (380f + t * 1400f) * t).toFloat() * 0.28f
            ((wind + sweep) * env * 19000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthChestFanfare(): ShortArray {
        val dur = 0.56f
        val len = (sampleRate * dur).toInt()
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 987.77f, 1318.5f)
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            var s = 0f
            for (idx in notes.indices) {
                val st = idx * 0.065f
                if (t >= st) {
                    val lt = t - st
                    s += (sin(2.0 * PI * notes[idx] * lt) * 0.65 + sin(2.0 * PI * notes[idx] * 2.0 * lt) * 0.22).toFloat() * exp(-lt * 7.2f)
                }
            }
            (s * 12000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthPickupDing(isEnergy: Boolean): ShortArray {
        val dur = if (isEnergy) 0.11f else 0.09f
        val len = (sampleRate * dur).toInt()
        val f1 = if (isEnergy) 880f else 1174.66f
        val f2 = if (isEnergy) 1318.5f else 1567.98f
        return ShortArray(len) { i ->
            val t = i.toFloat() / sampleRate
            val f = if (t < dur * 0.45f) f1 else f2
            val env = exp(-t * 24f)
            (sin(2.0 * PI * f * t).toFloat() * env * 16000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthUiClick(kind: String): ShortArray {
        return when (kind) {
            "tab" -> {
                val len = (sampleRate * 0.055f).toInt()
                ShortArray(len) { i ->
                    val t = i.toFloat() / sampleRate
                    (sin(2.0 * PI * (680f + t * 1800f) * t).toFloat() * exp(-t * 58f) * 14000f).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            "equip" -> {
                val len = (sampleRate * 0.12f).toInt()
                ShortArray(len) { i ->
                    val t = i.toFloat() / sampleRate
                    val f = if (t < 0.05f) 587.33f else 880f
                    ((sin(2.0 * PI * f * t) * 0.7 + sin(2.0 * PI * f * 2.0 * t) * 0.25).toFloat() * exp(-t * 26f) * 15000f).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            "refresh" -> {
                val len = (sampleRate * 0.18f).toInt()
                ShortArray(len) { i ->
                    val t = i.toFloat() / sampleRate
                    val f = when {
                        t < 0.055f -> 523.25f
                        t < 0.11f -> 783.99f
                        else -> 1046.5f
                    }
                    (sin(2.0 * PI * f * t).toFloat() * exp(-t * 16f) * 15000f).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            "error" -> {
                val len = (sampleRate * 0.14f).toInt()
                ShortArray(len) { i ->
                    val t = i.toFloat() / sampleRate
                    val f = if (t < 0.07f) 240f else 185f
                    (sin(2.0 * PI * f * t).toFloat() * exp(-t * 18f) * 17000f).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            else -> {
                val len = (sampleRate * 0.04f).toInt()
                ShortArray(len) { i ->
                    val t = i.toFloat() / sampleRate
                    (sin(2.0 * PI * 920f * t).toFloat() * exp(-t * 82f) * 13000f).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
        }
    }

    companion object {
        private const val MAX_MIX_VOICES = 8
        /** Keep AudioTrack warm for ~8 seconds (345 * 512 / 22050s) to avoid frequent pause/flush AudioFlinger stalls */
        private const val IDLE_CHUNKS_BEFORE_PAUSE = 345
    }
}
