package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

enum class AmbientInstrument(val label: String, val subtitle: String) {
    FLUTE("Light Bansuri Flute", "Calm Raga Bhupali breathy flute & soft drone"),
    SITAR("Soft Sitar", "Gentle plucked strings with warm tanpura shimmer"),
    GUITAR("Acoustic Guitar", "Peaceful fingerpicked warm acoustic chords")
}

data class AmbientMusicUiState(
    val isPlaying: Boolean = false,
    val instrument: AmbientInstrument = AmbientInstrument.FLUTE,
    val volume: Float = 0.40f
)

/**
 * Lightweight, off-main-thread procedural Indian ambient music synthesizer.
 * Uses 22.05 kHz mono PCM streaming on Dispatchers.Default for ultra-low CPU
 * overhead, zero network dependency, and smooth lifecycle-safe playback.
 */
object AmbientMusicEngine {
    private const val TAG = "AmbientMusic"
    private const val SAMPLE_RATE = 22050
    private const val CHUNK_SAMPLES = 2048

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    private var userEnabled: Boolean = false

    private val _state = MutableStateFlow(AmbientMusicUiState())
    val state: StateFlow<AmbientMusicUiState> = _state.asStateFlow()

    // Raga Bhupali (C major pentatonic: Sa, Re, Ga, Pa, Dha, Sa', Re', Ga')
    private val bhupaliNotes = doubleArrayOf(
        261.63, // C4 (Sa)
        293.66, // D4 (Re)
        329.63, // E4 (Ga)
        392.00, // G4 (Pa)
        440.00, // A4 (Dha)
        523.25, // C5 (Sa')
        587.33, // D5 (Re')
        659.25  // E5 (Ga')
    )

    // Peaceful melodic phrasing indices over Raga Bhupali
    private val flutePhrase = intArrayOf(
        0, 1, 2, 3, 2, 1, 0, -1,
        2, 3, 4, 5, 4, 3, 2, -1,
        3, 4, 5, 6, 5, 4, 3, 2,
        1, 2, 0, -1, 0, 2, 3, 0
    )

    private val sitarPhrase = intArrayOf(
        0, 2, 3, 4, 5, 4, 3, 2,
        1, 2, 3, 0, -1, 2, 4, 5,
        6, 5, 4, 3, 2, 1, 0, 2,
        3, 5, 4, 2, 1, 0, -1, 0
    )

    // Warm welcoming acoustic guitar arpeggios (Cadd9, G6, Am7, Fmaj7)
    private val guitarChords = arrayOf(
        doubleArrayOf(130.81, 196.00, 261.63, 293.66, 329.63, 293.66, 261.63, 196.00), // Cadd9
        doubleArrayOf(196.00, 246.94, 293.66, 329.63, 392.00, 329.63, 293.66, 246.94), // G6
        doubleArrayOf(110.00, 164.81, 220.00, 261.63, 329.63, 261.63, 220.00, 164.81), // Am7
        doubleArrayOf(174.61, 220.00, 261.63, 329.63, 392.00, 329.63, 261.63, 220.00)  // Fmaj7/9
    )

    fun startIfUserEnabled() {
        if (userEnabled && !_state.value.isPlaying) {
            startInternal()
        }
    }

    fun startDefaultWelcomeIfNotStopped() {
        if (!hasBeenTouched) {
            hasBeenTouched = true
            userEnabled = true
            startInternal()
        }
    }

    @Volatile
    private var hasBeenTouched: Boolean = false

    fun togglePlayPause() {
        hasBeenTouched = true
        if (_state.value.isPlaying) {
            userEnabled = false
            stopInternal()
        } else {
            userEnabled = true
            startInternal()
        }
    }

    fun selectInstrument(instrument: AmbientInstrument) {
        hasBeenTouched = true
        _state.value = _state.value.copy(instrument = instrument)
        if (!_state.value.isPlaying) {
            userEnabled = true
            startInternal()
        }
    }

    fun setVolume(volume: Float) {
        _state.value = _state.value.copy(volume = volume.coerceIn(0.05f, 1.0f))
    }

    fun pauseForLifecycle() {
        stopInternal()
    }

