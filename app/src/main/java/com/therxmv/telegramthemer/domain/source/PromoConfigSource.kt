package com.therxmv.telegramthemer.domain.source

import com.therxmv.telegramthemer.domain.model.PromoConfig
import kotlinx.coroutines.flow.StateFlow

interface PromoConfigSource {
    val config: StateFlow<PromoConfig>

    /** Caches a downloaded `promo.json` and starts using it; an invalid [body] changes nothing. */
    fun save(body: String)
}
