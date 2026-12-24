package io.github.alexanderop.blatt.app.elm

import io.github.alexanderop.blatt.app.state.*
import io.github.alexanderop.blatt.feature.dictionary.Sense
import io.github.alexanderop.blatt.feature.review.*

sealed interface Msg {
    data class Save(val word: Word) : Msg
    data class Delete(val id: String) : Msg
    data class Select(val mode: Mode) : Msg
    data class Result(val token: String, val source: String, val senses: List<Sense>) : Msg
    data object Start : Msg
    data object Reveal : Msg
    data class Rate(val rating: Rating) : Msg
    data object Undo : Msg
    data object Leave : Msg
}

enum class Cmd { STORE, LOOKUP }
data class Previous(val prompt: Prompt, val track: Track, val repeated: Boolean)
data class Session(
    val queue: List<Prompt>, val revealed: Boolean = false,
    val previous: Previous? = null, val completed: Int = 0
)
data class Model(val library: Library, val session: Session? = null)
data class Change(val model: Model, val commands: List<Cmd> = emptyList())

fun update(m: Model, msg: Msg, now: Long): Change {
    val lib = m.library
    val session = m.session
    val next = when (msg) {
        is Msg.Save -> {
            val w = msg.word
            val updated = if (lib.word(w.id) == null) lib.copy(words = listOf(w) + lib.words)
                else lib.replace(w)
            m.copy(library = updated)
        }
        is Msg.Delete -> m.copy(library = lib.copy(words = lib.words.filterNot { it.id == msg.id }))
        is Msg.Select -> m.copy(library = lib.copy(mode = msg.mode))
        is Msg.Result -> {
            val w = lib.words.find { it.pending && it.lookupId == msg.token } ?: return Change(m)
            val options = msg.senses
            val translated = options.filter { it.german.isNotBlank() }
            val answer = when {
                w.ready -> w.answer
                translated.size == 1 -> translated.first().let { suggestion ->
                    suggestion.copy(definition = w.answer.definition.ifBlank { suggestion.definition })
                }
                else -> Sense("", w.answer.definition.ifBlank { options.firstOrNull()?.definition.orEmpty() })
            }
            m.copy(library = lib.replace(w.copy(answer = answer, source = msg.source,
                suggestions = options, pending = false)))
        }
        Msg.Start -> m.copy(session = Session(lib.queue(now)))
        Msg.Leave -> m.copy(session = null)
        Msg.Reveal -> m.copy(session = session?.copy(revealed = true))
        is Msg.Rate -> {
            if (session?.revealed != true) return Change(m)
            val p = session.queue.firstOrNull() ?: return Change(m)
            val w = lib.word(p.id) ?: return Change(m)
            val before = w.track(p.english)
            val again = msg.rating == Rating.AGAIN
            val queue = session.queue.drop(1) + if (again) listOf(p) else emptyList()
            m.copy(library = lib.replace(w.withTrack(p.english, before.rate(msg.rating, now))),
                session = Session(queue, previous = Previous(p, before, again),
                    completed = session.completed + if (again) 0 else 1))
        }
        Msg.Undo -> {
            val prev = session?.previous ?: return Change(m)
            val p = prev.prompt
            val w = lib.word(p.id) ?: return Change(m)
            val rest = if (prev.repeated) session.queue.dropLast(1) else session.queue
            m.copy(library = lib.replace(w.withTrack(p.english, prev.track)),
                session = Session(listOf(p) + rest, true,
                    completed = session.completed - if (prev.repeated) 0 else 1))
        }
    }
    return Change(next, buildList {
        if (next.library != lib) add(Cmd.STORE)
        if (msg is Msg.Save && msg.word.pending) add(Cmd.LOOKUP)
    })
}
