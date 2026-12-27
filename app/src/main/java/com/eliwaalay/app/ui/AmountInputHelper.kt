package com.eliwaalay.app.ui

import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.widget.EditText
import com.eliwaalay.app.R

/**
 * Formats numeric input with dot (.) thousand separators while typing (e.g., 1000000 -> 1.000.000)
 * and parses formatted values back to Double safely.
 */
object AmountInputHelper {

    fun attach(editText: EditText) {
        if (editText.getTag(R.id.tag_amount_watcher) == true) return
        editText.setTag(R.id.tag_amount_watcher, true)
        editText.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL

        val watcher = object : TextWatcher {
            private var isFormatting = false

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(s: Editable?) {
                if (isFormatting || s == null) return
                val raw = s.toString()
                if (raw.isEmpty()) return

                val cursor = editText.selectionStart.coerceIn(0, raw.length)
                // Count digits after cursor so we can restore cursor cleanly
                val digitsAfterCursor = raw.substring(cursor).count { it.isDigit() }

                val formatted = formatInputWithDots(raw)
                if (formatted != raw) {
                    isFormatting = true
                    s.replace(0, s.length, formatted)
                    var newCursor = formatted.length
                    var seen = 0
                    for (i in formatted.length - 1 downTo 0) {
                        if (seen == digitsAfterCursor) {
                            newCursor = i + 1
                            break
                        }
                        if (formatted[i].isDigit()) seen++
                        if (i == 0 && seen == digitsAfterCursor) newCursor = 0
                    }
                    editText.setSelection(newCursor.coerceIn(0, formatted.length))
                    isFormatting = false
                }
            }
        }
        editText.addTextChangedListener(watcher)
    }

    /** Formats a raw string using '.' for thousand grouping (e.g. 1000000 -> 1.000.000). */
    fun formatInputWithDots(raw: String): String {
        val cleaned = raw.replace(" ", "")
        // Support comma as decimal separator if user explicitly typed one
        val hasCommaDecimal = cleaned.contains(',')
        val intRaw: String
        val decRaw: String?
        if (hasCommaDecimal) {
            val parts = cleaned.split(',', limit = 2)
            intRaw = parts[0].filter { it.isDigit() }
            decRaw = parts.getOrNull(1)?.filter { it.isDigit() }?.take(2)
        } else {
            intRaw = cleaned.filter { it.isDigit() }
            decRaw = null
        }

        if (intRaw.isEmpty() && decRaw == null) return ""
        val trimmedInt = intRaw.trimStart('0').ifEmpty { "0" }
        val grouped = buildString {
            val len = trimmedInt.length
            for (i in 0 until len) {
                append(trimmedInt[i])
                val remaining = len - 1 - i
                if (remaining > 0 && remaining % 3 == 0) {
                    append('.')
                }
            }
        }
        return if (decRaw != null) "$grouped,$decRaw" else grouped
    }

    fun formatValue(amount: Double): String {
        if (amount <= 0.0) return ""
        val whole = amount.toLong()
        return if (kotlin.math.abs(amount - whole.toDouble()) < 0.001) {
            formatInputWithDots(whole.toString())
        } else {
            val frac = kotlin.math.round((amount - whole) * 100).toInt().toString().padStart(2, '0').trimEnd('0')
            "${formatInputWithDots(whole.toString())},$frac"
        }
    }

    fun parse(raw: String?): Double? {
        val s = raw?.trim()?.replace(" ", "")?.replace("٬", "")?.replace("٫", ".") ?: return null
        if (s.isEmpty()) return null
        // Convert Arabic-Indic digits if any
        val normalized = buildString {
            for (ch in s) {
                when (ch) {
                    in '٠'..'٩' -> append(('0' + (ch - '٠')))
                    in '۰'..'۹' -> append(('0' + (ch - '۰')))
                    else -> append(ch)
                }
            }
        }
        return when {
            normalized.contains('.') && normalized.contains(',') -> {
                normalized.replace(".", "").replace(',', '.').toDoubleOrNull()
            }
            normalized.count { it == '.' } > 1 -> {
                normalized.replace(".", "").toDoubleOrNull()
            }
            normalized.contains('.') -> {
                val parts = normalized.split('.')
                if (parts.size == 2 && parts[1].length == 3) {
                    normalized.replace(".", "").toDoubleOrNull()
                } else {
                    normalized.toDoubleOrNull()
                }
            }
            normalized.contains(',') -> {
                val parts = normalized.split(',')
                if (parts.size == 2 && parts[1].length <= 2) {
                    normalized.replace(',', '.').toDoubleOrNull()
                } else {
                    normalized.replace(",", "").toDoubleOrNull()
                }
            }
            else -> normalized.toDoubleOrNull()
        }
    }
}
