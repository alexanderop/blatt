package io.github.alexanderop.blatt

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp")
class ShareTest {
    @get:Rule val app = createEmptyComposeRule()

    @Test fun sharingRequiresExplicitSave() {
        val intent = Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java)
            .setAction(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "glimmer")
        ActivityScenario.launch<MainActivity>(intent).use {
            app.onNodeWithText("glimmer").assertExists()
            app.onNodeWithText("Cancel").performClick()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            app.onNodeWithText("Your first word").assertExists()
        }
    }
}
