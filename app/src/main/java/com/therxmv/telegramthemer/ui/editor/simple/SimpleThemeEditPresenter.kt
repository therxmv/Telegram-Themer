package com.therxmv.telegramthemer.ui.editor.simple

import androidx.lifecycle.lifecycleScope
import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.Platform
import com.therxmv.telegramthemer.domain.model.TemplateStyle
import com.therxmv.telegramthemer.domain.model.ThemeState
import com.therxmv.telegramthemer.domain.source.PromoConfigSource
import com.therxmv.telegramthemer.domain.usecase.GetAvailableStylesUseCase
import com.therxmv.telegramthemer.domain.usecase.GetMonetAccentColorUseCase
import com.therxmv.telegramthemer.domain.usecase.GetPreviewColorsModelUseCase
import com.therxmv.telegramthemer.domain.usecase.GetRecentAccentColorsUseCase
import com.therxmv.telegramthemer.domain.usecase.GetTemplateCapabilitiesUseCase
import com.therxmv.telegramthemer.domain.usecase.SaveRecentAccentColorsUseCase
import com.therxmv.telegramthemer.ui.editor.ThemeEditorEvent
import com.therxmv.telegramthemer.ui.editor.ThemeEditorEventProvider
import com.therxmv.telegramthemer.ui.editor.ThemeStateListener
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Named

