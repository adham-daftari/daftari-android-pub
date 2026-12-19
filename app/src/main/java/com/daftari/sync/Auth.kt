package com.daftari.sync

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Google sign-in for an Android app that ships no Play Services and no HTTP library.
 *
 * The flow is OAuth 2.0 authorization code with PKCE (RFC 7636) in the system browser, which is the
 * only shape available to this app: the app has no Google Play services dependency and its build
 * is offline, so the Google Identity Services SDK is not an option. Everything here is pure JVM so
 * it can be compiled and tested without an Android device; the pieces that need Android (browser
 * intent, keystore, redirect activity) live in the `android/` folder and are listed in the README.
 *
 * Facts this file depends on, each checked against Google's current documentation (Dec 2026):
 *  - PKCE is required for installed apps; the verifier is 43-128 unreserved chars, the challenge is
 *    BASE64URL(SHA256(verifier)) with no padding. (developers.google.com/identity/protocols/oauth2/native-app)
 *  - Custom URI scheme redirects are disabled by default for new Android OAuth clients and must be
 *    turned on in the client's Advanced Settings; Google recommends the GIS Android SDK instead.
 *    (developers.googleblog.com, Oct 2 2023)
 *  - A consent screen in "Testing" issues refresh tokens that expire in 7 days unless the only
 *    scopes are name/email/profile. drive.appdata is not in that exception, so Testing mode means
 *    sync dies every week. (developers.google.com/identity/protocols/oauth2)
 *  - drive.appdata is a NON-sensitive Drive scope, so no sensitive-scope review is required.
 *    (developers.google.com/drive/api/guides/api-specific-auth)
 */
object GoogleAuth {

    const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
    const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
    const val REVOKE_ENDPOINT = "https://oauth2.googleapis.com/revoke"

    /** App data folder only: the app can see its own files and nothing else in the user's Drive. */
    const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"

    /** Lets the app show which account is signed in, and nothing more. */
    const val SCOPE_OPENID = "openid"
    const val SCOPE_EMAIL = "email"

    val SCOPES: List<String> = listOf(SCOPE_OPENID, SCOPE_EMAIL, SCOPE_DRIVE_APPDATA)

    /** Reverse-DNS scheme; must contain a period and must be enabled in the client's Advanced Settings. */
    const val REDIRECT_SCHEME = "com.daftari.app"
    const val REDIRECT_URI = "com.daftari.app:/oauth2redirect"

    fun scopeString(): String = SCOPES.joinToString(" ")

    fun newState(): String = randomUrlSafe(24)

    fun newCodeVerifier(): String = randomUrlSafe(48)   // 64 chars, inside the 43..128 range

    fun codeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private fun randomUrlSafe(bytes: Int): String {
        val b = ByteArray(bytes)
        SecureRandom().nextBytes(b)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    }

    /**
     * The URL the system browser opens.
     *
     * `access_type=offline` is what makes Google return a refresh token at all, and
     * `prompt=consent` is what makes it return one on a repeat sign-in (Google only sends a refresh
     * token on the first consent otherwise). Both cost the user one extra tap and save the app from
     * silently losing background sync.
     */
    fun authorizationUrl(
        clientId: String,
        codeChallenge: String,
        state: String,
        redirectUri: String = REDIRECT_URI,
        loginHint: String? = null
    ): String {
        val params = linkedMapOf(
            "client_id" to clientId,
            "redirect_uri" to redirectUri,
            "response_type" to "code",
            "scope" to scopeString(),
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256",
            "access_type" to "offline",
            "prompt" to "consent",
            "include_granted_scopes" to "true",
            "state" to state
        )
        if (loginHint != null) params["login_hint"] = loginHint
        return AUTH_ENDPOINT + "?" + params.entries.joinToString("&") { (k, v) -> "$k=" + urlEncode(v) }
    }

    /** Body for POST /token when exchanging the code. Android clients have no client secret. */
    fun codeExchangeBody(code: String, codeVerifier: String, clientId: String, redirectUri: String = REDIRECT_URI): String =
        form(
            "grant_type" to "authorization_code",
            "code" to code,
            "code_verifier" to codeVerifier,
            "client_id" to clientId,
            "redirect_uri" to redirectUri
        )

