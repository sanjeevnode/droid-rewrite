package com.sanjeevnode.droid_rewrite.data.local.crypto

import javax.crypto.SecretKey

/**
 * Supplies the key [AesGcmCipher] encrypts with. Production uses [AndroidKeystoreKeyProvider];
 * JVM tests pass a software key.
 */
fun interface SecretKeyProvider {
    /** Returns the key, creating it on first use if needed. May block (Keystore access is a binder call). */
    fun key(): SecretKey
}
