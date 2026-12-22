package com.example.fitlog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.fitlog.data.local.dao.DayDao
import com.example.fitlog.data.local.dao.EntryDao
import com.example.fitlog.data.local.dao.ExerciseDao
import com.example.fitlog.data.local.dao.NotificationPhraseDao
import com.example.fitlog.data.local.dao.PlanDao
import com.example.fitlog.data.local.entity.AliasEntity
import com.example.fitlog.data.local.entity.DayEntity
import com.example.fitlog.data.local.entity.EntryEntity
import com.example.fitlog.data.local.entity.ExerciseEntity
import com.example.fitlog.data.local.entity.NotificationPhraseEntity
import com.example.fitlog.data.local.entity.PlanRuleEntity
import com.example.fitlog.data.local.entity.PlanWeekDayEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

@Database(
    entities = [
        ExerciseEntity::class,
        AliasEntity::class,
        DayEntity::class,
        EntryEntity::class,
        PlanRuleEntity::class,
        PlanWeekDayEntity::class,
        NotificationPhraseEntity::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun exerciseDao(): ExerciseDao
    abstract fun dayDao(): DayDao
    abstract fun entryDao(): EntryDao
    abstract fun planDao(): PlanDao
    abstract fun notificationPhraseDao(): NotificationPhraseDao

    companion object {
        private const val DB_NAME = "fitlog.db"

        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE days ADD COLUMN isManualStatus INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "UPDATE days SET isManualStatus = 1 WHERE status != 'NONE'"
                )
                // Резолвер стал сравнивать даты как <= / > вместо < / >=,
                // поэтому граница сдвигается с 05.06 на 04.06 включительно.
                val oldCutoff = LocalDate.of(2025, 6, 5).toEpochDay()
                val newCutoff = LocalDate.of(2025, 6, 4).toEpochDay()
                db.execSQL(
                    "UPDATE exercises SET defaultFromEpochDay = $newCutoff " +
                        "WHERE defaultFromEpochDay = $oldCutoff"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `plan_rules` (" +
                        "`scope` TEXT NOT NULL, " +
                        "`dayOfWeek` INTEGER NOT NULL, " +
                        "`exerciseId` INTEGER NOT NULL, " +
                        "`reps` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`scope`, `dayOfWeek`, `exerciseId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `plan_week_days` (" +
                        "`dayOfWeek` INTEGER NOT NULL, " +
                        "`isRestDay` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`dayOfWeek`))"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Начальный порядок карточек: Отжимания, Пресс, Турник,
                // Бицепс, Брусья, Трицепс.
                db.execSQL("UPDATE exercises SET sortOrder = 0 WHERE id = 5")
                db.execSQL("UPDATE exercises SET sortOrder = 1 WHERE id = 4")
                db.execSQL("UPDATE exercises SET sortOrder = 2 WHERE id = 3")
                db.execSQL("UPDATE exercises SET sortOrder = 3 WHERE id = 1")
                db.execSQL("UPDATE exercises SET sortOrder = 4 WHERE id = 6")
                db.execSQL("UPDATE exercises SET sortOrder = 5 WHERE id = 2")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE exercises ADD COLUMN unit TEXT NOT NULL DEFAULT 'REPS'"
                )
                db.execSQL(
                    "ALTER TABLE exercises ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notification_phrases` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`text` TEXT NOT NULL, " +
                        "`isEnabled` INTEGER NOT NULL)"
                )
                Seed.notificationPhrases.forEach { text ->
                    db.execSQL(
                        "INSERT INTO notification_phrases (text, isEnabled) VALUES (?, 1)",
                        arrayOf(text)
                    )
                }
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6
                )
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Callback вызывается при первом открытии БД, когда instance уже создан.
                        instance?.let { database ->
                            CoroutineScope(Dispatchers.IO).launch {
                                Seed.populate(
                                    database.exerciseDao(),
                                    database.notificationPhraseDao()
                                )
                            }
                        }
                    }
                })
                .build()
    }
}
