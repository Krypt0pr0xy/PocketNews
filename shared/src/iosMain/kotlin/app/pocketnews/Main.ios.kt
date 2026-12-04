package app.pocketnews

import androidx.compose.runtime.Composable

/** iOS has no back button; every screen has a back arrow. */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}
