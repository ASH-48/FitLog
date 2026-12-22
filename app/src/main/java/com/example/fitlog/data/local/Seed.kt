package com.example.fitlog.data.local

import com.example.fitlog.data.local.dao.ExerciseDao
import com.example.fitlog.data.local.dao.NotificationPhraseDao
import com.example.fitlog.data.local.entity.AliasEntity
import com.example.fitlog.data.local.entity.ExerciseEntity
import com.example.fitlog.data.local.entity.NotificationPhraseEntity
import java.time.LocalDate

/**
 * Начальный справочник упражнений и алиасов.
 * Загружается один раз при создании БД (RoomDatabase.Callback.onCreate).
 */
object Seed {

    /** С 04.06.2025 включительно ещё «до», с 05.06.2025 — «после». */
    private val DEFAULT_FROM: LocalDate = LocalDate.of(2025, 6, 4)
    private val DEFAULT_FROM_EPOCH_DAY = DEFAULT_FROM.toEpochDay()

    val exercises: List<ExerciseEntity> = listOf(
        ExerciseEntity(
            id = 1,
            name = "Бицепс с гантелями",
            defaultFromEpochDay = DEFAULT_FROM_EPOCH_DAY,
            defaultBefore = true,
            sortOrder = 3
        ),
        ExerciseEntity(id = 2, name = "Трицепс", sortOrder = 5),
        ExerciseEntity(id = 3, name = "Турник", sortOrder = 2),
        ExerciseEntity(id = 4, name = "Пресс", sortOrder = 1),
        ExerciseEntity(
            id = 5,
            name = "Отжимания",
            defaultFromEpochDay = DEFAULT_FROM_EPOCH_DAY,
            defaultBefore = false,
            sortOrder = 0
        ),
        ExerciseEntity(id = 6, name = "Брусья", sortOrder = 4)
    )

    val aliases: List<AliasEntity> = listOf(
        AliasEntity("биц", 1),
        AliasEntity("б", 1),
        AliasEntity("гт", 1),
        AliasEntity("г", 1),
        AliasEntity("тр", 2),
        AliasEntity("триц", 2),
        AliasEntity("т", 3),
        AliasEntity("п", 4),
        AliasEntity("о", 5),
        AliasEntity("от", 5),
        AliasEntity("бр", 6)
    )

    suspend fun populate(dao: ExerciseDao, phraseDao: NotificationPhraseDao) {
        if (dao.count() == 0) {
            dao.insertExercises(exercises)
            dao.insertAliases(aliases)
        }
        if (phraseDao.count() == 0) {
            phraseDao.insertAll(notificationPhrases.map { NotificationPhraseEntity(text = it) })
        }
    }

    val notificationPhrases: List<String> = listOf(
        "Опять работать?!",
        "Иди работай, сука!",
        "Пресс качать, бегит!",
        "Вставай, хозяин!",
        "Милорд, вы толстеете!",
        "С таким телом грязнульки тебя не заметят.",
        "Лёха, привет!",
        "Не должен мужчине ходить повесив голову, Симон!",
        "Братанчик, у тебя сегодня по плану: {план}",
        "А ты топи, топи ту тапочку в пол",
        "«Работа — не волк. Работа — ворк. А волк — это ходить»",
        "«Одна ошибка — и ты ошибся»",
        "«Никогда не сдавайся, позорься до конца»",
        "«Лучше посрать и опоздать, чем прийти вовремя и обосраться».",
        "«Делай как надо, как не надо — не делай»",
        "Я тебя спас и в благородство играть не буду: выполнишь {план} — и мы в расчёте.",
        "100 отжиманий, 100 на пресс, 100 приседаний и 10 км бега! Каждый день!",
        "Милорд, казна пустеет! А долг сам себя не закроет: {долг}.",
        "Опять ты за своё? Ну заходи, раз пришёл. По плану: {план}.",
        "Никаких оправданий. Только {план}.",
        "Сынок, наномашины не закачаются сами собой!",
        "Вставай, самурай. Нам нужно закрыть {план}.",
        "Сыграем в Гвинт?",
        "Мяу",
        "Мяу {план}."
    )
}
