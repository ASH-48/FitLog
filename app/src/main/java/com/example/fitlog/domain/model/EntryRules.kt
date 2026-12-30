package com.example.fitlog.domain.model

object EntryRules {

    /**
     * Запись не несёт смысла: сделано 0 и плана нет.
     * Такие записи не сохраняем (если плана нет) и не показываем в «Ленте».
     */
    fun isEmptyZero(done: Long?, planned: Long?): Boolean =
        (done ?: 0L) <= 0L && (planned ?: 0L) <= 0L
}
