package com.therxmv.telegramthemer.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Switches, texts and pause of the bot sheet, from `promo.json`. */
@Serializable
data class PromoConfig(
    val schema: Int,
    val pause: Pause,
    val cases: Map<String, Case>,
) {

    @Serializable
    data class Pause(val days: Int, val opens: Int, val exports: Int)

    @Serializable
    data class Case(
        val enabled: Boolean,
        val title: Map<String, String> = emptyMap(),
        val text: Map<String, String> = emptyMap(),
    ) {
        fun titleIn(language: String): String = title.localized(language)
        fun textIn(language: String): String = text.localized(language)

        internal fun hasFallbackText() = !title[FALLBACK_LANGUAGE].isNullOrBlank() && !text[FALLBACK_LANGUAGE].isNullOrBlank()

        private fun Map<String, String>.localized(language: String): String =
            this[language]?.takeIf { it.isNotBlank() } ?: this[FALLBACK_LANGUAGE].orEmpty()
    }

    fun enabledCase(case: BotSheetCase): Case? = cases[case.id]?.takeIf { it.enabled }

    private fun isValid(): Boolean =
        schema == SCHEMA &&
            pause.days >= 1 && pause.opens >= 1 && pause.exports >= 1 &&
            cases.values.all { !it.enabled || it.hasFallbackText() }

    companion object {
        const val FILE_NAME = "promo.json"
        private const val SCHEMA = 1
        private const val FALLBACK_LANGUAGE = "en"
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(body: String): PromoConfig? =
            runCatching { json.decodeFromString<PromoConfig>(body) }.getOrNull()?.takeIf { it.isValid() }
    }
}
