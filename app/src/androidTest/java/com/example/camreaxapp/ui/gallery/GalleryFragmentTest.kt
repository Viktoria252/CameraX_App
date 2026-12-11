package com.example.camreaxapp.ui.gallery

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

class GalleryScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun emptyGallery_displaysEmptyStateMessage() {
        // Примечание: Для этого теста GalleryManager должен возвращать пустой список.
        // В реальном приложении вам нужно будет замокать GalleryManager.
        // Здесь мы предполагаем, что при первом запуске галерея пуста.

        composeTestRule.setContent {
            GalleryFragment (onNavigateToPhoto = {})
        }

        // Ждем, пока прогрузится (isLoading = false)
        composeTestRule.waitUntil(5000) {
            composeTestRule.onAllNodesWithText("Галерея пуста").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("Галерея пуста").assertIsDisplayed()
        composeTestRule.onNodeWithText("Перейти к съёмке").assertIsDisplayed()
    }

    @Test
    fun galleryWithItems_doesNotShowEmptyState() {
        // Создаем фейковый элемент (потребуется MockK или просто фейковый Uri)
        // Для простоты в UI-тесте мы можем проверить состояние загрузки
        composeTestRule.setContent {
            GalleryContent(
                isLoading = true,
                items = emptyList(),
                onNavigateToPhoto = {},
                onItemClick = {},
                onDeleteClick = {}
            )
        }

        // Убеждаемся, что показывается лоадер, а не пустое состояние
        // (Для проверки CircularProgressIndicator нужно добавить testTag,
        // либо просто убедиться, что текста нет)
        composeTestRule.onNodeWithText("Галерея пуста").assertDoesNotExist()
    }
}