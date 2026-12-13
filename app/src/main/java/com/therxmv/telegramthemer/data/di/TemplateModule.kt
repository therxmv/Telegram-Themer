package com.therxmv.telegramthemer.data.di

import android.content.Context
import com.therxmv.telegramthemer.data.source.PromoConfigDataSource
import com.therxmv.telegramthemer.data.source.TemplateLocalDataSource
import com.therxmv.telegramthemer.data.source.TemplateRemoteDataSource
import com.therxmv.telegramthemer.domain.model.PromoConfig
import com.therxmv.telegramthemer.domain.source.PromoConfigSource
import com.therxmv.telegramthemer.domain.source.TemplateLocalSource
import com.therxmv.telegramthemer.domain.source.TemplateRemoteSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
abstract class TemplateModule {

    @Singleton
    @Binds
    abstract fun bindsTemplateRemoteSource(source: TemplateRemoteDataSource): TemplateRemoteSource

    @Singleton
    @Binds
    abstract fun bindsTemplateLocalSource(source: TemplateLocalDataSource): TemplateLocalSource

    companion object {
        @Provides
        @Singleton
        fun providesOkHttpClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()

        @Provides
        @Singleton
        fun providesPromoConfigSource(context: Context): PromoConfigSource =
            PromoConfigDataSource(
                cacheFile = File(context.filesDir, PromoConfig.FILE_NAME),
                readBundled = { context.assets.open(PromoConfig.FILE_NAME).bufferedReader().use { it.readText() } },
            )
    }
}
