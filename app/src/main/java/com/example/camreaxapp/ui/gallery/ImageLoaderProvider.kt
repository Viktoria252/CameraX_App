package com.example.camreaxapp.ui.gallery

import android.content.Context
import coil.ImageLoader
import coil.decode.VideoFrameDecoder

object ImageLoaderProvider {
    @Volatile
    private var imageLoader: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return imageLoader ?: synchronized(this) {
            imageLoader ?: ImageLoader.Builder(context)
                .components {
                    // Добавляем поддержку видео ГЛОБАЛЬНО
                    add(VideoFrameDecoder.Factory())
                }
                .build()
                .also { imageLoader = it }
        }
    }
}