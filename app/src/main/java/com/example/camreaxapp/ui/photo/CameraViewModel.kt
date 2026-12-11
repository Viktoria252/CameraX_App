package com.example.camreaxapp.ui.photo

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest

data class CameraUiState(
    val surfaceRequest: SurfaceRequest? = null, // <-- Добавлено для превью
    val isSaving: Boolean = false,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val savedPhotoUri: Uri? = null,
    val errorMessage: String? = null
)

class CameraViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var preview: Preview? = null

    suspend fun bindCamera(context: Context, lifecycleOwner: LifecycleOwner) {
        try {
            val provider = ProcessCameraProvider.awaitInstance(context)
            cameraProvider = provider

            if (imageCapture == null) {
                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
            }
            if (preview == null) {
                preview = Preview.Builder().build().also {
                    // Передаем SurfaceRequest в Compose
                    it.setSurfaceProvider { request ->
                        _uiState.update { state -> state.copy(surfaceRequest = request) }
                    }
                }
            }

            bindUseCases(lifecycleOwner)
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update { it.copy(errorMessage = "Камера недоступна: ${e.message}") }
        } finally {
            // Отвязываем ТОЛЬКО СВОИ Use Cases
            preview?.let { p ->
                imageCapture?.let { ic ->
                    cameraProvider?.unbind(p, ic)
                }
            }
            cameraProvider = null
            camera = null
            imageCapture = null
            preview = null
        }
    }

    private fun bindUseCases(lifecycleOwner: LifecycleOwner) {
        val provider = cameraProvider ?: return
        val capture = imageCapture ?: return
        val pv = preview ?: return

        val cameraSelector = CameraSelector.Builder()
            .requireLensFacing(_uiState.value.lensFacing)
            .build()

        if (!provider.hasCamera(cameraSelector)) {
            _uiState.update { it.copy(errorMessage = "Выбранная камера недоступна") }
            if (_uiState.value.lensFacing != CameraSelector.LENS_FACING_BACK) {
                _uiState.update { it.copy(lensFacing = CameraSelector.LENS_FACING_BACK) }
                bindUseCases(lifecycleOwner)
            }
            return
        }

        try {
            provider.unbind(pv, capture) // Отвязываем только свои
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                pv,
                capture
            )
        } catch (e: Exception) {
            _uiState.update { it.copy(errorMessage = "Ошибка запуска камеры: ${e.message}") }
        }
    }

    fun switchCamera(lifecycleOwner: LifecycleOwner) {
        _uiState.update {
            it.copy(
                lensFacing = if (it.lensFacing == CameraSelector.LENS_FACING_BACK) {
                    CameraSelector.LENS_FACING_FRONT
                } else {
                    CameraSelector.LENS_FACING_BACK
                }
            )
        }
        bindUseCases(lifecycleOwner)
    }

    @SuppressLint("MissingPermission")
    fun takePhoto(context: Context) {
        if (_uiState.value.isSaving) return
        val capture = imageCapture ?: return

        _uiState.update { it.copy(isSaving = true) }

        val name = "IMG_${System.currentTimeMillis()}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CameraX-App")
            }
        }

        val outputOptions = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        ).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    _uiState.update {
                        it.copy(isSaving = false, savedPhotoUri = outputFileResults.savedUri)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = "Ошибка захвата: ${exception.message}")
                    }
                }
            }
        )
    }

    fun focusOnPoint(surfaceRequest: SurfaceRequest, x: Float, y: Float) {
        val capture = imageCapture ?: return
        val cam = camera ?: return

        // 1. Создаём фабрику на основе разрешения поверхности
        val factory = SurfaceOrientedMeteringPointFactory(
            surfaceRequest.resolution.width.toFloat(),
            surfaceRequest.resolution.height.toFloat()
        )

        // 2. Теперь createPoint доступен у экземпляра фабрики
        val point = factory.createPoint(x, y)

        // 3. Запускаем фокусировку
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF
        ).build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun zoomBy(scaleFactor: Float) {
        val cam = camera ?: return
        val currentZoom = cam.cameraInfo.zoomState.value?.zoomRatio ?: 1f
        cam.cameraControl.setZoomRatio(currentZoom * scaleFactor)
    }

    fun clearSavedUri() = _uiState.update { it.copy(savedPhotoUri = null) }
    fun clearError() = _uiState.update { it.copy(errorMessage = null) }
}