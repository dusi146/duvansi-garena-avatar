package io.github.yakayna.garenaavatar

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SavedAccount(
    val username: String,
    val password: String,
    val lastUsedMs: Long,
)

/**
 * Local-only encrypted store backed by Android Keystore (AES-256-GCM).
 *
 * Credentials never leave the device and `allowBackup=false` prevents cloud
 * backup extraction. Also persists the user's Light/Dark theme selection.
 */
class SecureAccountStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadDarkMode(systemIsDark: Boolean): Boolean {
        return when (prefs.getString(KEY_THEME, null)) {
            THEME_LIGHT -> false
            THEME_DARK -> true
            else -> systemIsDark
        }
    }

    fun saveDarkMode(isDark: Boolean) {
        prefs.edit()
            .putString(KEY_THEME, if (isDark) THEME_DARK else THEME_LIGHT)
            .apply()
    }

    fun loadAccounts(): List<SavedAccount> {
        val raw = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        return runCatching {
            val plaintext = decrypt(raw) ?: return emptyList()
            val array = JSONArray(plaintext)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val user = obj.optString("u", "")
                    val pass = obj.optString("p", "")
                    val ts = obj.optLong("t", 0L)
                    if (user.isNotBlank() && pass.isNotEmpty()) {
                        add(SavedAccount(username = user, password = pass, lastUsedMs = ts))
                    }
                }
            }.sortedByDescending { it.lastUsedMs }
        }.getOrElse {
            // If keystore key was invalidated or data corrupted, reset cleanly.
            prefs.edit().remove(KEY_ACCOUNTS).apply()
            emptyList()
        }
    }

    fun saveAccount(username: String, password: String): List<SavedAccount> {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) return loadAccounts()
        val updated = buildList {
            add(SavedAccount(cleanUser, password, System.currentTimeMillis()))
            loadAccounts()
                .filterNot { it.username.equals(cleanUser, ignoreCase = true) }
                .forEach { add(it) }
        }.take(MAX_SAVED_ACCOUNTS)
        persist(updated)
        return updated
    }

    fun removeAccount(username: String): List<SavedAccount> {
        val updated = loadAccounts()
            .filterNot { it.username.equals(username, ignoreCase = true) }
        persist(updated)
        return updated
    }

    private fun persist(accounts: List<SavedAccount>) {
        if (accounts.isEmpty()) {
            prefs.edit().remove(KEY_ACCOUNTS).apply()
            return
        }
        val array = JSONArray()
        for (item in accounts) {
            array.put(
                JSONObject()
                    .put("u", item.username)
                    .put("p", item.password)
                    .put("t", item.lastUsedMs),
            )
        }
        runCatching {
            val encoded = encrypt(array.toString())
            prefs.edit().putString(KEY_ACCOUNTS, encoded).apply()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(1 + iv.size + ciphertext.size)
        payload[0] = iv.size.toByte()
        System.arraycopy(iv, 0, payload, 1, iv.size)
        System.arraycopy(ciphertext, 0, payload, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        val payload = Base64.decode(encoded, Base64.NO_WRAP)
        if (payload.size < 14) return null
        val ivLength = payload[0].toInt() and 0xFF
        if (ivLength !in 12..16 || payload.size <= 1 + ivLength) return null
        val iv = payload.copyOfRange(1, 1 + ivLength)
        val ciphertext = payload.copyOfRange(1 + ivLength, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(ciphertext)
        return String(plainBytes, Charsets.UTF_8)
    }

    private companion object {
        const val PREFS_NAME = "duvansi_local_prefs"
        const val KEY_THEME = "theme_mode"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"
        const val KEY_ACCOUNTS = "saved_accounts_enc"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "duvansi_saved_accounts_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val MAX_SAVED_ACCOUNTS = 8
    }
}
