package com.burgundy.nowplaying

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.service.notification.NotificationListenerService
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Watches the phone's media sessions. Whenever Spotify or Apple Music reports a song,
 * it is saved and the widget is refreshed. Needs "Notification access" to be switched on.
 */
class MediaListenerService : NotificationListenerService() {

    private val tracked = HashMap<MediaSession.Token, MediaController>()
    private val callbacks = HashMap<MediaSession.Token, MediaController.Callback>()
    private val io = Executors.newSingleThreadExecutor()
    private var sessionManager: MediaSessionManager? = null

    private val component by lazy { ComponentName(this, MediaListenerService::class.java) }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> attach(list.orEmpty(), initial = false) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            val msm = getSystemService(MediaSessionManager::class.java)
            sessionManager = msm
            msm.addOnActiveSessionsChangedListener(sessionsListener, component)
            attach(msm.getActiveSessions(component), initial = true)
        } catch (e: SecurityException) {
            // Notification access not granted yet
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        cleanup()
    }

    override fun onDestroy() {
        cleanup()
        io.shutdown()
        super.onDestroy()
    }

    private fun cleanup() {
        sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        sessionManager = null
        tracked.keys.toList().forEach { detach(it) }
    }

    private fun detach(token: MediaSession.Token) {
        val controller = tracked.remove(token)
        val cb = callbacks.remove(token)
        if (controller != null && cb != null) {
            try {
                controller.unregisterCallback(cb)
            } catch (_: Exception) {
            }
        }
    }

    private fun attach(all: List<MediaController>, initial: Boolean) {
        val relevant = all.filter { it.packageName in TrackStore.SOURCES }
        val liveTokens = relevant.map { it.sessionToken }.toSet()

        tracked.keys.filter { it !in liveTokens }.forEach { detach(it) }

        // Handle idle players first and playing ones last, so a playing song always wins.
        val ordered = relevant.sortedBy { isPlaying(it) }
        for (c in ordered) {
            val token = c.sessionToken
            if (token !in tracked) {
                val cb = object : MediaController.Callback() {
                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        handleMetadata(c, force = true)
                    }

                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        handleState(c)
                    }

                    override fun onSessionDestroyed() {
                        detach(token)
                    }
                }
                c.registerCallback(cb)
                tracked[token] = c
                callbacks[token] = cb
            }
            // On first connect, an idle player only counts if we have nothing saved yet.
            handleMetadata(c, force = !initial || isPlaying(c))
        }
    }

    private fun isPlaying(c: MediaController) = c.playbackState?.state == PlaybackState.STATE_PLAYING

    private fun handleState(c: MediaController) {
        if (isPlaying(c)) {
            handleMetadata(c, force = true)
        } else {
            val saved = TrackStore.load(this)
            if (saved != null && saved.pkg == c.packageName) {
                TrackStore.setPlaying(this, false)
                MusicWidgetProvider.refresh(this)
            }
        }
    }

    private fun handleMetadata(c: MediaController, force: Boolean) {
        val md = c.metadata ?: return
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        // Skip empty titles and Spotify ad breaks
        if (title.isEmpty() || title.equals("Advertisement", ignoreCase = true)) return
        val artist = (md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: "").trim()

        val prev = TrackStore.load(this)
        if (!force && prev != null) return

        val changed = prev == null || prev.title != title || prev.artist != artist || prev.pkg != c.packageName
        if (changed) TrackStore.clearArt(this)
        TrackStore.save(this, title, artist, c.packageName, isPlaying(c))

        val bmp = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        if (bmp != null) {
            TrackStore.saveArt(this, bmp)
        } else if (changed || !TrackStore.hasArt(this)) {
            val uri = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: md.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            if (uri != null) io.execute { loadArtFromUri(uri, title) }
        }
        MusicWidgetProvider.refresh(this)
    }

    private fun loadArtFromUri(uriString: String, forTitle: String) {
        try {
            val uri = Uri.parse(uriString)
            val bmp: Bitmap? = when (uri.scheme) {
                "content", "file", "android.resource" ->
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                "http", "https" -> {
                    val conn = URL(uriString).openConnection() as HttpURLConnection
                    conn.connectTimeout = 5000
                    conn.readTimeout = 5000
                    try {
                        conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    } finally {
                        conn.disconnect()
                    }
                }
                else -> null
            }
            // Make sure the song didn't change while we were downloading
            if (bmp != null && TrackStore.load(this)?.title == forTitle) {
                TrackStore.saveArt(this, bmp)
                MusicWidgetProvider.refresh(this)
            }
        } catch (_: Exception) {
        }
    }
}
