package com.sanjeevnode.droid_rewrite.domain.repository

/**
 * Deletes everything the app has saved: the way out when the saved data cannot be opened at all (for example
 * when the device's secure key store stays broken after a system update).
 */
interface StorageResetter {
    /**
     * Deletes the encryption key, then every saved value: API keys, personalities, history, settings and caches.
     * Throws when the key could not be deleted; the saved data is then left as it was. The stores open in this
     * process must not be used afterwards: the app restarts, and starts again with onboarding.
     */
    suspend fun resetAll()
}
