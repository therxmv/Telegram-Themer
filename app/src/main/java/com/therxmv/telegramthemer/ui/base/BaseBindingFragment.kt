package com.therxmv.telegramthemer.ui.base

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding
import dagger.android.support.DaggerFragment

abstract class BaseBindingFragment<B: ViewBinding> : DaggerFragment() {

    private var _binding: B? = null
    protected val binding: B get() = requireNotNull(_binding)

    protected fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> B,
    ): View {
        _binding = bindingInflater(inflater, container, false)
        return binding.root
    }

    /**
     * Runs [action] on the main thread, or drops it when the view is gone by then: theme updates come from a
     * background thread and can arrive while the screen is being recreated.
     */
    protected fun runOnUiThreadWithView(action: () -> Unit) {
        activity?.runOnUiThread {
            if (_binding != null) action()
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}