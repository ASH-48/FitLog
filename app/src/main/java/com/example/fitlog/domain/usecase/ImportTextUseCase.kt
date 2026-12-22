package com.example.fitlog.domain.usecase

import com.example.fitlog.domain.model.ExerciseCatalog
import com.example.fitlog.domain.parser.NoteParser
import com.example.fitlog.domain.parser.ParseResult

/**
 * Разбор текста заметок с актуальным справочником алиасов из БД.
 * Справочник запрашивается при каждом вызове, поэтому новые алиасы
 * подхватываются без перезапуска приложения.
 */
class ImportTextUseCase(
    private val catalogProvider: suspend () -> ExerciseCatalog,
    private val startYear: Int = NoteParser.DEFAULT_START_YEAR
) {
    suspend operator fun invoke(text: String): ParseResult =
        NoteParser(catalogProvider(), startYear).parse(text)
}
