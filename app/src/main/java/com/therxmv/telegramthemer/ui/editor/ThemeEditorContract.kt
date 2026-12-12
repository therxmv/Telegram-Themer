package com.therxmv.telegramthemer.ui.editor

import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.PromoConfig
import com.therxmv.telegramthemer.ui.base.BasePresenter
import com.therxmv.telegramthemer.ui.editor.bot.BotSheetListener
import java.io.File

interface ThemeEditorContract {

    interface View {
        val isBotSheetOpen: Boolean
        fun openColorPicker(currentColor: Int)
        fun shareThemeFile(file: File)
        fun requestInAppReview()
        fun openAdvancedEditor()

        /** Returns false, showing nothing, when the screen is gone or another dialog is open. */
        fun showBotSheet(case: BotSheetCase, content: PromoConfig.Case): Boolean
        fun openTelegram(link: String)
    }

    abstract class Presenter: BasePresenter<View>(), BotSheetListener {
        abstract val areTemplatesReady: Boolean
        abstract fun onColorChanged(color: Int)
        abstract fun onColorPickerClosed()
        abstract fun getShareDescription(): String
        abstract fun onStart()
        abstract fun onStop()
        abstract fun saveSession(): String?
        abstract fun restoreSession(saved: String?)
    }
}