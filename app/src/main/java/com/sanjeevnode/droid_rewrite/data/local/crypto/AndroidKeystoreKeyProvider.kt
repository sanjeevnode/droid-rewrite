package com.sanjeevnode.droid_rewrite.data.local.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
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
 * If the key is lost (for example after a device restore), a new key is created; data written with the
 * old key then fails to decrypt and each store resets to its defaults.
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

    private fun loadOrCreate(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = try {
            keyStore.getKey(alias, null) as? SecretKey
        } catch (_: UnrecoverableKeyException) {
            keyStore.deleteEntry(alias)
            null
        }
        return existing ?: create()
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
