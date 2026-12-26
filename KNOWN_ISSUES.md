# Known issues

Problems we know about and haven't fixed yet. When one is fixed, remove it here and add it to [CHANGELOG.md](CHANGELOG.md).

## Two phones on one account can lose supplement logs

- **Since:** cloud sync for My Supplements (1.9.0). Found in review on 2026-12-26, not reported by a user.
- **What happens:** the whole planner is stored as one document, and the copy saved last wins. If two phones log doses before either has synced, the later save replaces the other phone's entries. Only workout finish times are merged.
- **Affects:** people using the same account on more than one phone. Measurements, workouts and sets are stored one document each, so they aren't affected.
- **Where:** `mergePlanners` and `update` in `app/src/main/java/com/FreeRave/shredzilla/supplements/SupplementStore.kt`.
- **Possible fix:** merge entries by dose (item, slot and day) instead of replacing the list. Undo and deleted supplements need a record of what was removed, or the merge would bring them back.
- **Planned for:** the release after 1.11.1.

## Battery saving can delay or stop reminders

- **What happens:** some phones, Realme and OnePlus among them, restrict background apps, so supplement reminders and the evening check can arrive late or not at all. The app also uses inexact alarms, which Android may delay by some minutes in Doze.
- **Affects:** reminders only. Nothing logged is lost, and past days can be logged later from the supplements page.
- **Workaround:** in the phone's settings, set DotShredzilla's battery use to **Unrestricted** (the name varies by phone).
- **Where:** `sync` in `app/src/main/java/com/FreeRave/shredzilla/supplements/SupplementAlerts.kt`.
- **Possible fix:** a short tip on the supplements page that explains the setting and opens it.
