package com.magickamy.liquid.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.magickamy.liquid.audio.youtube.YouTubeMusicRepository
import com.magickamy.liquid.audio.youtube.YouTubeMusicSettings
import com.magickamy.liquid.screens.YouTubeMusicLoginDialog
import com.magickamy.liquid.ui.theme.Liqueed
import com.magickamy.liquid.ui.theme.liqueedSurface
import kotlinx.coroutines.launch

@Composable
fun YouTubePlayerSettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { YouTubeMusicRepository(context) }
    var signedIn by remember { mutableStateOf(repository.isSignedIn) }
    var showLogin by remember { mutableStateOf(false) }
    var quality by remember { mutableStateOf(YouTubeMusicSettings.audioQuality(context)) }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("YouTube Player", style = MaterialTheme.typography.headlineSmall)
        }

        Column(
            Modifier.fillMaxWidth().liqueedSurface(RoundedCornerShape(20.dp), Liqueed.Control).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("YouTube Music account", style = MaterialTheme.typography.titleMedium)
            Text(
                if (signedIn) "A YouTube Music session is stored encrypted on this device."
                else "Connect with Google inside the secure WebView to enable personal recommendations and your library.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            if (signedIn) {
                TextButton(onClick = {
                    scope.launch {
                        repository.disconnect()
                        signedIn = false
                    }
                }) { Text("Disconnect account") }
            } else {
                TextButton(onClick = { showLogin = true }) { Text("Connect YouTube Music") }
            }
        }

        Column(
            Modifier.fillMaxWidth().liqueedSurface(RoundedCornerShape(20.dp), Liqueed.Control).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Audio quality", style = MaterialTheme.typography.titleMedium)
            Text("Controls the audio format selected when Liquid resolves a track. Higher bitrates use more data.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            YouTubeMusicSettings.AudioQuality.entries.forEach { option ->
                val label = when (option) {
                    YouTubeMusicSettings.AudioQuality.AUTO -> "Auto · highest available"
                    YouTubeMusicSettings.AudioQuality.HIGH -> "High · highest bitrate"
                    YouTubeMusicSettings.AudioQuality.NORMAL -> "Normal · near 128 kbps"
                    YouTubeMusicSettings.AudioQuality.DATA_SAVER -> "Data saver · lowest bitrate"
                }
                TextButton(
                    onClick = {
                        quality = option
                        YouTubeMusicSettings.setAudioQuality(context, option)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        (if (quality == option) "●  " else "○  ") + label,
                        color = if (quality == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    if (showLogin) {
        YouTubeMusicLoginDialog(
            onDismiss = { showLogin = false },
            onCookieCaptured = repository::saveCookie,
            onConnected = {
                signedIn = true
                showLogin = false
            },
        )
    }
}
