package com.magickamy.liquid.simp

import androidx.compose.runtime.Composable
import com.magickamy.liquid.audio.AudioPlayerViewModel
import com.magickamy.liquid.screens.SimpSection

@Composable
fun SimpEntry(audioPlayer: AudioPlayerViewModel, onOpenPlayer: () -> Unit) {
    SimpSection(audioPlayer = audioPlayer, onOpenPlayer = onOpenPlayer)
}
