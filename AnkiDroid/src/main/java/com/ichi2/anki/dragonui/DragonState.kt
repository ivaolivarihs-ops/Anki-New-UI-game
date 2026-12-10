package com.ichi2.anki.dragonui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import kotlin.math.roundToInt
import kotlin.random.Random

enum class CardEase { AGAIN, HARD, GOOD, EASY }

enum class DragonEvolution(val label: String, val minLevel: Int, val bonusPct: Int) {
    HATCHLING("Hatchling", 1, 0),
    WHELP("Whelp", 5, 12),
    DRAKE("Drake", 15, 25),
    FIRE_DRAKE("Fire Drake", 30, 38),
    ELDER_DRAGON("Elder Dragon", 60, 50);

    companion object {
        fun forLevel(level: Int): DragonEvolution =
            entries.lastOrNull { level >= it.minLevel } ?: HATCHLING
    }
}

data class DragonDeckItem(
    val id: Long,
    val name: String,
    val folder: String,
    val isFavorite: Boolean,
    val hasSubdecks: Boolean,
    val newCount: Int,
    val learnCount: Int,
    val dueCount: Int
)

data class WeeklyActivityDay(
    val dayLabel: String,
    val dateLabel: String,
    val count: Int,
    val isToday: Boolean = false
)

data class BattleAttackEvent(
    val id: Long,
    val fromHero: Boolean,
    val damage: Int,
    val isCrit: Boolean
)

data class DragonUiState(
    val dailyGoal: Int = 250,
    val studiedToday: Int = 0,
    val level: Int = 1,
    val xp: Int = 0,
    val xpToNext: Int = 1000,
    val streakDays: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncMessage: String? = null,
    val activeFolder: String? = null,
    val searchQuery: String = "",
    val sortMode: String = "due",
    val decks: List<DragonDeckItem> = emptyList(),
    val weeklyActivity: List<WeeklyActivityDay> = emptyList(),
    val timerDurationSec: Int = 30,
    val timerRemainingSec: Int = 30,
    val timerPaused: Boolean = false,
    val reducedEffects: Boolean = false,
    val soundEnabled: Boolean = true,
    val heroBaseHp: Int = 100,
    val enemyBaseHp: Int = 100,
    val heroHp: Int = 100,
    val enemyHp: Int = 100,
    val battleWins: Int = 0,
    val lastAttackEvent: BattleAttackEvent? = null
) {
    val evolution: DragonEvolution get() = DragonEvolution.forLevel(level)
    val heroMaxHp: Int get() = heroBaseHp + evolution.bonusPct
}

/**
 * Pure presentation & gamification ViewModel.
 * Never alters AnkiDroid's Collection database, FSRS/SM-2 scheduling, or AnkiWeb sync.
 */
class DragonViewModel : ViewModel() {
    var uiState by mutableStateOf(DragonUiState())
        private set

    fun bindCollectionDecks(decks: List<DragonDeckItem>, studiedToday: Int, weekly: List<WeeklyActivityDay>) {
        uiState = uiState.copy(
            decks = decks,
            studiedToday = studiedToday,
            weeklyActivity = weekly,
            heroHp = uiState.heroMaxHp
        )
    }

    fun setSyncing(syncing: Boolean, message: String? = null) {
        uiState = uiState.copy(isSyncing = syncing, lastSyncMessage = message)
    }

    fun updateSearch(query: String) {
        uiState = uiState.copy(searchQuery = query)
    }

    fun updateSort(mode: String) {
        uiState = uiState.copy(sortMode = mode)
    }

    fun selectFolder(folder: String?) {
        uiState = uiState.copy(activeFolder = folder)
    }

    fun toggleFavorite(deckId: Long) {
        uiState = uiState.copy(
            decks = uiState.decks.map {
                if (it.id == deckId) it.copy(isFavorite = !it.isFavorite) else it
            }
        )
    }

    fun updateDailyGoal(goal: Int) {
        uiState = uiState.copy(dailyGoal = goal.coerceIn(10, 2000))
    }

    fun setTimerDuration(seconds: Int) {
        uiState = uiState.copy(timerDurationSec = seconds, timerRemainingSec = seconds, timerPaused = false)
    }

    fun toggleTimerPause() {
        uiState = uiState.copy(timerPaused = !uiState.timerPaused)
    }

    fun tickTimer() {
        val s = uiState
        if (s.timerDurationSec <= 0 || s.timerPaused || s.timerRemainingSec <= 0) return
        uiState = s.copy(timerRemainingSec = s.timerRemainingSec - 1)
    }

    fun resetTimerForNextCard() {
        uiState = uiState.copy(timerRemainingSec = uiState.timerDurationSec)
    }

    fun updateBattleSettings(reducedEffects: Boolean, soundEnabled: Boolean) {
        uiState = uiState.copy(reducedEffects = reducedEffects, soundEnabled = soundEnabled)
    }

    /**
     * Read-only observer called AFTER AnkiDroid's Backend/Collection processes the card answer.
     */
    fun onCardAnswered(ease: CardEase) {
        val s = uiState
        val evo = s.evolution
        val multiplier = 1f + (evo.bonusPct / 100f)

        if (ease == CardEase.AGAIN) {
            val enemyDmg = 12
            val nextHeroHp = (s.heroHp - enemyDmg).coerceAtLeast(0)
            val revivedHp = if (nextHeroHp == 0) s.heroMaxHp else nextHeroHp
            uiState = s.copy(
                heroHp = revivedHp,
                lastAttackEvent = BattleAttackEvent(System.nanoTime(), fromHero = false, damage = enemyDmg, isCrit = false),
                timerRemainingSec = s.timerDurationSec
            )
            return
        }

        val baseDmg = when (ease) {
            CardEase.HARD -> 7
            CardEase.GOOD -> 10
            CardEase.EASY -> 14
            CardEase.AGAIN -> 0
        }
        val isCrit = Random.nextFloat() < 0.20f
        val dmg = (baseDmg * multiplier * if (isCrit) 1.5f else 1f).roundToInt()

        var nextEnemyHp = (s.enemyHp - dmg).coerceAtLeast(0)
        var nextWins = s.battleWins
        var bonusXp = if (ease == CardEase.EASY) 25 else 15

        if (nextEnemyHp == 0) {
            nextWins += 1
            bonusXp += 50
            nextEnemyHp = s.enemyBaseHp
        }

        var nextXp = s.xp + bonusXp
        var nextLevel = s.level
        while (nextXp >= s.xpToNext) {
            nextXp -= s.xpToNext
            nextLevel += 1
        }

        uiState = s.copy(
            studiedToday = s.studiedToday + 1,
            xp = nextXp,
            level = nextLevel,
            enemyHp = nextEnemyHp,
            battleWins = nextWins,
            lastAttackEvent = BattleAttackEvent(System.nanoTime(), fromHero = true, damage = dmg, isCrit = isCrit),
            timerRemainingSec = s.timerDurationSec
        )
    }
}
