package com.therxmv.telegramthemer.domain.model

/**
 * Reasons to send the user to the Themer bot. [id] is the key in `promo.json`, [sourceCode] is the
 * source's position in the web app's `LINK_SOURCES` and must never change; the styles share the
 * promo's. [style] is a style only the bot has: the style picker lists it, and the bot opens on it
 * instead of the current one.
 */
enum class BotSheetCase(val id: String, val sourceCode: Int, val style: TemplateStyle? = null) {
    PHOTO("photo", 3),
    IOS_EXPORT("ios_export", 4),
    ADVANCED("advanced", 7),
    PROMO("promo", 8),
    CLEAR("clear", 8, TemplateStyle(id = "clear", label = "Clear")),
    DUO("duo", 8, TemplateStyle(id = "duo", label = "Duo"));

    /** The user tapped something only the bot has, so the sheet always answers. */
    val isAskedFor: Boolean get() = this == PHOTO || style != null
}
