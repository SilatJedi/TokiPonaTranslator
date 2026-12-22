package com.madsonnoir.tokipona

import androidx.compose.runtime.Composable

/** Desktop has no system Back: nothing to handle (the screen's own back arrow is the way out). */
@Composable
internal actual fun SystemBackHandler(onBack: () -> Unit) {}
