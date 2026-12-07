package com.bassma.attendance

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * الصوت الوحيد في التطبيق: كلمة "Thank you" عند الدخول / المغادرة / العودة / الخروج.
 * رفع الصوت: صوت الوسائط للحد الأقصى + LoudnessEnhancer لتضخيم إضافي، ثم يُعاد الصوت كما كان.
 */
class SoundManager(private val app: Context) {
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var savedVol = -1
    private var currentId = ""
    private var token = 0

    private val sessionId: Int = try { audio.generateAudioSessionId() } catch (_: Exception) { -1 }
    private var enhancer: LoudnessEnhancer? = null

    var playing by mutableStateOf(false)
        private set

    init {
        if (sessionId > 0) {
            try {
                enhancer = LoudnessEnhancer(sessionId).also { it.setEnabled(true) }
            } catch (_: Exception) {
                enhancer = null
            }
        }
        tts = TextToSpeech(app) { status ->
            val t = tts
            if (status == TextToSpeech.SUCCESS && t != null) {
                val r = t.setLanguage(Locale.US)
                ready = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                t.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == currentId) {
                            val g = token
                            main.post { if (g == token) finish() }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == currentId) {
                            val g = token
                            main.post { if (g == token) finish() }
                        }
                    }
                })
            }
        }
    }

    /** ينطق "Thank you" فقط (للدخول والمغادرة والعودة والخروج) */
    fun thankYou() {
        stop()
        val t = tts
        if (t == null || !ready) return
        boost()
        playing = true
        try { enhancer?.setTargetGain(1800) } catch (_: Exception) {}
        currentId = "u" + System.nanoTime()
        t.setPitch(1.0f)
        t.setSpeechRate(0.9f)
        val p = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f)
            if (sessionId > 0) putInt(TextToSpeech.Engine.KEY_PARAM_SESSION_ID, sessionId)
        }
        if (t.speak("Thank you", TextToSpeech.QUEUE_FLUSH, p, currentId) != TextToSpeech.SUCCESS) finish()
    }

    fun stop() {
        token++
        try { tts?.stop() } catch (_: Exception) {}
        currentId = ""
        finish()
    }

    private fun finish() {
        restore()
        playing = false
    }

    private fun boost() {
        try {
            if (savedVol < 0) savedVol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
                0
            )
        } catch (_: Exception) {}
    }

    private fun restore() {
        try {
            if (savedVol >= 0) audio.setStreamVolume(AudioManager.STREAM_MUSIC, savedVol, 0)
        } catch (_: Exception) {}
        savedVol = -1
    }

    fun release() {
        stop()
        try { tts?.shutdown() } catch (_: Exception) {}
        tts = null
        try { enhancer?.release() } catch (_: Exception) {}
        enhancer = null
    }
}
