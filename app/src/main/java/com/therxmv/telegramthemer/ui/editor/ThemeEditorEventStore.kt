package com.therxmv.telegramthemer.ui.editor

import com.therxmv.preview.utils.AtthemePreviewKeys
import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.Platform
import com.therxmv.telegramthemer.domain.model.ThemeState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

/**
 * Storage that holds a mutable [Flow] of [ThemeEditorEvent]s.
 * Those events are produced and emitted by Editor Fragment's Presenters
 * and intended to be handled (reacted to) by the parent activity.
 */
class ThemeEditorEventStore @Inject constructor() : ThemeEditorEventProvider {
    override val eventFlow = MutableStateFlow<ThemeEditorEvent?>(null)
}

/**
 * Read-only provider
 */
interface ThemeEditorEventProvider {
    val eventFlow: MutableStateFlow<ThemeEditorEvent?>
}

sealed interface ThemeEditorEvent {

    data class OpenColorPicker(val overwrittenKey: AtthemePreviewKeys? = null, val currentColor: Int? = null) : ThemeEditorEvent
    data class UpdateThemeProperties(val themeState: ThemeState) : ThemeEditorEvent
    data object ResetOverwrittenColors : ThemeEditorEvent
    data class ChangePlatform(val platform: Platform) : ThemeEditorEvent
    data object ExportTheme : ThemeEditorEvent
    data object OpenAdvancedEditor : ThemeEditorEvent
    data object AddPhoto : ThemeEditorEvent
    data class OpenBotStyle(val case: BotSheetCase) : ThemeEditorEvent
    data class SubscribeOnColorChanges(val listener: ThemeStateListener) : ThemeEditorEvent
    data class UnsubscribeFromColorChanges(val listener: ThemeStateListener) : ThemeEditorEvent
}