    fun refreshBody(refreshToken: String, clientId: String): String =
        form("grant_type" to "refresh_token", "refresh_token" to refreshToken, "client_id" to clientId)

    private fun form(vararg pairs: Pair<String, String>): String =
        pairs.joinToString("&") { (k, v) -> "$k=" + urlEncode(v) }

    fun urlEncode(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")

    /** Parsed token endpoint response. */
    data class TokenResponse(
        val accessToken: String?,
        val refreshToken: String?,
        val expiresInSeconds: Long,
        val scope: String?,
        val idToken: String?,
        val error: String?,
        val errorDescription: String?
    ) {
        val ok: Boolean get() = accessToken != null && error == null
    }

    fun parseTokenResponse(json: String): TokenResponse {
        val map = try {
            @Suppress("UNCHECKED_CAST")
            Json.parse(json) as? Map<String, Any?> ?: emptyMap()
        } catch (e: Exception) {
            emptyMap()
        }
        fun str(k: String) = map[k] as? String
        return TokenResponse(
            accessToken = str("access_token"),
            refreshToken = str("refresh_token"),
            expiresInSeconds = (map["expires_in"] as? Double)?.toLong() ?: 0L,
            scope = str("scope"),
            idToken = str("id_token"),
            error = str("error"),
            errorDescription = str("error_description")
        )
    }

    /**
     * The account id (`sub`) from the id token. This is the stable identity the encryption key is
     * derived from: the email can change, the subject cannot.
     */
    fun accountIdFromIdToken(idToken: String?): String? {
        if (idToken == null) return null
        val parts = idToken.split('.')
        if (parts.size < 2) return null
        return try {
            val payload = String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
            @Suppress("UNCHECKED_CAST")
            val map = Json.parse(payload) as? Map<String, Any?> ?: return null
            map["sub"] as? String
        } catch (e: Exception) {
            null
        }
    }

    /** Reads the email out of an id_token without verifying it (it came from Google over TLS). */
    fun emailFromIdToken(idToken: String?): String? {
        if (idToken == null) return null
        val parts = idToken.split('.')
        if (parts.size < 2) return null
        return try {
            val payload = String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
            @Suppress("UNCHECKED_CAST")
            val map = Json.parse(payload) as? Map<String, Any?> ?: return null
            map["email"] as? String
        } catch (e: Exception) {
            null
        }
    }
}

/** Why the app is asking the user to sign in again, in words the settings screen can show. */
enum class AuthReason {
    /** The user tapped "not now" or refused the consent screen. Nothing is broken. */
    USER_DENIED,
    /** No network at the moment. Everything local keeps working; sync resumes when it returns. */
    OFFLINE,
    /** The refresh token no longer works (revoked, password changed, or the 7-day testing expiry). */
    EXPIRED,
    /** The app has no OAuth client id configured. Nothing is attempted. */
    NOT_CONFIGURED,
    /** Google returned an error the app does not know how to fix. */
    FAILED
}

sealed class AuthState {
    /** Never signed in, or signed out on purpose. */
    object SignedOut : AuthState()

    /** The browser is open and the app is waiting for the redirect. */
    data class SigningIn(val state: String, val startedAtMs: Long) : AuthState()

    /** A refresh token is on the device and works as far as the app knows. */
    data class SignedIn(val email: String?, val accessExpiresAtMs: Long) : AuthState()

    /** Sign-in did not finish, or a token stopped working. [message] is what the user reads. */
    data class Attention(val reason: AuthReason, val message: String) : AuthState()
}

/** What the Android layer must do after a state change. Kept out of the state so it stays testable. */
enum class AuthEffect { NONE, OPEN_BROWSER, EXCHANGE_CODE, REFRESH_TOKEN, CLEAR_TOKENS, NOTIFY_USER }

data class AuthStep(val state: AuthState, val effect: AuthEffect)

/**
 * The sign-in state machine, as a pure function of (state, event).
 *
 * Its job is to make every failure land somewhere the user can see and act on: a refusal is not an
 * error, no network is not an error, and an expired token is a one-tap sign-in again, never a
 * silent stop.
 */
object AuthMachine {

