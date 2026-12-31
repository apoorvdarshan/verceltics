package com.apoorvdarshan.verceltics.ui.cloudflare.tools


internal fun formatBytes(bytes: Int): String = when {
    bytes >= 1_048_576 -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1_024 -> String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / 1_024.0)
    else -> "$bytes bytes"
}
