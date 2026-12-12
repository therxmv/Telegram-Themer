package com.therxmv.telegramthemer.data.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PromoConfigDataSourceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val cacheFile by lazy { File(folder.root, "promo.json") }

    @Test
    fun `uses the bundled file until a download succeeds`() {
        assertEquals(5, source().config.value.pause.days)
    }

    @Test
    fun `uses a valid download at once and after a restart`() {
        val source = source()
        source.save(config(days = 7))

        assertEquals(7, source.config.value.pause.days)
        assertEquals(7, source().config.value.pause.days)
    }

    @Test
    fun `keeps the last good download when a later one is bad`() {
        val source = source()
        source.save(config(days = 7))
        listOf("", "not json", config(days = 0), config(days = 9, schema = 2)).forEach(source::save)

        assertEquals(7, source.config.value.pause.days)
        assertEquals(config(days = 7), cacheFile.readText())
    }

    @Test
    fun `never caches a bad download`() {
        source().save(config(days = 0))

        assertFalse(cacheFile.exists())
    }

    @Test
    fun `ignores a damaged cache`() {
        cacheFile.writeText("{")

        assertTrue(cacheFile.exists())
        assertEquals(5, source().config.value.pause.days)
    }

    private fun source() = PromoConfigDataSource(cacheFile, readBundled = { config(days = 5) })

    private fun config(days: Int, schema: Int = 1) =
        """{ "schema": $schema, "pause": { "days": $days, "opens": 10, "exports": 10 }, "cases": {} }"""
}
