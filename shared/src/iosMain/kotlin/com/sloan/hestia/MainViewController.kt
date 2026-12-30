package com.sloan.hestia

import androidx.compose.ui.window.ComposeUIViewController
import com.sloan.hestia.ui.HestiaApp
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIUserInterfaceIdiomPad

private const val CREDENTIALS = "credentials"

/** The app as a view controller, for the Swift side to show. */
@Suppress("unused", "FunctionName")
fun MainViewController() = ComposeUIViewController {
    val pad = UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad
    UIApplication.sharedApplication.idleTimerDisabled = pad
    HestiaApp(credentialStore(), onHeldAwake = { UIApplication.sharedApplication.idleTimerDisabled = pad || it })
}

// shortcut: tokens sit in the app's own preferences, move them to the Keychain before sharing the app outside the home
private fun credentialStore() = NSUserDefaults.standardUserDefaults.let { defaults ->
    CredentialStore(
        read = { defaults.stringForKey(CREDENTIALS) },
        write = { defaults.setObject(it, CREDENTIALS) },
    )
}
