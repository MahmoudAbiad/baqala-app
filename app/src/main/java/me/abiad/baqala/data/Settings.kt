package me.abiad.baqala.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** إعدادات التطبيق في DataStore: PIN الإدارة، الجلسة، وآخر مزامنة. */
class Settings(private val context: Context) {
    private object Keys {
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_ENCRYPTED = stringPreferencesKey("pin_encrypted")
        val ADMIN_SESSION = booleanPreferencesKey("admin_session")
        val SEEDED = booleanPreferencesKey("seeded")
        val LAST_SYNC = longPreferencesKey("last_sync")
        val SEED_IMAGE_VERSION = intPreferencesKey("seed_image_version")
    }

    val pinHash: Flow<String?> = context.dataStore.data.map { it[Keys.PIN_HASH] }
    val adminSession: Flow<Boolean> = context.dataStore.data.map { it[Keys.ADMIN_SESSION] ?: false }
    val seeded: Flow<Boolean> = context.dataStore.data.map { it[Keys.SEEDED] ?: false }
    val lastSync: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_SYNC] ?: 0L }

    suspend fun pinSaltAndHash(): Pair<String, String>? {
        val prefs = context.dataStore.data.first()
        val salt = prefs[Keys.PIN_SALT] ?: return null
        val hash = prefs[Keys.PIN_HASH] ?: return null
        return salt to hash
    }

    suspend fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = PinHasher.hash(pin, salt)
            PinVault.encrypt(pin)?.let { prefs[Keys.PIN_ENCRYPTED] = it }
            prefs[Keys.ADMIN_SESSION] = true
        }
    }

    /** الـ PIN الأصلي للمزامنة، مفكوكاً من تشفير Keystore. */
    suspend fun storedPin(): String? =
        context.dataStore.data.first()[Keys.PIN_ENCRYPTED]?.let { PinVault.decrypt(it) }

    suspend fun setAdminSession(open: Boolean) {
        context.dataStore.edit { it[Keys.ADMIN_SESSION] = open }
    }

    suspend fun setSeeded() {
        context.dataStore.edit { it[Keys.SEEDED] = true }
    }

    suspend fun seedImageVersion(): Int =
        context.dataStore.data.first()[Keys.SEED_IMAGE_VERSION] ?: 0

    suspend fun setSeedImageVersion(version: Int) {
        context.dataStore.edit { it[Keys.SEED_IMAGE_VERSION] = version }
    }

    suspend fun setLastSync(at: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC] = at }
    }
}
