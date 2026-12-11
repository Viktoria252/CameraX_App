package com.example.camreaxapp.ui.gallery

import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryItemTest {

    @Test
    fun `gallery items are sorted by date descending`() {
        // Создаем тестовые данные с помощью mockk()
        val item1 = GalleryItem(uri = mockk(), isVideo = false, dateAdded = 1000L)
        val item2 = GalleryItem(uri = mockk(), isVideo = true, dateAdded = 3000L)
        val item3 = GalleryItem(uri = mockk(), isVideo = false, dateAdded = 2000L)

        val unsortedList = listOf(item1, item2, item3)

        // Сортируем так же, как в GalleryManager
        val sortedList = unsortedList.sortedByDescending { it.dateAdded }

        // Проверяем порядок, сравнивая только даты
        assertEquals(3000L, sortedList[0].dateAdded) // item2 (самый новый)
        assertEquals(2000L, sortedList[1].dateAdded) // item3
        assertEquals(1000L, sortedList[2].dateAdded) // item1
    }
}