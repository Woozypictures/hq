package uk.woozy.hq

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * HQ on the desktop draws the same cards as HQ on the phone and tablet, from the same data. This adds HQ's whole
 * snapshot, settings, profile, source status and muscle map to the JSON the desktop reads (the HQ Health page),
 * and takes settings changed on the desktop back (newest change wins).
 */
object Mirror {
    private fun pr(c: Context) = c.getSharedPreferences("hq", Context.MODE_PRIVATE)

    /** When the settings last changed (here or on the desktop). */
    fun cfgAt(c: Context): Long = pr(c).getLong("cfg_at", 0L)
    fun changedHere(c: Context) = pr(c).edit().putLong("cfg_at", System.currentTimeMillis()).apply()

    /** Settings and profile changed on the desktop. Only the keys sent are changed; the look has its own sync. */
    fun adoptSettings(c: Context, part: JSONObject, profile: JSONObject?, at: Long): Boolean {
        if (at <= cfgAt(c)) return false
        part.remove("theme"); part.remove("appearance"); part.remove("reduceEffects")
        val merged = Cfg.get(c).toJson()
        part.keys().forEach { k -> merged.put(k, part.get(k)) }
        Cfg.set(c, Settings.fromJson(merged, Cfg.get(c)))
        profile?.let { p ->
            if (p.has("name") && p.optString("name").isNotBlank()) Store.setName(c, p.optString("name"))
            if (p.has("dob")) Store.setDob(c, p.optString("dob"))
            if (p.has("height")) Store.setHeightCm(c, p.optString("height"))
        }
        pr(c).edit().putLong("cfg_at", at).apply()
        RefreshWorker.reschedule(c)
        return true
    }

    fun add(c: Context, token: String, s: Snapshot, body: JSONObject) {
        val snap = Store.toJson(s)
        body.put("snap", snap)
        body.put("cfg", Cfg.get(c).toJson()); body.put("cfgAt", cfgAt(c))
        body.put("profile", JSONObject().put("name", Store.name(c)).put("dob", Store.dob(c)).put("height", Store.heightCm(c)))
        body.put("diag", JSONObject().also { o ->
            Diag.states(c).values.forEach { st ->
                o.put(st.name, JSONObject().put("ok", st.ok).put("e", st.lastError).put("a", st.lastAttempt).put("s", st.lastSuccess).put("c", st.cached))
            }
        })
        body.put("version", runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "")
        runCatching { FitMuscles.read(c) }.getOrNull()?.let { rows ->
            body.put("muscles", JSONArray(rows.map { JSONObject().put("k", it.key).put("n", it.name).put("w", it.week).put("m", it.month).put("h", it.lastHit ?: JSONObject.NULL) }))
        }
        flat(c, token)?.let { body.put("flat", it) }
        // Notion takes up to 180,000 characters in one code block: drop the bulkiest parts first if it ever gets close.
        if (body.toString().length > 170_000) snap.remove("history")
        if (body.toString().length > 170_000) snap.remove("feed")
    }

    /** This month at the flat, read from Notion at most every 30 minutes. */
    private fun flat(c: Context, token: String): JSONObject? {
        val p = pr(c)
        val cached = p.getString("flat_json", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
        if (cached != null && System.currentTimeMillis() - p.getLong("flat_at", 0L) < 30 * 60_000L) return cached
        val f = runCatching { NotionSrc.flat(token) }.getOrNull() ?: return cached
        val o = JSONObject().put("budget", f.budget).put("lodgerBudget", f.lodgerBudget).put("spent", f.spent).put("bills", f.bills)
            .put("expected", f.expected).put("received", f.received).put("renewalDate", f.renewalDate).put("renewalName", f.renewalName)
        p.edit().putString("flat_json", o.toString()).putLong("flat_at", System.currentTimeMillis()).apply()
        return o
    }
}
