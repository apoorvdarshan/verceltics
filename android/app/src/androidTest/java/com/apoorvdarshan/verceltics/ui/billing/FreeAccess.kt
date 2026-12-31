package com.apoorvdarshan.verceltics.ui.billing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler

/** Someone without Pro. Counts how often the paywall was asked for and can finish the last request like a purchase does. */
internal class FreeAccess {
    var paywalls = 0
        private set
    val openedLinks = mutableListOf<String>()
    private var pending: (() -> Unit)? = null
    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) {
            openedLinks += uri
        }
    }

    val access = ProAccess(isUnlocked = false) { onUnlocked ->
        paywalls += 1
        pending = onUnlocked
    }

    fun buyPro() {
        pending?.invoke()
        pending = null
    }

    @Composable
    fun Provide(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalProAccess provides access, LocalUriHandler provides uriHandler, content = content)
}
