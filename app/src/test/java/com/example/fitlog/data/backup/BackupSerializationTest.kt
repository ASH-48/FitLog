package com.example.fitlog.data.backup

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupSerializationTest {

    @Test
    fun `backup file survives json round trip`() {
        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
        val backup = BackupFile(
            createdAt = "2026-12-22T10:00:00Z",
            scheduleMode = "WEEKLY",
            exercises = listOf(
                BackupExercise(
                    id = 1,
                    name = "Бег",
                    sortOrder = 2,
                    unit = "KILOMETERS",
                    isArchived = true
                )
            ),
            aliases = listOf(BackupAlias("бег", 1)),
            days = listOf(BackupDay(20_000, "заметка", "CLOSED", true, false)),
            entries = listOf(
                BackupEntry(5, 20_000, 1, "2.5 бег", 25, 50, listOf(5), null, false)
            ),
            planRules = listOf(BackupPlanRule("WEEKLY", 1, 1, 30)),
            planWeekDays = listOf(BackupPlanWeekDay(1, true))
        )

        val encoded = json.encodeToString(BackupFile.serializer(), backup)
        val decoded = json.decodeFromString(BackupFile.serializer(), encoded)

        assertEquals(backup, decoded)
    }
}
