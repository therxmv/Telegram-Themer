package com.therxmv.telegramthemer.ui.editor.bot

import com.therxmv.telegramthemer.domain.model.BotSheetCase

interface BotSheetListener {
    fun onBotSheetOpenTelegram(case: BotSheetCase)
    fun onBotSheetDeclined(case: BotSheetCase)
}
