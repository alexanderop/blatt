package io.github.alexanderop.blatt.app.state

import io.github.alexanderop.blatt.feature.dictionary.Sense
import io.github.alexanderop.blatt.feature.review.*
import kotlinx.serialization.Serializable

@Serializable
data class Word(
    val id: String,
    val term: String,
    val sentence: String = "",
    val book: String = "",
    val answer: Sense = Sense("", ""),
    val suggestions: List<Sense> = emptyList(),
    val source: String = "",
    val pending: Boolean = false,
    val lookupId: String = id,
    val english: Track = Track(),
    val german: Track = Track()
) {
    val ready get() = answer.german.isNotBlank()
    fun track(en: Boolean) = if (en) english else german
    fun withTrack(en: Boolean, track: Track) =
        if (en) copy(english = track) else copy(german = track)
}

@Serializable
data class Library(val words: List<Word> = emptyList(), val mode: Mode = Mode.MIXED) {
    fun word(id: String) = words.find { it.id == id }
    fun replace(w: Word) = copy(words = words.map { if (it.id == w.id) w else it })

    fun queue(now: Long): List<Prompt> = words.mapIndexedNotNull { index, w ->
        if (!w.ready) return@mapIndexedNotNull null
        val en = when (mode) {
            Mode.ENGLISH -> true
            Mode.GERMAN -> false
            Mode.MIXED -> {
                // Avoid showing the reverse immediately after revealing its answer.
                val last = maxOf(w.english.last, w.german.last)
                val repeat = last > 0 && listOf(w.english, w.german).any { it.last == last && it.days == 0 }
                if (!repeat && last > 0 && now - last < DAY) return@mapIndexedNotNull null
                when {
                    repeat -> w.english.last == last
                    w.english.due == w.german.due -> index % 2 == 0
                    else -> w.english.due < w.german.due
                }
            }
        }
        if (w.track(en).due <= now) Prompt(w.id, en) else null
    }
}
