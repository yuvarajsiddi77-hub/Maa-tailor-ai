package com.example.util

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val dateFormatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    fun formatDate(millis: Long): String = dateFormatter.format(Date(millis))

    fun formatRupees(raw: String): String {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> "Not set"
            clean.startsWith("₹") -> clean
            else -> "₹$clean"
        }
    }

    fun parseColorSafe(hex: String, fallback: Color): Color {
        return try {
            val normalized = if (hex.startsWith("#")) hex else "#$hex"
            Color(AndroidColor.parseColor(normalized))
        } catch (_: Exception) {
            fallback
        }
    }
}
