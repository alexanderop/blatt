package io.github.alexanderop.blatt.feature.dictionary.platform

import io.github.alexanderop.blatt.feature.dictionary.Sense
import java.net.URL
import java.net.URLEncoder
import kotlinx.serialization.json.*

private fun JsonObject.text(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.items(name: String) = (get(name) as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

fun parseEntries(body: String): List<Sense> = buildList {
    for (entry in Json.parseToJsonElement(body).jsonObject.items("entries")) {
        val ipa = entry.items("pronunciations").find { it.text("type") == "ipa" }?.text("text").orEmpty()
        for (s in entry.items("senses")) {
            val definition = s.text("definition")
            if (definition.isBlank()) continue
            val translations = s.items("translations")
                .filter { (it["language"] as? JsonObject)?.text("code") == "de" }
                .map { it.text("word") }.filter { it.isNotBlank() }.distinct().take(6)
            val example = (s["examples"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull.orEmpty()
            add(Sense(translations.joinToString(", "), definition.take(800),
                example.take(400), entry.text("partOfSpeech"), ipa))
        }
    }
}.distinct().sortedBy { it.german.isBlank() }.take(60)

private fun fetch(term: String): List<Sense> {
    val path = URLEncoder.encode(term, "UTF-8").replace("+", "%20")
    val url = URL("https://freedictionaryapi.com/api/v1/entries/en/$path?translations=true")
    val connection = url.openConnection() as javax.net.ssl.HttpsURLConnection
    try {
        connection.connectTimeout = 8000
        connection.readTimeout = 12000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "Blatt/1.0 (github.com/alexanderop/blatt)")
        if (connection.responseCode == 404) return emptyList()
        check(connection.responseCode == 200)
        return connection.inputStream.bufferedReader().use { parseEntries(it.readText()) }
    } finally {
        connection.disconnect()
    }
}

private fun wiktionaryPage(term: String): String {
    val query = URLEncoder.encode(term, "UTF-8")
    val connection = URL("https://en.wiktionary.org/w/api.php?action=parse&page=$query&prop=wikitext&format=json&formatversion=2&redirects=1")
        .openConnection() as javax.net.ssl.HttpsURLConnection
    try {
        connection.connectTimeout = 8000
        connection.readTimeout = 12000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "Blatt/1.0 (https://github.com/alexanderop/blatt)")
        if (connection.responseCode == 404) return ""
        check(connection.responseCode == 200)
        val response = connection.inputStream.bufferedReader().use { Json.parseToJsonElement(it.readText()).jsonObject }
        if ((response["error"] as? JsonObject)?.text("code") in setOf("missingtitle", "invalidtitle")) return ""
        check(!response.containsKey("error"))
        return (response["parse"] as? JsonObject)?.text("wikitext").orEmpty()
    } finally {
        connection.disconnect()
    }
}

fun lookup(
    term: String,
    fetchEntries: (String) -> List<Sense> = ::fetch,
    fetchWikiPage: (String) -> String = ::wiktionaryPage,
): Pair<String, List<Sense>> {
    val key = term.lowercase().trim()
    var source = key
    var senses = fetchEntries(key)
    val base = senses.singleOrNull()?.definition?.let {
        Regex("""(?:past participle|simple past|plural|present participle|singular simple present indicative) of ([a-zA-Z'-]+)\.?$""")
            .find(it)?.groupValues?.get(1)
    }
    if (base != null && base != key && senses.none { it.german.isNotBlank() }) {
        val expanded = fetchEntries(base)
        if (expanded.isNotEmpty()) {
            source = base
            senses = expanded
        }
    }
    val extra = supplements[source].orEmpty().filter { local ->
        senses.none { it.german.equals(local.german, ignoreCase = true) }
    }
    val combined = extra + senses
    // FreeDictionaryAPI sometimes omits all translations even when the original English Wiktionary entry has them.
    if (combined.any { it.german.isNotBlank() }) return source to combined
    val translated = try {
        parseWikiTranslations(fetchWikiPage(source), combined)
    } catch (error: Exception) {
        // A secondary provider outage must not throw away definitions we already have. If neither source
        // answered, preserve the exception so the background job retries instead of saving a false miss.
        if (combined.isEmpty()) throw error
        return source to combined
    }
    return source to (translated + combined.filterNot { old ->
        translated.any { it.definition == old.definition && it.part == old.part }
    }).distinct().take(60)
}

// Original glosses for common gaps in Wiktionary's German translations.
private val supplements = mapOf(
    "bank" to listOf(Sense("das Ufer", "The land along a river or lake.", part = "noun")),
    "bark" to listOf(
        Sense("die Rinde", "The outer covering of a tree.", part = "noun"),
        Sense("bellen", "To make the sharp sound of a dog.", part = "verb")
    ),
    "subtle" to listOf(Sense("subtil, fein", "Difficult to notice at first.", part = "adjective")),
    "look up" to listOf(
        Sense("nachschlagen", "To search a reference for information.", part = "verb"),
        Sense("aufblicken", "To raise your eyes.", part = "verb")
    )
)