    private fun startInternal() {
        if (playbackJob?.isActive == true) return
        _state.value = _state.value.copy(isPlaying = true)
        playbackJob = engineScope.launch {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(CHUNK_SAMPLES * 2)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    Log.w(TAG, "AudioTrack failed to initialize (state=${track.state})")
                    return@launch
                }

                track.play()

                val pcm = ShortArray(CHUNK_SAMPLES)
                var sampleIndex = 0L
                var melodyPhase = 0.0
                var dronePhase1 = 0.0
                var dronePhase2 = 0.0
                var dronePhase3 = 0.0
                var smoothedFreq = bhupaliNotes[0]
                var lowPassPrev = 0.0

                while (isActive) {
                    val current = _state.value
                    val masterVol = current.volume.toDouble() * 0.42
                    val instrument = current.instrument

                    for (i in 0 until CHUNK_SAMPLES) {
                        val t = sampleIndex.toDouble() / SAMPLE_RATE

                        // Gentle tanpura drone bed (C3 + G3 + soft C4)
                        dronePhase1 += 2.0 * PI * 130.81 / SAMPLE_RATE
                        dronePhase2 += 2.0 * PI * 196.00 / SAMPLE_RATE
                        dronePhase3 += 2.0 * PI * 261.63 / SAMPLE_RATE
                        if (dronePhase1 > 2.0 * PI) dronePhase1 -= 2.0 * PI
                        if (dronePhase2 > 2.0 * PI) dronePhase2 -= 2.0 * PI
                        if (dronePhase3 > 2.0 * PI) dronePhase3 -= 2.0 * PI

                        val droneBreath = 0.72 + 0.28 * sin(2.0 * PI * 0.14 * t)
                        val drone = (
                            0.50 * sin(dronePhase1) +
                                0.30 * sin(dronePhase2) +
                                0.20 * sin(dronePhase3)
                            ) * 0.14 * droneBreath

                        val rawVoice = when (instrument) {
                            AmbientInstrument.FLUTE -> {
                                val noteDur = 1.65 // Slow, serene bansuri pacing
                                val step = (t / noteDur).toInt()
                                val localT = t - step * noteDur
                                val noteIdx = flutePhrase[step % flutePhrase.size]
                                if (noteIdx < 0) {
                                    0.0
                                } else {
                                    val targetFreq = bhupaliNotes[noteIdx]
                                    // Smooth meend (portamento glide) typical of bansuri
                                    smoothedFreq += (targetFreq - smoothedFreq) * 0.0018
                                    val vibrato = 1.0 + 0.0045 * sin(2.0 * PI * 4.8 * t)
                                    melodyPhase += 2.0 * PI * (smoothedFreq * vibrato) / SAMPLE_RATE
                                    if (melodyPhase > 2.0 * PI) melodyPhase -= 2.0 * PI

                                    val attack = (localT / 0.28).coerceIn(0.0, 1.0)
                                    val release = ((noteDur - localT) / 0.38).coerceIn(0.0, 1.0)
                                    val env = attack * release
                                    // Pure mellow flute harmonic blend
                                    val tone = 0.80 * sin(melodyPhase) +
                                        0.16 * sin(2.0 * melodyPhase) +
                                        0.04 * sin(3.0 * melodyPhase)
                                    tone * env * 0.56
                                }
                            }

                            AmbientInstrument.SITAR -> {
                                val noteDur = 1.15
                                val step = (t / noteDur).toInt()
                                val localT = t - step * noteDur
                                val noteIdx = sitarPhrase[step % sitarPhrase.size]
                                if (noteIdx < 0) {
                                    0.0
                                } else {
                                    val freq = bhupaliNotes[noteIdx]
                                    // Subtle sitar meend bend on attack
                                    val bend = 1.0 - 0.012 * exp(-localT * 9.0)
                                    val w = 2.0 * PI * freq * bend * localT
                                    val attack = (localT / 0.015).coerceIn(0.0, 1.0)
                                    val decay = exp(-localT * 2.5)
                                    // Warm jawari shimmer harmonics
                                    val shimmer = 0.50 * sin(w) +
                                        0.26 * sin(2.0 * w) * exp(-localT * 1.2) +
                                        0.14 * sin(3.0 * w) * exp(-localT * 2.2) +
                                        0.10 * sin(4.0 * w) * exp(-localT * 3.0)
                                    shimmer * attack * decay * 0.62
                                }
                            }

                            AmbientInstrument.GUITAR -> {
                                val noteDur = 0.58 // Gentle fingerpicked arpeggio
                                val step = (t / noteDur).toInt()
                                val localT = t - step * noteDur
                                val chord = guitarChords[(step / 8) % guitarChords.size]
                                val freq = chord[step % chord.size]
                                val bassFreq = chord[0]
                                val chordLocalT = t - (step / 8) * (noteDur * 8.0)

                                val w = 2.0 * PI * freq * localT
                                val attack = (localT / 0.012).coerceIn(0.0, 1.0)
                                val decay = exp(-localT * 3.2)
                                val pluck = (
                                    0.68 * sin(w) +
                                        0.24 * sin(2.0 * w) * exp(-localT * 2.0) +
                                        0.08 * sin(3.0 * w) * exp(-localT * 4.5)
                                    ) * attack * decay

                                // Soft sustained bass root note per bar
                                val bassEnv = (chordLocalT / 0.03).coerceIn(0.0, 1.0) * exp(-chordLocalT * 0.85)
                                val bass = sin(2.0 * PI * bassFreq * chordLocalT) * bassEnv * 0.28

                                (pluck * 0.52 + bass)
                            }
                        }

                        // Soft single-pole low-pass filter for warm, cozy, non-fatiguing sound
                        val mixed = if (instrument == AmbientInstrument.GUITAR) {
                            rawVoice + drone * 0.35
                        } else {
                            rawVoice + drone
                        }
                        lowPassPrev += 0.22 * (mixed - lowPassPrev)

                        // Soft fade-in over first 1.2 seconds so startup feels calm and welcoming
                        val fadeIn = (t / 1.2).coerceIn(0.0, 1.0).pow(1.5)
                        val sample = (lowPassPrev * masterVol * fadeIn * 32767.0)
                            .toInt()
                            .coerceIn(-32767, 32767)
                        pcm[i] = sample.toShort()
                        sampleIndex++
                    }

                    val written = track.write(pcm, 0, pcm.size)
                    if (written < 0) {
                        Log.w(TAG, "AudioTrack write error: $written")
                        break
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ambient music playback error", e)
            } finally {
                runCatching {
                    track?.pause()
                    track?.flush()
                    track?.stop()
                    track?.release()
                }
                _state.value = _state.value.copy(isPlaying = false)
            }
        }
    }

    private fun stopInternal() {
        playbackJob?.cancel()
        playbackJob = null
        _state.value = _state.value.copy(isPlaying = false)
    }
}
