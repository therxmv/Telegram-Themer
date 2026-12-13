package com.therxmv.telegramthemer.domain.model

/**
 * Reasons to send the user to the Themer bot. [id] is the key in `promo.json`, [sourceCode] is the
 * source's position in the web app's `LINK_SOURCES` and must never change.
 */
enum class BotSheetCase(val id: String, val sourceCode: Int) {
    PHOTO("photo", 3),
    IOS_EXPORT("ios_export", 4),
    ADVANCED("advanced", 7),
    PROMO("promo", 8),
}
