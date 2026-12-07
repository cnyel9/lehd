package com.lehd.app.ui

import java.util.Locale

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0).replace('.', ',')
    else -> String.format(Locale.US, "%.2f MB", bytes / 1048576.0).replace('.', ',')
}
