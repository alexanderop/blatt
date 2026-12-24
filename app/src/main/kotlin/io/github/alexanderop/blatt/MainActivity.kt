package io.github.alexanderop.blatt

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import io.github.alexanderop.blatt.app.runtime.Blatt
import io.github.alexanderop.blatt.core.ui.colors
import io.github.alexanderop.blatt.feature.library.ui.LibraryScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val runtime = application as Blatt
        val shared = when (intent.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            else -> null
        }?.toString()?.trim()?.take(2000).orEmpty()
        val quick = intent.action in listOf(Intent.ACTION_SEND, Intent.ACTION_PROCESS_TEXT, "$packageName.ADD")
        setContent {
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize(), color = colors.background) {
                    Box(Modifier.safeDrawingPadding().imePadding()) {
                        if (runtime.readError) Text("Could not read the library. Your saved data has been preserved.")
                        else LibraryScreen(runtime.model, runtime::dispatch, shared, quick, ::finish)
                    }
                }
            }
        }
    }
}
