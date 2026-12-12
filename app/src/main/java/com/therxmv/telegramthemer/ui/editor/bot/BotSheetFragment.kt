package com.therxmv.telegramthemer.ui.editor.bot

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.therxmv.telegramthemer.databinding.FragmentBotSheetBinding
import com.therxmv.telegramthemer.domain.model.BotSheetCase
import com.therxmv.telegramthemer.ui.base.BaseBindingBottomSheetFragment

class BotSheetFragment : BaseBindingBottomSheetFragment<FragmentBotSheetBinding>() {

    companion object {
        const val TAG = "BotSheetFragment"

        private const val CASE_KEY = "Case"
        private const val TITLE_KEY = "Title"
        private const val TEXT_KEY = "Text"

        fun createInstance(case: BotSheetCase, title: String, text: String) = BotSheetFragment().apply {
            arguments = Bundle().apply {
                putString(CASE_KEY, case.name)
                putString(TITLE_KEY, title)
                putString(TEXT_KEY, text)
            }
        }
    }

    private val case by lazy { BotSheetCase.valueOf(requireNotNull(requireArguments().getString(CASE_KEY))) }
    private val visual by lazy { BotSheetVisual(case) }
    private val listener get() = activity as? BotSheetListener

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ) = onCreateView(inflater, container, FragmentBotSheetBinding::inflate)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.title.text = requireArguments().getString(TITLE_KEY)
        binding.text.text = requireArguments().getString(TEXT_KEY)
        binding.openButton.setOnClickListener {
            dismiss()
            listener?.onBotSheetOpenTelegram(case)
        }
        binding.notNowButton.setOnClickListener { dialog.cancel() }
    }

    override fun onStart() {
        super.onStart()
        // The sheet isn't draggable, so a collapsed one could hide its buttons for good.
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        visual.show(binding.visual)
    }

    override fun onStop() {
        visual.stop()
        super.onStop()
    }

    // Back, a tap outside and "Not now" all cancel the dialog; rotation only dismisses it.
    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        listener?.onBotSheetDeclined(case)
    }
}
