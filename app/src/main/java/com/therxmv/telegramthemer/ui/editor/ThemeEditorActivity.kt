package com.therxmv.telegramthemer.ui.editor

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.WindowInsets
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupWithNavController
import com.google.android.play.core.review.ReviewManager
import com.therxmv.telegramthemer.BuildConfig
import com.therxmv.telegramthemer.R
import com.therxmv.telegramthemer.databinding.ActivityThemeEditorBinding
import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.domain.model.PromoConfig
import com.therxmv.telegramthemer.ui.base.BaseBindingActivity
import com.therxmv.telegramthemer.ui.editor.advanced.AdvancedThemeEditFragment
import com.therxmv.telegramthemer.ui.editor.bot.BotSheetFragment
import com.therxmv.telegramthemer.ui.editor.bot.BotSheetListener
import com.therxmv.telegramthemer.ui.editor.help.HelpDialogFragment
import com.therxmv.telegramthemer.ui.editor.picker.ColorPickerBottomSheetFragment
import com.therxmv.telegramthemer.ui.editor.picker.ColorPickerSubscriber
import java.io.File
import javax.inject.Inject

class ThemeEditorActivity : BaseBindingActivity<ActivityThemeEditorBinding>(),
    ThemeEditorContract.View,
    ColorPickerSubscriber,
    BotSheetListener {

    companion object {
        private const val TELEGRAM_PACKAGE = "org.telegram.messenger"
        private const val TELEGRAM_WEB_PACKAGE = "org.telegram.messenger.web"
        private const val SESSION_KEY = "Session"
    }

    @Inject
    lateinit var presenter: ThemeEditorContract.Presenter

    @Inject
    lateinit var reviewManager: ReviewManager

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(ActivityThemeEditorBinding::inflate)
        splashScreen.setKeepOnScreenCondition { !presenter.areTemplatesReady }
        handleEdgeToEdge()
        presenter.restoreSession(savedInstanceState?.getString(SESSION_KEY))
        presenter.attachView(this@ThemeEditorActivity)
        setUpActionBar()
    }

    override fun onStart() {
        super.onStart()
        presenter.onStart()
    }

    override fun onStop() {
        presenter.onStop()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SESSION_KEY, presenter.saveSession())
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.action_bar_menu, menu)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem) = when (item.itemId) {
        R.id.action_help -> {
            val navHost = binding.navHostFragment.getFragment<NavHostFragment>()
            val isAdvancedFragment = navHost.childFragmentManager.fragments.first() is AdvancedThemeEditFragment
            HelpDialogFragment
                .createInstance(isAdvancedFragment)
                .show(supportFragmentManager, "HelpDialogFragment")

            true
        }

        else -> {
            super.onOptionsItemSelected(item)
        }
    }

    override fun onDestroy() {
        presenter.detachView()
        super.onDestroy()
    }

    private fun setUpActionBar() {
        val toolbar = binding.mainToolbar
        setSupportActionBar(toolbar)

        val navController = binding.navHostFragment.getFragment<NavHostFragment>().navController
        val appBarConfiguration = AppBarConfiguration(navController.graph)
        toolbar.setupWithNavController(navController, appBarConfiguration)
    }

    private fun handleEdgeToEdge() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return

        binding.layout.setOnApplyWindowInsetsListener { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )

            view.updatePadding(
                left = insets.left,
                right = insets.right,
                top = insets.top,
                bottom = insets.bottom
            )

            WindowInsets.CONSUMED
        }
    }

    override fun openColorPicker(currentColor: Int) {
        ColorPickerBottomSheetFragment
            .createInstance(currentColor)
            .show(supportFragmentManager, "ColorPickerBottomSheetFragment")
    }

    override fun onColorChanged(color: Int) {
        presenter.onColorChanged(color)
    }

    override fun onColorPickerClosed() {
        presenter.onColorPickerClosed()
    }

    override fun shareThemeFile(file: File) {
        val themeUri = FileProvider.getUriForFile(
            applicationContext,
            BuildConfig.APPLICATION_ID + ".provider",
            file,
        )
        val telegramPackage = getTelegramPackageIfExists()

        val intent = Intent(Intent.ACTION_SEND).apply {
            telegramPackage?.let { `package` = it }

            type = "*/*"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(Intent.EXTRA_STREAM, themeUri)
            putExtra(
                Intent.EXTRA_TEXT,
                presenter.getShareDescription()
            )
        }
        val intentToStart = intent.takeIf { telegramPackage != null }
            ?: Intent.createChooser(intent, file.name)

        intentToStart.grantUriPermissions(themeUri)

        try {
            startActivity(intentToStart)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, getString(R.string.something_went_wrong), Toast.LENGTH_LONG).show()
        }
    }

    override fun requestInAppReview() {
        val request = reviewManager.requestReviewFlow()
        request.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                reviewManager.launchReviewFlow(this, task.result)
            }
        }
    }

    override fun openAdvancedEditor() {
        val navController = binding.navHostFragment.getFragment<NavHostFragment>().navController
        if (navController.currentDestination?.id != R.id.simpleThemeEditFragment) return

        navController.navigate(R.id.action_simpleThemeEditFragment_to_advancedThemeEditFragment)
    }

    override val isBotSheetOpen: Boolean
        get() = supportFragmentManager.findFragmentByTag(BotSheetFragment.TAG) != null

    override fun showBotSheet(case: BotSheetCase, content: PromoConfig.Case): Boolean {
        val fragmentManager = supportFragmentManager
        if (fragmentManager.isStateSaved || fragmentManager.fragments.any { it is DialogFragment }) return false

        val language = getString(R.string.bot_sheet_language)
        BotSheetFragment
            .createInstance(case, content.titleIn(language), content.textIn(language))
            .show(fragmentManager, BotSheetFragment.TAG)
        fragmentManager.executePendingTransactions()

        return true
    }

    override fun onBotSheetOpenTelegram(case: BotSheetCase) {
        presenter.onBotSheetOpenTelegram(case)
    }

    override fun onBotSheetDeclined(case: BotSheetCase) {
        presenter.onBotSheetDeclined(case)
    }

    override fun openTelegram(link: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val telegramIntent = getTelegramPackageIfExists()?.let { Intent(intent).setPackage(it) }

        val isOpened = listOfNotNull(telegramIntent, intent).any {
            runCatching { startActivity(it) }.isSuccess
        }
        if (!isOpened) {
            Toast.makeText(this, getString(R.string.something_went_wrong), Toast.LENGTH_LONG).show()
        }
    }

    private fun getTelegramPackageIfExists(): String? {
        val takeIfInstalled: String.() -> String? = {
            this.takeIf {
                packageManager.getLaunchIntentForPackage(it) != null
            }
        }

        return TELEGRAM_PACKAGE.takeIfInstalled() ?: TELEGRAM_WEB_PACKAGE.takeIfInstalled()
    }

    private fun Intent.grantUriPermissions(uri: Uri) {
        val intentHandlers = packageManager.queryIntentActivities(
            this,
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        for (handler in intentHandlers) {
            val packageName = handler.activityInfo.packageName
            grantUriPermission(
                packageName,
                uri,
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }
}