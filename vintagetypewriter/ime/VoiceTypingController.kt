package com.vintagetypewriter.ime

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

class VoiceTypingController(
    private val context: Context,
    private val listener: Listener
) {

    interface Listener {
        fun onVoiceReady()
        fun onVoicePartial(text: String)
        fun onVoiceFinal(text: String)
        fun onVoiceRmsChanged(rmsdB: Float)
        fun onVoiceError(message: String)
        fun onVoiceStopped()
    }

    private var speechRecognizer: SpeechRecognizer? = null
    var isListening: Boolean = false
        private set

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startListening(languageTag: String, partialResults: Boolean) {
        if (!hasAudioPermission()) {
            listener.onVoiceError(context.getString(R.string.voice_permission_needed))
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            listener.onVoiceError("Speech recognition service unavailable on this device.")
            return
        }

        stopListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                listener.onVoiceReady()
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                listener.onVoiceRmsChanged(rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(error: Int) {
                isListening = false
                val message = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission denied."
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        "No speech recognized. Please speak clearly."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network error during speech recognition."
                    SpeechRecognizer.ERROR_AUDIO ->
                        "Audio recording error."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "Listening timed out. Tap mic to try again."
                    else -> "Voice recognition error ($error)."
                }
                listener.onVoiceError(message)
                listener.onVoiceStopped()
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull()?.trim().orEmpty()
                if (best.isNotEmpty()) {
                    listener.onVoiceFinal(best)
                }
                listener.onVoiceStopped()
            }

            override fun onPartialResults(partialResultsBundle: Bundle?) {
                val matches = partialResultsBundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull().orEmpty()
                if (partial.isNotEmpty()) {
                    listener.onVoicePartial(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, partialResults)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        isListening = true
        recognizer.startListening(intent)
    }

    fun stopListening() {
        if (isListening) {
            speechRecognizer?.stopListening()
        }
        isListening = false
        speechRecognizer?.destroy()
        speechRecognizer = null
    }
}
