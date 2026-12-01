package com.sanjeevnode.droid_rewrite.data.local

import com.sanjeevnode.droid_rewrite.domain.repository.StorageResetter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * [StorageResetter] for the encrypted stores: deletes the Keystore key with [deleteKey], then [directory], which
 * holds every store file (and DataStore's temporary files), on [ioDispatcher].
 *
 * The key goes first. When the Keystore cannot even delete it, it throws and the files are kept, so the data can
 * still come back if the Keystore recovers. Once the key is gone the files can never be read again; if deleting one
 * of them fails, the next start reads it as unreadable and resets that store to its default.
 */
class LocalStorageResetter(
    private val deleteKey: () -> Unit,
    private val directory: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StorageResetter {

    override suspend fun resetAll() {
        withContext(ioDispatcher) {
            deleteKey()
            if (directory.exists() && !directory.deleteRecursively()) throw IOException("Could not delete the saved data")
        }
    }
}
