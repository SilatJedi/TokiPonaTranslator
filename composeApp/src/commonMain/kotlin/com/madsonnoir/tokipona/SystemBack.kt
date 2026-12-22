package com.madsonnoir.tokipona

import androidx.compose.runtime.Composable

/**
 * While this is in the composition, the system Back gesture or button calls [onBack] instead of leaving the app
 * (Android). Platforms without a system Back (desktop, iOS, web) ignore it.
 */
@Composable
internal expect fun SystemBackHandler(onBack: () -> Unit)
