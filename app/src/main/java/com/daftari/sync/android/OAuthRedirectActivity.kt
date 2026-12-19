package com.daftari.sync.android

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/**
 * Where the browser comes back.
 *
 * The manifest needs this intent filter on the activity (see `manifest-snippet.xml`):
 *
 *   <intent-filter>
 *     <action android:name="android.intent.action.VIEW" />
 *     <category android:name="android.intent.category.DEFAULT" />
 *     <category android:name="android.intent.category.BROWSABLE" />
 *     <data android:scheme="com.daftari.app" android:path="/oauth2redirect" />
 *   </intent-filter>
 *
 * The scheme only works if the OAuth client has the custom URI scheme method enabled in its
 * Advanced Settings; otherwise Google refuses the request before the app ever sees a redirect.
 */
class OAuthRedirectActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = intent?.data
        val code = data?.getQueryParameter("code")
        val state = data?.getQueryParameter("state")
        val error = data?.getQueryParameter("error")

        if (code == null && error == null) {
            finish(); return
        }
        SyncFacade.get(this).onRedirect(code, state, error)
        if (error != null) Toast.makeText(this, "ما اتسجلش دخول. بياناتك على الجهاز زي ما هي.", Toast.LENGTH_SHORT).show()
        finish()
    }
}
