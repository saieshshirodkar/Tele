package com.saiesh.tele.data.store

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

private const val PREFIX = "v1:"
private const val TAG = "ApiCredentialsStore"

class ApiCredentialsStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getApiId(): String? = decodeValue(prefs.getString(KEY_API_ID, null)) { decrypt(it) }

    fun getApiHash(): String? = decodeValue(prefs.getString(KEY_API_HASH, null)) { decrypt(it) }

    fun save(
        apiId: String,
        apiHash: String,
    ) {
        val encodedId = runCatching { encodeValue(apiId.trim()) { encrypt(it) } }.getOrNull()
        val encodedHash = runCatching { encodeValue(apiHash.trim()) { encrypt(it) } }.getOrNull()
        if (encodedId == null || encodedHash == null) {
            Log.e(TAG, "credential encryption unavailable; not storing")
            return
        }
        prefs.edit {
            putString(KEY_API_ID, encodedId)
            putString(KEY_API_HASH, encodedHash)
        }
    }

    private fun encrypt(plain: String): String {
        val useGcm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        val cipher =
            Cipher.getInstance(if (useGcm) "AES/GCM/NoPadding" else "AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey(useGcm))
        val modeTag = if (useGcm) "g" else "c"
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$modeTag:$iv:$ct"
    }

    private fun decrypt(payload: String): String? =
        try {
            val parts = payload.split(":", limit = 3)
            if (parts.size != 3) return null
            val useGcm = parts[0] == "g"
            val cipher =
                Cipher.getInstance(if (useGcm) "AES/GCM/NoPadding" else "AES/CBC/PKCS5Padding")
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(useGcm), javax.crypto.spec.IvParameterSpec(iv))
            String(cipher.doFinal(Base64.decode(parts[2], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "credential decryption failed", e)
            null
        }

    private fun secretKey(useGcm: Boolean): SecretKey {
        val alias = if (useGcm) "tele_api_credentials_gcm" else "tele_api_credentials_cbc"
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)
        (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec =
            KeyGenParameterSpec
                .Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(
                    if (useGcm) KeyProperties.BLOCK_MODE_GCM else KeyProperties.BLOCK_MODE_CBC,
                ).setEncryptionPaddings(
                    if (useGcm) {
                        KeyProperties.ENCRYPTION_PADDING_NONE
                    } else {
                        KeyProperties.ENCRYPTION_PADDING_PKCS7
                    },
                ).build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "telegram_api_credentials"
        private const val KEY_API_ID = "api_id"
        private const val KEY_API_HASH = "api_hash"
    }
}

internal fun encodeValue(
    plain: String,
    encrypt: (String) -> String,
): String = PREFIX + encrypt(plain)

internal fun decodeValue(
    stored: String?,
    decrypt: (String) -> String?,
): String? {
    if (stored == null) return null
    if (!stored.startsWith(PREFIX)) return stored
    return decrypt(stored.removePrefix(PREFIX))
}
