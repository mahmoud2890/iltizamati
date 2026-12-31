package com.example.util

import com.example.data.local.PaymentRecordEntity

/**
 * Arabic-aware normalization and matching helpers so minor spelling differences
 * (hamza variants, taa marbuta, alif maqsura, diacritics, extra spaces) map together.
 */
object ArabicTextUtils {

    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val stripped = DIACRITICS_REGEX.replace(input.trim(), "")
        val unified = buildString(stripped.length) {
            for (ch in stripped) {
                append(
                    when (ch) {
                        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                        'ة' -> 'ه'
                        'ى' -> 'ي'
                        'ؤ' -> 'و'
                        'ئ' -> 'ي'
                        else -> ch.lowercaseChar()
                    }
                )
            }
        }
        return MULTI_SPACE_REGEX.replace(unified, " ").trim()
    }

    fun matches(text: String, query: String): Boolean {
        val normQuery = normalize(query)
        if (normQuery.isEmpty()) return true
        return normalize(text).contains(normQuery)
    }

    /**
     * Picks the most frequently used (tie-broken by most recent) spelling for a group of raw titles.
     */
    fun canonicalDisplayTitle(payments: List<PaymentRecordEntity>): String {
        return payments
            .groupBy { it.obligationTitle.trim() }
            .maxWithOrNull(
                compareBy<Map.Entry<String, List<PaymentRecordEntity>>> { it.value.size }
                    .thenBy { entry -> entry.value.maxOfOrNull { it.paidDateMillis } ?: 0L }
            )
            ?.key
            .orEmpty()
    }

    /**
     * Suggests item titles ranked by current query match, matching group, frequency, and recency,
     * falling back to provided presets when history is sparse.
     */
    fun buildSuggestions(
        payments: List<PaymentRecordEntity>,
        preferredGroupId: Long?,
        query: String,
        fallbackPresets: List<String>,
        maxCount: Int = 10
    ): List<String> {
        val normQuery = normalize(query)
        val grouped = payments
            .filter { it.obligationTitle.isNotBlank() }
            .groupBy { normalize(it.obligationTitle) }
            .values
            .map { group ->
                val display = canonicalDisplayTitle(group)
                val inGroupCount = if (preferredGroupId != null) {
                    group.count { it.groupId == preferredGroupId }
                } else 0
                val latestMillis = group.maxOfOrNull { it.paidDateMillis } ?: 0L
                Triple(display, Pair(inGroupCount, group.size), latestMillis)
            }
            .filter { (display, _, _) ->
                normQuery.isEmpty() || normalize(display).contains(normQuery)
            }
            .sortedWith(
                compareByDescending<Triple<String, Pair<Int, Int>, Long>> { it.second.first > 0 }
                    .thenByDescending { it.second.first }
                    .thenByDescending { it.second.second }
                    .thenByDescending { it.third }
            )
            .map { it.first }

        val seenKeys = grouped.map { normalize(it) }.toMutableSet()
        val combined = grouped.toMutableList()

        for (preset in fallbackPresets) {
            val key = normalize(preset)
            if (key in seenKeys) continue
            if (normQuery.isNotEmpty() && !key.contains(normQuery)) continue
            seenKeys.add(key)
            combined.add(preset)
        }

        return combined.take(maxCount)
    }
}
