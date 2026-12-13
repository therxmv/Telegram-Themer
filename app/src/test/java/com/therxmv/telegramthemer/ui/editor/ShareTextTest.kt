package com.therxmv.telegramthemer.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class ShareTextTest {

    @Test
    fun `share text is the bot's file caption`() {
        assertEquals("Tap the file, then Apply.\nMake your own theme: @ThemerApp", ThemeEditorPresenter.SHARE_TEXT)
    }
}
