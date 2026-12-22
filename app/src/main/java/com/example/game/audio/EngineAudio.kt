package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural motorsport audio synthesizer using Android AudioTrack:
 * - Multi-harmonic engine roar mapped to live RPM & throttle load
 * - Turbo whine & nitrous rush
 * - Filtered tire screech during drift/slip
 * - Distance-attenuated pulsing police siren when Heat >= 1
 */
class EngineAudio {
    @Volatile private var running = false
    @Volatile private var muted = false
    @Volatile private var rpmRatio = 0.14f
    @Volatile private var throttle = 0f
    @Volatile private var driftIntensity = 0f
    @Volatile private var nosActive = false
    @Volatile private var policeProximity = 0f // 0..1

    private var thread: Thread? = null
    private val sampleRate = 22050

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
    }

    fun update(rpm: Float, thr: Float, drift: Float, nos: Boolean, policeProx: Float) {
        rpmRatio = rpm.coerceIn(0.1f, 1.0f)
        throttle = thr.coerceIn(0f, 1f)
        driftIntensity = drift.coerceIn(0f, 1f)
        nosActive = nos
        policeProximity = policeProx.coerceIn(0f, 1f)
    }

    fun start() {
        if (running) return
        running = true
        thread = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@Thread

            val buf = ShortArray(512)
            var phase1 = 0.0
            var phase2 = 0.0
            var phaseTurbo = 0.0
            var phaseSiren = 0.0
            var sirenLfo = 0.0
            var screechLP = 0.0
            var nosLP = 0.0
            var smoothRpm = 0.14
            val rng = Random(7)

            track.play()
            while (running) {
                if (muted) {
                    buf.fill(0)
                    track.write(buf, 0, buf.size)
                    Thread.sleep(16)
                    continue
                }

                val targetRpm = rpmRatio.toDouble()
                val thr = throttle.toDouble()
                val drift = driftIntensity.toDouble()
                val nos = if (nosActive) 1.0 else 0.0
                val pProx = policeProximity.toDouble()

                for (i in buf.indices) {
                    smoothRpm += (targetRpm - smoothRpm) * 0.0025
                    val baseFreq = 48.0 + smoothRpm * 165.0 + nos * 28.0
                    phase1 += (2.0 * PI * baseFreq) / sampleRate
                    phase2 += (2.0 * PI * baseFreq * 1.98) / sampleRate
                    if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                    if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI

                    // Gritty V6/V8 sport exhaust harmonics
                    val engineRaw = sin(phase1) * 0.45 +
                        sin(phase1 * 2.0) * 0.28 +
                        sin(phase2) * 0.20 +
                        sin(phase1 * 3.0) * (0.12 + thr * 0.15)
                    val engineAmp = 0.10 + thr * 0.14 + smoothRpm * 0.08
                    var sample = engineRaw * engineAmp

                    // Subtle turbo spool whine at high RPM
                    phaseTurbo += (2.0 * PI * (680.0 + smoothRpm * 1450.0)) / sampleRate
                    if (phaseTurbo > 2.0 * PI) phaseTurbo -= 2.0 * PI
                    sample += sin(phaseTurbo) * (smoothRpm * smoothRpm * 0.032 + nos * 0.04)

                    // Nitrous whoosh
                    val white = rng.nextDouble(-1.0, 1.0)
                    nosLP += (white - nosLP) * 0.12
                    if (nos > 0.1) sample += nosLP * 0.20

                    // Tire screech noise
                    if (drift > 0.05) {
                        val band = sin(2.0 * PI * 1420.0 * (i.toDouble() / sampleRate))
                        screechLP += (white * band - screechLP) * 0.35
                        sample += (screechLP * 0.26 + white * 0.05) * drift
                    }

                    // Pulsing distant police siren
                    if (pProx > 0.05) {
                        sirenLfo += 1.65 / sampleRate
                        if (sirenLfo > 1.0) sirenLfo -= 1.0
                        val sFreq = 660.0 + sin(sirenLfo * 2.0 * PI) * 230.0
                        phaseSiren += (2.0 * PI * sFreq) / sampleRate
                        if (phaseSiren > 2.0 * PI) phaseSiren -= 2.0 * PI
                        sample += sin(phaseSiren) * pProx * 0.11
                    }

                    val clamped = (sample * 32767.0).toInt().coerceIn(-32000, 32000)
                    buf[i] = clamped.toShort()
                }
                track.write(buf, 0, buf.size)
            }
            runCatching {
                track.stop()
                track.release()
            }
        }, "EngineAudioThread").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
    }
}
