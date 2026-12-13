package com.therxmv.telegramthemer.data.source

import com.therxmv.telegramthemer.domain.model.PromoConfig
import com.therxmv.telegramthemer.domain.source.PromoConfigSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

class PromoConfigDataSource(
    private val cacheFile: File,
    private val readBundled: () -> String,
) : PromoConfigSource {

    private val state by lazy { MutableStateFlow(readCached() ?: readDefault()) }

    override val config: StateFlow<PromoConfig> get() = state

    override fun save(body: String) {
        val downloaded = PromoConfig.parse(body) ?: return

        val tmp = File(cacheFile.path + ".tmp")
        tmp.writeText(body)
        tmp.renameTo(cacheFile)

        state.value = downloaded
    }

    private fun readCached(): PromoConfig? =
        runCatching { cacheFile.readText() }.getOrNull()?.let(PromoConfig::parse)

    private fun readDefault(): PromoConfig =
        requireNotNull(PromoConfig.parse(readBundled())) { "Bundled ${PromoConfig.FILE_NAME} is invalid" }
}
