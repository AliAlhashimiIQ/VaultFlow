package com.example.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Shows 1250000 as 1,250,000 while the field itself keeps only digits. */
object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val whole = raw.substringBefore('.')
        val shown = whole.reversed().chunked(3).joinToString(",").reversed() + raw.drop(whole.length)
        /** Commas that sit before the raw position. */
        fun commasBefore(offset: Int): Int {
            if (whole.isEmpty()) return 0
            val total = (whole.length - 1) / 3
            val after = (whole.length - offset.coerceAtMost(whole.length)).let { if (it <= 0) 0 else (it - 1) / 3 }
            return total - after
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = (offset + commasBefore(offset)).coerceAtMost(shown.length)
            override fun transformedToOriginal(offset: Int): Int = shown.take(offset).count { it != ',' }.coerceAtMost(raw.length)
        }
        return TransformedText(AnnotatedString(shown), mapping)
    }
}
