package com.magickamy.liquid.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.magickamy.liquid.utils.Forecast
import com.magickamy.liquid.utils.WeatherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WeatherScreen() {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) WeatherRepository.useGps(context)
    }
    val forecast by produceState<Forecast?>(null, WeatherRepository.changes) {
        value = withContext(Dispatchers.IO) { WeatherRepository.forecast(context) }
    }
    LazyColumn(Modifier.fillMaxSize().systemBarsPadding(), contentPadding = PaddingValues(32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text(forecast?.city ?: "…", style = MaterialTheme.typography.headlineMedium)
            Button(onClick = { ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }) {
                Text("Use my location / موقعیت من")
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                items(forecast?.hours.orEmpty()) {
                    Text(it, Modifier.clickable {}.padding(8.dp))
                }
            }
        }
        items(forecast?.days.orEmpty()) {
            Text(it, Modifier.fillMaxWidth().clickable {}.padding(8.dp))
        }
    }
}
