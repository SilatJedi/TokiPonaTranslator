package com.madsonnoir.tokipona

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** The Android app's only screen: hands the app context to the shared platform code, then shows [App]. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initAndroidPlatform(this)
        enableEdgeToEdge()
        setContent { App() }
    }
}
