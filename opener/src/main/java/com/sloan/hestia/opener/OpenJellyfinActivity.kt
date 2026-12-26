package com.sloan.hestia.opener

import android.app.Activity
import android.os.Bundle

/** Opens Jellyfin when Google TV's remote protocol asks for `theater://jellyfin`, then disappears. */
class OpenJellyfinActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packageManager.getLeanbackLaunchIntentForPackage("org.jellyfin.androidtv")?.let(::startActivity)
        finish()
    }
}
