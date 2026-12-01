package com.falcon.notch.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

private val Context.pocketDataStore: DataStore<Preferences> by preferencesDataStore(name = "falcon_notch_pocket")

@Immutable
data class PocketItem(
    val id: Long,
    val text: String,
    val isNote: Boolean,
    val timestamp: Long
)

class PocketRepository(private val context: Context) {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutationMutex = Mutex()
    private val itemsKey = stringPreferencesKey("pocket_items_json")
    private val lastAutoClipboardKey = stringPreferencesKey("last_auto_clipboard_text")
    private val deletedTextsKey = stringSetPreferencesKey("deleted_clipboard_texts")
    private val lastGeneratedId = AtomicLong(0L)
    private val optimisticVersion = AtomicLong(0L)

    private val _itemsFlow = MutableStateFlow<List<PocketItem>>(emptyList())
    val itemsFlow: StateFlow<List<PocketItem>> = _itemsFlow.asStateFlow()

    init {
        repoScope.launch {
            context.pocketDataStore.data
                .catch { exception ->
                    if (exception is IOException) emit(emptyPreferences()) else throw exception
                }
                .map { prefs -> parseItems(prefs[itemsKey] ?: "[]") }
                .collectLatest { parsed ->
                    mutationMutex.withLock {
                        _itemsFlow.value = parsed
                    }
                }
        }
    }

    /**
     * Auto-captures system clipboard ONLY when its text is genuinely NEW since the last capture or delete.
     * Deleting a clipboard item or clearing Pocket will NEVER let the same clipboard text resurrect!
     */
    suspend fun addClipboardIfNew(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        withContext(NonCancellable) {
            mutationMutex.withLock {
                var result: List<PocketItem>? = null
                context.pocketDataStore.edit { prefs ->
                    val deletedSet = prefs[deletedTextsKey].orEmpty()
                    if (shouldSkipAutoClipboard(cleaned, prefs[lastAutoClipboardKey], deletedSet)) return@edit
                    prefs[lastAutoClipboardKey] = cleaned
                    result = insertItemLocked(prefs, cleaned, isNote = false)
                }
                result?.let { _itemsFlow.value = it }
            }
        }
    }

    suspend fun markClipboardSeen(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        withContext(NonCancellable) {
            context.pocketDataStore.edit { prefs ->
                prefs[lastAutoClipboardKey] = cleaned
            }
        }
    }

