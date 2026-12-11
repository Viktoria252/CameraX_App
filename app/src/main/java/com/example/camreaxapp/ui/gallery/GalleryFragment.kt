package com.example.camreaxapp.ui.gallery

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.camreaxapp.ui.video.VideoPlayerScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun GalleryFragment(
    onNavigateToPhoto: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val galleryManager = remember { GalleryManager(context) }

    // --- Состояния ---
    var items by remember { mutableStateOf<List<GalleryItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var itemToDelete by remember { mutableStateOf<GalleryItem?>(null) }
    var viewingVideoUri by remember { mutableStateOf<Uri?>(null) } // Для показа видео на весь экран
    var viewingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    // --- Функция обновления галереи ---
    fun refreshGallery() {
        scope.launch {
            isLoading = true
            // Запрос к MediaStore — не на главном потоке
            val loaded = withContext(Dispatchers.IO) {
                galleryManager.loadMedia()
            }
            items = loaded
            isLoading = false
        }
    }

    // Загружаем при старте и при возвращении на экран
    LaunchedEffect(Unit) {
        refreshGallery()
    }

    // --- UI ---
    when {
        viewingVideoUri != null -> {
            VideoPlayerScreen(
                videoUri = viewingVideoUri!!,
                onBack = { viewingVideoUri = null },
                onDeleteConfirmed = {
                    scope.launch {
                        // Ищем элемент в списке, чтобы удалить
                        val item = items.find { it.uri == viewingVideoUri }
                        if (item != null) {
                            val success = withContext(Dispatchers.IO) {
                                galleryManager.deleteMedia(item)
                            }
                            if (success) {
                                Toast.makeText(context, "Видео удалено", Toast.LENGTH_SHORT).show()
                                viewingVideoUri = null // Закрываем плеер
                                refreshGallery()       // Обновляем сетку
                            } else {
                                Toast.makeText(context, "Не удалось удалить", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            )
            return
        }
        viewingPhotoUri != null -> {
            PhotoViewerScreen(
                photoUri = viewingPhotoUri!!,
                onBack = { viewingPhotoUri = null },
                onDeleteConfirmed = {
                    scope.launch {
                        val item = items.find { it.uri == viewingPhotoUri }
                        if (item != null) {
                            val success = withContext(Dispatchers.IO) {
                                galleryManager.deleteMedia(item)
                            }
                            if (success) {
                                Toast.makeText(context, "Фото удалено", Toast.LENGTH_SHORT).show()
                                viewingPhotoUri = null
                                refreshGallery()
                            } else {
                                Toast.makeText(context, "Не удалось удалить", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            )
            return
        }
    }

    GalleryContent(
        isLoading = isLoading,
        items = items,
        onNavigateToPhoto = onNavigateToPhoto,
        onItemClick = { item ->
            if (item.isVideo) viewingVideoUri = item.uri else viewingPhotoUri = item.uri
        },
        onDeleteClick = { item ->
            itemToDelete = item
        }
    )

    // --- Диалог подтверждения удаления ---
    itemToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("Удалить файл?") },
            text = { Text("Файл будет удален из галереи и хранилища устройства.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val success = withContext(Dispatchers.IO) {
                                galleryManager.deleteMedia(item)
                            }
                            if (success) {
                                Toast.makeText(context, "Файл удален", Toast.LENGTH_SHORT).show()
                                refreshGallery() // Обновляем галерею
                            } else {
                                Toast.makeText(context, "Не удалось удалить файл", Toast.LENGTH_SHORT).show()
                            }
                            itemToDelete = null
                        }
                    }
                ) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
fun GalleryContent(
    isLoading: Boolean,
    items: List<GalleryItem>,
    onNavigateToPhoto: () -> Unit,
    onItemClick: (GalleryItem) -> Unit,
    onDeleteClick: (GalleryItem) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Галерея") },
                navigationIcon = {
                    IconButton(onClick = onNavigateToPhoto) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                items.isEmpty() -> {
                    // Пустое состояние
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color.Gray
                        )
                        Spacer(Modifier.height(16.dp))
                        Text("Галерея пуста", style = MaterialTheme.typography.titleMedium)
                        Text("Создайте фото или видео", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(24.dp))
                        Button(onClick = onNavigateToPhoto) {
                            Text("Перейти к съёмке")
                        }
                    }
                }
                else -> {
                    // Сетка превью
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 96.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        items(items, key = { it.uri.toString() }) { item ->
                            GalleryItemThumbnail(
                                item = item,
                                onClick = { onItemClick(item) },
                                onDeleteClick = { onDeleteClick(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Ячейка сетки галереи: превью, иконка видео и кнопка удаления.
 */
@Composable
fun GalleryItemThumbnail(
    item: GalleryItem,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val context = LocalContext.current
    // Форматируем дату (item.dateAdded у нас в секундах)
    val dateString = remember(item.dateAdded) {
        val formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ZoneId.systemDefault())
        formatter.format(Instant.ofEpochSecond(item.dateAdded))
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        // Превью
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(item.uri)
                .videoFrameMillis(1000) // Coil проигнорирует это для картинок и применит для видео
                .build(),
            imageLoader = ImageLoaderProvider.get(context), // Используем глобальный загрузчик
            contentDescription = if (item.isVideo) "Видео" else "Фото",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Затемнение снизу для читаемости текста
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                    )
                )
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            // Дата создания
            Text(
                text = dateString,
                color = Color.White,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.BottomStart)
            )

            // Тип контента (иконка)
            if (item.isVideo) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Видео",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                )
            }
        }

        // Кнопка удаления (остается в правом верхнем углу)
        IconButton(
            onClick = onDeleteClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(32.dp)
                .background(Color.Black.copy(alpha = 0.5f))
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Удалить",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

