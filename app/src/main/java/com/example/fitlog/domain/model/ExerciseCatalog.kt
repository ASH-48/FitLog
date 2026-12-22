package com.example.fitlog.domain.model

import java.time.LocalDate

/**
 * Справочник упражнений и алиасов в виде, пригодном для парсера.
 */
data class ExerciseCatalog(
    val exercises: List<Exercise> = emptyList(),
    val aliases: Map<String, Long> = emptyMap()
) {
    val exercisesById: Map<Long, Exercise> = exercises.associateBy { it.id }

    private val defaultResolver = DefaultExerciseResolver(exercises)
    private val names: Map<String, Long> =
        exercises.associate { it.name.normalizeAlias() to it.id }

    /** Алиас из строки заметки ("биц", "гт", "10т" -> "т") или null. */
    fun resolveAlias(token: String): Long? {
        val normalized = token.normalizeAlias()
        return aliases[normalized] ?: names[normalized]
    }

    /**
     * Упражнение по умолчанию для даты, если алиас не указан.
     * Правило хранится в БД ([Exercise.defaultFromEpochDay], [Exercise.defaultBefore]).
     */
    fun defaultExerciseFor(date: LocalDate): Long? = defaultResolver.resolve(date)?.id

    companion object {
        fun from(exercises: List<Exercise>, aliases: List<Pair<String, Long>>): ExerciseCatalog =
            ExerciseCatalog(
                exercises = exercises,
                aliases = aliases.associate { (alias, exerciseId) -> alias.normalizeAlias() to exerciseId }
            )
    }
}

/** "Биц," -> "биц"; пробелы, цифры и пунктуация отбрасываются. */
fun String.normalizeAlias(): String =
    lowercase().filter { it.isLetter() }
