package com.example.camreaxapp.ui.video

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.PendingRecording
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class VideoRecorderUiState(
    val surfaceRequest: SurfaceRequest? = null,
    val cameraSelector: CameraSelector = CameraSelector.DEFAULT_BACK_CAMERA,
    val isRecording: Boolean = false,
    val isSaving: Boolean = false,
    val isSwitchingCamera: Boolean = false,
    val isAudioEnabled: Boolean = false,
    val savedVideoUri: Uri? = null,
    val errorMessage: String? = null
)

class VideoRecorderViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(VideoRecorderUiState())
    val uiState: StateFlow<VideoRecorderUiState> = _uiState.asStateFlow()

    private val preview = Preview.Builder().build().apply {
        setSurfaceProvider { request ->
            _uiState.update { it.copy(surfaceRequest = request) }
        }
    }

    private val recorder = Recorder.Builder()
        .setQualitySelector(
            QualitySelector.fromOrderedList(
                listOf(
                    Quality.UHD,   // 4K — если поддерживается
                    Quality.FHD,   // 1080p
                    Quality.HD,    // 720p
                    Quality.SD     // 480p — самый безопасный вариант
                ),
                // Если ни одно из перечисленных качеств не поддерживается,
                // попробовать любое доступное (даже если оно ниже SD)
                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
            )
        )
        .build()

    private val videoCapture = VideoCapture.withOutput(recorder)

    private var cameraProvider: ProcessCameraProvider? = null
    private var currentLifecycleOwner: LifecycleOwner? = null
    private var activeSession: RecordingSession? = null

    private class RecordingSession(
        val recording: Recording,
        val finalizeDeferred: CompletableDeferred<VideoRecordEvent.Finalize> = CompletableDeferred()
    )

    fun updateAudioPermission(hasPermission: Boolean) {
        _uiState.update { it.copy(isAudioEnabled = hasPermission) }
    }

    /**
     * Привязывает Preview и VideoCapture к жизненному циклу экрана.
     * Использует классический bindToLifecycle без SessionConfig,
     * чтобы избежать IllegalArgumentException на устройствах,
     * не поддерживающих SessionConfig с этой комбинацией Use Cases.
     */
    suspend fun bindCamera(appContext: Context, lifecycleOwner: LifecycleOwner) {
        val provider = try {
            ProcessCameraProvider.awaitInstance(appContext)
        } catch (e: Exception) {
            Log.e(TAG, "awaitInstance failed", e)
            _uiState.update { it.copy(errorMessage = "Камера недоступна: ${e.message}") }
            return
        }
        cameraProvider = provider
        currentLifecycleOwner = lifecycleOwner

        val selector = _uiState.value.cameraSelector
        if (!provider.hasCamera(selector)) {
            _uiState.update { it.copy(errorMessage = "Камера недоступна на этом устройстве") }
            cameraProvider = null
            currentLifecycleOwner = null
            return
        }

        try {
            provider.bindToLifecycle(
                lifecycleOwner,
                selector,
                preview,
                videoCapture
            )
            Log.d(TAG, "bindToLifecycle OK for $selector")
            // «Висим» до отмены LaunchedEffect (уход с экрана)
            awaitCancellation()
        } catch (e: Exception) {
            Log.e(TAG, "bindToLifecycle failed", e)
            _uiState.update { it.copy(errorMessage = "Ошибка конфигурации камеры: ${e.message}") }
        } finally {
            stopRecordingAndWait()
            try {
                provider.unbind(preview, videoCapture)
            } catch (e: Exception) {
                Log.w(TAG, "unbind failed", e)
            }
            cameraProvider = null
            currentLifecycleOwner = null
        }
    }

    /**
     * Переключает камеру. Без SessionConfig это делается повторным
     * bindToLifecycle с теми же Preview + VideoCapture и новым CameraSelector.
     * CameraX сам атомарно перепривяжет Use Cases к другой камере.
     * Запись (activeSession) при этом НЕ трогается.
     */
    fun switchCamera() {
        val provider = cameraProvider ?: return
        val lifecycleOwner = currentLifecycleOwner ?: return
        if (_uiState.value.isSwitchingCamera) return

        val nextSelector = if (_uiState.value.cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        if (!provider.hasCamera(nextSelector)) {
            _uiState.update { it.copy(errorMessage = "Камера недоступна") }
            return
        }

        _uiState.update { it.copy(isSwitchingCamera = true, errorMessage = null) }

        try {
            // 1. Отвязываем текущую привязку, но НЕ трогаем activeSession
            provider.unbind(preview, videoCapture)

            // 2. Привязываем те же Use Cases к новой камере
            provider.bindToLifecycle(
                lifecycleOwner,
                nextSelector,
                preview,
                videoCapture
            )
            _uiState.update { it.copy(cameraSelector = nextSelector) }
            Log.d(TAG, "switchCamera OK -> $nextSelector, activeRecording=${activeSession != null}")
        } catch (e: Exception) {
            Log.e(TAG, "switchCamera failed", e)
            _uiState.update { it.copy(errorMessage = "Ошибка переключения: ${e.message}") }
        } finally {
            _uiState.update { it.copy(isSwitchingCamera = false) }
        }
    }

    @SuppressLint("MissingPermission")
    fun toggleRecording(context: Context) {
        if (_uiState.value.isSwitchingCamera) return

        if (activeSession != null) {
            _uiState.update { it.copy(isSaving = true) }
            viewModelScope.launch { stopRecordingAndWait() }
        } else {
            startRecording(context)
        }
    }

    /** Вызывается из ON_PAUSE. Живёт в viewModelScope, не отменяется композицией. */
    fun stopRecordingInBackground() {
        if (activeSession == null) return
        viewModelScope.launch { stopRecordingAndWait() }
    }

    fun clearSavedUri() {
        _uiState.update { it.copy(savedVideoUri = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    @SuppressLint("MissingPermission")
    private fun startRecording(context: Context) {
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "VID_${System.currentTimeMillis()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CameraX-App")
        }

        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )
            .setContentValues(contentValues)
            .build()

        var pending: PendingRecording = videoCapture.output
            .prepareRecording(context, outputOptions)

        // Аудио — только при наличии разрешения
        val hasAudio = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasAudio) {
            pending = pending.withAudioEnabled()
        }
        _uiState.update { it.copy(isAudioEnabled = hasAudio) }

        val finalizeDeferred = CompletableDeferred<VideoRecordEvent.Finalize>()

        val recording = pending
            .asPersistentRecording()
            .start(ContextCompat.getMainExecutor(context)) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        Log.d(TAG, "Recording started")
                        _uiState.update {
                            it.copy(isRecording = true, savedVideoUri = null, errorMessage = null)
                        }
                    }
                    is VideoRecordEvent.Finalize -> {
                        Log.d(
                            TAG,
                            "Finalize: hasError=${event.hasError()}, error=${event.error}, uri=${event.outputResults.outputUri}"
                        )
                        finalizeDeferred.complete(event)
                        _uiState.update {
                            it.copy(
                                isRecording = false,
                                isSaving = false,
                                savedVideoUri = if (!event.hasError()) event.outputResults.outputUri else null,
                                errorMessage = if (event.hasError()) "Ошибка записи: ${event.error}" else null
                            )
                        }
                    }
                }
            }

        activeSession = RecordingSession(recording, finalizeDeferred)
    }

    suspend fun stopRecordingAndWait() {
        val session = activeSession ?: return
        activeSession = null
        try {
            session.recording.stop()
        } catch (e: Exception) {
            Log.e(TAG, "recording.stop() failed", e)
        }
        withTimeoutOrNull(3000L) {
            session.finalizeDeferred.await()
        }
        _uiState.update { it.copy(isRecording = false, isSaving = false) }
    }

    companion object {
        private const val TAG = "VideoRecorderVM"
    }
}