package com.example.fitlog.ui.common

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Запись текста в выбранный через SAF документ. */
suspend fun Context.writeTextToUri(uri: Uri, text: String): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                writer.write(text)
            } ?: error("Не удалось открыть файл для записи")
        }.isSuccess
    }

/** Чтение текста из выбранного через SAF документа. */
suspend fun Context.readTextFromUri(uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
    }
