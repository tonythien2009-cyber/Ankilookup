package com.example.ankilookup

import android.content.ContentValues
import android.content.Context
import android.net.Uri

object AnkiHelper {
    private const val AUTH = "com.ichi2.anki.flashcards"
    private val NOTES_URI = Uri.parse("content://$AUTH/notes")
    private val MODELS_URI = Uri.parse("content://$AUTH/models")
    private val DECKS_URI = Uri.parse("content://$AUTH/decks")

    data class Deck(val id: Long, val name: String)

    fun listDecks(ctx: Context): List<Deck> {
        val out = mutableListOf<Deck>()
        ctx.contentResolver.query(DECKS_URI, null, null, null, null)?.use { c ->
            val idIdx = c.getColumnIndexOrThrow("deck_id")
            val nameIdx = c.getColumnIndexOrThrow("deck_name")
            while (c.moveToNext()) {
                out.add(Deck(c.getLong(idIdx), c.getString(nameIdx)))
            }
        }
        return out.sortedBy { it.name }
    }

    fun addNote(ctx: Context, deckId: Long, front: String, back: String): Boolean {
        val resolver = ctx.contentResolver
        val modelId = findBasicModel(ctx) ?: return false

        val values = ContentValues().apply {
            put("mid", modelId)
            put("flds", listOf(front, back).joinToString("\u001f"))
            put("tags", "ankilookup")
        }
        val noteUri = resolver.insert(NOTES_URI, values) ?: return false

        val cardValues = ContentValues().apply { put("deck_id", deckId) }
        resolver.update(Uri.withAppendedPath(noteUri, "cards"), cardValues, null, null)
        return true
    }

    private fun findBasicModel(ctx: Context): Long? {
        ctx.contentResolver.query(MODELS_URI, null, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getString(c.getColumnIndexOrThrow("name")) == "Basic") {
                    return c.getLong(c.getColumnIndexOrThrow("_id"))
                }
            }
        }
        return null
    }
}
