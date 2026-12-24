package com.flekx.app.ui.pushup

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Provides loud, unmistakable chime + spoken voice-over feedback for the AI Push-Up Counter
 * (3-2-1-Go countdown, every registered rep, and set completion).
 */
class PushUpVoiceFeedback(context: Context) {
    private var ttsReady = false
    private val toneGen: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, ToneGenerator.MAX_VOLUME)
    }.getOrNull()

    private val tts: TextToSpeech? = runCatching {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                runCatching {
                    instance?.language = Locale.US
                    instance?.setSpeechRate(1.12f)
                    instance?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    ttsReady = true
                }
            }
        }
        instance
    }.getOrNull()

    fun speakCountdown(label: String, isGo: Boolean) {
        runCatching {
            if (isGo) {
                toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 220)
            } else {
                toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
            }
        }
        speak(label)
    }

    fun announceRep(repNumber: Int) {
        runCatching {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP2, 140)
        }
        speak("$repNumber")
    }

    fun announceSetBanked(setNumber: Int, reps: Int) {
        runCatching {
            toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 220)
        }
        speak("Set $setNumber complete, $reps reps")
    }

    fun announceGoalReached(totalReps: Int) {
        runCatching {
            toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 300)
        }
        speak("$totalReps reps! Goal complete!")
    }

    private fun speak(text: String) {
        if (!ttsReady) return
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "flekx_${System.nanoTime()}")
        }
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        runCatching {
            toneGen?.release()
        }
    }
}
