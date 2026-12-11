package com.example.camreaxapp.ui.video

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.testTag
import java.util.Locale

@Composable
fun VideoFragment(
    onNavigateToPhoto: () -> Unit,
    onNavigateToGallery: () -> Unit,
    viewModel: VideoRecorderViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // --- Разрешение на микрофон ---
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateAudioPermission(granted)
        if (!granted) {
            Toast.makeText(context, "Запись будет без звука", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updateAudioPermission(granted)
        if (!granted) audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // --- Привязка камеры ---
    LaunchedEffect(Unit) {
        viewModel.bindCamera(context.applicationContext, lifecycleOwner)
    }

    // --- Останавливаем запись при уходе в фон ---
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.stopRecordingInBackground()
    }

    // --- Тосты на успех/ошибку ---
    LaunchedEffect(uiState.savedVideoUri) {
        uiState.savedVideoUri?.let { uri ->
            Toast.makeText(context, "Видео сохранено: $uri", Toast.LENGTH_SHORT).show()
            viewModel.clearSavedUri()
        }
    }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearError()
        }
    }

    // --- Таймер длительности записи ---
    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(uiState.isRecording) {
        if (uiState.isRecording) {
            val start = System.currentTimeMillis()
            while (uiState.isRecording) {
                elapsedMs = System.currentTimeMillis() - start
                delay(100)
            }
            elapsedMs = 0L
        }
    }

    // --- UI ---
    VideoContent(
        uiState = uiState,
        elapsedMs = elapsedMs,
        onToggleRecording = { viewModel.toggleRecording(context) },
        onSwitchCamera = { viewModel.switchCamera() },
        onNavigateToPhoto = onNavigateToPhoto,
        onNavigateToGallery = onNavigateToGallery
    )
}

@Composable
fun VideoContent(
    uiState: VideoRecorderUiState,
    elapsedMs: Long,
    onToggleRecording: () -> Unit,
    onSwitchCamera: () -> Unit,
    onNavigateToPhoto: () -> Unit,
    onNavigateToGallery: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Видоискатель
        uiState.surfaceRequest?.let { request ->
            CameraXViewfinder(
                surfaceRequest = request,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Верхняя панель
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Индикатор записи
                if (uiState.isRecording) {
                    Row(
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(10.dp).background(Color.Red, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text("REC", color = Color.Red, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            formatDuration(elapsedMs),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                // Индикатор звука
                if (!uiState.isAudioEnabled) {
                    Icon(Icons.Default.MicOff, contentDescription = "Без звука", tint = Color.Red)
                }
            }
        }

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
                    modifier = Modifier
                        .size(56.dp)
                        .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Галерея", tint = Color.White)
                }

                // Кнопка начала/остановки записи
                Button(
                    onClick = onToggleRecording,
                    enabled = !uiState.isSwitchingCamera && !uiState.isSaving,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            uiState.isSaving -> Color.DarkGray
                            uiState.isRecording -> Color.Red
                            else -> Color.White
                        }
                    )
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (uiState.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                            contentDescription = if (uiState.isRecording) "Стоп" else "Запись",
                            tint = if (uiState.isRecording) Color.White else Color.Red,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                // Переключение камеры
                IconButton(
                    onClick = onSwitchCamera,
                    enabled = !uiState.isSwitchingCamera && !uiState.isSaving,
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            Color.Black.copy(alpha = if (uiState.isSwitchingCamera) 0.2f else 0.5f),
                            CircleShape
                        )
                ) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Переключить камеру", tint = Color.White)
                }
            }

            // Кнопка «Фото»
            TextButton(
                onClick = onNavigateToPhoto,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 104.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            ) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Фото")
            }
        }
    }
}