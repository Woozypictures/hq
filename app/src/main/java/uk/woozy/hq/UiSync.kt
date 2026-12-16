package uk.woozy.hq

import android.content.Context
import org.json.JSONObject

/**
 * One colour scheme, appearance and Reduce effects across HQ, Woozy Fit and the desktop. Each place stores when it last changed
 * ("ui_at"); the newest change wins. HQ is the hub: it compares with Woozy Fit through Fit's provider
 * (`ui_get` / `ui_set`), takes desktop changes from the HQ Fit Inbox (`ui.set` ops) and reports the result
 * to the desktop in the HQ Health page JSON.
 */
object UiSync {
    private val URI = android.net.Uri.parse("content://uk.woozy.fit.summary")
    private fun pr(c: Context) = c.getSharedPreferences("hq", Context.MODE_PRIVATE)

    fun at(c: Context): Long = pr(c).getLong("ui_at", 0L)

    /** The scheme or appearance was changed in HQ's own Settings. */
    fun changedHere(c: Context) {
        pr(c).edit().putLong("ui_at", System.currentTimeMillis()).apply()
        runCatching { pushToFit(c) }
    }

    /** Takes a change made in Fit or on the desktop when it is newer than HQ's own. */
    fun adopt(c: Context, theme: String, appearance: String, at: Long, reduce: Boolean? = null): Boolean {
        if (at <= at(c)) return false
        val s = Cfg.get(c)
        val t = theme.takeIf { it in THEME_IDS } ?: s.theme
        val a = appearance.takeIf { it in setOf("system", "light", "dark") } ?: s.appearance
        Cfg.set(c, s.copy(theme = t, appearance = a, reduceEffects = reduce ?: s.reduceEffects))
        pr(c).edit().putLong("ui_at", at).apply()
        return true
    }

    private fun call(c: Context, method: String, arg: String?): JSONObject? {
        if (!FitSrc.installed(c)) return null
        val b = c.contentResolver.call(URI, method, arg, null) ?: return null
        return b.getString("json")?.let { JSONObject(it) }
    }

    fun pushToFit(c: Context) {
        val s = Cfg.get(c)
        call(c, "ui_set", JSONObject().put("theme", s.theme).put("appearance", s.appearance).put("reduce", s.reduceEffects).put("at", at(c)).toString())
    }

    /** A profile picture chosen in Woozy Fit, newer than HQ's: HQ takes it (and Notion and the desktop follow). */
    private fun pictureFromFit(c: Context) {
        val f = call(c, "avatar_get", Avatar.at(c).toString()) ?: return
        val fAt = f.optLong("at", 0L)
        val data = f.optString("data")
        if (fAt > Avatar.at(c) && data.isNotEmpty()) Avatar.adopt(c, android.util.Base64.decode(data, android.util.Base64.DEFAULT), fAt)
    }

    /** HQ and Fit compare: whichever changed last wins. Returns true when HQ's own look changed. */
    fun reconcile(c: Context): Boolean {
        runCatching { pictureFromFit(c) }
        val f = runCatching { call(c, "ui_get", null) }.getOrNull() ?: return false
        val fAt = f.optLong("at", 0L)
        val mine = at(c)
        if (fAt == 0L && mine == 0L) {
            // Neither has a change on record yet: HQ's current look becomes the shared one.
            pr(c).edit().putLong("ui_at", 1L).apply()
            runCatching { pushToFit(c) }
            return false
        }
        if (fAt > mine) return adopt(c, f.optString("theme"), f.optString("appearance"), fAt, if (f.has("reduce")) f.optBoolean("reduce") else null)
        if (mine > fAt) runCatching { pushToFit(c) }
        return false
    }
}
