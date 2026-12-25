package com.magickamy.liquid.audio.youtube

import android.content.Context

/** Playback quality policy for YouTube Music's adaptive audio formats. */
object YouTubeMusicSettings {
    enum class AudioQuality { AUTO, HIGH, NORMAL, DATA_SAVER }

    private const val PREFS = "youtube_music_player"
    private const val KEY_QUALITY = "audio_quality"

    fun audioQuality(context: Context): AudioQuality {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_QUALITY, null)
        return AudioQuality.entries.firstOrNull { it.name == value } ?: AudioQuality.AUTO
    }

    fun setAudioQuality(context: Context, quality: AudioQuality) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_QUALITY, quality.name)
            .apply()
    }
}
