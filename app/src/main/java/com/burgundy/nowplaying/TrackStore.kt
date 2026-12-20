package com.burgundy.nowplaying

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

data class Track(
    val title: String,
    val artist: String,
    val pkg: String,
    val playing: Boolean
)

/** Remembers the last song heard, so the widget still shows it when music is paused or stopped. */
object TrackStore {
    private const val PREFS = "last_track"
    private const val ART_FILE = "art.jpg"
    private const val ART_MAX_PX = 300

    /** Supported music apps: package name -> label shown on the widget. */
    val SOURCES = mapOf(
        "com.spotify.music" to "Spotify",
        "com.apple.android.music" to "Apple Music"
    )

    fun save(ctx: Context, title: String, artist: String, pkg: String, playing: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("title", title)
            .putString("artist", artist)
            .putString("pkg", pkg)
            .putBoolean("playing", playing)
            .apply()
    }

    fun setPlaying(ctx: Context, playing: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("playing", playing)
            .apply()
    }

    fun load(ctx: Context): Track? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val title = p.getString("title", null) ?: return null
        return Track(
            title = title,
            artist = p.getString("artist", "") ?: "",
            pkg = p.getString("pkg", "") ?: "",
            playing = p.getBoolean("playing", false)
        )
    }

    private fun artFile(ctx: Context) = File(ctx.filesDir, ART_FILE)

    fun hasArt(ctx: Context) = artFile(ctx).exists()

    fun clearArt(ctx: Context) {
        artFile(ctx).delete()
    }

    fun saveArt(ctx: Context, bmp: Bitmap) {
        val scale = ART_MAX_PX.toFloat() / maxOf(bmp.width, bmp.height)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * scale).toInt().coerceAtLeast(1),
                (bmp.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bmp
        artFile(ctx).outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    fun loadArt(ctx: Context): Bitmap? {
        val f = artFile(ctx)
        return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }
}
