package io.github.alexanderop.blatt.feature.library.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.blatt.app.elm.*
import io.github.alexanderop.blatt.app.state.*
import io.github.alexanderop.blatt.core.ui.*
import io.github.alexanderop.blatt.feature.review.*
import kotlinx.coroutines.delay

@Composable
fun LibraryScreen(model: Model, send: (Msg) -> Unit, shared: String, quick: Boolean, finish: () -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    var edit by rememberSaveable { mutableStateOf(if (quick) "" else null) }
    var practice by rememberSaveable { mutableStateOf(false) }
    var notice by rememberSaveable { mutableStateOf("") }
    val lib = model.library
    fun close() { if (quick) finish() else edit = null }
    fun leave() { practice = false; send(Msg.Leave) }

    if (edit != null) {
        Editor(lib, edit?.let(lib::word), shared, send, ::close) { message ->
            notice = message
            close()
        }
        return
    }
    if (practice && model.session != null) {
        BackHandler { leave() }
        Training(lib, model.session, send, ::leave)
        return
    }
    BackHandler(enabled = all) { all = false }
    var query by rememberSaveable { mutableStateOf("") }
    var modeOpen by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lib) {
        while (true) { now = System.currentTimeMillis(); delay(30000) }
    }
    LaunchedEffect(notice) { if (notice.isNotBlank()) { delay(4000); notice = "" } }
    val due = lib.queue(now).size
    val needs = lib.words.count { !it.ready }
    val shown = if (all) lib.words.filter {
        listOf(it.term, it.answer.german, it.book).any { value -> value.contains(query, true) }
    }.sortedBy { it.ready } else lib.words.take(5)

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Heading(if (all) "Words" else "Today")
                Hint(if (all) "${lib.words.size} saved · $needs need attention" else "English ⇄ German")
            }
            if (notice.isNotBlank()) item { Text(notice) }
            if (lib.words.isEmpty()) item {
                Panel {
                    Heading("Your first word")
                    Text("Share a word from your reader or type one from a printed book.")
                    Primary("Add a word") { edit = "" }
                }
            } else if (all) {
                item { Field(query, "Search words or books") { query = it } }
                if (shown.isEmpty()) item { Hint("No matching words") }
            } else {
                item {
                    Panel(hero = true) {
                        Hint("Daily review")
                        Heading(when {
                            due > 0 -> "$due " + if (due == 1) "word due" else "words due"
                            lib.words.none { it.ready } -> "Preparing cards"
                            else -> "All caught up"
                        })
                        Box {
                            FilledTonalButton({ modeOpen = true }, Modifier.fillMaxWidth()) {
                                Text(lib.mode.label + "  ▾")
                            }
                            DropdownMenu(modeOpen, { modeOpen = false }) {
                                Mode.entries.forEach { mode ->
                                    DropdownMenuItem({ Text(mode.label) }, {
                                        modeOpen = false
                                        send(Msg.Select(mode))
                                    })
                                }
                            }
                        }
                        if (due > 0) Primary("Start training") { send(Msg.Start); practice = true }
                        else if (lib.words.any { it.ready }) Hint("Come back later or switch direction.")
                    }
                }
                if (needs > 0) item {
                    OutlinedButton({ all = true; query = "" }, Modifier.fillMaxWidth()) {
                        Text("Pending or missing meanings · $needs")
                    }
                }
                item { Text("Recently saved", style = MaterialTheme.typography.titleLarge) }
            }
            items(shown, key = { it.id }) { w ->
                Surface(onClick = { edit = w.id }, shape = MaterialTheme.shapes.large,
                    color = colors.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(w.term, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Hint(when {
                            w.ready -> w.answer.german
                            w.pending -> "Lookup queued · edit or retry"
                            w.suggestions.any { it.german.isNotBlank() } -> "Choose meaning"
                            else -> "Add translation"
                        })
                        if (w.book.isNotBlank()) Hint(w.book)
                    }
                }
            }
            item { Attribution() }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            TabButton("Today", !all) { all = false }
            FilledTonalIconButton({ edit = "" }, Modifier.size(56.dp)) {
                AddIcon()
            }
            TabButton("Words", all) { query = ""; all = true }
        }
    }
}

@Composable
private fun TabButton(label: String, selected: Boolean, action: () -> Unit) {
    if (selected) FilledTonalButton(action) { Text(label) }
    else TextButton(action) { Text(label, color = colors.onSurfaceVariant) }
}

@Composable
private fun Training(lib: Library, s: Session, send: (Msg) -> Unit, leave: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(leave) { Text("Close", color = colors.onSurface) }
            if (s.previous != null) TextButton({ send(Msg.Undo) }) { Text("Undo rating", color = colors.onSurface) }
        }
        val p = s.queue.firstOrNull()
        val w = p?.let { lib.word(it.id) }
        if (p == null || w == null) {
            Heading("Session complete")
            Text("${s.completed} reviewed")
            Primary("Done", action = leave)
            return@Column
        }
        Hint("${s.queue.size} left  ·  ${s.completed} reviewed")
        Panel {
            Spacer(Modifier.height(20.dp))
            Hint(if (p.english) "Say it in English" else "Say it in German")
            Heading(if (p.english) w.answer.german else w.term)
            Spacer(Modifier.height(20.dp))
            if (s.revealed) {
                HorizontalDivider()
                Heading(if (p.english) w.term else w.answer.german)
                if (w.answer.ipa.isNotBlank()) Hint(w.answer.ipa)
                if (w.answer.definition.isNotBlank()) Text(w.answer.definition)
                val example = w.sentence.ifBlank { w.answer.example }
                if (example.isNotBlank()) Text("“$example”")
                if (w.book.isNotBlank()) Hint(w.book)
                if (w.source.isNotEmpty()) Hint("Wiktionary · FreeDictionaryAPI.com · CC BY-SA 4.0")
            }
        }
        if (!s.revealed) Primary("Show answer") { send(Msg.Reveal) }
        else Rating.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { rating ->
                    val n = w.track(p.english).interval(rating)
                    FilledTonalButton({ send(Msg.Rate(rating)) }, Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(rating.label)
                            Hint(when (n) { 0 -> "Soon"; 1 -> "1 day"; else -> "$n days" })
                        }
                    }
                }
            }
        }
    }
}
