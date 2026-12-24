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

fun lookup(term: String): Pair<String, List<Sense>> {
    val key = term.lowercase().trim()
    val senses = fetch(key)
    val base = senses.singleOrNull()?.definition?.let {
        Regex("""(?:past participle|simple past|plural|present participle|singular simple present indicative) of ([a-zA-Z'-]+)\.?$""")
            .find(it)?.groupValues?.get(1)
    }
    if (base != null && base != key && senses.none { it.german.isNotBlank() }) {
        val expanded = fetch(base)
        if (expanded.isNotEmpty()) return base to expanded
    }
    val extra = supplements[key].orEmpty().filter { local ->
        senses.none { it.german.equals(local.german, ignoreCase = true) }
    }
    return key to (extra + senses)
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
