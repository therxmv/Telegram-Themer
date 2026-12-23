package com.therxmv.telegramthemer.domain.usecase

import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.BotSheetCase.ADVANCED
import com.therxmv.telegramthemer.domain.model.BotSheetCase.CLEAR
import com.therxmv.telegramthemer.domain.model.BotSheetCase.DUO
import com.therxmv.telegramthemer.domain.model.BotSheetCase.IOS_EXPORT
import com.therxmv.telegramthemer.domain.model.BotSheetCase.PHOTO
import com.therxmv.telegramthemer.domain.model.BotSheetCase.PROMO
import com.therxmv.telegramthemer.domain.model.BotSheetHistory
import com.therxmv.telegramthemer.domain.model.PromoConfig
import com.therxmv.telegramthemer.domain.model.ThemeState
import com.therxmv.telegramthemer.domain.source.SharedPrefsSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class BotSheetRulesTest {

    private val start = 1_800_000_000_000L
    private val prefs = FakePrefs()
    private val rules = BotSheetRules(prefs)
    private val config = config(BotSheetCase.values().toSet())

    @Test
    fun `every case is due the first time`() {
        rules.onStart(start)

        BotSheetCase.values().forEach { assertTrue(it.name, rules.canShow(it, config, start)) }
    }

    @Test
    fun `only one case shows per session, except those the user asked for`() {
        rules.onStart(start)
        rules.onShown(PROMO, start)

        assertTrue(rules.isPromoShown)
        listOf(IOS_EXPORT, ADVANCED, PROMO).forEach { assertFalse(it.name, rules.canShow(it, config, start)) }
        listOf(PHOTO, CLEAR, DUO).forEach { assertTrue(it.name, rules.canShow(it, config, start)) }
    }

    @Test
    fun `showing a case the user asked for doesn't use up the session`() {
        rules.onStart(start)
        listOf(PHOTO, CLEAR, DUO).forEach { rules.onShown(it, start) }

        assertTrue(rules.canShow(ADVANCED, config, start))
        assertEquals(emptyMap<String, Any>(), prefs.history.shown)
    }

    @Test
    fun `stays quiet within the pause`() {
        showAdvanced()
        repeat(3) { openApp(start + days(2)) }
        rules.onExport()

        assertFalse(rules.canShow(ADVANCED, config, start + days(2)))
    }

    @Test
    fun `shows again after 5 days`() {
        showAdvanced()
        openApp(start + days(1))

        assertFalse(rules.canShow(ADVANCED, config, start + days(5) - 1))
        assertTrue(rules.canShow(ADVANCED, config, start + days(5)))
    }

    @Test
    fun `shows again after 10 opens`() {
        showAdvanced()
        repeat(9) { openApp(start) }
        assertFalse(rules.canShow(ADVANCED, config, start))

        openApp(start)
        assertTrue(rules.canShow(ADVANCED, config, start))
    }

    @Test
    fun `shows again after 10 exports`() {
        showAdvanced()
        openApp(start)
        repeat(9) { rules.onExport() }
        assertFalse(rules.canShow(ADVANCED, config, start))

        rules.onExport()
        assertTrue(rules.canShow(ADVANCED, config, start))
    }

    @Test
    fun `each case has its own pause`() {
        showAdvanced()
        openApp(start)

        assertFalse(rules.canShow(ADVANCED, config, start))
        assertTrue(rules.canShow(IOS_EXPORT, config, start))
    }

    @Test
    fun `a case that is off never shows`() {
        rules.onStart(start)

        BotSheetCase.values().forEach { assertFalse(it.name, rules.canShow(it, config(emptySet()), start)) }
    }

    @Test
    fun `rotation and a short trip away stay in the session`() {
        rules.onStart(start)
        rules.onShown(PROMO, start)
        rules.onStop(start)
        rules.onStart(start + minutes(30) - 1)

        assertEquals(1, prefs.history.opens)
        assertFalse(rules.canShow(ADVANCED, config, start))
    }

    @Test
    fun `30 minutes in the background start a new session`() {
        rules.onStart(start)
        assertTrue(rules.takePromoCheck())
        rules.onShown(PROMO, start)
        rules.onStop(start)
        rules.onStart(start + minutes(30))

        assertEquals(2, prefs.history.opens)
        assertTrue(rules.takePromoCheck())
        assertTrue(rules.canShow(ADVANCED, config, start))
    }

    @Test
    fun `the promo is offered once per session`() {
        assertFalse(rules.takePromoCheck())
        rules.onStart(start)

        assertTrue(rules.takePromoCheck())
        assertFalse(rules.takePromoCheck())
    }

    @Test
    fun `a process restore continues the session`() {
        rules.onStart(start)
        rules.takePromoCheck()
        rules.onShown(PROMO, start)
        val saved = rules.saveSession(start)

        val restored = BotSheetRules(prefs)
        restored.restoreSession(saved)
        restored.onStart(start + minutes(5))

        assertEquals(1, prefs.history.opens)
        assertTrue(restored.isPromoShown)
        assertFalse(restored.takePromoCheck())
        assertFalse(restored.canShow(ADVANCED, config, start))
    }

    @Test
    fun `a late process restore starts a new session`() {
        rules.onStart(start)
        rules.onStop(start)
        val saved = rules.saveSession(start + minutes(1))

        val restored = BotSheetRules(prefs)
        restored.restoreSession(saved)
        restored.onStart(start + minutes(30))

        assertEquals(2, prefs.history.opens)
    }

    @Test
    fun `restoring never replaces a live session`() {
        rules.onStart(start)
        val saved = rules.saveSession(start)
        rules.onShown(PROMO, start)
        rules.restoreSession(saved)

        assertTrue(rules.isPromoShown)
    }

    private fun showAdvanced() {
        rules.onStart(start)
        rules.onShown(ADVANCED, start)
    }

    private fun openApp(now: Long) {
        rules.onStop(now - minutes(30))
        rules.onStart(now)
    }

    private fun days(count: Long) = TimeUnit.DAYS.toMillis(count)
    private fun minutes(count: Long) = TimeUnit.MINUTES.toMillis(count)

    private fun config(enabled: Set<BotSheetCase>) = PromoConfig(
        schema = 1,
        pause = PromoConfig.Pause(days = 5, opens = 10, exports = 10),
        cases = BotSheetCase.values().associate { it.id to PromoConfig.Case(enabled = it in enabled) },
    )

    private class FakePrefs : SharedPrefsSource {
        var history = BotSheetHistory()

        override fun saveBotSheetHistory(history: BotSheetHistory) {
            this.history = history
        }

        override fun getBotSheetHistory() = history

        override fun saveThemeState(themeState: ThemeState) = throw UnsupportedOperationException()
        override fun getThemeState() = throw UnsupportedOperationException()
        override fun saveRecentAccentColors(colors: List<Int>) = throw UnsupportedOperationException()
        override fun getRecentAccentColors() = throw UnsupportedOperationException()
        override fun saveLastReviewRequestTimestamp(timestamp: Long) = throw UnsupportedOperationException()
        override fun getLastReviewRequestTimestamp() = throw UnsupportedOperationException()
    }
}
