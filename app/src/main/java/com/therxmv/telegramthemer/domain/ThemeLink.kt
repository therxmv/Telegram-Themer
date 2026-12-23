package com.therxmv.telegramthemer.domain

import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.DEFAULT_STYLE_ID
import com.therxmv.telegramthemer.domain.model.Platform
import com.therxmv.telegramthemer.domain.model.ThemeState
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

const val BOT_USERNAME = "ThemerApp"

private const val LINK_VERSION = "v1"
private const val DARK = 1
private const val AMOLED = 2
private const val GRADIENT = 4
private val STYLE_ID = Regex("[a-z0-9_-]{1,32}")

fun botLink(theme: ThemeState, case: BotSheetCase): String {
    val opened = case.style?.let { theme.copy(style = it.id) } ?: theme
    return "https://t.me/$BOT_USERNAME?startapp=${encodeThemeLink(opened, case.sourceCode)}"
}

/** Mirrors `encodeThemeLink` in Themer-web's `packages/theme-core/src/link.ts`. */
@OptIn(ExperimentalEncodingApi::class)
fun encodeThemeLink(theme: ThemeState, sourceCode: Int): String {
    // The web app rejects the whole link on a malformed style id, but opens unknown ones as the default.
    val style = theme.style.takeIf(STYLE_ID::matches) ?: DEFAULT_STYLE_ID
    val flags = (if (theme.isDark) DARK else 0) or
        (if (theme.isAmoled) AMOLED else 0) or
        (if (theme.isGradient) GRADIENT else 0)

    val bytes = byteArrayOf(
        if (theme.platform == Platform.IOS) 1 else 0,
        (theme.accent shr 16).toByte(),
        (theme.accent shr 8).toByte(),
        theme.accent.toByte(),
        style.length.toByte(),
        *style.encodeToByteArray(),
        flags.toByte(),
        sourceCode.toByte(),
    )

    return LINK_VERSION + Base64.UrlSafe.encode(bytes + crc8(bytes)).trimEnd('=')
}

// CRC-8/SMBUS: polynomial 0x07, initial value 0, no reflection, no final XOR.
private fun crc8(bytes: ByteArray): Byte {
    var crc = 0
    bytes.forEach { byte ->
        crc = crc xor (byte.toInt() and 0xFF)
        repeat(8) {
            crc = if (crc and 0x80 != 0) ((crc shl 1) xor 0x07) and 0xFF else crc shl 1
        }
    }
    return crc.toByte()
}
