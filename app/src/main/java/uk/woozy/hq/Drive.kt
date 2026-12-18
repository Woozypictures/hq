package uk.woozy.hq

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Google Drive sign-in. HQ asks Google for a short-lived access token each time it needs one (the Authorization API),
 * so no password, refresh token or key is stored in the app. The one-off consent screen is shown by [signIn].
 */
object DriveAuth {
    const val SCOPE = "https://www.googleapis.com/auth/drive"
    /** Set by MainActivity: starts Google's consent screen. */
    var launch: ((IntentSender) -> Unit)? = null
    private var onDone: ((Boolean, String) -> Unit)? = null
    private var cached: String? = null
    private var cachedAt = 0L

    private fun prefs(c: Context) = c.getSharedPreferences("hq", Context.MODE_PRIVATE)
    private fun req() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    fun enabled(c: Context): Boolean = prefs(c).getBoolean("drive_on", false)

    /** A token when consent was already given, else null. Blocks, so call it off the main thread. */
    fun token(c: Context): String? {
        cached?.let { if (System.currentTimeMillis() - cachedAt < 45 * 60_000L) return it }
        val r = try { Tasks.await(Identity.getAuthorizationClient(c).authorize(req()), 20, TimeUnit.SECONDS) } catch (e: Exception) { throw IOException("Google sign-in: " + (e.cause?.message ?: e.message ?: "failed")) }
        if (r.hasResolution()) return null
        return r.accessToken?.also { cached = it; cachedAt = System.currentTimeMillis() }
    }

    /** From a button: asks for consent when needed. [done] says whether Drive is now signed in. */
    fun signIn(c: Context, done: (Boolean, String) -> Unit) {
        Identity.getAuthorizationClient(c).authorize(req())
            .addOnSuccessListener { r ->
                if (r.hasResolution()) {
                    val sender = r.pendingIntent?.intentSender
                    val l = launch
                    if (sender == null || l == null) { done(false, "Couldn't open Google's sign-in"); return@addOnSuccessListener }
                    onDone = done
                    l(sender)
                } else {
                    cached = r.accessToken; cachedAt = System.currentTimeMillis()
                    prefs(c).edit().putBoolean("drive_on", true).apply()
                    done(true, "")
                }
            }
            .addOnFailureListener { done(false, it.message ?: "Sign-in failed") }
    }

    /** The result of Google's consent screen (called from MainActivity). */
    fun finish(c: Context, data: Intent?) {
        val cb = onDone; onDone = null
        try {
            val r = Identity.getAuthorizationClient(c).getAuthorizationResultFromIntent(data)
            cached = r.accessToken; cachedAt = System.currentTimeMillis()
            prefs(c).edit().putBoolean("drive_on", true).apply()
            cb?.invoke(true, "")
        } catch (e: Exception) { cb?.invoke(false, e.message ?: "Sign-in was cancelled") }
    }

    fun signOut(c: Context) { cached = null; prefs(c).edit().putBoolean("drive_on", false).apply() }
}

/**
 * A small Drive v3 client. Everything HQ keeps in Drive sits in one folder called "HQ" in My Drive. Each device writes
 * only its own files (phone-*.json here, desk-*.json from the desktop) and reads the other's, so nothing is ever
 * edited from two places.
 */
internal object DriveApi {
    private const val API = "https://www.googleapis.com/drive/v3"
    private const val UP = "https://www.googleapis.com/upload/drive/v3"
    const val FOLDER = "HQ"

