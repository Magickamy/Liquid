/*
 * Adapted from SimpMusic (https://github.com/maxrave-dev/SimpMusic)
 * Copyright (C) 2023-present maxrave-dev and contributors
 * GNU GPL v3.0 with additional terms under section 7. Modified for Liquid, 2026.
 */
package com.magickamy.liquid.simp

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import com.eygraber.uri.toKmpUriOrNull
import com.maxrave.common.SELECTED_LANGUAGE
import com.maxrave.domain.data.model.intent.GenericIntent
import com.maxrave.domain.mediaservice.handler.MediaPlayerHandler
import com.maxrave.media3.di.setServiceActivitySession
import com.maxrave.media3.di.startService
import com.maxrave.simpmusic.App
import com.maxrave.simpmusic.utils.VersionManager
import com.maxrave.simpmusic.viewModel.SharedViewModel
import org.koin.android.ext.android.inject
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.util.Locale

class SimpActivity : AppCompatActivity() {
    private val viewModel: SharedViewModel by inject()
    private val player: MediaPlayerHandler by inject()
    private var bound = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            setServiceActivitySession(this@SimpActivity, SimpActivity::class.java, service)
        }

        override fun onServiceDisconnected(name: ComponentName?) = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadKoinModules(module { single<AppCompatActivity> { this@SimpActivity } })
        VersionManager.initialize()
        if (viewModel.getString(SELECTED_LANGUAGE) == null) {
            viewModel.putString(SELECTED_LANGUAGE, Locale.getDefault().toLanguageTag())
            viewModel.putString("location", Locale.getDefault().country.ifBlank { "US" })
        }
        player.pushPlayerError = { }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        forwardIntent(intent)
        viewModel.checkIsRestoring()
        viewModel.getLocation()
        enableEdgeToEdge()
        setContent { App(viewModel) }
    }

    override fun onStart() {
        super.onStart()
        startService(this, connection)
        bound = true
        viewModel.isServiceRunning = true
        viewModel.runSmartDownloadsIfDue()
        viewModel.runPlaylistUpdatesIfDue()
    }

    override fun onStop() {
        super.onStop()
        if (bound) {
            runCatching { unbindService(connection) }
            bound = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        forwardIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        viewModel.activityRecreate()
    }

    private fun forwardIntent(intent: Intent) {
        val data = (intent.data ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.toUri())?.toKmpUriOrNull() ?: return
        viewModel.setIntent(GenericIntent(action = intent.action, data = data, type = intent.type))
    }
}
