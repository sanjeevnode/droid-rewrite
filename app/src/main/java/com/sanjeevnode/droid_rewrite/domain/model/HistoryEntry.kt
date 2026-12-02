package com.sanjeevnode.droid_rewrite.domain.model

/** One finished rewrite, kept (encrypted) on the device only. The app keeps the last [MAX_ENTRIES]. */
data class HistoryEntry(
    val id: String,
    val original: String,
    val result: String,
    val personalityName: String,
    val personalityIcon: String,
    val provider: Provider,
    val model: String,
    val timestampMillis: Long,
) {
    companion object {
        const val MAX_ENTRIES = 20
    }
}
