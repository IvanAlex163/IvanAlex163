# FinMate Android v1.2 (Visual redesign)

Native Android expense tracker / shopping list / statistical dashboard.

## Actual UI
- Dark navy FinMate header, shopping cart icon, bottom navigation
- Month selector, blue gradient expenses hero, gradient action cards, recent expenses
- Shopping checklist and voice action, progress, multiline inline transcription preview with individual products
- Month/week/day donut category statistics, percentages, totals and 6-month bar chart
- Reset statistics without deleting recorded expenses or shopping list
- SQLite local data, Russian system voice recognition (offline preferred, not guaranteed)
- Settings (currency / export / voice diagnostics)

## Data and signing
This is a new package ID com.finmate.personal.v12, because the previous v1.1 used an ephemeral debug signing key. It installs alongside v1.1 and does **not** automatically import its data. Do not delete v1.1 while it contains data you need.
This app is designed for private installation; production releases need a persistent secure signing key.

## Speech limitation
Text recognition depends on the Android speech engine. Product segmentation uses a common-word dictionary and may need manual correction. After dictation the app displays an inline preview rather than opening a dialog in onActivityResult.

## Build
GitHub Actions / Build FinMate APK, branch finmate-android.

## Version 1.3
Safer manual and voice shopping workflow: input -> inline preview -> confirm -> SQLite transaction -> render. Errors are captured and can be copied via Settings. Separate package ID so v1.2 is not overwritten, due to per-run debug signing keys.


## Version 1.4
- Independent named shopping lists with create / switch / rename / delete.
- Existing v1 schema migrates safely to shopping_lists(id,name) plus shopping.list_id DEFAULT 1 without deleting expenses or check states; all existing rows map to "Мой список".
- Shopping input, voice, check/uncheck, progress and clear-checked are scoped to selected list.
- Insets-aware Android 15+ header avoids overlapping status clock and battery, bottom bar avoids navigation controls.
- Version 1.4 uses a separate package ID because v1.3 was debug-signed on an ephemeral GitHub runner. The Android OS cannot import private v1.3 local data into v1.4 automatically. Do not uninstall v1.3 while it contains anything valuable.
