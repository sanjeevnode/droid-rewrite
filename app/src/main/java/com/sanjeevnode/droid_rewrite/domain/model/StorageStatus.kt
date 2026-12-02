package com.sanjeevnode.droid_rewrite.domain.model

/** Whether the app's saved data (keys, settings, personalities, history) can be read right now. */
enum class StorageStatus {
    /** Nothing is failing: every store read so far could be decrypted. */
    AVAILABLE,

    /**
     * At least one store cannot be decrypted because the device's secure key store is not answering. Nothing has
     * been deleted: reads wait and are retried, and the data comes back on its own once the key store answers.
     */
    UNAVAILABLE,
}
