package com.ichi2.anki.dragonui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DragonDeckBrowserScreen(
    state: DragonUiState,
    onSyncClick: () -> Unit,
    onStudyDeck: (Long) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit
) {
    var showGoalDialog by remember { mutableStateOf(false) }

    val filteredDecks = remember(state.decks, state.activeFolder, state.searchQuery, state.sortMode) {
        state.decks
            .filter { d ->
                (state.activeFolder == null || d.folder == state.activeFolder) &&
                    (state.searchQuery.isBlank() ||
                        d.name.contains(state.searchQuery, ignoreCase = true) ||
                        d.folder.contains(state.searchQuery, ignoreCase = true))
            }
            .sortedWith(
                when (state.sortMode) {
                    "az" -> compareBy { it.name }
                    "fav" -> compareByDescending<DragonDeckItem> { it.isFavorite }.thenByDescending { it.dueCount }
                    else -> compareByDescending { it.dueCount + it.learnCount + it.newCount }
                }
            )
    }

    DragonTheme {
        Scaffold(
            containerColor = DragonColors.CanvasBg,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .dragonGlassCard(radius = 18.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "AnkiDroid Dragon",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = state.lastSyncMessage ?: "AnkiWeb Sync Ready",
                            color = DragonColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = onSyncClick,
                        enabled = !state.isSyncing,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = DragonColors.PrimaryBlue)
                    ) {
                        Text(if (state.isSyncing) "Syncing..." else "Sync")
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item {
                    DailyGoalAndDragonCard(
                        state = state,
                        onEditGoal = { showGoalDialog = true }
                    )
                }

                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Filter decks...", color = DragonColors.TextSecondary) },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (state.activeFolder != null) {
                    item {
                        TextButton(onClick = { onSelectFolder(null) }) {
                            Text("← All Decks / ${state.activeFolder}", color = DragonColors.CountNew)
                        }
                    }
                }

                val favorites = filteredDecks.filter { it.isFavorite }
                if (favorites.isNotEmpty()) {
                    item {
                        Text(
                            text = "STARRED DECKS",
                            color = DragonColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(favorites, key = { "fav_${it.id}" }) { deck ->
                        DeckGlassCard(
                            deck = deck,
                            onClick = { onStudyDeck(deck.id) },
                            onFolderClick = { onSelectFolder(deck.folder) },
                            onToggleFav = { onToggleFavorite(deck.id) }
                        )
                    }
                }

                item {
                    Text(
                        text = "DECKS (${filteredDecks.size})",
                        color = DragonColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                items(filteredDecks, key = { it.id }) { deck ->
                    DeckGlassCard(
                        deck = deck,
                        onClick = { onStudyDeck(deck.id) },
                        onFolderClick = { onSelectFolder(deck.folder) },
                        onToggleFav = { onToggleFavorite(deck.id) }
                    )
                }
            }
        }

        if (showGoalDialog) {
            var goalInput by remember { mutableStateOf(state.dailyGoal.toString()) }
            AlertDialog(
                onDismissRequest = { showGoalDialog = false },
                title = { Text("Edit Daily Card Goal") },
                text = {
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it.filter { ch -> ch.isDigit() } },
                        singleLine = true,
                        label = { Text("Cards per day") }
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        goalInput.toIntOrNull()?.let(onUpdateDailyGoal)
                        showGoalDialog = false
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun DailyGoalAndDragonCard(
    state: DragonUiState,
    onEditGoal: () -> Unit
) {
    val pct = (state.studiedToday.toFloat() / state.dailyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(targetValue = pct * 360f, animationSpec = tween(700), label = "goalRing")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .dragonGlassCard()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.size(88.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color(0x3060A5FA),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = DragonColors.RingGradient,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = "${(pct * 100).toInt()}%",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Level ${state.level} • ${state.evolution.label}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    text = "Edit goal",
                    color = DragonColors.CountNew,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable(onClick = onEditGoal)
                )
            }
            Text("${state.studiedToday} / ${state.dailyGoal} cards today", color = DragonColors.TextSecondary, fontSize = 12.sp)
            LinearProgressIndicator(
                progress = { (state.xp.toFloat() / state.xpToNext.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape),
                color = DragonColors.PrimaryBlue,
                trackColor = Color(0x2860A5FA)
            )
            Text("${state.xp} / ${state.xpToNext} XP • ${state.streakDays}-day streak", color = DragonColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun DeckGlassCard(
    deck: DragonDeckItem,
    onClick: () -> Unit,
    onFolderClick: () -> Unit,
    onToggleFav: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .dragonGlassCard(elevated = deck.hasSubdecks)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = deck.folder,
                color = DragonColors.CountNew,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onFolderClick)
            )
            Text(
                text = if (deck.isFavorite) "★" else "☆",
                color = if (deck.isFavorite) DragonColors.CountLearn else DragonColors.TextSecondary,
                fontSize = 18.sp,
                modifier = Modifier.clickable(onClick = onToggleFav)
            )
        }
        Text(
            text = deck.name,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            CountChip("New", deck.newCount, DragonColors.CountNew)
            CountChip("Learn", deck.learnCount, DragonColors.CountLearn)
            CountChip("Due", deck.dueCount, DragonColors.CountDue)
        }
    }
}

@Composable
private fun CountChip(label: String, count: Int, color: Color) {
    Column {
        Text(label, color = DragonColors.TextSecondary, fontSize = 10.sp)
        Text(count.toString(), color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}
