package com.example.ankilookup

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URLEncoder

data class Entry(
    val word: String,
    val ipaUk: String,
    val ipaUs: String,
    val audioUk: String?,
    val audioUs: String?,
    val enDefs: List<String>,
    val viDefs: List<String>
) {
    fun toText(): String = buildString {
        val ipa = listOfNotNull(
            ipaUk.takeIf { it.isNotEmpty() }?.let { "UK /$it/" },
            ipaUs.takeIf { it.isNotEmpty() }?.let { "US /$it/" }
        ).joinToString("   ")
        if (ipa.isNotEmpty()) appendLine(ipa)
        enDefs.forEach { appendLine("EN: $it") }
        viDefs.forEach { appendLine("VI: $it") }
    }.trim()
}

object DictionaryClient {
    private const val BASE = "https://dictionary.cambridge.org"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"

    fun lookup(word: String): Entry? {
        val slug = URLEncoder.encode(word.trim().lowercase().replace(" ", "-"), "UTF-8")
        return try {
            val en = fetch("$BASE/dictionary/english/$slug")
            val vi = try {
                fetch("$BASE/dictionary/english-vietnamese/$slug")
            } catch (e: Exception) {
                null
            }
            Entry(
                word = word.trim(),
                ipaUk = ipa(en, "uk"),
                ipaUs = ipa(en, "us"),
                audioUk = audio(en, "uk"),
                audioUs = audio(en, "us"),
                enDefs = en.select("div.def").take(2).map { it.text() },
                viDefs = vi?.select("span.trans")?.take(3)?.map { it.text() }.orEmpty()
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun fetch(url: String): Document =
        Jsoup.connect(url).userAgent(UA).timeout(10_000).get()

    private fun ipa(doc: Document, variant: String): String =
        doc.select("span.$variant span.ipa").firstOrNull()
            ?.text()?.replace("/", "")?.trim().orEmpty()

    private fun audio(doc: Document, variant: String): String? {
        val src = doc.select("span.audio_play_button.pron-$variant").firstOrNull()
            ?.attr("data-src-mp3")?.takeIf { it.isNotEmpty() } ?: return null
        return if (src.startsWith("http")) src else BASE + src
    }
}
