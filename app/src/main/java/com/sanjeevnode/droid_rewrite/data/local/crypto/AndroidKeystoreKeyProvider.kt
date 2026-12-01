package com.sanjeevnode.droid_rewrite.data.local.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * A non-exportable AES-256 key in the Android Keystore, created on first use.
 *
 * The key is GCM-only, requires randomized encryption and is not bound to user authentication, so the
 * app can read its data without a lock-screen prompt. On API 28+ it is created in StrongBox when the
 * device has one; otherwise in the regular (TEE-backed) Keystore.
 *
 * A new key is created only when the Keystore reports that it has none for the alias (a fresh install, or a
 * key lost in a device restore); data written with a lost key then fails to decrypt and each store resets to
 * its defaults. Any other failure to read the key is thrown and the key is kept: Android reports every
 * Keystore error but "not found" (a busy or failing Keystore service included) as [UnrecoverableKeyException],
 * so treating that as a lost key would destroy the user's data over a passing failure.
 */
class AndroidKeystoreKeyProvider(private val alias: String = DEFAULT_ALIAS) : SecretKeyProvider {

    @Volatile
    private var cached: SecretKey? = null

    /**
     * Creation is serialized process-wide, not per instance: generating a key for an alias that already has
     * one replaces it, so two instances racing on first use would leave data sealed with a discarded key.
     */
    override fun key(): SecretKey = cached ?: synchronized(CREATION_LOCK) {
        cached ?: loadOrCreate().also { cached = it }
    }

    /**
     * Deletes the key from the Keystore, so the next [key] creates a new one. Everything sealed with the old key can
     * never be read again: this is only for "Reset app data". Throws when the Keystore cannot delete it.
     */
    fun delete() {
        synchronized(CREATION_LOCK) {
            cached = null
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            deleteEntry(delete = { keyStore.deleteEntry(alias) }, contains = { keyStore.containsAlias(alias) })
        }
    }

    private fun loadOrCreate(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return loadOrCreate(load = { keyStore.getKey(alias, null) }, create = ::create)
    }

    private fun create(): SecretKey = createPreferringStrongBox(alias, Build.VERSION.SDK_INT, ::generate)

    private fun generate(spec: KeyGenParameterSpec): SecretKey =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(spec)
            generateKey()
        }

    companion object {
        const val DEFAULT_ALIAS = "rewrite_data_key_v1"
        const val KEY_SIZE_BITS = 256
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private val CREATION_LOCK = Any()

        /**
         * The key [load] returns, or a new one from [create] when [load] returns null (the Keystore's "key not
         * found"). A failure of [load] propagates unchanged, so nothing is deleted or replaced because of it; the
         * next [key] call tries again.
         */
        internal fun loadOrCreate(load: () -> Key?, create: () -> SecretKey): SecretKey {
            val existing = load() ?: return create()
            return existing as? SecretKey ?: throw UnrecoverableKeyException("The data key is not a secret key")
        }

        /**
         * Runs [delete]. Some Keystore versions fail to delete an alias that does not exist, so a failure only counts
         * when the alias is still there afterwards ([contains]).
         */
        internal fun deleteEntry(delete: () -> Unit, contains: () -> Boolean) {
            try {
                delete()
            } catch (failure: KeyStoreException) {
                if (contains()) throw failure
            }
        }

        /**
         * Generates the key in StrongBox on API 28+ ([sdkInt]) and falls back to the regular Keystore when
         * StrongBox is missing or rejects the spec. A failure of the regular Keystore is not caught.
         */
        internal fun createPreferringStrongBox(
            alias: String,
            sdkInt: Int,
            generate: (KeyGenParameterSpec) -> SecretKey,
        ): SecretKey {
            if (sdkInt >= Build.VERSION_CODES.P) {
                try {
                    return generate(keySpec(alias, strongBox = true))
                } catch (_: ProviderException) {
                    // StrongBoxUnavailableException is a ProviderException: fall back to the regular Keystore.
                } catch (_: GeneralSecurityException) {
                    // Some devices reject the StrongBox spec at init time: fall back as well.
                }
            }
            return generate(keySpec(alias, strongBox = false))
        }

        /** The key's parameters. [strongBox] must only be true on API 28+. */
        internal fun keySpec(alias: String, strongBox: Boolean): KeyGenParameterSpec {
            val builder = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setKeySize(KEY_SIZE_BITS)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
            if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setIsStrongBoxBacked(true)
            }
            return builder.build()
        }
    }
}
