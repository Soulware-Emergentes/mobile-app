package com.soulware.sgt.shared.infrastructure.http

import android.util.Log
import com.soulware.sgt.shared.infrastructure.security.KeystoreCipher
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.io.File

/**
 * The cookies the BFF hands the app: its session cookie, the only credential the app holds, and the
 * CSRF token it echoes. Kept in memory and, so a login outlives the app being closed, in a file
 * encrypted with a Keystore key, out of backups. The tokens themselves never reach the app.
 */
class SessionCookieJar(
    private val file: File,
    private val cipher: KeystoreCipher,
    private val now: () -> Long = System::currentTimeMillis,
) : CookieJar {

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private var cookies: List<Cookie>? = null

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            val kept = stored().filterNot { old -> cookies.any { it.name == old.name && it.domain == old.domain && it.path == old.path } }
            this.cookies = (kept + cookies).filter { it.expiresAt > now() }
            persist()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        stored().filter { it.expiresAt > now() && it.matches(url) }
    }

    /** @return the value of the cookie named `name` the jar would send to `url`, if any */
    fun valueFor(url: HttpUrl, name: String): String? = loadForRequest(url).firstOrNull { it.name == name }?.value

    /** Forgets every cookie, as when the person signs out. */
    fun clear() {
        synchronized(lock) {
            cookies = emptyList()
            file.delete()
        }
    }

    private fun stored(): List<Cookie> = cookies ?: load().also { cookies = it }

    private fun load(): List<Cookie> = runCatching {
        if (!file.exists()) return emptyList()
        val plain = cipher.decrypt(file.readBytes()).decodeToString()
        json.decodeFromString<List<StoredCookie>>(plain).map(StoredCookie::toCookie)
    }.getOrElse { failure ->
        // A file the key can no longer open, such as after restoring the app elsewhere: start over.
        Log.w(TAG, "Could not read the stored session; starting without one", failure)
        file.delete()
        emptyList()
    }

    private fun persist() {
        val persistent = cookies.orEmpty().filter { it.persistent }
        if (persistent.isEmpty()) {
            file.delete()
            return
        }
        val plain = json.encodeToString(persistent.map(StoredCookie::of)).encodeToByteArray()
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeBytes(cipher.encrypt(plain))
        temporary.renameTo(file)
    }

    @Serializable
    private data class StoredCookie(
        val name: String,
        val value: String,
        val expiresAt: Long,
        val domain: String,
        val path: String,
        val secure: Boolean,
        val httpOnly: Boolean,
        val hostOnly: Boolean,
    ) {
        fun toCookie(): Cookie = Cookie.Builder()
            .name(name)
            .value(value)
            .expiresAt(expiresAt)
            .path(path)
            .apply { if (hostOnly) hostOnlyDomain(domain) else domain(domain) }
            .apply { if (secure) secure() }
            .apply { if (httpOnly) httpOnly() }
            .build()

        companion object {
            fun of(cookie: Cookie) = StoredCookie(
                name = cookie.name,
                value = cookie.value,
                expiresAt = cookie.expiresAt,
                domain = cookie.domain,
                path = cookie.path,
                secure = cookie.secure,
                httpOnly = cookie.httpOnly,
                hostOnly = cookie.hostOnly,
            )
        }
    }

    private companion object {
        const val TAG = "SessionCookieJar"
    }
}
