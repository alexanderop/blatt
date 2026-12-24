package io.github.alexanderop.blatt

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class ScreenTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()
    private fun tap(text: String) = app.onNodeWithText(text).performScrollTo().performClick()
    private fun field(label: String, text: String) =
        app.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextInput(text)

    @Test fun saveTrainUndoAndReverse() {
        tap("Add a word")
        field("English word or phrase", "reluctant")
        tap("Enter my own meaning")
        field("German", "widerwillig")
        tap("Save card")
        tap("Start training")
        app.onNodeWithText("widerwillig").assertExists()
        app.onNodeWithText("reluctant").assertDoesNotExist()
        tap("Show answer")
        app.onNodeWithText("reluctant").assertExists()
        tap("Again")
        tap("Undo rating")
        tap("Good")
        tap("Done")
        app.onNodeWithText("All caught up").assertExists()
        tap("Mixed directions  ▾")
        app.onNodeWithText("English → German").performClick()
        tap("Start training")
        app.onNodeWithText("reluctant").assertExists()
        app.onNodeWithText("widerwillig").assertDoesNotExist()
    }

    @Test fun cancelDoesNotCreateCard() {
        tap("Add a word")
        field("English word or phrase", "unsaved")
        tap("Cancel")
        app.onNodeWithText("Your first word").assertExists()
    }
}
