package com.therxmv.telegramthemer.ui.base

import androidx.lifecycle.LifecycleOwner

abstract class BasePresenter<V> : Presenter<V> {

    @Volatile
    private var _view: V? = null
    val view: V get() = requireNotNull(_view)

    /** For work that can outlive the view, such as theme updates from a background thread. */
    protected val viewOrNull: V? get() = _view

    @Volatile
    private var _lifecycleOwner: LifecycleOwner? = null
    val lifecycleOwner: LifecycleOwner get() = requireNotNull(_lifecycleOwner)
    protected val lifecycleOwnerOrNull: LifecycleOwner? get() = _lifecycleOwner

    override fun attachView(view: V) {
        _view = view
        _lifecycleOwner = view as? LifecycleOwner
    }

    override fun detachView() {
        _lifecycleOwner = null
        _view = null
    }
}

private interface Presenter<V> {
    fun attachView(view: V)
    fun detachView()
}