    suspend fun addItem(text: String, isNote: Boolean) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        withContext(NonCancellable) {
            mutationMutex.withLock {
                var result: List<PocketItem>? = null
                context.pocketDataStore.edit { prefs ->
                    if (!isNote) {
                        prefs[lastAutoClipboardKey] = cleaned
                    }
                    val currentDeleted = prefs[deletedTextsKey].orEmpty()
                    if (cleaned in currentDeleted) {
                        prefs[deletedTextsKey] = currentDeleted - cleaned
                    }
                    result = insertItemLocked(prefs, cleaned, isNote)
                }
                result?.let { _itemsFlow.value = it }
            }
        }
    }

    fun launchDeleteItem(id: Long) {
        optimisticVersion.incrementAndGet()
        val (_, optimisticRemaining) = filterOutDeletedItem(_itemsFlow.value, id)
        _itemsFlow.value = optimisticRemaining
        repoScope.launch { deleteItem(id) }
    }

    fun launchAddItem(text: String, isNote: Boolean) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        optimisticVersion.incrementAndGet()
        val now = System.currentTimeMillis()
        val maxExisting = _itemsFlow.value.maxOfOrNull { it.id } ?: 0L
        val nextId = lastGeneratedId.updateAndGet { prev -> maxOf(now, maxOf(prev, maxExisting) + 1L) }
        val filtered = _itemsFlow.value.filterNot { it.text.trim() == cleaned }
        _itemsFlow.value = (listOf(PocketItem(nextId, cleaned, isNote, now)) + filtered).take(20)
        repoScope.launch { addItem(text, isNote) }
    }

    suspend fun deleteItem(id: Long) {
        withContext(NonCancellable) {
            mutationMutex.withLock {
                var updatedList: List<PocketItem> = emptyList()
                context.pocketDataStore.edit { prefs ->
                    val current = parseItems(prefs[itemsKey] ?: "[]")
                    val (deletedClean, remaining) = filterOutDeletedItem(current, id)
                    if (deletedClean.isNotEmpty()) {
                        // Remember deleted text permanently so auto-capture NEVER resurrects it from Android's clipboard
                        prefs[lastAutoClipboardKey] = deletedClean
                        val updatedDeleted = (prefs[deletedTextsKey].orEmpty().toList() + deletedClean)
                            .distinct()
                            .takeLast(50)
                            .toSet()
                        prefs[deletedTextsKey] = updatedDeleted
                    }
                    prefs[itemsKey] = serializeItems(remaining)
                    updatedList = remaining
                }
                _itemsFlow.value = updatedList
            }
        }
    }

    suspend fun clearAll() {
        withContext(NonCancellable) {
            mutationMutex.withLock {
                _itemsFlow.value = emptyList()
                context.pocketDataStore.edit { prefs ->
                    val current = parseItems(prefs[itemsKey] ?: "[]")
                    val removedTexts = current.map { it.text.trim() }.filter { it.isNotEmpty() }
                    if (removedTexts.isNotEmpty()) {
                        val updatedDeleted = (prefs[deletedTextsKey].orEmpty().toList() + removedTexts)
                            .distinct()
                            .takeLast(50)
                            .toSet()
                        prefs[deletedTextsKey] = updatedDeleted
                    }
                    if (prefs[lastAutoClipboardKey].isNullOrBlank()) {
                        current.firstOrNull()?.let { prefs[lastAutoClipboardKey] = it.text.trim() }
                    }
                    prefs[itemsKey] = "[]"
                }
            }
        }
    }

    private fun insertItemLocked(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        cleaned: String,
        isNote: Boolean
    ): List<PocketItem> {
        val list = parseItems(prefs[itemsKey] ?: "[]").toMutableList()
        list.removeAll { it.text.trim() == cleaned }
        val now = System.currentTimeMillis()
        val maxExisting = list.maxOfOrNull { it.id } ?: 0L
        val nextId = lastGeneratedId.updateAndGet { prev ->
            maxOf(now, maxOf(prev, maxExisting) + 1L)
        }
        val newItem = PocketItem(
            id = nextId,
            text = cleaned,
            isNote = isNote,
            timestamp = now
        )
        list.add(0, newItem)
        val trimmed = list.take(20)
        prefs[itemsKey] = serializeItems(trimmed)
        return trimmed
    }

    private fun parseItems(json: String): List<PocketItem> {
        return runCatching {
            val arr = JSONArray(json)
            val seenIds = hashSetOf<Long>()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    var id = obj.optLong("id")
                    while (id <= 0L || !seenIds.add(id)) {
                        id = (id.coerceAtLeast(1L)) + 1L
                    }
                    add(
                        PocketItem(
                            id = id,
                            text = obj.optString("text"),
                            isNote = obj.optBoolean("isNote"),
                            timestamp = obj.optLong("timestamp")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeItems(items: List<PocketItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("isNote", item.isNote)
                    put("timestamp", item.timestamp)
                }
            )
        }
        return arr.toString()
    }

    companion object {
        internal fun shouldSkipAutoClipboard(
            cleanedText: String,
            lastAutoText: String?,
            deletedTexts: Set<String>
        ): Boolean = cleanedText.isEmpty() || cleanedText == lastAutoText || cleanedText in deletedTexts

        internal fun filterOutDeletedItem(
            current: List<PocketItem>,
            targetId: Long
        ): Pair<String, List<PocketItem>> {
            val deletedClean = current.firstOrNull { it.id == targetId }?.text?.trim().orEmpty()
            val remaining = current.filterNot {
                it.id == targetId || (deletedClean.isNotEmpty() && it.text.trim() == deletedClean)
            }
            return deletedClean to remaining
        }
    }
}
