package com.example.fitlog.data.settings

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Состояние секундомера, переживающее выгрузку процесса приложения.
 * Хранятся оба времени старта: elapsedRealtime для обычного перезапуска
 * процесса и currentTimeMillis как запасной вариант после перезагрузки.
 */
@Serializable
data class StoredStopwatch(
    val dayEpochDay: Long,
    val exerciseId: Long,
    val startedAtElapsedMillis: Long? = null,
    val startedAtWallMillis: Long? = null,
    val accumulatedMillis: Long = 0L,
    val creditedMillis: Long = 0L
)

/** Сохранение активных секундомеров в SharedPreferences. */
class StopwatchStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<StoredStopwatch> =
        decodeStopwatches(prefs.getString(KEY_STOPWATCHES, null))

    fun save(stopwatches: List<StoredStopwatch>) {
        if (stopwatches.isEmpty()) {
            prefs.edit().remove(KEY_STOPWATCHES).apply()
        } else {
            prefs.edit().putString(KEY_STOPWATCHES, encodeStopwatches(stopwatches)).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "fitlog_stopwatch"
        private const val KEY_STOPWATCHES = "active_stopwatches"
    }
}

private val stopwatchJson = Json { ignoreUnknownKeys = true }
private val stopwatchListSerializer = ListSerializer(StoredStopwatch.serializer())

internal fun encodeStopwatches(stopwatches: List<StoredStopwatch>): String =
    stopwatchJson.encodeToString(stopwatchListSerializer, stopwatches)

internal fun decodeStopwatches(raw: String?): List<StoredStopwatch> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { stopwatchJson.decodeFromString(stopwatchListSerializer, raw) }
        .getOrDefault(emptyList())
        .filter { it.accumulatedMillis >= 0L && it.creditedMillis >= 0L }
}
