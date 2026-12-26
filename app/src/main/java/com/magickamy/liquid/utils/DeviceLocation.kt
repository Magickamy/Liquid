package com.magickamy.liquid.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal object DeviceLocation {
    /** Blocking; null without permission or a location provider. */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun find(context: Context): Triple<Float, Float, String?>? = runCatching {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = manager.getProviders(true)
        val provider = providers.firstOrNull { it == LocationManager.NETWORK_PROVIDER }
            ?: providers.firstOrNull { it == LocationManager.GPS_PROVIDER } ?: return null
        var location: android.location.Location? = null
        val done = CountDownLatch(1)
        LocationManagerCompat.getCurrentLocation(manager, provider,
            null as android.os.CancellationSignal?, { it.run() }) { location = it; done.countDown() }
        done.await(8, TimeUnit.SECONDS)
        val found = location ?: manager.getLastKnownLocation(provider) ?: return null
        val city = runCatching {
            Geocoder(context).getFromLocation(found.latitude, found.longitude, 1)?.firstOrNull()?.locality
        }.getOrNull()
        Triple(found.latitude.toFloat(), found.longitude.toFloat(), city)
    }.getOrNull()
}
