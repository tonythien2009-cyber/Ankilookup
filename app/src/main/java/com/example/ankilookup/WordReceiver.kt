package com.example.ankilookup

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.widget.Toast

class WordReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL = "lookup"
        const val ACTION_LOOKUP = "com.example.ankilookup.LOOKUP"
        const val ACTION_PLAY = "com.example.ankilookup.PLAY"
        const val KEY_TEXT = "word"
        const val NOTIF_ID = 1
        private val mainHandler = Handler(Looper.getMainLooper())
        private var player: MediaPlayer? = null

        private fun ensureChannel(ctx: Context): NotificationManager {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Tra từ", NotificationManager.IMPORTANCE_HIGH)
            )
            return nm
        }

        fun showPrompt(ctx: Context) {
            ensureChannel(ctx).notify(
                NOTIF_ID,
                buildNotification(ctx, "Tra từ tiếng Anh", "Nhập từ bạn chưa biết", emptyList())
            )
        }

        private fun lookupAction(ctx: Context): Notification.Action {
            val remote = RemoteInput.Builder(KEY_TEXT).setLabel("Nhập từ...").build()
            val intent = Intent(ctx, WordReceiver::class.java).setAction(ACTION_LOOKUP)
            val pi = PendingIntent.getBroadcast(
                ctx, 1, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            return Notification.Action.Builder(
                Icon.createWithResource(ctx, android.R.drawable.ic_menu_search), "Tra từ khác", pi
            ).addRemoteInput(remote).build()
        }

        private fun buildNotification(
            ctx: Context, title: String, body: String, extra: List<Notification.Action>
        ): Notification {
            val b = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentTitle(title)
                .setContentText(body.lineSequence().first())
                .setStyle(Notification.BigTextStyle().bigText(body))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(lookupAction(ctx))
            extra.forEach { b.addAction(it) }
            return b.build()
        }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            ACTION_LOOKUP -> {
                val word = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(KEY_TEXT)?.toString()?.trim().orEmpty()
                if (word.isEmpty()) {
                    showPrompt(ctx)
                    return
                }
                val pending = goAsync()
                Thread {
                    try {
                        val nm = ensureChannel(ctx)
                        val entry = DictionaryClient.lookup(word)
                        if (entry == null) {
                            nm.notify(
                                NOTIF_ID,
                                buildNotification(
                                    ctx, word,
                                    "Không tra được \"$word\". Kiểm tra từ hoặc mạng rồi thử lại.",
                                    emptyList()
                                )
                            )
                        } else {
                            val actions = mutableListOf<Notification.Action>()

                            val audio = entry.audioUk ?: entry.audioUs
                            if (audio != null) {
                                val playPi = PendingIntent.getBroadcast(
                                    ctx, 2,
                                    Intent(ctx, WordReceiver::class.java)
                                        .setAction(ACTION_PLAY)
                                        .putExtra("url", audio),
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                actions.add(
                                    Notification.Action.Builder(
                                        Icon.createWithResource(ctx, android.R.drawable.ic_media_play),
                                        "Nghe", playPi
                                    ).build()
                                )
                            }

                            // Mở màn hình chọn bộ thẻ
                            val addPi = PendingIntent.getActivity(
                                ctx, word.hashCode(),
                                Intent(ctx, DeckPickerActivity::class.java)
                                    .putExtra("word", entry.word)
                                    .putExtra("meaning", entry.toText())
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            actions.add(
                                Notification.Action.Builder(
                                    Icon.createWithResource(ctx, android.R.drawable.ic_input_add),
                                    "Thêm vào Anki", addPi
                                ).build()
                            )

                            nm.notify(
                                NOTIF_ID,
                                buildNotification(ctx, entry.word, entry.toText(), actions)
                            )
                        }
                    } finally {
                        pending.finish()
                    }
                }.start()
            }

            ACTION_PLAY -> {
                val url = intent.getStringExtra("url") ?: return
                try {
                    player?.release()
                    player = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        setDataSource(url)
                        setOnPreparedListener { it.start() }
                        setOnCompletionListener { it.release(); player = null }
                        setOnErrorListener { mp, _, _ -> mp.release(); player = null; true }
                        prepareAsync()
                    }
                } catch (e: Exception) {
                    mainHandler.post {
                        Toast.makeText(ctx, "Không phát được âm thanh", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
