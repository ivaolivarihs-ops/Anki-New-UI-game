package com.ichi2.anki.dragonui

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.recyclerview.widget.RecyclerView

/**
 * Automatically hooks Dragon UI into AnkiDroid's DeckPicker and Reviewer
 * without modifying upstream Kotlin source files or breaking AnkiWeb Sync.
 */
class DragonUiInitProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context?.applicationContext as? Application ?: return false
        val sharedVm = DragonViewModel()
        app.registerActivityLifecycleCallbacks(DragonLifecycleHooks(sharedVm))
        return true
    }

    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(u: Uri): String? = null
    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0
}

private class DragonLifecycleHooks(
    private val vm: DragonViewModel
) : Application.ActivityLifecycleCallbacks {

    override fun onActivityResumed(activity: Activity) {
        when (activity.javaClass.simpleName) {
            "DeckPicker" -> attachDeckOverlay(activity)
            "Reviewer" -> attachReviewerOverlay(activity)
        }
    }

    private fun attachDeckOverlay(activity: Activity) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (root.findViewWithTag<View>("dragon_deck_overlay") != null) {
            syncDecksFromUi(root)
            return
        }

        // Give RecyclerView a moment to populate, then mirror decks into DragonViewModel
        root.postDelayed({ syncDecksFromUi(root) }, 350)

        val composeView = ComposeView(activity).apply {
            tag = "dragon_deck_overlay"
            setContent {
                var overlayVisible by remember { mutableStateOf(true) }
                if (overlayVisible) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        DragonDeckBrowserScreen(
                            state = vm.uiState,
                            onSyncClick = { triggerRealSync(activity, root) },
                            onStudyDeck = { deckId -> clickRealDeck(root, deckId) },
                            onToggleFavorite = { vm.toggleFavorite(it) },
                            onSearchChange = { vm.updateSearch(it) },
                            onSelectFolder = { vm.selectFolder(it) },
                            onUpdateDailyGoal = { vm.updateDailyGoal(it) }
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
    }

    private fun attachReviewerOverlay(activity: Activity) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (root.findViewWithTag<View>("dragon_reviewer_overlay") != null) return

        // Reserve top space so the flashcard WebView sits cleanly below the Dragon Battle Arena
        val firstChild = root.getChildAt(0)
        firstChild?.setPadding(
            firstChild.paddingLeft,
            (225 * activity.resources.displayMetrics.density).toInt(),
            firstChild.paddingRight,
            firstChild.paddingBottom
        )

        val composeView = ComposeView(activity).apply {
            tag = "dragon_reviewer_overlay"
            setContent {
                DragonReviewerOverlay(
                    deckTitle = activity.title?.toString() ?: "Study",
                    viewModel = vm,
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

        // Hook AnkiDroid's 4 ease buttons (read-only) to trigger Dragon Battle attacks
        root.postDelayed({ hookEaseButtons(activity, root) }, 400)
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
                    if (event.action == android.view.MotionEvent.ACTION_UP) {
                        vm.onCardAnswered(ease)
                    }
                    false // Do NOT consume event; let AnkiDroid's Reviewer answer the card normally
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
            vm.bindCollectionDecks(items, vm.uiState.studiedToday, vm.uiState.weeklyActivity)
        }
    }

    private fun clickRealDeck(root: ViewGroup, deckId: Long) {
        val rv = findRecyclerView(root) ?: return
        rv.getChildAt(deckId.toInt())?.performClick()
    }

    private fun triggerRealSync(activity: Activity, root: ViewGroup) {
        vm.setSyncing(true, "Syncing via AnkiWeb...")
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
        root.postDelayed({ vm.setSyncing(false, "AnkiWeb Sync Ready") }, 1500)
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

    override fun onActivityCreated(a: Activity, b: Bundle?) {}
    override fun onActivityStarted(a: Activity) {}
    override fun onActivityPaused(a: Activity) {}
    override fun onActivityStopped(a: Activity) {}
    override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
    override fun onActivityDestroyed(a: Activity) {}
}
