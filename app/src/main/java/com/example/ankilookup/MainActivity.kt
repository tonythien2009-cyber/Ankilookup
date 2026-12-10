package com.example.ankilookup

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestPermissions(
            arrayOf(
                "android.permission.POST_NOTIFICATIONS",
                "com.ichi2.anki.permission.READ_WRITE_DATABASE"
            ), 1
        )

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        layout.addView(TextView(this).apply {
            text = "AnkiLookup: bấm nút để hiện ô tra từ trên thanh thông báo."
            textSize = 18f
        })
        layout.addView(Button(this).apply {
            text = "Hiện ô tra từ"
            setOnClickListener { WordReceiver.showPrompt(this@MainActivity) }
        })
        setContentView(layout)
    }
}