    private fun call(token: String, method: String, url: String, body: ByteArray? = null, contentType: String? = null): String {
        val c = URL(url).openConnection() as HttpURLConnection
        // Android's HttpURLConnection has no PATCH; Google accepts the override header on a POST.
        if (method == "PATCH") { c.requestMethod = "POST"; c.setRequestProperty("X-HTTP-Method-Override", "PATCH") } else c.requestMethod = method
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) { c.doOutput = true; if (contentType != null) c.setRequestProperty("Content-Type", contentType); c.outputStream.use { it.write(body) } }
        val code = c.responseCode
        val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw IOException(when (code) {
            401 -> "Drive sign-in expired. Sign in again."
            403 -> if (txt.contains("has not been used") || txt.contains("is disabled")) "Drive API is switched off in the Google project. Turn it on in Google Cloud, then try again." else "Drive refused access (403)."
            else -> "Drive error $code"
        })
        return txt
    }

    private fun q(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun esc(s: String) = s.replace("\\", "\\\\").replace("'", "\\'")

    /** The HQ folder: the oldest one if there are several, made if there is none. */
    fun folder(token: String): String {
        val query = "name='$FOLDER' and mimeType='application/vnd.google-apps.folder' and 'root' in parents and trashed=false"
        val r = JSONObject(call(token, "GET", "$API/files?q=${q(query)}&orderBy=createdTime&pageSize=5&fields=files(id)"))
        r.optJSONArray("files")?.takeIf { it.length() > 0 }?.let { return it.getJSONObject(0).getString("id") }
        val meta = JSONObject().put("name", FOLDER).put("mimeType", "application/vnd.google-apps.folder").put("parents", JSONArray().put("root"))
        return JSONObject(call(token, "POST", "$API/files?fields=id", meta.toString().toByteArray(), "application/json; charset=UTF-8")).getString("id")
    }

    /** The newest file with this exact name inside the folder, or null. */
    fun find(token: String, name: String, parent: String): String? {
        val query = "name='${esc(name)}' and '$parent' in parents and trashed=false"
        val r = JSONObject(call(token, "GET", "$API/files?q=${q(query)}&orderBy=modifiedTime%20desc&pageSize=5&fields=files(id)"))
        return r.optJSONArray("files")?.takeIf { it.length() > 0 }?.getJSONObject(0)?.getString("id")
    }

    /** The newest file whose name starts with [prefix] inside the folder (the desktop writes a new dated file each time), or null. */
    fun findLatest(token: String, prefix: String, parent: String): String? {
        val query = "'$parent' in parents and trashed=false"
        val r = JSONObject(call(token, "GET", "$API/files?q=${q(query)}&orderBy=modifiedTime%20desc&pageSize=100&fields=files(id,name)"))
        val a = r.optJSONArray("files") ?: return null
        for (i in 0 until a.length()) { val f = a.getJSONObject(i); if (f.optString("name").startsWith(prefix)) return f.getString("id") }
        return null
    }

    fun read(token: String, id: String): String = call(token, "GET", "$API/files/$id?alt=media")

    /** Writes the file, creating it when [existing] is null. Returns the file id. */
    fun upsert(token: String, parent: String, name: String, content: String, existing: String?): String {
        if (existing != null) {
            call(token, "PATCH", "$UP/files/$existing?uploadType=media", content.toByteArray(), "text/plain; charset=UTF-8")
            return existing
        }
        val b = "hqboundary" + System.nanoTime()
        val meta = JSONObject().put("name", name).put("parents", JSONArray().put(parent)).put("mimeType", "text/plain")
        val body = "--$b\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$b\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n$content\r\n--$b--"
        return JSONObject(call(token, "POST", "$UP/files?uploadType=multipart&fields=id", body.toByteArray(), "multipart/related; boundary=$b")).getString("id")
    }
}


/** One-call helpers for the files the desktop reads (phone-fit.json, phone-health.json) and writes (desk-inbox-*.json). */
object DeskDrive {
    private val gate = Any()

    /** Writes [content] to the HQ folder under [name] (replaced when it exists). False when Drive isn't signed in. */
    fun put(c: Context, name: String, content: String): Boolean = synchronized(gate) {
        if (!DriveAuth.enabled(c)) return false
        val tok = DriveAuth.token(c) ?: return false
        val folder = DriveApi.folder(tok)
        DriveApi.upsert(tok, folder, name, content, DriveApi.find(tok, name, folder))
        true
    }

    /** The newest file starting with [prefix], read as text, or null. */
    fun latest(c: Context, prefix: String): String? = synchronized(gate) {
        if (!DriveAuth.enabled(c)) return null
        val tok = DriveAuth.token(c) ?: return null
        val id = DriveApi.findLatest(tok, prefix, DriveApi.folder(tok)) ?: return null
        DriveApi.read(tok, id)
    }
}
