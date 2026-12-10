package com.ichi2.anki.dragonui

import android.app.Activity
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.recyclerview.widget.RecyclerView

/**
 * Direct entry-point bridge called from AnkiDroid's DeckPicker and Reviewer.
 * Keeps Collection, Scheduling, and AnkiWeb Sync 100% untouched.
 */
object DragonActivityBridge {
    val sharedViewModel: DragonViewModel by lazy { DragonViewModel() }

    @JvmStatic
    fun attachDeckPicker(activity: Activity) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        root.post {
            if (root.findViewWithTag<View>("dragon_deck_overlay") != null) {
                syncDecksFromUi(root)
                return@post
            }

            // Poll briefly after startup so async DeckPicker deck loading is captured
            listOf(150L, 500L, 1200L, 2500L).forEach { delayMs ->
                root.postDelayed({ syncDecksFromUi(root) }, delayMs)
            }

            val composeView = ComposeView(activity).apply {
                tag = "dragon_deck_overlay"
                elevation = 100f
                setContent {
                    var overlayVisible by remember { mutableStateOf(true) }
                    if (overlayVisible) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            DragonDeckBrowserScreen(
                                state = sharedViewModel.uiState,
                                onSyncClick = { triggerRealSync(activity, root) },
                                onStudyDeck = { deckId -> clickRealDeck(root, deckId) },
                                onToggleFavorite = { sharedViewModel.toggleFavorite(it) },
                                onSearchChange = { sharedViewModel.updateSearch(it) },
                                onSelectFolder = { sharedViewModel.selectFolder(it) },
                                onUpdateDailyGoal = { sharedViewModel.updateDailyGoal(it) }
                            )
                            TextButton(
                                onClick = { overlayVisible = false },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                            ) {
                                Text("Classic Menu", color = DragonColors.CountNew)
                            }
                        }
                    }
                }
            }

            root.addView(
                composeView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            composeView.bringToFront()
        }
    }

    @JvmStatic
    fun attachReviewer(activity: Activity) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        root.post {
            if (root.findViewWithTag<View>("dragon_reviewer_overlay") != null) return@post

            val firstChild = root.getChildAt(0)
            firstChild?.setPadding(
                firstChild.paddingLeft,
                (225 * activity.resources.displayMetrics.density).toInt(),
                firstChild.paddingRight,
                firstChild.paddingBottom
            )

            val composeView = ComposeView(activity).apply {
                tag = "dragon_reviewer_overlay"
                elevation = 100f
                setContent {
                    DragonReviewerOverlay(
                        deckTitle = activity.title?.toString() ?: "Study",
                        viewModel = sharedViewModel,
                        onBackClick = { activity.finish() }
                    )
                }
            }

            root.addView(
                composeView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP
                )
            )
            composeView.bringToFront()

            root.postDelayed({ hookEaseButtons(activity, root) }, 400)
        }
    }

    @JvmStatic
    fun notifyCardAnswered(easeIndex: Int) {
        val ease = when (easeIndex) {
            0 -> CardEase.AGAIN
            1 -> CardEase.HARD
            2 -> CardEase.GOOD
            else -> CardEase.EASY
        }
        sharedViewModel.onCardAnswered(ease)
    }

    private fun hookEaseButtons(activity: Activity, root: ViewGroup) {
        val pkg = activity.packageName
        val map = listOf(
            "flashcard_layout_ease1" to CardEase.AGAIN,
            "flashcard_layout_ease2" to CardEase.HARD,
            "flashcard_layout_ease3" to CardEase.GOOD,
            "flashcard_layout_ease4" to CardEase.EASY
        )
        map.forEach { (idName, ease) ->
            val resId = activity.resources.getIdentifier(idName, "id", pkg)
            if (resId != 0) {
                root.findViewById<View>(resId)?.setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP) {
                        sharedViewModel.onCardAnswered(ease)
                    }
                    false
                }
            }
        }
    }

    private fun syncDecksFromUi(root: ViewGroup) {
        val rv = findRecyclerView(root) ?: return
        val items = mutableListOf<DragonDeckItem>()
        for (i in 0 until rv.childCount) {
            val row = rv.getChildAt(i)
            val texts = collectTexts(row)
            if (texts.isNotEmpty()) {
                val name = texts.first()
                val nums = texts.drop(1).mapNotNull { it.toIntOrNull() }
                items.add(
                    DragonDeckItem(
                        id = i.toLong(),
                        name = name,
                        folder = name.substringBefore("::", "Collection"),
                        isFavorite = false,
                        hasSubdecks = name.contains("::"),
                        newCount = nums.getOrElse(0) { 0 },
                        learnCount = nums.getOrElse(1) { 0 },
                        dueCount = nums.getOrElse(2) { 0 }
                    )
                )
            }
        }
        if (items.isNotEmpty()) {
            sharedViewModel.bindCollectionDecks(
                items,
                sharedViewModel.uiState.studiedToday,
                sharedViewModel.uiState.weeklyActivity
            )
        }
    }

    private fun clickRealDeck(root: ViewGroup, deckId: Long) {
        val rv = findRecyclerView(root) ?: return
        rv.getChildAt(deckId.toInt())?.performClick()
    }

    private fun triggerRealSync(activity: Activity, root: ViewGroup) {
        sharedViewModel.setSyncing(true, "Syncing via AnkiWeb...")
        try {
            val method = activity.javaClass.methods.firstOrNull {
                it.name == "sync" && it.parameterCount == 0
            }
            if (method != null) {
                method.invoke(activity)
            } else {
                val syncId = activity.resources.getIdentifier("action_sync", "id", activity.packageName)
                if (syncId != 0) root.findViewById<View>(syncId)?.performClick()
            }
        } catch (_: Throwable) {
        }
        root.postDelayed({ sharedViewModel.setSyncing(false, "AnkiWeb Sync Ready") }, 1500)
    }

    private fun findRecyclerView(view: View): RecyclerView? {
        if (view is RecyclerView && view.tag != "dragon_deck_overlay") return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findRecyclerView(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun collectTexts(view: View): List<String> {
        val out = mutableListOf<String>()
        if (view is TextView && !view.text.isNullOrBlank()) out.add(view.text.toString())
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) out.addAll(collectTexts(view.getChildAt(i)))
        }
        return out
    }
}
