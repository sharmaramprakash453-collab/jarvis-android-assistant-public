package com.personal.jarvis

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var secureStore: SecureStore
    private lateinit var status: TextView
    private lateinit var question: EditText
    private lateinit var openAiKey: EditText
    private lateinit var elevenLabsKey: EditText
    private var speechRecognizer: SpeechRecognizer? = null
    private var recorder: MediaRecorder? = null
    private var voiceSample: File? = null
    private var textToSpeech: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        secureStore = SecureStore(this)
        textToSpeech = TextToSpeech(this, this)
        buildScreen()
    }

    override fun onInit(result: Int) {
        ttsReady = result == TextToSpeech.SUCCESS
        textToSpeech?.language = Locale.forLanguageTag("hi-IN")
    }

    private fun buildScreen() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        val scroll = ScrollView(this).apply { addView(content) }
        setContentView(scroll)

        content.addView(TextView(this).apply {
            text = "Jarvis Assistant"
            textSize = 26f
        })
        status = TextView(this).apply {
            text = "Ready. Try: “brightness kam karo”"
            textSize = 16f
            setPadding(0, 12, 0, 12)
        }
        content.addView(status)

        question = EditText(this).apply {
            hint = "Ask a question or enter a voice command"
            minLines = 2
            gravity = Gravity.TOP
        }
        content.addView(question, matchWidth())
        addButton(content, "Listen") { listen() }
        addButton(content, "Ask / Run command") { handleInput(question.text.toString()) }
        addButton(content, "Grant brightness access") { requestBrightnessAccess() }

        addHeader(content, "OpenAI")
        openAiKey = EditText(this).apply {
            hint = "OpenAI API key"
            inputType = 129
            setText(secureStore.get("openai_key").orEmpty())
        }
        content.addView(openAiKey, matchWidth())
        addButton(content, "Save OpenAI key") {
            secureStore.put("openai_key", openAiKey.text.toString().trim())
            status.text = "OpenAI key saved encrypted on this device."
        }

        addHeader(content, "Optional: your ElevenLabs voice")
        elevenLabsKey = EditText(this).apply {
            hint = "ElevenLabs API key"
            inputType = 129
            setText(secureStore.get("elevenlabs_key").orEmpty())
        }
        content.addView(elevenLabsKey, matchWidth())
        addButton(content, "Save ElevenLabs key") {
            secureStore.put("elevenlabs_key", elevenLabsKey.text.toString().trim())
            status.text = "ElevenLabs key saved encrypted on this device."
        }
        addButton(content, "Record voice sample") { recordVoiceSample() }
        addButton(content, "Create my voice") { confirmVoiceUpload() }
        addButton(content, "Stop listening / recording") {
            speechRecognizer?.cancel()
            if (recorder != null) stopRecording() else status.text = "Voice activity stopped."
        }
        val stopSpeakingButton = Button(this).apply {
            text = "Stop speaking"
            setOnClickListener {
                textToSpeech?.stop()
                mediaPlayer?.release()
                mediaPlayer = null
            }
        }
        content.addView(stopSpeakingButton, matchWidth())
    }

    private fun addHeader(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = 20f
            setPadding(0, 20, 0, 4)
        })
    }

    private fun addButton(parent: LinearLayout, text: String, action: () -> Unit) {
        parent.addView(Button(this).apply {
            this.text = text
            setOnClickListener { action() }
        }, matchWidth())
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "No speech recognition service is available on this device."
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { status.text = "Listening..." }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onError(error: Int) { status.text = "Speech recognition failed (code $error)." }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (spoken.isNullOrBlank()) {
                        status.text = "I didn't catch that. Try again."
                    } else {
                        question.setText(spoken)
                        handleInput(spoken)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            )
        }
    }

    private fun handleInput(text: String) {
        val normalized = text.lowercase(Locale.ROOT)
        val brightnessWord = listOf("brightness", "bright", "roshni", "screen light")
            .any { normalized.contains(it) }
        if (brightnessWord && listOf("kam", "low", "down", "decrease", "dim").any { normalized.contains(it) }) {
            changeBrightness(-32)
            return
        }
        if (brightnessWord && listOf("badha", "zyada", "up", "increase", "high").any { normalized.contains(it) }) {
            changeBrightness(32)
            return
        }
        if (text.isBlank()) {
            status.text = "Say or type a question first."
            return
        }
        val key = secureStore.get("openai_key").orEmpty()
        if (key.isBlank()) {
            status.text = "Add and save an OpenAI API key to ask questions."
            return
        }
        status.text = "Getting an answer..."
        worker.execute {
            try {
                val answer = ProviderClients.askOpenAi(key, text)
                runOnUiThread {
                    status.text = answer
                    speak(answer)
                }
            } catch (error: Exception) {
                runOnUiThread { status.text = "Could not get an answer: ${error.message}" }
            }
        }
    }

    private fun changeBrightness(delta: Int) {
        if (!Settings.System.canWrite(this)) {
            status.text = "Allow brightness access in Android settings, then try again."
            requestBrightnessAccess()
            return
        }
        val current = Settings.System.getInt(
            contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            128
        ).coerceIn(0, 255)
        val updated = (current + delta).coerceIn(10, 255)
        val changed = Settings.System.putInt(
            contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            updated
        )
        status.text = if (changed) {
            if (delta < 0) "Brightness lowered." else "Brightness increased."
        } else {
            "Android could not change brightness."
        }
        if (changed) speak(status.text.toString())
    }

    private fun requestBrightnessAccess() {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun recordVoiceSample() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
            return
        }
        stopRecording()
        val file = File(cacheDir, "voice-sample.m4a")
        try {
            @Suppress("DEPRECATION")
            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            voiceSample = file
            status.text = "Recording voice sample. Tap Stop listening / recording when done."
        } catch (error: Exception) {
            recorder?.release()
            recorder = null
            status.text = "Could not start recording: ${error.message}"
        }
    }

    private fun stopRecording() {
        recorder?.let {
            try {
                it.stop()
                status.text = "Voice sample recorded. It stays on this device until you confirm upload."
            } catch (_: RuntimeException) {
                status.text = "Recording was too short. Record a longer sample and try again."
            } finally {
                it.release()
            }
        }
        recorder = null
    }

    private fun confirmVoiceUpload() {
        stopRecording()
        val sample = voiceSample
        val key = secureStore.get("elevenlabs_key").orEmpty()
        if (key.isBlank()) {
            status.text = "Add and save an ElevenLabs API key first."
            return
        }
        if (sample == null || !sample.exists() || sample.length() == 0L) {
            status.text = "Record a voice sample first."
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Upload voice sample?")
            .setMessage("This recording will be sent to ElevenLabs to create a voice. Continue only if this is your voice and you agree to their processing terms.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Upload") { _, _ ->
                status.text = "Creating your voice..."
                worker.execute {
                    try {
                        val voiceId = ProviderClients.createElevenLabsVoice(key, sample)
                        secureStore.put("elevenlabs_voice_id", voiceId)
                        runOnUiThread { status.text = "Voice created and saved on this device." }
                    } catch (error: Exception) {
                        runOnUiThread { status.text = "Could not create voice: ${error.message}" }
                    }
                }
            }
            .show()
    }

    private fun speak(text: String) {
        val apiKey = secureStore.get("elevenlabs_key").orEmpty()
        val voiceId = secureStore.get("elevenlabs_voice_id").orEmpty()
        if (apiKey.isNotBlank() && voiceId.isNotBlank()) {
            worker.execute {
                try {
                    val audio = ProviderClients.synthesizeElevenLabs(apiKey, voiceId, text)
                    val file = File(cacheDir, "answer.mp3")
                    file.writeBytes(audio)
                    runOnUiThread {
                        mediaPlayer?.release()
                        mediaPlayer = MediaPlayer().apply {
                            setDataSource(file.absolutePath)
                            setOnCompletionListener { it.release(); mediaPlayer = null }
                            setOnPreparedListener { it.start() }
                            prepareAsync()
                        }
                    }
                } catch (error: Exception) {
                    runOnUiThread {
                        status.text = "Voice playback failed: ${error.message}"
                        speakWithAndroid(text)
                    }
                }
            }
        } else {
            speakWithAndroid(text)
        }
    }

    private fun speakWithAndroid(text: String) {
        if (ttsReady) {
            textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis-answer")
        }
    }

    override fun onDestroy() {
        stopRecording()
        speechRecognizer?.destroy()
        textToSpeech?.shutdown()
        mediaPlayer?.release()
        worker.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_AUDIO = 100
    }
}
