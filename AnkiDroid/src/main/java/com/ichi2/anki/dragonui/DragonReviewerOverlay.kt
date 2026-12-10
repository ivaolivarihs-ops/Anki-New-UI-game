package com.ichi2.anki.dragonui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Drop-in Compose header placed above AnkiDroid's Reviewer WebView.
 * Scheduling & AnkiWeb sync remain untouched in AnkiDroid's Reviewer / Backend.
 */
@Composable
fun DragonReviewerOverlay(
    deckTitle: String,
    viewModel: DragonViewModel,
    onBackClick: () -> Unit
) {
    val state = viewModel.uiState

    LaunchedEffect(state.timerDurationSec, state.timerPaused) {
        while (true) {
            delay(1000L)
            viewModel.tickTimer()
        }
    }

    DragonTheme {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBackClick) {
                    Text("← Decks", color = DragonColors.CountNew)
                }
                Text(
                    text = deckTitle,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                StudyTimerPill(
                    durationSec = state.timerDurationSec,
                    remainingSec = state.timerRemainingSec,
                    isPaused = state.timerPaused,
                    onTogglePause = { viewModel.toggleTimerPause() },
                    onSelectDuration = { viewModel.setTimerDuration(it) }
                )
            }

            DragonBattleArena(
                state = state,
                onUpdateSettings = { reduced, sound ->
                    viewModel.updateBattleSettings(reduced, sound)
                }
            )
        }
    }
}
