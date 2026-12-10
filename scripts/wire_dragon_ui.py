#!/usr/bin/env python3
import os
import re
import sys

def find_file(root, filename):
    for dirpath, _, filenames in os.walk(root):
        if filename in filenames:
            return os.path.join(dirpath, filename)
    return None

def inject_after_super_oncreate(path, call_stmt):
    with open(path, "r", encoding="utf-8") as f:
        text = f.read()
    if call_stmt in text:
        print(f"Already wired: {path}")
        return
    pattern = re.compile(r"(super\.onCreate\s*\([^\)]*\))")
    m = pattern.search(text)
    if not m:
        raise RuntimeError(f"Could not find super.onCreate(...) in {path}")
    updated = text[:m.end()] + f"\n        {call_stmt}" + text[m.end():]
    with open(path, "w", encoding="utf-8") as f:
        f.write(updated)
    print(f"Wired {call_stmt} into {path}")

def main():
    src_root = "AnkiDroid/src/main/java/com/ichi2/anki"
    deck_picker = find_file(src_root, "DeckPicker.kt")
    reviewer = find_file(src_root, "Reviewer.kt")
    if not deck_picker:
        raise RuntimeError("DeckPicker.kt not found in AnkiDroid source tree")
    if not reviewer:
        raise RuntimeError("Reviewer.kt not found in AnkiDroid source tree")

    inject_after_super_oncreate(
        deck_picker,
        "com.ichi2.anki.dragonui.DragonActivityBridge.attachDeckPicker(this)"
    )
    inject_after_super_oncreate(
        reviewer,
        "com.ichi2.anki.dragonui.DragonActivityBridge.attachReviewer(this)"
    )

if __name__ == "__main__":
    main()
