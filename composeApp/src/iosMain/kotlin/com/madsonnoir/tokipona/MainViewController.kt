package com.madsonnoir.tokipona

import androidx.compose.ui.window.ComposeUIViewController

/** iOS entry point: the app as a UIViewController, shown by the Xcode project in iosApp/. */
fun MainViewController() = ComposeUIViewController { App() }
