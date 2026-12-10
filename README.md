# AnkiDroid Dragon UI (Kotlin + Jetpack Compose Overlay)

A modern **Blue Glass & Dragon Battle** UI layer for [ankidroid/Anki-Android](https://github.com/ankidroid/Anki-Android), inspired by `AnkiBattleDragon.ankiaddon`.

## Why Sync & Scheduling Stay 100% Identical
AnkiDroid separates its Android UI from Anki's core Rust backend (`rslib` via [ankidroid/Anki-Android-Backend](https://github.com/ankidroid/Anki-Android-Backend)).
- **Presentation Layer (This Repo):** Kotlin + Jetpack Compose (`com.ichi2.anki.dragonui`) renders the Blue Glass Deck Browser, Daily Goal Ring, XP/Level Companion, Weekly Activity, Study Timer, and Dragon Battle Arena.
- **Sync & Scheduling Layer (Unchanged):** Collection storage, FSRS/SM-2 scheduling, and **AnkiWeb Sync** continue to run through AnkiDroid's official `Collection` / `Backend` APIs. `DragonViewModel` only observes card rating events (`Again`, `Hard`, `Good`, `Easy`) without modifying scheduling data.

## How to Build & Download as an APK on GitHub
Because this package is a UI + CI overlay for AnkiDroid:
1. **Fork** [ankidroid/Anki-Android](https://github.com/ankidroid/Anki-Android) on GitHub and clone your fork locally.
2. **Apply this overlay** into your cloned `Anki-Android` directory:
   ```bash
   ./scripts/apply_to_ankidroid.sh /path/to/your/Anki-Android
   ```
3. **Wire the Compose screens** in your `DeckPicker` and `Reviewer` activities to `DragonDeckBrowserScreen(...)` and `DragonReviewerOverlay(...)` (passing your existing `sync()` and `answerCard(ease)` callbacks).
4. **Push to GitHub**:
   ```bash
   git add .
   git commit -m "feat: add AnkiDroid Dragon UI + APK build workflow"
   git push origin main
   ```
5. **Download the APK**: Open your GitHub repository → **Actions** tab → **Build AnkiDroid Dragon APK** → download the `AnkiDroid-Dragon-APK` artifact (`.apk` file) to install on your Android device.
