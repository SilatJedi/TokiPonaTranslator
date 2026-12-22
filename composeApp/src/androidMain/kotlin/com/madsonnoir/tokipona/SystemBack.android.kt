package com.madsonnoir.tokipona

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/** Android: the system Back gesture or button calls [onBack]. */
@Composable
internal actual fun SystemBackHandler(onBack: () -> Unit) = BackHandler(onBack = onBack)