    sealed class Event {
        object StartSignIn : Event()
        data class CodeReceived(val code: String?, val state: String?, val error: String?) : Event()
        data class TokensReceived(val response: GoogleAuth.TokenResponse, val nowMs: Long) : Event()
        data class NetworkFailed(val nowMs: Long) : Event()
        data class AccessTokenExpired(val nowMs: Long) : Event()
        object SignOut : Event()
        object Revoked : Event()
        data class NotConfigured(val nowMs: Long) : Event()
    }

    fun reduce(state: AuthState, event: Event): AuthStep = when (event) {

        is Event.StartSignIn ->
            AuthStep(AuthState.SigningIn(GoogleAuth.newState(), 0L), AuthEffect.OPEN_BROWSER)

        is Event.NotConfigured ->
            AuthStep(
                AuthState.Attention(
                    AuthReason.NOT_CONFIGURED,
                    "المزامنة مش متظبطة على النسخة دي (مفيش معرّف عميل جوجل). كل حاجة شغالة على الجهاز."
                ),
                AuthEffect.NONE
            )

        is Event.CodeReceived -> when {
            event.error == "access_denied" ->
                // The user said no. Nothing is broken, and the app must not nag.
                AuthStep(
                    AuthState.Attention(
                        AuthReason.USER_DENIED,
                        "ما اتسجلش دخول. كل بياناتك على الجهاز زي ما هي، وتقدر تسجّل الدخول في أي وقت."
                    ),
                    AuthEffect.NONE
                )
            event.code != null ->
                AuthStep(state, AuthEffect.EXCHANGE_CODE)
            else ->
                AuthStep(
                    AuthState.Attention(AuthReason.FAILED, "الرد من جوجل مش مفهوم. جرّب تسجيل الدخول تاني."),
                    AuthEffect.NONE
                )
        }

        is Event.TokensReceived -> when {
            event.response.ok -> AuthStep(
                AuthState.SignedIn(
                    GoogleAuth.emailFromIdToken(event.response.idToken),
                    event.nowMs + event.response.expiresInSeconds * 1000L
                ),
                AuthEffect.NONE
            )
            event.response.error == "invalid_grant" || event.response.error == "invalid_request" ->
                AuthStep(
                    AuthState.Attention(
                        AuthReason.EXPIRED,
                        "الصلاحية خلصت. سجّل الدخول تاني بضغطة واحدة، وكل حاجة على الجهاز محفوظة."
                    ),
                    AuthEffect.CLEAR_TOKENS
                )
            else -> AuthStep(
                AuthState.Attention(AuthReason.FAILED, "جوجل رفض الطلب. جرّب تاني بعد شوية."),
                AuthEffect.NONE
            )
        }

        is Event.NetworkFailed -> when (state) {
            is AuthState.SigningIn ->
                AuthStep(
                    AuthState.Attention(
                        AuthReason.OFFLINE,
                        "مفيش نت. سجّل الدخول لما ترجع الشبكة؛ وكل شغلك على الجهاز بيتحفظ عادي."
                    ),
                    AuthEffect.NONE
                )
            is AuthState.SignedIn ->
                // Stay signed in: the refresh token is still good, only this attempt failed.
                AuthStep(state, AuthEffect.NONE)
            else ->
                AuthStep(
                    AuthState.Attention(AuthReason.OFFLINE, "مفيش نت. المزامنة هترجع لوحدها أول ما الشبكة ترجع."),
                    AuthEffect.NONE
                )
        }

        is Event.AccessTokenExpired -> when (state) {
            is AuthState.SignedIn -> AuthStep(state, AuthEffect.REFRESH_TOKEN)
            else -> AuthStep(state, AuthEffect.NONE)
        }

        is Event.SignOut -> AuthStep(AuthState.SignedOut, AuthEffect.CLEAR_TOKENS)

        is Event.Revoked ->
            AuthStep(
                AuthState.Attention(
                    AuthReason.EXPIRED,
                    "الوصول لمخزن جوجل اتلغى. البيانات اللي على الجهاز زي ما هي، " +
                        "ولو مسحت المزامنة من الإعدادات بتتمسح من جوجل كمان."
                ),
                AuthEffect.CLEAR_TOKENS
            )
    }
}
