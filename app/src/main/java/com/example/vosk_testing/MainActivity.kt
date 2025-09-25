package com.example.vosk_testing

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.vosk.*
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.SpeechStreamService
import org.vosk.android.StorageService
import java.io.IOException
import java.io.InputStream

class VoskComposeActivity : ComponentActivity(), RecognitionListener {

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var speechStreamService: SpeechStreamService? = null

    private var onResultCallback: ((String) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d("VoskApp", "onCreate called")

        LibVosk.setLogLevel(LogLevel.INFO)

        // Ask mic permission
        val requestPermissionLauncher =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                Log.d("VoskApp", "Permission granted = $granted")
                if (granted) initModel() else Log.e("VoskApp", "Mic permission denied")
            }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.d("VoskApp", "Requesting RECORD_AUDIO permission")
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            Log.d("VoskApp", "Permission already granted, init model")
            initModel()
        }

        setContent {
            var resultText by remember { mutableStateOf("Preparing...") }
            var modelLoaded by remember { mutableStateOf(false) }

            onResultCallback = { text ->
                resultText += "\n$text"
                Log.d("VoskApp", "Result callback: $text")
                if (text.contains("Model Loaded", ignoreCase = true)) {
                    modelLoaded = true
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = resultText,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp),
                   horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(onClick = { recognizeFile() }, enabled = modelLoaded) {
                        Text("Recognize File")
                    }
                    Button(onClick = { recognizeMicrophone() }, enabled = modelLoaded) {
                        Text("Recognize Mic")
                    }
                    Button(onClick = {resultText=""}) {
                        Text("Clear")
                    }
                }
            }
        }
    }

    private fun initModel() {
        Log.d("VoskApp", "Unpacking model...")
        StorageService.unpack(
            this,
            "model-en-us",
            "model",
            { unpackedModel ->
                Log.d("VoskApp", "Model unpacked successfully")
                model = unpackedModel
                onResultCallback?.invoke("Model Loaded Successfully")
            },
            { e ->
                Log.e("VoskApp", "Failed to unpack model: ${e.message}", e)
                onResultCallback?.invoke("Failed to unpack model: ${e.message}")
            }
        )
    }

    private fun recognizeFile() {
        Log.d("VoskApp", "recognizeFile clicked")
        if (speechStreamService != null) {
            Log.d("VoskApp", "Stopping stream service")
            speechStreamService?.stop()
            speechStreamService = null
        } else {
            try {
                val rec = Recognizer(model, 16000f)
//                val ais: InputStream = assets.open("10001-90210-01803.wav")
                val ais: InputStream = assets.open("love_me_like_you_do.wav")
                if (ais.skip(44) != 44L) throw IOException("File too short")

                speechStreamService = SpeechStreamService(rec, ais, 16000f)
                Log.d("VoskApp", "Starting stream recognition")
                speechStreamService?.start(this)
            } catch (e: IOException) {
                Log.e("VoskApp", "Error in recognizeFile: ${e.message}", e)
                onResultCallback?.invoke("Error: ${e.message}")
            }
        }
    }

    private fun recognizeMicrophone() {
        Log.d("VoskApp", "recognizeMicrophone clicked")
        if (speechService != null) {
            Log.d("VoskApp", "Stopping mic service")
            speechService?.stop()
            speechService = null
        } else {
            try {
                val rec = Recognizer(model, 16000f)
                speechService = SpeechService(rec, 16000f)
                Log.d("VoskApp", "Starting mic recognition")
                speechService?.startListening(this)
            } catch (e: IOException) {
                Log.e("VoskApp", "Error in recognizeMicrophone: ${e.message}", e)
                onResultCallback?.invoke("Error: ${e.message}")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d("VoskApp", "onDestroy: stopping services")
        speechService?.stop()
        speechService?.shutdown()
        speechStreamService?.stop()
    }

    // RecognitionListener callbacks
    override fun onPartialResult(hypothesis: String?) {
        Log.d("VoskApp", "Partial result: $hypothesis")
        onResultCallback?.invoke("Partial: $hypothesis")
    }

    override fun onResult(hypothesis: String?) {
        Log.d("VoskApp", "Result: $hypothesis")
        onResultCallback?.invoke("Result: $hypothesis")
    }

    override fun onFinalResult(hypothesis: String?) {
        Log.d("VoskApp", "Final result: $hypothesis")
        onResultCallback?.invoke("Final: $hypothesis")
    }

    override fun onError(e: java.lang.Exception?) {
        Log.e("VoskApp", "Recognition error: ${e?.message}", e)
        onResultCallback?.invoke("Error: ${e?.message}")
    }

    override fun onTimeout() {
        Log.d("VoskApp", "Timeout reached")
        onResultCallback?.invoke("Timeout!")
    }
}
