package com.example.fitlog.ui

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel

enum class MainTab { TODAY, FEED, STATS, SETTINGS }

/**
 * Сигналы «пользователь повторно нажал активную вкладку».
 * Channel.CONFLATED хранит событие, даже если экран ещё не скомпонован
 * (например, после popBackStack с вложенного экрана настроек).
 */
class TabReselectChannels {
    private val channels: Map<MainTab, Channel<Unit>> =
        MainTab.values().associateWith { Channel<Unit>(Channel.CONFLATED) }

    fun channel(tab: MainTab): ReceiveChannel<Unit> = channels.getValue(tab)

    fun notify(tab: MainTab) {
        channels.getValue(tab).trySend(Unit)
    }
}
