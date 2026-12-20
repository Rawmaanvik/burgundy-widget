package com.burgundy.nowplaying

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.widget.RemoteViews
import android.widget.Toast

class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) manager.updateAppWidget(id, buildViews(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE -> withController(context) { c ->
                if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    c.transportControls.pause()
                } else {
                    c.transportControls.play()
                }
            }
            ACTION_NEXT -> withController(context) { it.transportControls.skipToNext() }
        }
    }

    private fun withController(context: Context, block: (MediaController) -> Unit) {
        val controller = findController(context)
        if (controller == null) {
            Toast.makeText(
                context,
                "Start a song in Spotify or Apple Music first",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            block(controller)
        }
    }

    private fun findController(context: Context): MediaController? = try {
        val msm = context.getSystemService(MediaSessionManager::class.java)
        val list = msm.getActiveSessions(ComponentName(context, MediaListenerService::class.java))
            .filter { it.packageName in TrackStore.SOURCES }
        val savedPkg = TrackStore.load(context)?.pkg
        list.firstOrNull { it.packageName == savedPkg } ?: list.firstOrNull()
    } catch (e: SecurityException) {
        null
    }

    companion object {
        const val ACTION_TOGGLE = "com.burgundy.nowplaying.TOGGLE"
        const val ACTION_NEXT = "com.burgundy.nowplaying.NEXT"

        /** Redraws every copy of the widget on the home screen. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java))
            if (ids.isEmpty()) return
            manager.updateAppWidget(ids, buildViews(context))
        }

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_music)
            val track = TrackStore.load(context)

            if (track == null) {
                views.setTextViewText(R.id.w_title, "Nothing played yet")
                views.setTextViewText(R.id.w_artist, "Play a song on Spotify or Apple Music")
                views.setTextViewText(R.id.w_source, "")
                views.setImageViewResource(R.id.w_art, R.drawable.ic_art_placeholder)
            } else {
                views.setTextViewText(R.id.w_title, track.title)
                views.setTextViewText(R.id.w_artist, track.artist)
                views.setTextViewText(R.id.w_source, TrackStore.SOURCES[track.pkg] ?: "")
                val art = TrackStore.loadArt(context)
                if (art != null) {
                    views.setImageViewBitmap(R.id.w_art, roundedSquare(art))
                } else {
                    views.setImageViewResource(R.id.w_art, R.drawable.ic_art_placeholder)
                }
            }

            views.setImageViewResource(
                R.id.w_play,
                if (track?.playing == true) R.drawable.ic_pause else R.drawable.ic_play
            )

            // Tapping the widget opens the app the song came from (or this app if nothing yet)
            val open = track?.let { context.packageManager.getLaunchIntentForPackage(it.pkg) }
                ?: Intent(context, MainActivity::class.java)
            views.setOnClickPendingIntent(
                R.id.w_root,
                PendingIntent.getActivity(context, 0, open, FLAGS)
            )
            views.setOnClickPendingIntent(R.id.w_play, broadcast(context, ACTION_TOGGLE, 1))
            views.setOnClickPendingIntent(R.id.w_next, broadcast(context, ACTION_NEXT, 2))
            return views
        }

        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        private fun broadcast(context: Context, action: String, code: Int): PendingIntent {
            val intent = Intent(context, MusicWidgetProvider::class.java).setAction(action)
            return PendingIntent.getBroadcast(context, code, intent, FLAGS)
        }

        /** Center-crops the album art into a square with rounded corners. */
        private fun roundedSquare(src: Bitmap): Bitmap {
            val size = 200
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = maxOf(size.toFloat() / src.width, size.toFloat() / src.height)
            val m = Matrix().apply {
                setScale(scale, scale)
                postTranslate((size - src.width * scale) / 2f, (size - src.height * scale) / 2f)
            }
            shader.setLocalMatrix(m)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            Canvas(out).drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 40f, 40f, paint)
            return out
        }
    }
}
