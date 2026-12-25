/*
 * Adapted from SimpMusic (https://github.com/maxrave-dev/SimpMusic)
 * Copyright (C) 2023-present maxrave-dev and contributors
 * GNU GPL v3.0 with additional terms under section 7. Modified for Liquid, 2026.
 */
package com.magickamy.liquid.simp

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.preferEndFirstIntrinsicSize
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.magickamy.liquid.BuildConfig
import com.maxrave.common.AppIdentity
import com.maxrave.data.di.loader.loadAllModules
import com.maxrave.ktorext.network.applyAppNetwork
import com.maxrave.logger.Logger
import com.maxrave.simpmusic.BuildKonfig
import com.maxrave.simpmusic.carlights.carLightsModule
import com.maxrave.simpmusic.di.viewModelModule
import com.maxrave.simpmusic.utils.NetworkFirstInterceptor
import com.maxrave.simpmusic.utils.SmallerArtworkInterceptor
import multiplatform.network.cmptoast.AppContext
import okhttp3.OkHttpClient
import okio.FileSystem
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.loadKoinModules
import org.koin.core.context.startKoin
import org.simpmusic.discord.configDiscord
import org.simpmusic.lastfm.configLastfm
import java.io.File

/** Koin must be ready at process start: Android can start SIMP's services without any screen. */
class LiquidFullApplication : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        Logger.enableFileLogging(File(filesDir, "logs").path)
        configLastfm(BuildKonfig.lastfmApiKey, BuildKonfig.lastfmSecret)
        configDiscord(BuildKonfig.discordClientId)
        startKoin {
            androidContext(this@LiquidFullApplication)
            loadAllModules(
                AppIdentity(
                    applicationId = BuildConfig.APPLICATION_ID,
                    versionName = BuildConfig.VERSION_NAME,
                    platform = "Android ${Build.VERSION.RELEASE}",
                    isDevBuild = BuildConfig.DEBUG,
                ),
            )
            loadKoinModules(viewModelModule)
            loadKoinModules(carLightsModule)
        }
        AppContext.apply { set(applicationContext) }
    }

    @OptIn(ExperimentalCoilApi::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        lateinit var loader: ImageLoader
        loader = ImageLoader.Builder(context)
            .components {
                add(SmallerArtworkInterceptor())
                add(NetworkFirstInterceptor { loader })
                add(OkHttpNetworkFetcherFactory(callFactory = { OkHttpClient.Builder().applyAppNetwork().build() }))
            }
            .diskCache(
                DiskCache.Builder()
                    .directory(FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "image_cache")
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build(),
            )
            .crossfade(true)
            .preferEndFirstIntrinsicSize(true)
            .build()
        return loader
    }
}
