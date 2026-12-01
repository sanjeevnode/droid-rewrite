package com.sanjeevnode.droid_rewrite.data.local

import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import com.sanjeevnode.droid_rewrite.data.local.datastore.EncryptedDataStores
import com.sanjeevnode.droid_rewrite.data.local.datastore.LocalStore
import kotlinx.coroutines.test.TestScope
import java.io.File

/** The production stores, in [directory] and on the test's background scope (cancelled when the test ends). */
internal fun TestScope.testStores(
    directory: File,
    cipher: AeadCipher = softwareCipher(),
    onReset: (LocalStore) -> Unit = {},
): EncryptedDataStores = EncryptedDataStores.create(cipher, backgroundScope, onReset) { File(directory, it.fileName) }
