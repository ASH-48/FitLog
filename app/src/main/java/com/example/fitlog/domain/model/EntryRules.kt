package com.example.fitlog.domain.model

object EntryRules {

    /**
     * Запись не несёт смысла: сделано 0 и плана нет.
     * Такие записи не сохраняем (если плана нет) и не показываем в «Ленте».
     */
    fun isEmptyZero(done: Int?, planned: Int?): Boolean =
        (done ?: 0) <= 0 && (planned ?: 0) <= 0
}
