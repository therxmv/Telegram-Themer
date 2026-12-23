package com.therxmv.telegramthemer.ui.editor

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import com.therxmv.preview.utils.AtthemePreviewKeys
import com.therxmv.telegramthemer.domain.BOT_USERNAME
import com.therxmv.telegramthemer.domain.botLink
import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.Platform
import com.therxmv.telegramthemer.domain.model.ThemeState
import com.therxmv.telegramthemer.domain.source.PromoConfigSource
import com.therxmv.telegramthemer.domain.usecase.BotSheetRules
import com.therxmv.telegramthemer.domain.usecase.GetAtthemeFileUseCase
import com.therxmv.telegramthemer.domain.usecase.GetCachedThemeUseCase
import com.therxmv.telegramthemer.domain.usecase.GetTemplateCapabilitiesUseCase
import com.therxmv.telegramthemer.domain.usecase.SaveThemeUseCase
import com.therxmv.telegramthemer.domain.usecase.ShouldRequestReviewUseCase
import com.therxmv.telegramthemer.domain.usecase.SyncTemplatesUseCase
import com.therxmv.telegramthemer.ui.extensions.isMonetAvailable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Named

class ThemeEditorPresenter @Inject constructor(
    @Named("Default") private val defaultDispatcher: CoroutineDispatcher,
    @Named("IO") private val ioDispatcher: CoroutineDispatcher,
    @Named("Main") private val mainDispatcher: CoroutineDispatcher,
    private val themeEditorEventProvider: ThemeEditorEventProvider,
    getCachedTheme: GetCachedThemeUseCase,
    private val saveTheme: SaveThemeUseCase,
    private val getAtthemeFile: GetAtthemeFileUseCase,
    private val syncTemplates: SyncTemplatesUseCase,
    private val getTemplateCapabilities: GetTemplateCapabilitiesUseCase,
    private val shouldRequestReview: ShouldRequestReviewUseCase,
    private val promoConfigSource: PromoConfigSource,
    private val botSheetRules: BotSheetRules,
) : ThemeEditorContract.Presenter() {

    companion object {
        const val SHARE_TEXT = "Tap the file, then Apply.\nMake your own theme: @$BOT_USERNAME"

        // Splash screen waits at most this long for the template sync before
        // dismissing anyway - the sync itself keeps running in the background
        // either way (see attachView).
        private const val SPLASH_TIMEOUT_MS = 5000L
    }

    private var themeState = clampToCapabilities(getCachedTheme())
    private var currentOverwrittenKey: AtthemePreviewKeys? = null
    private val listeners: MutableList<ThemeStateListener> = mutableListOf()
    private var collectJob: Job? = null
    private var templatesReadyJob: Job? = null
    private var isReviewChecked = false

    @Volatile
    private var exportJob: Job? = null

    @Volatile
    override var areTemplatesReady = false
        private set

    override fun attachView(view: ThemeEditorContract.View) {
        super.attachView(view)

        val syncJob = lifecycleOwner.lifecycleScope.launch(ioDispatcher) { syncTemplates() }
        templatesReadyJob = lifecycleOwner.lifecycleScope.launch(ioDispatcher) {
            // Only the wait is bounded - a slow syncJob is never cancelled here,
            // it just keeps caching whatever it can after the splash dismisses.
            withTimeoutOrNull(SPLASH_TIMEOUT_MS) { syncJob.join() }
            areTemplatesReady = true
        }

        collectJob = lifecycleOwner.lifecycleScope.launch(defaultDispatcher) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                themeEditorEventProvider.eventFlow.collect(::collectThemeEvent)
            }
        }
    }

    override fun onStart() {
        botSheetRules.onStart()

        val lifecycle = lifecycleOwner.lifecycle
        lifecycleOwner.lifecycleScope.launch(mainDispatcher) {
            templatesReadyJob?.join()
            lifecycle.withResumed { showStartPrompts() }
        }
    }

    override fun onStop() {
        botSheetRules.onStop()
    }

    override fun saveSession(): String? = botSheetRules.saveSession()

    override fun restoreSession(saved: String?) {
        botSheetRules.restoreSession(saved)
    }

    private fun showStartPrompts() {
        if (botSheetRules.takePromoCheck()) {
            showBotSheet(BotSheetCase.PROMO)
        }

        if (isReviewChecked) return
        isReviewChecked = true
        if (!botSheetRules.isPromoShown && shouldRequestReview()) {
            view.requestInAppReview()
        }
    }

    override fun detachView() {
        listeners.clear()
        collectJob?.cancel()
        collectJob = null
        super.detachView()
    }

    private fun collectThemeEvent(event: ThemeEditorEvent?) {
        if (event == null) return

        when (event) {
            is ThemeEditorEvent.OpenColorPicker -> {
                currentOverwrittenKey = event.overwrittenKey

                val color = event.currentColor ?: themeState.accent
                view.openColorPicker(color)
            }

            is ThemeEditorEvent.UpdateThemeProperties -> {
                updateThemeSate(event.themeState)
            }

            is ThemeEditorEvent.ResetOverwrittenColors -> {
                currentOverwrittenKey = null
                updateThemeSate(themeState.copy(overwrittenColors = emptyMap()))
            }

            is ThemeEditorEvent.ChangePlatform -> {
                // Advanced (per-key) overrides only exist for the Android export format.
                val overwrittenColors = themeState.overwrittenColors.takeIf { event.platform == Platform.ANDROID } ?: emptyMap()
                updateThemeSate(themeState.copy(platform = event.platform, overwrittenColors = overwrittenColors))
            }

            is ThemeEditorEvent.ExportTheme -> {
                if (themeState.platform == Platform.IOS) {
                    showBotSheetOr(BotSheetCase.IOS_EXPORT) { exportTheme() }
                } else {
                    exportTheme()
                }
            }

            is ThemeEditorEvent.OpenAdvancedEditor -> {
                showBotSheetOr(BotSheetCase.ADVANCED) { view.openAdvancedEditor() }
            }

            is ThemeEditorEvent.AddPhoto -> {
                showBotSheetOr(BotSheetCase.PHOTO) {}
            }

            is ThemeEditorEvent.OpenBotStyle -> {
                showBotSheetOr(event.case) {}
            }

            is ThemeEditorEvent.SubscribeOnColorChanges -> {
                listeners.add(event.listener)
                event.listener.onStateChange(themeState)
            }

            is ThemeEditorEvent.UnsubscribeFromColorChanges -> {
                listeners.remove(event.listener)
            }
        }
        // Clears only the handled event, so one emitted meanwhile still gets collected.
        themeEditorEventProvider.eventFlow.compareAndSet(event, null)
    }

    override fun onColorChanged(color: Int) {
        val newState = if (currentOverwrittenKey == null) {
            themeState.copy(accent = color, isMonet = false)
        } else {
            val overwrittenMap = themeState.overwrittenColors.toMutableMap()
            currentOverwrittenKey?.let {
                it.similarKeys.forEach { name ->
                    overwrittenMap[name] = color
                }
            }

            themeState.copy(overwrittenColors = overwrittenMap)
        }

        updateThemeSate(newState)
    }

    override fun onColorPickerClosed() {
        listeners.forEach { it.onColorPickerClosed() }
    }

    override fun getShareDescription(): String = SHARE_TEXT

    override fun onBotSheetOpenTelegram(case: BotSheetCase) {
        view.openTelegram(botLink(themeState, case))
    }

    override fun onBotSheetDeclined(case: BotSheetCase) {
        when (case) {
            BotSheetCase.IOS_EXPORT -> exportTheme()
            BotSheetCase.ADVANCED -> view.openAdvancedEditor()
            BotSheetCase.PHOTO, BotSheetCase.PROMO, BotSheetCase.CLEAR, BotSheetCase.DUO -> Unit
        }
    }

    private fun showBotSheetOr(case: BotSheetCase, action: () -> Unit) {
        lifecycleOwner.lifecycleScope.launch(mainDispatcher) {
            // A second tap can arrive before the sheet covers the button.
            if (view.isBotSheetOpen) return@launch

            if (!showBotSheet(case)) action()
        }
    }

    private fun showBotSheet(case: BotSheetCase): Boolean {
        val config = promoConfigSource.config.value
        if (!botSheetRules.canShow(case, config)) return false

        val content = config.enabledCase(case) ?: return false
        return view.showBotSheet(case, content).also { isShown ->
            if (isShown) botSheetRules.onShown(case)
        }
    }

    private fun exportTheme() {
        if (exportJob?.isActive == true) return

        exportJob = lifecycleOwner.lifecycleScope.launch(defaultDispatcher) {
            val file = getAtthemeFile(themeState)
            botSheetRules.onExport()
            view.shareThemeFile(file)
        }
    }

    private fun updateThemeSate(newState: ThemeState) {
        themeState = clampToCapabilities(newState)
        saveTheme(themeState)

        listeners.forEach {
            it.onStateChange(themeState)
        }
    }

    /**
     * Forces the toggles that depend on template availability/platform back
     * to a valid combination, since [state] may have come from before a
     * style/platform switch that no longer supports them (or from a cached
     * [ThemeState] predating a remote change) - the source of truth for what
     * gets persisted/exported, independent of whether the UI that produced
     * [state] already hid the corresponding toggle.
     */
    private fun clampToCapabilities(state: ThemeState): ThemeState {
        val capabilities = getTemplateCapabilities(state)
        // Either variant could be the one missing - a dark-only style must
        // resolve to dark, not just fall back to light like a light-only one.
        val isDark = when {
            state.isDark && capabilities.hasDark -> true
            !state.isDark && capabilities.hasLight -> false
            else -> capabilities.hasDark
        }

        return state.copy(
            // A ThemeState cached before this app version had `style` as an
            // uppercase enum name (e.g. "SOZA") - lowercasing here, the one
            // place ThemeState gets sanitized before anything downstream sees
            // it, keeps it matching TemplateStyle.id (always lowercase) for
            // the rest of the app, e.g. the style picker's label lookup.
            style = state.style.lowercase(),
            isDark = isDark,
            isAmoled = state.isAmoled && isDark,
            isGradient = state.isGradient && capabilities.hasGradient,
            isMonet = state.isMonet && isMonetAvailable(),
        )
    }
}