package com.therxmv.telegramthemer.domain.usecase

import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.BotSheetHistory
import com.therxmv.telegramthemer.domain.model.PromoConfig
import com.therxmv.telegramthemer.domain.source.SharedPrefsSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decides when the bot sheet may show: each case waits out its own pause, and at most one case shows
 * per session. [BotSheetCase.PHOTO] is asked for by the user, so it follows neither rule.
 *
 * A session outlives the activity (rotation, a trip to Telegram) and ends after [SESSION_GAP_MILLIS] in
 * the background. It lives in memory, so [saveSession]/[restoreSession] carry it over a process restore.
 */
@Singleton
class BotSheetRules @Inject constructor(
    private val prefsSource: SharedPrefsSource,
) {

    companion object {
        private val SESSION_GAP_MILLIS = TimeUnit.MINUTES.toMillis(30)
    }

    @Serializable
    private data class Session(
        val shownCase: BotSheetCase? = null,
        val isPromoChecked: Boolean = false,
        val stoppedAt: Long? = null,
    )

    private var session: Session? = null

    val isPromoShown: Boolean
        @Synchronized get() = session?.shownCase == BotSheetCase.PROMO

    @Synchronized
    fun onStart(now: Long = System.currentTimeMillis()) {
        val current = session
        val isSameSession = current != null && (current.stoppedAt == null || now - current.stoppedAt < SESSION_GAP_MILLIS)

        if (current != null && isSameSession) {
            session = current.copy(stoppedAt = null)
        } else {
            session = Session()
            updateHistory { it.copy(opens = it.opens + 1) }
        }
    }

    @Synchronized
    fun onStop(now: Long = System.currentTimeMillis()) {
        session = session?.copy(stoppedAt = now)
    }

    @Synchronized
    fun saveSession(now: Long = System.currentTimeMillis()): String? =
        session?.let { Json.encodeToString(it.copy(stoppedAt = it.stoppedAt ?: now)) }

    @Synchronized
    fun restoreSession(saved: String?) {
        if (session != null || saved == null) return

        session = runCatching { Json.decodeFromString<Session>(saved) }.getOrNull()
    }

    /** True once per session: the promo is only offered when a session starts. */
    @Synchronized
    fun takePromoCheck(): Boolean {
        val current = session ?: return false
        session = current.copy(isPromoChecked = true)
        return !current.isPromoChecked
    }

    @Synchronized
    fun canShow(case: BotSheetCase, config: PromoConfig, now: Long = System.currentTimeMillis()): Boolean = when {
        config.enabledCase(case) == null -> false
        case == BotSheetCase.PHOTO -> true
        session?.shownCase != null -> false
        else -> isPauseOver(case, config.pause, now)
    }

    @Synchronized
    fun onShown(case: BotSheetCase, now: Long = System.currentTimeMillis()) {
        if (case == BotSheetCase.PHOTO) return

        session = session?.copy(shownCase = case)
        updateHistory {
            it.copy(shown = it.shown + (case.id to BotSheetHistory.Showing(now, it.opens, it.exports)))
        }
    }

    @Synchronized
    fun onExport() {
        updateHistory { it.copy(exports = it.exports + 1) }
    }

    private fun isPauseOver(case: BotSheetCase, pause: PromoConfig.Pause, now: Long): Boolean {
        val history = prefsSource.getBotSheetHistory()
        val last = history.shown[case.id] ?: return true

        return now - last.timestamp >= TimeUnit.DAYS.toMillis(pause.days.toLong()) ||
            history.opens - last.opens >= pause.opens ||
            history.exports - last.exports >= pause.exports
    }

    private fun updateHistory(update: (BotSheetHistory) -> BotSheetHistory) {
        prefsSource.saveBotSheetHistory(update(prefsSource.getBotSheetHistory()))
    }
}
