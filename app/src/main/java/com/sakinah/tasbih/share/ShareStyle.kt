package com.sakinah.tasbih.share

import android.content.Context

/**
 * The frame and the paper the user last chose, kept for the next card on this phone. The theme is
 * not kept: it follows the hour and the day, night after Maghrib and sand on the days of the year.
 */
internal object ShareStyle {
    private const val FILE = "share_style"
    private const val FRAME = "frame"
    private const val BACKDROP = "backdrop"

    fun frame(context: Context): CardFrame =
        read(context, FRAME)?.let { name -> CardFrame.entries.firstOrNull { it.name == name } } ?: CardFrame.MIHRAB

    fun backdrop(context: Context): CardBackdrop =
        read(context, BACKDROP)?.let { name -> CardBackdrop.entries.firstOrNull { it.name == name } } ?: CardBackdrop.GLOW

    fun save(context: Context, frame: CardFrame) = write(context, FRAME, frame.name)

    fun save(context: Context, backdrop: CardBackdrop) = write(context, BACKDROP, backdrop.name)

    private fun read(context: Context, key: String): String? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(key, null)

    private fun write(context: Context, key: String, value: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(key, value).apply()
    }
}
