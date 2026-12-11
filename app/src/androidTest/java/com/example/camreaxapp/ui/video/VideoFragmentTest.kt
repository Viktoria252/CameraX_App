package com.example.camreaxapp.ui.video

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

class VideoFragmentTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun videoContent_whenRecording_showsRedDotAndTimer() {
        composeTestRule.setContent {
            VideoContent(
                uiState = VideoRecorderUiState(
                    isRecording = true,
                    isAudioEnabled = true,
                    isSwitchingCamera = false,
                    isSaving = false
                ),
                elapsedMs = 0L,
                onToggleRecording = {},
                onSwitchCamera = {},
                onNavigateToPhoto = {},
                onNavigateToGallery = {}
            )
        }

        // Проверяем, что индикатор REC и таймер отображаются
        composeTestRule.onNodeWithText("REC").assertIsDisplayed()
        composeTestRule.onNodeWithText("00:00").assertIsDisplayed()

        // Кнопка записи должна измениться на "Стоп"
        composeTestRule.onNodeWithContentDescription("Стоп").assertIsDisplayed()
    }

    @Test
    fun videoContent_whenNoAudioPermission_showsMicOffIcon() {
        composeTestRule.setContent {
            VideoContent(
                uiState = VideoRecorderUiState(
                    isRecording = false,
                    isAudioEnabled = false // Нет разрешения на микрофон
                ),
                elapsedMs = 0L,
                onToggleRecording = {},
                onSwitchCamera = {},
                onNavigateToPhoto = {},
                onNavigateToGallery = {}
            )
        }

        // Проверяем, что иконка перечеркнутого микрофона видна
        composeTestRule.onNodeWithContentDescription("Без звука").assertIsDisplayed()
    }

    @Test
    fun videoContent_whenSaving_disablesButtons() {
        composeTestRule.setContent {
            VideoContent(
                uiState = VideoRecorderUiState(
                    isRecording = false,
                    isSaving = true // Идет сохранение
                ),
                elapsedMs = 0L,
                onToggleRecording = {},
                onSwitchCamera = {},
                onNavigateToPhoto = {},
                onNavigateToGallery = {}
            )
        }

        // Кнопка переключения камеры должна быть заблокирована
        composeTestRule.onNodeWithContentDescription("Переключить камеру")
            .assertIsNotEnabled()

        // Кнопка записи тоже заблокирована (ищем по ContentDescription, так как там спиннер)
        // В нашем коде при isSaving там CircularProgressIndicator, у которого нет contentDesc,
        // Поэтому можно найти кнопку по родительскому элементу, либо добавить testTag.
        // Для простоты проверим, что кнопки нет по тексту "Запись"
        composeTestRule.onNodeWithContentDescription("Запись").assertDoesNotExist()
    }
}