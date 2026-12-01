package com.auramusic.desktop.data

import com.auramusic.innertube.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.net.HttpURLConnection
import java.net.URI

@Serializable
data class AccountSession(
    val cookie: String = "",
    val visitorData: String = "",
    val dataSyncId: String = "",
    val name: String = "",
    val email: String = "",
    val channelHandle: String = "",
    val thumbnailUrl: String? = null,
    val signedInAt: Long = 0,
) {
    val isSignedIn: Boolean
        get() = cookie.contains("SAPISID") || cookie.contains("__Secure-3PSID")
}

/**
 * YouTube Music sign-in for the desktop app.
 *
 * Desktop has no WebView, so the credential comes from the user's browser
 * cookies. `DATASYNC_ID` and `VISITOR_DATA` are read back from music.youtube.com
 * with those cookies (the same values the mobile WebView pulls out of ytcfg),
 * which is what the music endpoints need for account-scoped browsing.
 */
class AccountRepository(
    private val file: JsonFile<AccountSession> = JsonFile(
        "account.json",
        AccountSession.serializer(),
        ::AccountSession,
    ),
) {
    private var session: AccountSession = file.load()

    val current: AccountSession get() = session
    val isSignedIn: Boolean get() = session.isSignedIn

    /** Apply a stored session to the InnerTube client at startup. */
    fun restore() {
        if (!session.isSignedIn) return
        apply(session)
    }

    private fun apply(value: AccountSession) {
        YouTube.cookie = value.cookie
        YouTube.visitorData = value.visitorData.takeIf { it.isNotBlank() }
        YouTube.dataSyncId = value.dataSyncId.takeIf { it.isNotBlank() }
    }

    /** Validate pasted cookies, resolve the account and persist the session. */
    suspend fun signIn(rawCookie: String): Result<AccountSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cookie = normalizeCookie(rawCookie)
            require(cookie.contains("SAPISID") || cookie.contains("__Secure-3PSID")) {
                "That didn't look like a YouTube Music cookie. Copy the full cookie header " +
                    "from music.youtube.com while signed in."
            }

            val ytcfg = fetchYtcfg(cookie)
            val provisional = AccountSession(
                cookie = cookie,
                visitorData = ytcfg.visitorData.orEmpty(),
                dataSyncId = ytcfg.dataSyncId.orEmpty(),
            )
            apply(provisional)

            // The account probe can race cookie propagation; retry briefly.
            var info: com.auramusic.innertube.models.AccountInfo? = null
            var lastError: Throwable? = null
            repeat(4) { attempt ->
                val result = YouTube.accountInfo()
                info = result.getOrNull()
                lastError = result.exceptionOrNull()
                if (info != null) return@repeat
                delay(400L * (attempt + 1))
            }

            val account = info ?: throw IllegalStateException(
                "Signed-in cookies were rejected by YouTube" +
                    (lastError?.message?.let { ": $it" } ?: "."),
            )

            val resolved = provisional.copy(
                name = account.name,
                email = account.email.orEmpty(),
                channelHandle = account.channelHandle.orEmpty(),
                thumbnailUrl = account.thumbnailUrl,
                signedInAt = System.currentTimeMillis(),
            )
            session = resolved
            file.save(resolved)
            apply(resolved)
            resolved
        }
    }

    fun signOut() {
        session = AccountSession()
        file.save(session)
        YouTube.cookie = null
        YouTube.visitorData = null
        YouTube.dataSyncId = null
        YouTube.oauthToken = null
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private data class Ytcfg(val visitorData: String?, val dataSyncId: String?)

    /** Scrape the ytcfg values out of the signed-in music.youtube.com page. */
    private fun fetchYtcfg(cookie: String): Ytcfg {
        val html = runCatching { httpGet("https://music.youtube.com/", cookie) }.getOrNull()
            ?: return Ytcfg(null, null)
        val dataSyncId = DATASYNC_ID.find(html)?.groupValues?.getOrNull(1)
            ?.substringBefore("||")
            ?.takeIf { it.isNotBlank() && it != "null" }
        val visitorData = VISITOR_DATA.find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() && it != "null" }
        return Ytcfg(visitorData, dataSyncId)
    }

    private fun httpGet(url: String, cookie: String): String {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("Cookie", cookie)
        connection.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0 Safari/537.36",
        )
        connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private val DATASYNC_ID = Regex("\"DATASYNC_ID\"\\s*:\\s*\"([^\"]+)\"")
        private val VISITOR_DATA = Regex("\"VISITOR_DATA\"\\s*:\\s*\"([^\"]+)\"")

        /** Accept a bare cookie header, a `Cookie:` prefixed one, or multi-line DevTools output. */
        fun normalizeCookie(raw: String): String = raw
            .lineSequence()
            .map { it.trim().removePrefix("Cookie:").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("; ")
            .replace(Regex(";\\s*;"), ";")
            .trim()
            .trimEnd(';')
    }
}
