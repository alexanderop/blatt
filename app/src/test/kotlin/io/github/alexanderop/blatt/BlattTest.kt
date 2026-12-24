package io.github.alexanderop.blatt

import io.github.alexanderop.blatt.app.elm.*
import io.github.alexanderop.blatt.app.state.*
import io.github.alexanderop.blatt.feature.dictionary.Sense
import io.github.alexanderop.blatt.feature.dictionary.platform.*
import io.github.alexanderop.blatt.feature.review.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class BlattTest {
    private val now = 100 * DAY
    private val w = Word("1", "wary", answer = Sense("vorsichtig", "Careful"))
    private val lib = Library(listOf(w))
    private fun Model.applyMsg(msg: Msg) = update(this, msg, now).model
    private fun session() = Model(lib).applyMsg(Msg.Start).applyMsg(Msg.Reveal)

    @Test fun reverseIsIndependentAndMixedDefersSibling() {
        val after = session().applyMsg(Msg.Rate(Rating.GOOD)).library
        assertTrue(after.queue(now).isEmpty())
        assertEquals(false, after.queue(now + DAY).single().english)
        assertEquals(false, after.copy(mode = Mode.GERMAN).queue(now).single().english)
        assertTrue(after.copy(mode = Mode.ENGLISH).queue(now + 2 * DAY).isEmpty())
        assertEquals(1, after.copy(mode = Mode.ENGLISH).queue(now + 3 * DAY).size)
    }

    @Test fun allRatingsUndoExactlyAndSurviveSerialization() {
        for (rating in Rating.entries) {
            val after = session().applyMsg(Msg.Rate(rating))
            assertEquals(after.library, Json.decodeFromString<Library>(Json.encodeToString(after.library)))
            assertEquals(session(), after.applyMsg(Msg.Undo))
            assertEquals(rating == Rating.AGAIN, after.session!!.queue.isNotEmpty())
        }
    }

    @Test fun staleRepliesCannotOverwriteEditsOrRestoreDeletes() {
        val queued = w.copy(pending = true, answer = Sense("", ""))
        val saved = update(Model(Library()), Msg.Save(queued), now)
        assertEquals(listOf(Cmd.STORE, Cmd.LOOKUP), saved.commands)
        val reply = Msg.Result("1", "wary", listOf(Sense("wrong", "")))
        assertEquals(lib, saved.model.applyMsg(Msg.Save(w)).applyMsg(reply).library)
        assertEquals(Library(), saved.model.applyMsg(Msg.Delete("1")).applyMsg(reply).library)
    }

    @Test fun ambiguousWordsWaitForSelection() {
        val m = Model(Library(listOf(Word("1", "bank", pending = true))))
        val choices = listOf(Sense("Ufer", "river"), Sense("Bank", "money"))
        val result = m.applyMsg(Msg.Result("1", "bank", choices))
        assertTrue(result.library.queue(now).isEmpty())
        assertEquals(choices, result.library.words.single().suggestions)
    }

    @Test fun senseAndTranslationStayTogether() {
        val senses = parseEntries("""{"entries":[{"senses":[{"definition":"river"},
            {"definition":"money","translations":[{"language":{"code":"de"},"word":"Bank"},
            {"language":{"code":"fr"},"word":"banque"}]}]}]}""")
        assertEquals(listOf(Sense("Bank", "money"), Sense("", "river")), senses)
    }

    @Test fun architecture() {
        val root = java.io.File("src/main/kotlin/io/github/alexanderop/blatt")
        assertTrue(root.exists())
        root.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val path = file.relativeTo(root).invariantSeparatorsPath
            if (path == "MainActivity.kt" || listOf("/ui/", "/runtime/", "/platform/").any { it in path }) return@forEach
            for (line in file.readLines().filter { it.startsWith("import ") }) {
                assertFalse("$path imports $line", listOf("import android", ".runtime.", ".platform.", ".ui.", "java.net.", "java.io.").any { it in line })
                if (path.startsWith("feature/")) assertFalse("$path imports $line", ".app." in line)
            }
        }
    }
}
