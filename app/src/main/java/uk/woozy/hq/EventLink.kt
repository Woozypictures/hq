package uk.woozy.hq

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.CalendarContract

/** Opens one calendar event, in Samsung Calendar when it is installed, else whichever calendar app takes it. */
object CalendarOpen {
    private const val SAMSUNG = "com.samsung.android.calendar"

    fun event(c: Context, id: Long, newTask: Boolean = false) {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)
        val i = Intent(Intent.ACTION_VIEW, uri)
        // Calendar apps open the right day of a repeating or all-day event only with its times.
        runCatching {
            c.contentResolver.query(uri, arrayOf(CalendarContract.Events.DTSTART, CalendarContract.Events.DTEND), null, null, null)?.use { cur ->
                if (cur.moveToFirst()) {
                    i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, cur.getLong(0))
                    if (!cur.isNull(1)) i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, cur.getLong(1))
                }
            }
        }
        if (newTask) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { c.startActivity(Intent(i).setPackage(SAMSUNG)) }.isSuccess
        if (!ok) runCatching { c.startActivity(i) }
    }
}

/**
 * hq://event/<id> from a KWGT Open link touch action ($br(hq, cd1_link)$). A content:// link opened from KWGT goes to
 * whichever app Android picks; this opens the event the same way HQ's own countdown tiles do, then gets out of the way.
 */
class EventLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.data?.takeIf { it.scheme == "hq" && it.host == "event" }?.lastPathSegment?.toLongOrNull()
        if (id != null) CalendarOpen.event(this, id)
        finish()
    }
}
