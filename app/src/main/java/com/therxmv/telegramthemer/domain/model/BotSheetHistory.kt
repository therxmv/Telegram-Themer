package com.therxmv.telegramthemer.domain.model

import kotlinx.serialization.Serializable

/** Persisted counters behind the bot sheet's pause; [shown] is keyed by [BotSheetCase.id]. */
@Serializable
data class BotSheetHistory(
    val opens: Int = 0,
    val exports: Int = 0,
    val shown: Map<String, Showing> = emptyMap(),
) {

    @Serializable
    data class Showing(val timestamp: Long, val opens: Int, val exports: Int)
}
