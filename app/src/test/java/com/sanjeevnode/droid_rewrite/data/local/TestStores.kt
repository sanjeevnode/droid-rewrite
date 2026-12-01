package com.sanjeevnode.droid_rewrite.data.local

import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import com.sanjeevnode.droid_rewrite.data.local.datastore.EncryptedDataStores
import com.sanjeevnode.droid_rewrite.data.local.datastore.LocalStore
import com.sanjeevnode.droid_rewrite.data.local.datastore.StoreAvailability
import kotlinx.coroutines.test.TestScope
import java.io.File

/**
 * The production stores, in [directory] and on the test's background scope (cancelled when the test ends).
 * [onReset] comes last, so a trailing lambda records resets.
 */
internal fun TestScope.testStores(
    directory: File,
    cipher: AeadCipher = softwareCipher(),
    availability: StoreAvailability = StoreAvailability(backgroundScope),
    onReset: (LocalStore) -> Unit = {},
): EncryptedDataStores = EncryptedDataStores.create(cipher, backgroundScope, onReset, availability) { File(directory, it.fileName) }
