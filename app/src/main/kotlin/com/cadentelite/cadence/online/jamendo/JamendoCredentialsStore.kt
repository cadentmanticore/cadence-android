// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/jamendo/JamendoCredentialsStore.kt
// PURPOSE: Stores the user-supplied Jamendo client_id encrypted with Android Keystore AES-GCM.

package com.cadentelite.cadence.online.jamendo

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class JamendoCredentialsStore(
    context: Context
) {
    private val preferences = context.applicationContext
        .getSharedPreferences(
            PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )

    @Synchronized
    fun save(apiKey: String) {
        val normalizedKey = apiKey.trim()

        require(normalizedKey.isNotEmpty()) {
            "Jamendo client_id cannot be empty."
        }

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            getOrCreateKey()
        )

        val ciphertext = cipher.doFinal(
            normalizedKey.toByteArray(Charsets.UTF_8)
        )

        val saved = preferences.edit()
            .putString(
                KEY_IV,
                Base64.encodeToString(
                    cipher.iv,
                    Base64.NO_WRAP
                )
            )
            .putString(
                KEY_CIPHERTEXT,
                Base64.encodeToString(
                    ciphertext,
                    Base64.NO_WRAP
                )
            )
            .commit()

        check(saved) {
            "Unable to save encrypted Jamendo credentials."
        }
    }

    @Synchronized
    fun get(): String? {
        val encodedIv = preferences.getString(KEY_IV, null)
            ?: return null

        val encodedCiphertext =
            preferences.getString(KEY_CIPHERTEXT, null)
                ?: return null

        val iv = Base64.decode(
            encodedIv,
            Base64.NO_WRAP
        )

        val ciphertext = Base64.decode(
            encodedCiphertext,
            Base64.NO_WRAP
        )

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        )

        return cipher.doFinal(ciphertext)
            .toString(Charsets.UTF_8)
            .takeIf(String::isNotBlank)
    }

    @Synchronized
    fun isConfigured(): Boolean =
        get() != null

    @Synchronized
    fun clear() {
        val cleared = preferences.edit()
            .remove(KEY_IV)
            .remove(KEY_CIPHERTEXT)
            .commit()

        check(cleared) {
            "Unable to clear Jamendo credentials."
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE)
            .apply {
                load(null)
            }

        val existingKey = keyStore.getKey(
            KEY_ALIAS,
            null
        ) as? SecretKey

        if (existingKey != null) {
            return existingKey
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEY_STORE
        )

        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(
                    KeyProperties.ENCRYPTION_PADDING_NONE
                )
                .setRandomizedEncryptionRequired(true)
                .build()
        )

        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME =
            "jamendo_secure_credentials"

        const val KEY_IV = "credentials_iv"
        const val KEY_CIPHERTEXT = "credentials_ciphertext"

        const val KEY_ALIAS =
            "com.cadentelite.cadence.jamendo.apikey"

        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
