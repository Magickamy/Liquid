package com.magickamy.liquid.simp

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.magickamy.liquid.audio.AudioPlayerViewModel

/** Full edition: the SIMP tab opens the complete SimpMusic-based environment. */
@Composable
@Suppress("UNUSED_PARAMETER")
fun SimpEntry(audioPlayer: AudioPlayerViewModel, onOpenPlayer: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SIMP", style = MaterialTheme.typography.headlineSmall)
        Text("Based on SimpMusic by maxrave-dev", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { context.startActivity(Intent(context, SimpActivity::class.java)) }) {
            Text("Open SIMP")
        }
    }
}
