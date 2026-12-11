package com.example.camreaxapp.ui.photo

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camreaxapp.ui.photo.CameraViewModel
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput


@Composable
fun CameraFragment(
    onNavigateToVideo: () -> Unit,
    onNavigateToGallery: () -> Unit,
    viewModel: CameraViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var hasRequestedPermission by remember { mutableStateOf(false) }
    val flashAlpha = remember { Animatable(0f) }
    val coordinateTransformer = remember { MutableCoordinateTransformer() }

    // Запрос разрешения
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasRequestedPermission = true
        if (!isGranted) {
            Toast.makeText(context, "Разрешение на камеру не предоставлено", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasRequestedPermission) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                hasRequestedPermission = true
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    // Привязка камеры
    LaunchedEffect(hasRequestedPermission) {
        if (hasRequestedPermission && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            viewModel.bindCamera(context, lifecycleOwner)
        }
    }

    // Обработка успеха/ошибки
    LaunchedEffect(uiState.savedPhotoUri) {
        uiState.savedPhotoUri?.let {
            Toast.makeText(context, "Фото сохранено", Toast.LENGTH_SHORT).show()
            viewModel.clearSavedUri()
        }
    }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearError()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Видоискатель (CameraXViewfinder)
        uiState.surfaceRequest?.let { request ->
            CameraXViewfinder(
                surfaceRequest = request,
                modifier = Modifier.fillMaxSize()
                    // Обработка зума (пинч)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            viewModel.zoomBy(zoom)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            with(coordinateTransformer) {
                                val surfaceCoords = offset.transform()
                                // Передаём request в метод фокусировки
                                viewModel.focusOnPoint(request, surfaceCoords.x, surfaceCoords.y)
                            }
                        }
                    },
                coordinateTransformer = coordinateTransformer
            )
        }

        // Анимация вспышки
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = flashAlpha.value))
        )

        // Нижняя панель
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Галерея
                IconButton(
                    onClick = onNavigateToGallery,
                    modifier = Modifier.size(56.dp).background(Color.Black.copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Галерея", tint = Color.White)
                }

                // Кнопка съёмки
                Button(
                    onClick = {
                        if (uiState.isSaving) return@Button
                        scope.launch {
                            flashAlpha.snapTo(0.8f)
                            flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 350))
                        }
                        viewModel.takePhoto(context)
                    },
                    enabled = !uiState.isSaving && hasRequestedPermission,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp))
                    } else {
                        Icon(Icons.Default.PhotoCamera, contentDescription = "Сделать фото")
                    }
                }

                // Переключение камеры
                IconButton(
                    onClick = { viewModel.switchCamera(lifecycleOwner) },
                    enabled = !uiState.isSaving,
                    modifier = Modifier.size(56.dp).background(Color.Black.copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Переключить камеру", tint = Color.White)
                }
            }

            // Кнопка «Видео»
            TextButton(
                onClick = onNavigateToVideo,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 104.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            ) {
                Icon(Icons.Default.Videocam, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Видео")
            }
        }
    }
}