package com.apoorvdarshan.verceltics.ui.billing

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf

/**
 * Pro access for screens. Everything can be viewed for free; anything that changes something at a
 * provider, and adding another account, goes through [requestPro] before its form or confirmation
 * opens. `docs/free-and-pro.md` has the full rules.
 */
@Stable
class ProAccess(
    /** True with an active entitlement, and in the read-only sample-data preview. */
    val isUnlocked: Boolean,
    private val presentPaywall: (onUnlocked: () -> Unit) -> Unit,
) {
    /** Runs [onUnlocked] now for Pro users; otherwise shows the paywall and runs it after purchase. */
    fun requestPro(onUnlocked: () -> Unit) {
        if (isUnlocked) onUnlocked() else presentPaywall(onUnlocked)
    }

    companion object {
        /** Used by previews and tests that render screens without the app shell. */
        val Unlocked = ProAccess(isUnlocked = true) { it() }
    }
}

val LocalProAccess = compositionLocalOf { ProAccess.Unlocked }
