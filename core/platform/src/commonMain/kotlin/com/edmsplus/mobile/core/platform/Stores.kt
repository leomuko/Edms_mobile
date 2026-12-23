package com.edmsplus.mobile.core.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Small unencrypted persistent store for preferences (theme, view choices, lock switch).
 * Values are strings; use the typed extensions below. Never put secrets here, use [SecureStore].
 */
interface KeyValueStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
    /** Emits the current value, then every change. */
    fun observe(key: String): Flow<String?>
}

fun KeyValueStore.getBoolean(key: String, default: Boolean = false): Boolean = get(key)?.toBooleanStrictOrNull() ?: default
fun KeyValueStore.putBoolean(key: String, value: Boolean) = put(key, value.toString())
fun KeyValueStore.observeBoolean(key: String, default: Boolean = false): Flow<Boolean> =
    observe(key).map { it?.toBooleanStrictOrNull() ?: default }.distinctUntilChanged()

fun KeyValueStore.getInt(key: String, default: Int = 0): Int = get(key)?.toIntOrNull() ?: default
fun KeyValueStore.putInt(key: String, value: Int) = put(key, value.toString())

fun KeyValueStore.getLong(key: String, default: Long = 0L): Long = get(key)?.toLongOrNull() ?: default
fun KeyValueStore.putLong(key: String, value: Long) = put(key, value.toString())

/** Enum stored by name; unknown or missing values fall back to [default]. */
inline fun <reified E : Enum<E>> KeyValueStore.getEnum(key: String, default: E): E =
    get(key)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

inline fun <reified E : Enum<E>> KeyValueStore.observeEnum(key: String, default: E): Flow<E> =
    observe(key).map { raw -> raw?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default }.distinctUntilChanged()

fun <E : Enum<E>> KeyValueStore.putEnum(key: String, value: E) = put(key, value.name)

/** Adds change notification on top of a raw synchronous backend (SharedPreferences, NSUserDefaults, a map). */
abstract class ObservableKeyValueStore : KeyValueStore {
    private val changes = MutableSharedFlow<String>(extraBufferCapacity = 64)

    protected abstract fun readRaw(key: String): String?
    protected abstract fun writeRaw(key: String, value: String)
    protected abstract fun removeRaw(key: String)

    final override fun get(key: String): String? = readRaw(key)

    final override fun put(key: String, value: String) {
        writeRaw(key, value)
        changes.tryEmit(key)
    }

    final override fun remove(key: String) {
        removeRaw(key)
        changes.tryEmit(key)
    }

    final override fun observe(key: String): Flow<String?> =
        changes.filter { it == key }.onStart { emit(key) }.map { readRaw(key) }.distinctUntilChanged()
}

/** In-memory store for tests and previews. */
class InMemoryKeyValueStore : ObservableKeyValueStore() {
    private val values = mutableMapOf<String, String>()
    override fun readRaw(key: String) = values[key]
    override fun writeRaw(key: String, value: String) { values[key] = value }
    override fun removeRaw(key: String) { values.remove(key) }
}

enum class SecureWrite { Saved, Failed }

/**
 * Values encrypted with a key that never leaves the Android Keystore (iOS: Keychain).
 * Use for tokens, the saved signature, TOTP secret, backup codes.
 */
interface SecureStore {
    /** Null when missing or when the value can no longer be decrypted (key invalidated); an unreadable entry is removed. */
    fun get(key: String): String?
    fun put(key: String, value: String): SecureWrite
    fun remove(key: String)
    /** Removes every entry, e.g. on sign-out. */
    fun clear()
}

/** In-memory secure store for tests and previews (not secure). */
class InMemorySecureStore : SecureStore {
    private val values = mutableMapOf<String, String>()
    override fun get(key: String) = values[key]
    override fun put(key: String, value: String): SecureWrite { values[key] = value; return SecureWrite.Saved }
    override fun remove(key: String) { values.remove(key) }
    override fun clear() = values.clear()
}
