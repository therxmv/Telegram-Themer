package com.therxmv.telegramthemer.domain

import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.Platform
import com.therxmv.telegramthemer.domain.model.ThemeState
import org.junit.Assert.assertEquals
import org.junit.Test

/** Expected values are the EXAMPLES of Themer-web's `packages/theme-core/test/link.test.ts`. */
class ThemeLinkTest {

    private val soza = ThemeState(style = "soza", accent = 0xFFB5B65A.toInt(), isDark = true, isGradient = true)

    @Test
    fun `matches the web app's example values`() {
        assertEquals("v1ALW2WgRzb3phBQIE", encodeThemeLink(soza, sourceCode = 2))
        assertEquals(
            "v1ASmf6QdkZWZhdWx0AAH5",
            encodeThemeLink(ThemeState(style = "default", platform = Platform.IOS, accent = 0xFF299FE9.toInt()), sourceCode = 1),
        )
        assertEquals(
            "v1AAAAAAdkZWZhdWx0AwN-",
            encodeThemeLink(
                ThemeState(style = "default", accent = 0xFF000000.toInt(), isDark = true, isAmoled = true),
                BotSheetCase.PHOTO.sourceCode,
            ),
        )
        assertEquals(
            "v1AP___wRzb3phBwjr",
            encodeThemeLink(soza.copy(accent = 0xFFFFFFFF.toInt(), isAmoled = true), BotSheetCase.PROMO.sourceCode),
        )
    }

    @Test
    fun `keeps the source codes fixed`() {
        assertEquals(
            mapOf("photo" to 3, "ios_export" to 4, "advanced" to 7, "promo" to 8, "clear" to 8, "duo" to 8),
            BotSheetCase.values().associate { it.id to it.sourceCode },
        )
    }

    @Test
    fun `carries only the accent, style, platform, modes and source`() {
        val full = soza.copy(isMonet = true, overwrittenColors = mapOf("chat_outBubble" to 0xFF123456.toInt()))

        assertEquals("v1ALW2WgRzb3phBQIE", encodeThemeLink(full, sourceCode = 2))
    }

    @Test
    fun `sends a style id the web app would reject as the default style`() {
        val expected = encodeThemeLink(soza.copy(style = "default"), sourceCode = 2)

        listOf("", "Soza", "a b", "x".repeat(33)).forEach {
            assertEquals(expected, encodeThemeLink(soza.copy(style = it), sourceCode = 2))
        }
    }

    @Test
    fun `opens the bot's Mini App`() {
        val black = ThemeState(style = "default", accent = 0xFF000000.toInt(), isDark = true, isAmoled = true)

        assertEquals("https://t.me/ThemerApp?startapp=v1AAAAAAdkZWZhdWx0AwN-", botLink(black, BotSheetCase.PHOTO))
    }

    @Test
    fun `opens a bot style's sheet on that style, in the current colour`() {
        assertEquals("https://t.me/ThemerApp?startapp=v1ALW2WgVjbGVhcgUIhw", botLink(soza, BotSheetCase.CLEAR))
        assertEquals("https://t.me/ThemerApp?startapp=v1ALW2WgNkdW8FCLA", botLink(soza, BotSheetCase.DUO))
    }
}
