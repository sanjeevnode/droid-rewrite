package com.sanjeevnode.droid_rewrite.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import com.sanjeevnode.droid_rewrite.data.local.json.ApiKeysJsonMapper
import com.sanjeevnode.droid_rewrite.data.local.json.AppSettingsJsonMapper
import com.sanjeevnode.droid_rewrite.data.local.json.HistoryJsonMapper
import com.sanjeevnode.droid_rewrite.data.local.json.ModelCacheJsonMapper
import com.sanjeevnode.droid_rewrite.data.local.json.ModelQuirksJsonMapper
import com.sanjeevnode.droid_rewrite.data.local.json.PersonalitiesJsonMapper
import com.sanjeevnode.droid_rewrite.data.local.model.ApiKeys
import com.sanjeevnode.droid_rewrite.data.local.model.ModelCache
import com.sanjeevnode.droid_rewrite.data.local.model.ModelQuirks
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/**
 * One encrypted DataStore per [LocalStore].
 *
 * Build exactly one instance per process (DataStore allows a single active store per file). Each store
 * resets to its default when its file cannot be decrypted with the key (for example when the Keystore key was
 * lost) or cannot be parsed, instead of crashing. A Keystore failure is not a bad file: the file is kept (see
 * [EncryptedJsonSerializer]), and each store's `data` waits until the Keystore answers again instead of failing or
 * emitting defaults, while the shared [StoreAvailability] reports it (see [RetryingDataStore]). Writes still fail
 * while a store cannot be read.
 *
 * [modelQuirks] is the exception: it holds a hint the app can do without, so its reads fail instead of waiting and
 * it is never reported as unavailable.
 */
class EncryptedDataStores(
    val settings: DataStore<AppSettings>,
    val apiKeys: DataStore<ApiKeys>,
    /** Defaults to [DefaultPersonalities.initial], so a fresh install starts with the built-in and the starters. */
    val personalities: DataStore<List<Personality>>,
    val history: DataStore<List<HistoryEntry>>,
    val modelCache: DataStore<ModelCache>,
    /**
     * Gemini models that reject the thinking budget: a hint only (see the Gemini client), so a rewrite must never
     * wait for it. While the Keystore fails, its reads and writes fail after the serializer's retries instead of
     * waiting, and the app's storage status is left alone.
     */
    val modelQuirks: DataStore<ModelQuirks>,
) {
    companion object {
        /** Directory inside `filesDir` that holds the store files. */
        const val DIRECTORY = "datastore"

        /** The scope production stores run in: IO work, and one failing store does not cancel the others. */
        fun defaultScope(): CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        /** The directory inside [filesDir] that holds every store file. */
        fun directory(filesDir: File): File = File(filesDir, DIRECTORY)

        /**
         * Stores in `filesDir/datastore/`. [onReset] is called (on the store's scope) when a store had to be
         * reset to its default because its file could not be decrypted with the key or parsed. [availability]
         * tracks the stores the Keystore cannot open; by default it retries them on [scope].
         */
        fun create(
            context: Context,
            cipher: AeadCipher,
            scope: CoroutineScope = defaultScope(),
            onReset: (LocalStore) -> Unit = {},
            availability: StoreAvailability = StoreAvailability(scope),
        ): EncryptedDataStores {
            val appContext = context.applicationContext ?: context
            // Resolved lazily by DataStore on its own scope, so building the stores does no disk I/O.
            return create(cipher, scope, onReset, availability) { store -> File(directory(appContext.filesDir), store.fileName) }
        }

        /** Stores at the files [fileFor] returns. Tests use this with temporary files and a test scope. */
        fun create(
            cipher: AeadCipher,
            scope: CoroutineScope,
            onReset: (LocalStore) -> Unit = {},
            availability: StoreAvailability = StoreAvailability(scope),
            fileFor: (LocalStore) -> File,
        ): EncryptedDataStores {
            /** With [waitForKeystore], reads wait out a failing Keystore ([RetryingDataStore]); without it they fail. */
            fun <T> store(store: LocalStore, default: T, mapper: JsonMapper<T>, waitForKeystore: Boolean = true): DataStore<T> {
                val dataStore = DataStoreFactory.create(
                    serializer = EncryptedJsonSerializer(store.storeName, default, mapper, cipher),
                    corruptionHandler = ReplaceFileCorruptionHandler {
                        onReset(store)
                        default
                    },
                    scope = scope,
                    produceFile = { fileFor(store) },
                )
                return if (waitForKeystore) RetryingDataStore(store, dataStore, availability) else dataStore
            }

            return EncryptedDataStores(
                settings = store(LocalStore.SETTINGS, AppSettings(), AppSettingsJsonMapper),
                apiKeys = store(LocalStore.API_KEYS, ApiKeys(), ApiKeysJsonMapper),
                personalities = store(LocalStore.PERSONALITIES, DefaultPersonalities.initial, PersonalitiesJsonMapper),
                history = store(LocalStore.HISTORY, emptyList(), HistoryJsonMapper),
                modelCache = store(LocalStore.MODEL_CACHE, ModelCache(), ModelCacheJsonMapper),
                modelQuirks = store(LocalStore.MODEL_QUIRKS, ModelQuirks(), ModelQuirksJsonMapper, waitForKeystore = false),
            )
        }
    }
}
