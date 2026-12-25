/*
 * SimpMusic - https://github.com/maxrave-dev/SimpMusic
 * Copyright (C) 2023-present maxrave-dev and contributors
 *
 * Licensed under the GNU General Public License v3.0 with additional terms
 * under section 7 (see the LICENSE file).
 *
 * Liquid adaptation: the upstream extractor calls this hook so every downloader
 * can share one network policy. Liquid does not currently expose app-level
 * proxy/DoH preferences, so this adapter preserves Android's system proxy/DNS
 * behavior and applies bounded timeouts instead of importing SimpMusic's
 * separate DataStore network settings.
 */

package com.maxrave.ktorext.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

fun OkHttpClient.Builder.applyAppNetwork(): OkHttpClient.Builder =
    connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
