# FinMate Android

A personal offline-first Android expense tracker and shopping list for Samsung Galaxy S25 Ultra.

## Features
- Local SQLite expenses, category selection and editing
- Shopping checklist with persistent checkboxes and deletion
- Monthly totals, category breakdown
- Android system speech recognition for Russian, with offline preference (actual offline availability depends on installed speech services and language packs)
- CSV text export via Android share sheet
- No backend, no API keys, no subscriptions

## Build
GitHub Actions: **Build FinMate APK** on branch finmate-android. Download **FinMate-Android-APK** artifact and extract app-debug.apk. Install on Android after verifying provenance.

## Limitations of v1
- Voice input relies on Android's system recognition and may use internet depending on speech services
- A single voice message with multiple expenses is not automatically split into multiple records
- Export currently shares CSV text; use a receiving app to save it
- Currency selection relabels existing amounts without conversion; confirm warning
- Debug APK is for private test installation, not Play Store release
