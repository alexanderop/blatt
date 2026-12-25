package io.github.alexanderop.blatt.feature.library.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import io.github.alexanderop.blatt.app.elm.Msg
import io.github.alexanderop.blatt.app.state.*
import io.github.alexanderop.blatt.core.ui.*
import io.github.alexanderop.blatt.feature.dictionary.Sense
import java.util.UUID

@Composable fun AddIcon() {
    Text("+", Modifier.clearAndSetSemantics { contentDescription = "Add word" },
        style = MaterialTheme.typography.headlineMedium)
}

@Composable fun Attribution(source: String = "") {
    val handler = LocalUriHandler.current
    fun open(url: String) { runCatching { handler.openUri(url) } }
    if (source.isNotEmpty()) {
        TextButton({ open("https://en.wiktionary.org/wiki/" + Uri.encode(source.replace(' ', '_'))) }) {
            Hint("Wiktionary · $source ↗")
        }
    }
    TextButton({ open("https://freedictionaryapi.com/") }) { Hint("Dictionary by FreeDictionaryAPI.com ↗") }
    TextButton({ open("https://creativecommons.org/licenses/by-sa/4.0/") }) {
        Hint("Adapted from Wiktionary · CC BY-SA 4.0 ↗")
    }
}

@Composable
fun Editor(lib: Library, old: Word?, shared: String, send: (Msg) -> Unit,
           close: () -> Unit, done: (String) -> Unit) {
    val longText = '\n' in shared || shared.length > 80 || shared.split(Regex("\\s+")).size > 4
    var term by rememberSaveable { mutableStateOf(old?.term ?: if (longText) "" else shared) }
    var sentence by rememberSaveable { mutableStateOf(old?.sentence ?: if (longText) shared else "") }
    var book by rememberSaveable { mutableStateOf(old?.book.orEmpty()) }
    var de by rememberSaveable { mutableStateOf(old?.answer?.german.orEmpty()) }
    var def by rememberSaveable { mutableStateOf(old?.answer?.definition.orEmpty()) }
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    var confirm by remember { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(old != null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var touched by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(old?.answer) {
        if (!touched && old != null) {
            de = old.answer.german
            def = old.answer.definition
        }
    }
    val duplicate = lib.words.find { it.id != old?.id && it.term.equals(term.trim(), true) }
    val valid = term.isNotBlank() && term.length <= 100 && !term.contains('\n')
    fun save(lookup: Boolean) {
        val id = old?.id ?: UUID.randomUUID().toString()
        val changed = old != null && !old.term.equals(term.trim(), true)
        val base = if (old == null || changed) Word(id, term.trim()) else old
        val sense = base.suggestions.getOrNull(picked) ?: base.answer
        val answer = if (lookup && changed) Sense("", "") else sense.copy(german = de.trim(), definition = def.trim())
        val word = base.copy(term = term.trim(), sentence = sentence.trim(), book = book.trim(),
            answer = answer, pending = lookup, lookupId = UUID.randomUUID().toString())
        send(Msg.Save(word))
        done(if (lookup) "Saved · looking up ${word.term}" else "Card saved")
    }
    BackHandler { close() }
    if (confirm && old != null) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("Delete ${old.term}?") }, text = { Text("Both review histories will be removed.") },
        confirmButton = { TextButton({ send(Msg.Delete(old.id)); done("Word deleted") }) { Text("Delete") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } })
    val focus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(close) { Text("Cancel", color = colors.onSurface) }
            if (old != null) TextButton({ confirm = true }) { Text("Delete", color = colors.error) }
        }
        Heading(if (old == null) "Save word" else "Word details")
        OutlinedTextField(term, { term = it.take(100) }, Modifier.fillMaxWidth().focusRequester(focus),
            singleLine = true, label = { Text("English word or phrase") })
        if (old == null && shared.isEmpty()) LaunchedEffect(Unit) { focus.requestFocus() }
        if (duplicate != null) {
            Hint("Already saved · ${duplicate.answer.german}. A different meaning gets a separate card.")
        }
        if (old == null && !manual) {
            Primary("Save word", valid && duplicate == null) { save(true) }
            Hint("Only the English term goes to FreeDictionaryAPI.com and, if needed, Wiktionary. Offline lookups wait for a connection.")
        }
        Field(sentence, "Sentence (optional)", false) { sentence = it.take(2000) }
        Field(book, "Book (optional)") { book = it.take(200) }
        if (old == null && !manual) {
            OutlinedButton({ manual = true }) { Text("Enter my own meaning") }
        }
        if (manual) {
            if (old?.pending == true) Hint("Lookup queued. Saving your own translation stops the lookup for this card.")
            if (old != null && old.suggestions.isNotEmpty()) {
                if (old.source.isNotBlank() && !old.source.equals(old.term, true)) Hint("Dictionary form · ${old.source}")
                val phonetics = old.suggestions.firstOrNull { it.ipa.isNotBlank() }?.ipa
                if (phonetics != null) Hint(phonetics)
                if (!old.pending && old.suggestions.none { it.german.isNotBlank() }) {
                    Hint("German translation unavailable. Look up again or enter it yourself.")
                }
                Text("Choose a meaning", style = MaterialTheme.typography.titleMedium)
                val options = old.suggestions
                options.take(if (expanded) options.size else 3).forEachIndexed { index, s ->
                    Surface(onClick = {
                        picked = index
                        touched = true
                        de = s.german
                        def = s.definition
                    }, shape = MaterialTheme.shapes.medium,
                        color = if (picked == index) colors.secondaryContainer else colors.surface) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(s.german.ifBlank { "Add German translation" })
                            Hint(listOf(s.part, s.definition).filter { it.isNotBlank() }.joinToString(" · "))
                            if (s.example.isNotBlank()) Hint(s.example)
                        }
                    }
                }
                if (options.size > 3) TextButton({ expanded = !expanded }) {
                    Text(if (expanded) "Show fewer" else "All ${options.size} meanings")
                }
            }
            Field(de, "German") { touched = true; de = it.take(500) }
            Field(def, "English definition", false) { touched = true; def = it.take(1000) }
            val repeated = lib.words.any { it.id != old?.id && it.term.equals(term.trim(), true) &&
                it.answer.german.equals(de.trim(), true) }
            if (repeated && de.isNotBlank()) Hint("This word and meaning are already saved.")
            Primary("Save card", valid && de.isNotBlank() && !repeated) { save(false) }
            if (old != null) OutlinedButton({ save(true) }, enabled = valid) { Text("Look up again") }
        }
        Attribution(old?.source.orEmpty())
    }
}
