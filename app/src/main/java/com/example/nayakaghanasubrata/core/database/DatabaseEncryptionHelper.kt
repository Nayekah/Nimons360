package com.example.nayakaghanasubrata.core.database

import android.content.Context
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import androidx.sqlite.db.SupportSQLiteOpenHelper
import net.sqlcipher.database.SupportFactory
import java.security.SecureRandom

object DatabaseEncryptionHelper {
    private const val TAG = "DbEncryptionHelper"
    private const val PREFS_NAME = "db_encryption_prefs"
    private const val DB_PASSPHRASE_KEY = "db_passphrase_hex"
    private const val PASSPHRASE_LENGTH = 32

    fun getSupportFactory(context: Context): SupportFactory {
        val passphrase = getOrCreatePassphrase(context.applicationContext)
        val passphraseBytes = passphrase.toByteArray(Charsets.UTF_8)
        return SupportFactory(passphraseBytes)
    }

    private fun getOrCreatePassphrase(context: Context): String {
        val prefs = createEncryptedPrefs(context)
        val existing = prefs.getString(DB_PASSPHRASE_KEY, null)
        if (existing != null) return existing

        val bytes = ByteArray(PASSPHRASE_LENGTH)
        SecureRandom().nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }

        prefs.edit().putString(DB_PASSPHRASE_KEY, hex).apply()
        return hex
    }

    private fun createEncryptedPrefs(context: Context): android.content.SharedPreferences {
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        return runCatching {
            EncryptedSharedPreferences.create(
                PREFS_NAME,
                masterKeyAlias,
                context,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrElse { error ->
            Log.w(TAG, "Encrypted DB prefs unavailable, clearing and retrying", error)
            context.deleteSharedPreferences(PREFS_NAME)
            EncryptedSharedPreferences.create(
                PREFS_NAME,
                masterKeyAlias,
                context,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }
    }
}
