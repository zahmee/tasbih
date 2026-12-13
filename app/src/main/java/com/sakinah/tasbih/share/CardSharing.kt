package com.sakinah.tasbih.share

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.sakinah.tasbih.R
import com.sakinah.tasbih.calendar.HijriDate
import com.sakinah.tasbih.calendar.hijriDayFor
import com.sakinah.tasbih.data.timesQuantity
import com.sakinah.tasbih.prayer.Prayer
import com.sakinah.tasbih.prayer.PrayerSchedule
import com.sakinah.tasbih.ui.calendar.CalendarText
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hands a card to the phone's own share sheet. The picture is written to the app's cache,
 * where only the app that receives it may read it, so sharing needs no permission and works
 * without the internet. The store's link travels in the message beside the picture, as its
 * caption, so the picture itself carries only the app's name.
 */
object CardSharing {
    /** The listing on Google Play, the same for the trial build, which is not on the store. */
    const val STORE_LINK = "https://play.google.com/store/apps/details?id=com.sakinah.tasbih"

    private const val FOLDER = "share"

    /** The folder in the phone's pictures where saved cards go. */
    const val GALLERY_FOLDER = "Anaa"

    fun authority(context: Context): String = "${context.packageName}.share"

    /** Writes [bitmap] where the share sheet can read it, clearing the cards shared before. */
    suspend fun save(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, FOLDER).apply { mkdirs() }
        folder.listFiles()?.forEach { it.delete() }
        // A new name each time, as some apps keep a picture by its address.
        val file = File(folder, "anaa-${System.currentTimeMillis()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, authority(context), file)
    }

    /** Whether the picture can be kept in the phone's photos without asking for any permission. */
    val canSaveToGallery: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /**
     * Keeps [bitmap] in the phone's photos, in a folder of the app's own. From Android 10 a picture
     * is added there without any permission; on older phones the choice is not offered at all,
     * rather than asking to read and write all of the phone's storage.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    suspend fun saveToGallery(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val details = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "anaa-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$GALLERY_FOLDER")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), details)
            ?: error("The photos would not take the picture")
        try {
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                ?: error("The picture could not be written")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        } catch (failure: Exception) {
            resolver.delete(uri, null, null)
            throw failure
        }
        uri
    }

    fun shareImage(context: Context, uri: Uri) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption(context))
            // Lets the share sheet show the picture, and the receiving app read it.
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
    }

    fun shareText(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
    }

    fun caption(context: Context): String = context.getString(R.string.share_caption, STORE_LINK)

    /** The card in words, for those who would rather send a message than a picture. */
    fun text(context: Context, spec: ShareCardSpec): String = buildString {
        val content = spec.content
        if (spec.dedication.isNotBlank()) append(spec.dedication).append("\n\n")
        if (content.label.isNotBlank()) append(content.label).append("\n\n")
        append(content.text)
        if (content.repetitions > 1) append("\n").append(timesQuantity(content.repetitions))
        if (spec.showReference && content.reference.isNotBlank()) append("\n(").append(content.reference).append(")")
        if (content.note.isNotBlank()) append("\n\n").append(content.note)
        val dates = listOfNotNull(
            spec.dates.hijri.takeIf { spec.showHijri && it.isNotBlank() },
            spec.dates.gregorian.takeIf { spec.showGregorian && it.isNotBlank() },
        )
        if (dates.isNotEmpty()) append("\n\n").append(spec.dates.weekday).append("، ").append(dates.joinToString(" · "))
        append("\n\n").append(caption(context))
    }

    /**
     * Today's dates as the home screen gives them: the Hijri day turns at Maghrib when the user
     * chose that, and follows their correction of a month's start. Months are written by name.
     */
    /**
     * The Hijri day the home screen shows now, turned at Maghrib when the user chose that, or
     * null when the calendar is not ready yet.
     */
    fun hijriToday(calendarText: CalendarText?, schedule: PrayerSchedule?, now: Instant = Instant.now()): HijriDate? {
        calendarText ?: return null
        val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
        val maghrib = schedule?.let { it.day(it.today(now))[Prayer.MAGHRIB].toInstant() }
        return calendarText.calendar.fromGregorian(hijriDayFor(today, now, maghrib, calendarText.settings.hijriDayFromMaghrib))
    }

    /** Another day's dates, for an occasion shared ahead of its day. */
    fun datesOn(calendarText: CalendarText, date: LocalDate): CardDates = CardDates(
        weekday = calendarText.weekday(date.dayOfWeek),
        hijri = calendarText.hijriDate(date),
        gregorian = calendarText.gregorianDate(date),
    )

    /** The day's times in words, for those who would rather send a message. */
    fun text(context: Context, spec: TimesCardSpec): String = buildString {
        append(spec.title)
        if (spec.showPlace && spec.place.isNotBlank()) append(" — ").append(spec.place)
        val dates = listOfNotNull(
            spec.dates.hijri.takeIf { spec.showHijri && it.isNotBlank() },
            spec.dates.gregorian.takeIf { spec.showGregorian && it.isNotBlank() },
        )
        if (dates.isNotEmpty()) append("\n").append(spec.dates.weekday).append("، ").append(dates.joinToString(" · "))
        append("\n")
        spec.rows.forEach { append("\n").append(it.name).append(": ").append(it.time) }
        append("\n\n").append(caption(context))
    }

    fun dates(calendarText: CalendarText?, schedule: PrayerSchedule?, now: Instant = Instant.now()): CardDates {
        val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
        val arabic = Locale.forLanguageTag("ar")
        if (calendarText == null) {
            val formatter = DateTimeFormatter.ofPattern("d MMMM yyyy", arabic).withDecimalStyle(DecimalStyle.of(arabic))
            return CardDates(
                weekday = DateTimeFormatter.ofPattern("EEEE", arabic).format(today),
                hijri = formatter.format(HijrahDate.from(today)),
                gregorian = formatter.format(today),
            )
        }
        val maghrib = schedule?.let { it.day(it.today(now))[Prayer.MAGHRIB].toInstant() }
        val hijriDay = hijriDayFor(today, now, maghrib, calendarText.settings.hijriDayFromMaghrib)
        return CardDates(
            weekday = calendarText.weekday(today.dayOfWeek),
            hijri = calendarText.hijriDate(hijriDay),
            gregorian = calendarText.gregorianDate(today),
        )
    }
}
