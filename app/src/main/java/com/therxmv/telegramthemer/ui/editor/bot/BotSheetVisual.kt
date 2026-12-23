package com.therxmv.telegramthemer.ui.editor.bot

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import com.therxmv.telegramthemer.R
import com.therxmv.telegramthemer.domain.model.BotSheetCase

/**
 * The looping picture above the sheet's title, or its still version when the user turned animations off.
 */
class BotSheetVisual(case: BotSheetCase) {

    @DrawableRes
    private val animationRes: Int

    @DrawableRes
    private val stillRes: Int

    private var animation: AnimatedVectorDrawable? = null

    private val loop = object : Animatable2.AnimationCallback() {
        override fun onAnimationEnd(drawable: Drawable) {
            animation?.start()
        }
    }

    init {
        val (animated, still) = when (case) {
            BotSheetCase.PHOTO -> R.drawable.bot_visual_photo to R.drawable.bot_visual_photo_still
            BotSheetCase.IOS_EXPORT -> R.drawable.bot_visual_ios_export to R.drawable.bot_visual_ios_export_still
            BotSheetCase.ADVANCED -> R.drawable.bot_visual_advanced to R.drawable.bot_visual_advanced_still
            BotSheetCase.PROMO -> R.drawable.bot_visual_promo to R.drawable.bot_visual_promo_still
            BotSheetCase.CLEAR -> R.drawable.bot_visual_clear to R.drawable.bot_visual_clear_still
            BotSheetCase.DUO -> R.drawable.bot_visual_duo to R.drawable.bot_visual_duo_still
        }
        animationRes = animated
        stillRes = still
    }

    fun show(view: ImageView) {
        stop()

        val context = view.context
        // With animations off the animation would end at once, on its empty first frame, and restart forever.
        if (!context.areAnimationsEnabled()) {
            view.setImageDrawable(AppCompatResources.getDrawable(context, stillRes))
            return
        }

        animation = (context.getDrawable(animationRes) as AnimatedVectorDrawable).also {
            view.setImageDrawable(it)
            it.registerAnimationCallback(loop)
            it.start()
        }
    }

    fun stop() {
        animation?.unregisterAnimationCallback(loop)
        animation?.stop()
        animation = null
    }

    private fun Context.areAnimationsEnabled() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }
}
