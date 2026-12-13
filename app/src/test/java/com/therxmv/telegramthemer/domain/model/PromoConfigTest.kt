package com.therxmv.telegramthemer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PromoConfigTest {

    private val bundled = File("src/main/assets/${PromoConfig.FILE_NAME}").readText()

    @Test
    fun `bundled file covers every case in every language`() {
        val config = requireNotNull(PromoConfig.parse(bundled))

        assertEquals(PromoConfig.Pause(days = 5, opens = 10, exports = 10), config.pause)
        assertEquals(BotSheetCase.values().map { it.id }.toSet(), config.cases.keys)
        config.cases.values.forEach { case ->
            assertTrue(case.enabled)
            listOf(case.title, case.text).forEach { texts ->
                assertEquals(setOf("en", "uk", "ru"), texts.keys)
                assertTrue(texts.values.none { it.isBlank() })
            }
        }
    }

    @Test
    fun `bundled file and sheet strings never mention price, buying or gifts`() {
        val forbidden = Regex(
            "price|cost|\\bbuy|purchas|\\bpay|\\bdrops?\\b|credit|bonus|gift|free|discount|unlock|[$€₴₽💧⭐]" +
                "|цін|цен[аыу]|варт|стоит|куп|плат|опла|крапл|капл|кредит|бонус|подар|безкошт|бесплат|знижк|скидк",
            RegexOption.IGNORE_CASE,
        )
        val strings = listOf("values", "values-uk-rUA", "values-ru-rRU").flatMap { folder ->
            File("src/main/res/$folder/strings.xml").readLines().filter { "\"bot_sheet_" in it || "\"add_photo_" in it }
        }

        assertEquals(12, strings.size)
        (strings + bundled).forEach { assertNull(it, forbidden.find(it)) }
    }

    @Test
    fun `rejects a bad file`() {
        assertNotNull(PromoConfig.parse(config()))

        assertNull(PromoConfig.parse(""))
        assertNull(PromoConfig.parse("404: Not Found"))
        assertNull(PromoConfig.parse(config().dropLast(5)))
        assertNull(PromoConfig.parse("{}"))
        assertNull(PromoConfig.parse(config(schema = 2)))
        assertNull(PromoConfig.parse(config(days = 0)))
        assertNull(PromoConfig.parse(config(opens = 0)))
        assertNull(PromoConfig.parse(config(exports = -1)))
        assertNull(PromoConfig.parse(config(title = """{ "uk": "Фото" }""")))
        assertNull(PromoConfig.parse(config(text = """{ "en": " " }""")))
    }

    @Test
    fun `a case that is off needs no texts`() {
        val parsed = requireNotNull(PromoConfig.parse(config(enabled = false, title = "{}", text = "{}")))

        assertNull(parsed.enabledCase(BotSheetCase.PHOTO))
        assertNull(parsed.enabledCase(BotSheetCase.PROMO))
    }

    @Test
    fun `ignores fields it doesn't know`() {
        assertNotNull(PromoConfig.parse(config().replaceFirst("{", """{ "note": "x",""")))
    }

    @Test
    fun `falls back to English for a missing language`() {
        val case = requireNotNull(PromoConfig.parse(bundled)?.enabledCase(BotSheetCase.PHOTO))

        assertEquals("Додати фото", case.titleIn("uk"))
        assertEquals("Add a photo", case.titleIn("de"))
        assertEquals(case.text["en"], case.textIn("de"))
    }

    private fun config(
        schema: Int = 1,
        days: Int = 5,
        opens: Int = 10,
        exports: Int = 10,
        enabled: Boolean = true,
        title: String = """{ "en": "Title" }""",
        text: String = """{ "en": "Text" }""",
    ) = """{ "schema": $schema, "pause": { "days": $days, "opens": $opens, "exports": $exports },
        "cases": { "photo": { "enabled": $enabled, "title": $title, "text": $text } } }"""
}
