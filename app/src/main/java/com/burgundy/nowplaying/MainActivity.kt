package com.burgundy.nowplaying

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Small setup screen: switch on notification access, then add the widget. */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var last: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(48), dp(24), dp(24))
        }

        fun text(size: Float, bold: Boolean = false, alpha: Int = 255, topMargin: Int = 0) =
            TextView(this).apply {
                setTextColor(Color.argb(alpha, 255, 255, 255))
                textSize = size
                if (bold) setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(topMargin), 0, 0) }
            }

        root.addView(text(26f, bold = true).apply { text = "Burgundy Now Playing" })
        root.addView(text(14f, alpha = 200, topMargin = 6).apply {
            text = "A 2x2 widget showing the last song you heard on Spotify or Apple Music."
        })

        status = text(16f, bold = true, topMargin = 28)
        root.addView(status)

        root.addView(Button(this).apply {
            text = "Open notification access settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, dp(12), 0, 0)
                gravity = Gravity.START
            }
        })

        root.addView(text(13f, alpha = 160, topMargin = 28).apply { text = "LAST SONG HEARD" })
        last = text(16f, topMargin = 4)
        root.addView(last)

        root.addView(text(13f, alpha = 160, topMargin = 28).apply { text = "HOW TO ADD THE WIDGET" })
        root.addView(text(15f, alpha = 230, topMargin = 6).apply {
            text = "1. Turn on notification access for this app (button above).\n" +
                "2. Long-press an empty spot on your home screen.\n" +
                "3. Tap Widgets, find Burgundy Now Playing, and drag the 2x2 widget onto the screen.\n" +
                "4. Play a song in Spotify or Apple Music. The widget updates by itself."
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#6B0F24"))
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        val enabled = isListenerEnabled()
        if (enabled) {
            // Nudge Android to (re)connect the listener right after the permission is granted
            NotificationListenerService.requestRebind(
                ComponentName(this, MediaListenerService::class.java)
            )
        }
        status.text = if (enabled) "Notification access is ON" else "Notification access is OFF"
        val t = TrackStore.load(this)
        last.text = if (t == null) {
            "Nothing yet. Play a song in Spotify or Apple Music."
        } else {
            "${t.title}\n${t.artist}  -  ${TrackStore.SOURCES[t.pkg] ?: ""}"
        }
        MusicWidgetProvider.refresh(this)
    }

    private fun isListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?: return false
        return flat.split(":").any { ComponentName.unflattenFromString(it)?.packageName == packageName }
    }
}
