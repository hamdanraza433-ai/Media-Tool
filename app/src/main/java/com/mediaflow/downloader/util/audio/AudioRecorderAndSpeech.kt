package com.mediaflow.downloader.util.audio

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.mediaflow.downloader.data.model.MediaType
import com.mediaflow.downloader.util.video.FFmpegRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

object AudioRecorderAndSpeech {

    private const val TAG = "AudioRecorderAndSpeech"
    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var recordingStartTime: Long = 0L

    /**
     * Starts recording audio from the microphone into a high-quality M4A (AAC) file.
     */
    fun startRecording(context: Context): Result<Unit> {
        return try {
            try {
                mediaRecorder?.stop()
                mediaRecorder?.release()
            } catch (ignored: Exception) {}
            mediaRecorder = null
            currentRecordingFile?.delete()
            currentRecordingFile = null

            val outputFile = File.createTempFile("rec_", ".m4a", context.cacheDir)
            currentRecordingFile = outputFile

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(192000)
                setAudioSamplingRate(44100)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }

            mediaRecorder = recorder
            recordingStartTime = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Start recording error: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun getMaxAmplitude(): Int {
        return try {
            mediaRecorder?.maxAmplitude ?: 0
        } catch (e: Exception) {
            0
        }
    }

    fun isRecording(): Boolean = mediaRecorder != null

    /**
     * Stops recording and saves the resulting file to the device gallery / MediaStore.
     */
    suspend fun stopRecording(context: Context, customName: String? = null): Result<Uri?> = withContext(Dispatchers.IO) {
        val recorder = mediaRecorder ?: return@withContext Result.success(null)
        val file = currentRecordingFile ?: return@withContext Result.success(null)

        try {
            recorder.stop()
            recorder.release()
            mediaRecorder = null

            if (!file.exists() || file.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Recording file is empty"))
            }

            val targetName = if (!customName.isNullOrBlank()) {
                "${customName.trim()}.m4a"
            } else {
                "voice_recording_${System.currentTimeMillis()}.m4a"
            }

            val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                context = context,
                tempFile = file,
                targetFileName = targetName,
                mediaType = MediaType.AUDIO,
                mimeType = "audio/mp4"
            )
            Result.success(savedUri)
        } catch (e: Exception) {
            Log.e(TAG, "Stop recording error: ${e.message}", e)
            try { recorder.release() } catch (_: Exception) {}
            mediaRecorder = null
            Result.failure(e)
        } finally {
            file.delete()
            currentRecordingFile = null
        }
    }

    /**
     * Synthesizes text into spoken speech and saves it as an audio file (.wav) in storage.
     */
    suspend fun textToSpeechFile(
        context: Context,
        text: String,
        locale: Locale = Locale.US
    ): Result<Uri> {
        if (text.isBlank()) {
            return Result.failure(IllegalArgumentException("Text cannot be empty"))
        }

        val tempWav = withContext(Dispatchers.IO) {
            File.createTempFile("tts_", ".wav", context.cacheDir)
        }

        return try {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<Unit> { continuation ->
                    var tts: TextToSpeech? = null
                    continuation.invokeOnCancellation {
                        tts?.stop()
                        tts?.shutdown()
                        tempWav.delete()
                    }

                    tts = TextToSpeech(context.applicationContext) { status ->
                        if (status == TextToSpeech.SUCCESS) {
                            tts?.language = locale
                            val utteranceId = "tts_${System.currentTimeMillis()}"

                            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {}

                                override fun onDone(utteranceId: String?) {
                                    tts?.shutdown()
                                    if (continuation.isActive) continuation.resume(Unit)
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    tts?.shutdown()
                                    if (continuation.isActive) {
                                        continuation.resumeWith(Result.failure(RuntimeException("Text to speech synthesis error")))
                                    }
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    tts?.shutdown()
                                    if (continuation.isActive) {
                                        continuation.resumeWith(Result.failure(RuntimeException("Text to speech error code: $errorCode")))
                                    }
                                }
                            })

                            val synthResult = tts?.synthesizeToFile(text, null, tempWav, utteranceId)
                            if (synthResult != TextToSpeech.SUCCESS) {
                                tts?.shutdown()
                                if (continuation.isActive) {
                                    continuation.resumeWith(Result.failure(IllegalStateException("TTS synthesizeToFile failed")))
                                }
                            }
                        } else {
                            tts?.shutdown()
                            if (continuation.isActive) {
                                continuation.resumeWith(Result.failure(IllegalStateException("TTS engine failed to initialize")))
                            }
                        }
                    }
                }
            }

            withContext(Dispatchers.IO) {
                if (!tempWav.exists() || tempWav.length() == 0L) {
                    return@withContext Result.failure(RuntimeException("TTS generated an empty audio file"))
                }
                val savedUri = FFmpegRunner.saveTempFileToMediaStore(
                    context = context,
                    tempFile = tempWav,
                    targetFileName = "speech_synthesis_${System.currentTimeMillis()}.wav",
                    mediaType = MediaType.AUDIO,
                    mimeType = "audio/wav"
                )
                Result.success(savedUri)
            }
        } catch (e: Exception) {
            Log.e(TAG, "TTS error: ${e.message}", e)
            Result.failure(e)
        } finally {
            tempWav.delete()
        }
    }

    /**
     * Transcribes speech audio to text using the on-device SpeechRecognizer.
     */
    suspend fun transcribeSpeech(
        context: Context,
        onPartialResult: ((String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.Main) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            return@withContext Result.failure(IllegalStateException("Speech recognition service is not available on this device"))
        }

        suspendCancellableCoroutine { continuation ->
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            val intent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    recognizer.destroy()
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(RuntimeException("Speech recognition error code: $error")))
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val transcribed = matches?.firstOrNull() ?: ""
                    recognizer.destroy()
                    if (continuation.isActive) {
                        continuation.resume(Result.success(transcribed))
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partialMatches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = partialMatches?.firstOrNull() ?: ""
                    if (text.isNotBlank()) {
                        onPartialResult?.invoke(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            recognizer.startListening(intent)

            continuation.invokeOnCancellation {
                recognizer.cancel()
                recognizer.destroy()
            }
        }
    }
}