class SimpleThemeEditPresenter @Inject constructor(
    private val themeEditorEventProvider: ThemeEditorEventProvider,
    private val getPreviewColorsModel: GetPreviewColorsModelUseCase,
    private val getAvailableStyles: GetAvailableStylesUseCase,
    private val getTemplateCapabilities: GetTemplateCapabilitiesUseCase,
    private val getRecentAccentColors: GetRecentAccentColorsUseCase,
    private val saveRecentAccentColors: SaveRecentAccentColorsUseCase,
    private val getMonetAccentColor: GetMonetAccentColorUseCase,
    private val promoConfigSource: PromoConfigSource,
    @Named("Main") private val mainDispatcher: CoroutineDispatcher,
) : SimpleThemeEditContract.Presenter(), ThemeStateListener {

    private var currentState: ThemeState? = null
    private var availableStyles: List<TemplateStyle> = emptyList()
    private var botStyleCases: List<BotSheetCase> = emptyList()

    private var recentAccentColors: List<Int> = getRecentAccentColors()

    private var previewAnimationJob: Job? = null
    private var promoConfigJob: Job? = null

    override fun attachView(view: SimpleThemeEditContract.View) {
        super.attachView(view)

        themeEditorEventProvider.eventFlow.update {
            ThemeEditorEvent.SubscribeOnColorChanges(this@SimpleThemeEditPresenter)
        }

        with(view) {
            setUpColorPicker {
                themeEditorEventProvider.eventFlow.update { ThemeEditorEvent.OpenColorPicker() }
            }
            setUpAccentSwatches { index ->
                val state = currentState ?: return@setUpAccentSwatches
                val color = recentAccentColors.getOrNull(index) ?: return@setUpAccentSwatches
                val newState = state.copy(accent = color, isMonet = false)
                addRecentAccentColor(newState)
                updateThemeState(newState)
            }
            setUpStyleSelector { index ->
                val state = currentState ?: return@setUpStyleSelector
                val style = availableStyles.getOrNull(index)
                if (style != null) {
                    updateThemeState(state.copy(style = style.id))
                } else {
                    // The field already shows the tapped name, so it goes back to the current style.
                    renderOptionsCard()
                    val case = botStyleCases.getOrNull(index - availableStyles.size) ?: return@setUpStyleSelector
                    themeEditorEventProvider.eventFlow.update { ThemeEditorEvent.OpenBotStyle(case) }
                }
            }
            setUpToggles(
                onDarkToggled = { isDark ->
                    val state = currentState ?: return@setUpToggles
                    val isAmoled = state.isAmoled.takeIf { isDark } ?: false
                    applyToggle(state.copy(isDark = isDark, isAmoled = isAmoled))
                },
                onAmoledToggled = { isAmoled ->
                    val state = currentState ?: return@setUpToggles
                    val isDark = state.isDark.takeIf { !isAmoled } ?: true
                    applyToggle(state.copy(isDark = isDark, isAmoled = isAmoled))
                },
                onMonetToggled = { isMonet ->
                    val state = currentState ?: return@setUpToggles
                    applyToggle(state.copy(isMonet = isMonet))
                },
                onGradientToggled = { isGradient ->
                    val state = currentState ?: return@setUpToggles
                    updateThemeState(state.copy(isGradient = isGradient))
                },
            )
            setUpExportButton {
                themeEditorEventProvider.eventFlow.update { ThemeEditorEvent.ExportTheme }
            }
            setUpAdvancedButton {
                themeEditorEventProvider.eventFlow.update { ThemeEditorEvent.OpenAdvancedEditor }
            }
            setUpPhotoButton {
                themeEditorEventProvider.eventFlow.update { ThemeEditorEvent.AddPhoto }
            }
            setUpPlatformButtons(
                onAndroidClick = {
                    themeEditorEventProvider.eventFlow.update { ThemeEditorEvent.ChangePlatform(Platform.ANDROID) }
                },
                onIosClick = {
                    themeEditorEventProvider.eventFlow.update { ThemeEditorEvent.ChangePlatform(Platform.IOS) }
                },
            )
        }

        // Undispatched, so the button is already in place when the screen is first drawn.
        promoConfigJob = lifecycleOwner.lifecycleScope.launch(mainDispatcher, CoroutineStart.UNDISPATCHED) {
            promoConfigSource.config.collect {
                view.setPhotoButtonVisible(it.enabledCase(BotSheetCase.PHOTO) != null)
                renderOptionsCard()
            }
        }
    }

    override fun detachView() {
        themeEditorEventProvider.eventFlow.update {
            ThemeEditorEvent.UnsubscribeFromColorChanges(this@SimpleThemeEditPresenter)
        }
        currentState = null
        previewAnimationJob?.cancel()
        previewAnimationJob = null
        promoConfigJob?.cancel()
        promoConfigJob = null
        super.detachView()
    }

    override fun onStateChange(themeState: ThemeState) {
        if (themeState == currentState) return
        val view = viewOrNull ?: return

        val model = getPreviewColorsModel(themeState)

        if (currentState == null // Animate on start
            || themeState.isMonet // On monet checkbox
            || currentState?.accent == themeState.accent // On other checkboxes
        ) {
            animatePreviewBackground(model.previewGradient)
        }

        view.setPreviewColors(model)
        view.setPlatformSelection(themeState.platform)

        if (currentState?.platform != themeState.platform) {
            availableStyles = getAvailableStyles(themeState.platform)
        }
        currentState = themeState

        // Covers Monet already being on when this screen (re)attaches - e.g.
        // app restart - since then nothing went through onMonetToggled/
        // applyToggle below.
        if (themeState.isMonet && recentAccentColors.firstOrNull() != themeState.accent) {
            addRecentAccentColor(themeState)
        } else {
            renderOptionsCard()
        }
    }

    override fun onColorPickerClosed() {
        currentState?.let(::addRecentAccentColor)
    }

    /**
     * Commits [edited], first re-resolving the Monet accent if it leaves
     * Monet on - a Dark/Amoled toggle changes which system color (light/dark
     * variant) that resolves to - and joining the recents row the same way a
     * custom pick does.
     */
    private fun applyToggle(edited: ThemeState) {
        val newState = if (edited.isMonet) edited.copy(accent = getMonetAccentColor(edited.isDark)) else edited
        updateThemeState(newState)
        if (edited.isMonet) addRecentAccentColor(newState)
    }

    private fun updateThemeState(newState: ThemeState) {
        themeEditorEventProvider.eventFlow.update { ThemeEditorEvent.UpdateThemeProperties(newState) }
    }

    /**
     * Moves [state]'s accent to the front of the recent-colors row (deduping
     * it if already there), dropping the oldest entry past
     * [GetRecentAccentColorsUseCase.MAX_RECENT_ACCENT_COLORS], persists the
     * result, and plays the preview background's gradient animation - every
     * call site here is the user explicitly landing on an accent color
     * (swatch tap, custom picker close, enabling Monet), as opposed to a
     * continuous in-progress drag on the picker. [state] is taken explicitly
     * rather than read off [currentState] since a caller may still be ahead
     * of the ThemeState round-trip that updates it (e.g. a swatch tap, right
     * before its own event is processed).
     */
    private fun addRecentAccentColor(state: ThemeState) {
        val color = state.accent
        recentAccentColors = (listOf(color) + recentAccentColors.filterNot { it == color })
            .take(GetRecentAccentColorsUseCase.MAX_RECENT_ACCENT_COLORS)
        saveRecentAccentColors(recentAccentColors)
        animatePreviewBackground(getPreviewColorsModel(state).previewGradient)
        renderOptionsCard()
    }

    private fun renderOptionsCard() {
        val themeState = currentState ?: return
        val capabilities = getTemplateCapabilities(themeState)
        val config = promoConfigSource.config.value
        val availableIds = availableStyles.map { it.id }
        botStyleCases = BotSheetCase.values().filter {
            it.style != null && it.style.id !in availableIds && config.enabledCase(it) != null
        }
        viewOrNull?.renderOptionsCard(
            themeState = themeState,
            styles = availableStyles,
            botStyles = botStyleCases.mapNotNull { it.style },
            capabilities = capabilities,
            recentAccentColors = recentAccentColors,
        )
    }

    private fun animatePreviewBackground(gradient: List<Int>) {
        previewAnimationJob?.cancel()
        previewAnimationJob = lifecycleOwnerOrNull?.lifecycleScope?.launch(mainDispatcher) {
            viewOrNull?.startPreviewAnimation(gradient.toIntArray())
        }
    }
}