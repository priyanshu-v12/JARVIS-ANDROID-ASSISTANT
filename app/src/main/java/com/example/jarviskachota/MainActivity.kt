package com.example.jarviskachota

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.*

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tvCommand: TextView
    private lateinit var btnSpeak: Button
    private lateinit var speechRecognizer: SpeechRecognizer
    private lateinit var tts: TextToSpeech
    private lateinit var generativeModel: GenerativeModel

    private val apiKey = "AQ.Ab8RN6IwR4fmod6Lf8I_DcL-oKmPYKfCgKAx1U0I-WlRmGKDjg"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvCommand = findViewById(R.id.tvCommand)
        btnSpeak = findViewById(R.id.btnSpeak)
        tvCommand.visibility = View.GONE
        btnSpeak.visibility = View.GONE

        // Gemini AI Model Setup
        generativeModel = GenerativeModel(
            modelName = "gemini-1.5-flash",
            apiKey = apiKey
        )

        tts = TextToSpeech(this, this)
        setupSpeechRecognizer()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.ENGLISH
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    when (utteranceId) {
                        "START_LISTEN", "FOLLOW_UP" -> runOnUiThread { startListening() }
                        "CLOSE_APP" -> runOnUiThread { finish() }
                    }
                }

                override fun onError(utteranceId: String?) {}
            })
            speak("System online.", "START_LISTEN")
        }
    }

    private fun speak(text: String, utteranceId: String = "DEFAULT") {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    private fun setupSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                speak("I didn't catch that.", "CLOSE_APP")
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val command = matches[0].lowercase()
                    processCommand(command)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        speechRecognizer.startListening(intent)
    }

    private fun processCommand(command: String) {
        // App launch commands ko manually handle karenge taaki delay na ho
        if (command.contains("open whatsapp")) {
            speak("Opening WhatsApp.", "CLOSE_APP")
            val intent = packageManager.getLaunchIntentForPackage("com.whatsapp")
            if (intent != null) startActivity(intent)
            return
        }

        if (command.contains("open youtube")) {
            speak("Opening YouTube.", "CLOSE_APP")
            val intent = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            if (intent != null) startActivity(intent)
            return
        }

        // Agar command phone actions se related nahi hai, toh Gemini ko bhejenge
        askGemini(command)
    }

    private fun askGemini(query: String) {
        // AI ko context dena zaroori hai taaki wo chota aur assistant jaisa answer de
        val prompt = "You are a voice assistant named Jarvis. Answer in 1 or 2 short sentences max. User says: $query"

        CoroutineScope(Dispatchers.Main).launch {
            try {
                val response = generativeModel.generateContent(prompt)
                val reply = response.text ?: "I encountered an error."

                // AI ka reply check karke decide karenge ki aage sunna hai ya app close karna hai
                if (reply.lowercase().contains("goodbye") || reply.lowercase().contains("signing off")) {
                    speak(reply, "CLOSE_APP")
                } else {
                    speak(reply, "FOLLOW_UP")
                }
            } catch (e: Exception) {
                speak("Internet connection required or API error.", "FOLLOW_UP")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        speechRecognizer.destroy()
        if (this::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
    }
}