package com.example.ankilookup

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast

class DeckPickerActivity : Activity() {

    private val perm = "com.ichi2.anki.permission.READ_WRITE_DATABASE"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val word = intent.getStringExtra("word").orEmpty()
        val meaning = intent.getStringExtra("meaning").orEmpty()

        if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Chưa cấp quyền AnkiDroid. Mở AnkiLookup để cấp.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        Thread {
            val decks = try {
                AnkiHelper.listDecks(this)
            } catch (e: Exception) {
                emptyList()
            }
            runOnUiThread {
                if (decks.isEmpty()) {
                    Toast.makeText(
                        this,
                        "Không đọc được bộ thẻ. Kiểm tra AnkiDroid đã mở và đã cấp quyền chưa.",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                } else {
                    showPicker(decks, word, meaning)
                }
            }
        }.start()
    }

    private fun showPicker(decks: List<AnkiHelper.Deck>, word: String, meaning: String) {
        val prefs = getSharedPreferences("prefs", MODE_PRIVATE)
        val lastId = prefs.getLong("last_deck", -1L)
        // Bộ thẻ vừa dùng lần trước nằm đầu danh sách
        val sorted = decks.sortedByDescending { it.id == lastId }

        AlertDialog.Builder(this)
            .setTitle("Thêm \"$word\" vào bộ thẻ")
            .setItems(sorted.map { it.name }.toTypedArray()) { _, which ->
                val deck = sorted[which]
                prefs.edit().putLong("last_deck", deck.id).apply()
                Thread {
                    val msg = try {
                        if (AnkiHelper.addNote(this, deck.id, word, meaning))
                            "Đã thêm \"$word\" vào ${deck.name}"
                        else
                            "Không tìm thấy loại thẻ Basic trong AnkiDroid"
                    } catch (e: Exception) {
                        "Lỗi khi thêm vào Anki: ${e.message}"
                    }
                    runOnUiThread {
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                        finish()
                    }
                }.start()
            }
            .setOnCancelListener { finish() }
            .show()
    }
}
