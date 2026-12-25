package io.github.alexanderop.blatt.feature.dictionary.platform

import io.github.alexanderop.blatt.feature.dictionary.Sense

private val heading = Regex("""^(={2,6})\s*([^=]+?)\s*\1$""")
private val transTop = Regex("""^\{\{trans-top(?:-also)?\|([^|{}]+)(?:\|[^{}]*)?}}$""")
private val germanLine = Regex("""^\*+\s*German:\s*""")
private val germanTerm = Regex("""\{\{(?:t|t\+|tt|tt\+)\|de\|([^|{}]+)(?:\|[^{}]*)?}}""")
private val parts = setOf("noun", "proper noun", "verb", "adjective", "adverb", "pronoun", "preposition", "conjunction", "interjection", "determiner", "phrase", "proverb", "idiom", "numeral", "particle", "article")

/** Read only explicit German entries in checked translation tables of the English-language section.
 * Do not assume a table's ordinal equals the definition API's ordinal. Match a unique gloss or keep the table's own gloss.
 * Unknown templates and tables without a plain gloss are deliberately skipped.
 */
fun parseWikiTranslations(wikitext: String, primary: List<Sense>): List<Sense> = buildList {
    var english = false
    var part = ""
    var partDepth = 0
    var translations = false
    var gloss = ""
    val terms = mutableListOf<String>()
    for (raw in wikitext.lineSequence()) {
        val line = raw.trim()
        val section = heading.matchEntire(line)
        if (section != null) {
            val depth = section.groupValues[1].length
            val name = section.groupValues[2].trim().lowercase()
            if (depth == 2) { english = name == "english"; part = ""; partDepth = 0 }
            if (english && depth > 2) {
                if (depth <= partDepth) { part = ""; partDepth = 0 }
                if (name in parts) { part = name; partDepth = depth }
            }
            translations = english && depth > partDepth && part.isNotBlank() && name == "translations"
            gloss = ""
            terms.clear()
            continue
        }
        if (!translations) continue
        val start = transTop.matchEntire(line)
        if (start != null) {
            gloss = start.groupValues[1].trim().takeIf { it.isNotBlank() && it.none { c -> c in "[]{}<>\"'" } }.orEmpty()
            terms.clear()
            continue
        }
        if (line.startsWith("{{trans-bottom")) {
            if (gloss.isNotBlank() && terms.isNotEmpty()) {
                val german = terms.distinct().take(6).joinToString(", ")
                val matches = primary.filter { s -> s.part.equals(part, true) && sameGloss(s.definition, gloss) }
                val match = matches.singleOrNull()
                val ipa = primary.firstOrNull { it.part.equals(part, true) && it.ipa.isNotBlank() }?.ipa.orEmpty()
                add(match?.copy(german = german) ?: Sense(german, gloss.take(800), part = part, ipa = ipa))
            }
            gloss = ""
            terms.clear()
            continue
        }
        if (gloss.isNotBlank() && germanLine.containsMatchIn(line)) {
            for (term in germanTerm.findAll(line)) {
                val word = term.groupValues[1].trim()
                if (word.isNotBlank() && word.length <= 100 && word.none { it in "[]{}<>" }) terms.add(word)
            }
        }
    }
}.distinct().take(60)

private fun sameGloss(definition: String, gloss: String): Boolean {
    val text = definition.trim().lowercase()
    val prefix = gloss.trim().lowercase()
    return text.startsWith(prefix) && (text.length == prefix.length || !text[prefix.length].isLetterOrDigit())
}
