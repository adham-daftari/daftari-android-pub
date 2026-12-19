package com.daftari.sync.android

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.daftari.sync.GoogleAuth

/**
 * Opens the consent screen in the user's own browser (never a WebView: an embedded WebView cannot
 * see the user's Google session, and Google blocks it for OAuth).
 *
 * The redirect comes back to the app through the manifest intent filter for the scheme
 * `com.daftari.app` (path `/oauth2redirect`), which is only delivered if the OAuth client has the
 * custom URI scheme method enabled in its Advanced Settings (see docs/01-signin-flow.md).
 *
 * NOT COMPILED in this folder: needs android.jar.
 */
object OAuthBrowser {

    fun open(activity: Activity, clientId: String, state: String, verifier: String) {
        val url = GoogleAuth.authorizationUrl(clientId, GoogleAuth.codeChallenge(verifier), state)
        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    /** Reads the code and state out of the redirect the app received. */
    fun parseRedirect(data: Uri?): Triple<String?, String?, String?> = Triple(
        data?.getQueryParameter("code"),
        data?.getQueryParameter("state"),
        data?.getQueryParameter("error")
    )
}
