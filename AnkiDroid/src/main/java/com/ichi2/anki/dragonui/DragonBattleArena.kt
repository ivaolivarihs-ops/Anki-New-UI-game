package com.ichi2.anki.dragonui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StudyTimerPill(
    durationSec: Int,
    remainingSec: Int,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    onSelectDuration: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val fraction = if (durationSec > 0) remainingSec.toFloat() / durationSec else 1f
    val ringColor = if (remainingSec == 0 && durationSec > 0) DragonColors.CountLearn else DragonColors.CountNew

    Row(
        modifier = Modifier
            .dragonGlassCard(radius = 999.dp)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color(0x3060A5FA),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = fraction * 360f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = if (durationSec == 0) "Off" else remainingSec.toString(),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Box {
            Text(
                text = if (durationSec == 0) "Off" else "${durationSec}s",
                color = DragonColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { expanded = true }
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                listOf(15, 30, 60, 0).forEach { sec ->
                    DropdownMenuItem(
                        text = { Text(if (sec == 0) "Off" else "${sec}s") },
                        onClick = {
                            onSelectDuration(sec)
                            expanded = false
                        }
                    )
                }
            }
        }

        Text(
            text = if (isPaused) "Resume" else "Pause",
            color = DragonColors.CountNew,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable(onClick = onTogglePause)
        )
    }
}

@Composable
fun DragonBattleArena(
    state: DragonUiState,
    onUpdateSettings: (Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSettings by remember { mutableStateOf(false) }
    val projectileProgress = remember { Animatable(1f) }
    val lastAttack = state.lastAttackEvent

    LaunchedEffect(lastAttack?.id) {
        if (lastAttack != null) {
            projectileProgress.snapTo(0f)
            projectileProgress.animateTo(1f, animationSpec = tween(360))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .dragonGlassCard(radius = 16.dp)
            .background(Color(0xFF060B1A))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Wins: ${state.battleWins}", color = DragonColors.HeroAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Dragon Magic Duel", color = DragonColors.TextSecondary, fontSize = 11.sp)
            Text(
                text = "Settings",
                color = DragonColors.CountNew,
                fontSize = 11.sp,
                modifier = Modifier.clickable { showSettings = true }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF070D1F), Color(0xFF0F1B38)))
                )
                val heroCenter = Offset(size.width * 0.22f, size.height * 0.56f)
                val enemyCenter = Offset(size.width * 0.78f, size.height * 0.36f)

                // Hero Dragon silhouette
                drawCircle(color = DragonColors.HeroOrange, radius = 26f, center = heroCenter)
                drawCircle(color = Color.White, radius = 4f, center = heroCenter + Offset(10f, -8f))

                // Enemy Wyrm silhouette
                drawCircle(color = DragonColors.EnemyPurple, radius = 28f, center = enemyCenter)
                drawCircle(color = Color.White, radius = 4f, center = enemyCenter + Offset(-10f, -8f))

                // Fireball projectile
                val p = projectileProgress.value
                if (lastAttack != null && p < 1f) {
                    val start = if (lastAttack.fromHero) heroCenter else enemyCenter
                    val end = if (lastAttack.fromHero) enemyCenter else heroCenter
                    val pos = Offset(
                        x = start.x + (end.x - start.x) * p,
                        y = start.y + (end.y - start.y) * p
                    )
                    drawCircle(
                        color = if (lastAttack.fromHero) DragonColors.HeroAmber else DragonColors.EnemyFuchsia,
                        radius = if (lastAttack.isCrit) 14f else 10f,
                        center = pos
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HpBarCard(
                    title = "Hero ${state.evolution.label}",
                    hp = state.heroHp,
                    maxHp = state.heroMaxHp,
                    barColor = DragonColors.HeroOrange,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                HpBarCard(
                    title = "Shadow Wyrm",
                    hp = state.enemyHp,
                    maxHp = state.enemyBaseHp,
                    barColor = DragonColors.EnemyPurple,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showSettings) {
        var reduced by remember { mutableStateOf(state.reducedEffects) }
        var sound by remember { mutableStateOf(state.soundEnabled) }
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Dragon Battle Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Reduced Particle Effects")
                        Switch(checked = reduced, onCheckedChange = { reduced = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Sound Effects")
                        Switch(checked = sound, onCheckedChange = { sound = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateSettings(reduced, sound)
                    showSettings = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HpBarCard(
    title: String,
    hp: Int,
    maxHp: Int,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xBF020617))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Text("$hp/$maxHp", color = DragonColors.TextPrimary, fontSize = 10.sp)
        }
        Spacer(modifier = Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = Color(0xFF1E293B)
        )
    }
}
