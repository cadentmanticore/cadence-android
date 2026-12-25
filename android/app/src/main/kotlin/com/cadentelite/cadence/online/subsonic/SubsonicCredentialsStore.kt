// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/subsonic/SubsonicCredentialsStore.kt
// PURPOSE: Stores Subsonic server credentials encrypted with an Android Keystore AES-GCM key.

package com.cadentelite.cadence.online.subsonic

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class SubsonicCredentials(
    val serverUrl: String,
    val username: String = "",
    val password: String? = null,
    val apiKey: String? = null
)

class SubsonicCredentialsStore(
    context: Context
) {
    private val preferences = context.applicationContext
        .getSharedPreferences(
            PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )

    private val json = Json {
        ignoreUnknownKeys = true
    }

    @Synchronized
    fun save(
        serverUrl: String,
        username: String = "",
        password: String? = null,
        apiKey: String? = null
    ) {
        val normalizedUrl = normalizeServerUrl(serverUrl)
        val normalizedApiKey = apiKey
            ?.trim()
            ?.takeIf(String::isNotEmpty)

        val normalizedUsername = username.trim()
        val normalizedPassword = password
            ?.takeIf(String::isNotEmpty)

        require(
            normalizedApiKey != null ||
                (
                    normalizedUsername.isNotEmpty() &&
                        normalizedPassword != null
                    )
        ) {
            "Provide an OpenSubsonic API key or a username and password."
        }

        val credentials = SubsonicCredentials(
            serverUrl = normalizedUrl,
            username = normalizedUsername,
            password = normalizedPassword,
            apiKey = normalizedApiKey
        )

        val plaintext = json.encodeToString(credentials)
            .toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            getOrCreateKey()
        )

        val ciphertext = cipher.doFinal(plaintext)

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
            "Unable to save encrypted Subsonic credentials."
        }
    }

    @Synchronized
    fun get(): SubsonicCredentials? {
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

        val plaintext = cipher.doFinal(ciphertext)

        return json.decodeFromString(
            plaintext.toString(Charsets.UTF_8)
        )
    }

    @Synchronized
    fun clear() {
        val cleared = preferences.edit()
            .remove(KEY_IV)
            .remove(KEY_CIPHERTEXT)
            .commit()

        check(cleared) {
            "Unable to clear Subsonic credentials."
        }
    }

    private fun normalizeServerUrl(value: String): String {
        val trimmed = value.trim()

        val parsed = trimmed.toHttpUrlOrNull()
            ?: throw IllegalArgumentException(
                "Enter a valid Subsonic server URL."
            )

        require(
            parsed.scheme == "https" ||
                parsed.scheme == "http"
        ) {
            "Subsonic server URL must use HTTP or HTTPS."
        }

        require(
            parsed.username.isEmpty() &&
                parsed.password.isEmpty() &&
                parsed.query == null &&
                parsed.fragment == null
        ) {
            "Enter the server base URL without embedded credentials, query, or fragment."
        }

        return parsed.toString().trimEnd('/')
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
            "subsonic_secure_credentials"

        const val KEY_IV = "credentials_iv"
        const val KEY_CIPHERTEXT = "credentials_ciphertext"

        const val KEY_ALIAS =
            "com.cadentelite.cadence.subsonic.credentials"

        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
