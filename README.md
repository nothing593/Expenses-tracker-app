# Money Tracker

A fast, offline expense tracker for Android, built with Kotlin and Jetpack Compose (Material 3).
₹ (INR) is the default currency, with Indian digit grouping (₹1,00,000).

| Phone | Tablet |
|---|---|
| ![Home](app/screenshots/small_phone_home.png) | ![Tablet](app/screenshots/tablet_home.png) |

## Features

- **Quick add/edit**: expense or income, amount, category, date (Today/Yesterday shortcuts), payment method (UPI, cash, card, bank) and a note. Tap any transaction to edit it; swipe left to delete, with Undo.
- **History**: grouped by day with daily totals; search notes, categories and amounts across all months; filter by type and category.
- **Budgets**: an overall monthly budget and per-category budgets, with a safe-to-spend-per-day figure and a month-end projection.
- **Reports**: category donut, daily spending chart (tap a bar), last 6 months income vs expenses, payment-method split, and a comparison with the same period last month.
- **Bills & subscriptions**: weekly, monthly, quarterly or yearly bills. Mark one paid to log the expense and move it to the next due date (month-end dates stay at month-end). Daily reminder notifications are sent at around 9 AM.
- **Settings**: light, dark or system theme; optional Material You colors; 9 currencies; CSV export and import (backup and restore); sample data; delete all data.
- **Works on every screen**: edge-to-edge with correct status bar, navigation bar and keyboard insets. Phones use a bottom bar; tablets, foldables and landscape use a side rail with multi-column cards.

Data is stored on the device in a Room (SQLite) database and is included in Android's backup.

## Build

Open the project in Android Studio (Ladybug or newer) and run it, or use the command line:

```
./gradlew :app:assembleRelease     # optimized APK: app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest   # unit tests + screenshot tests (writes app/screenshots/)
```

Every push also builds the APK on GitHub Actions. Download it from the run's **Artifacts** section.

The release build is signed with the debug key so it can be installed directly. Set up your own signing key before publishing to the Play Store.

## Structure

```
app/src/main/java/com/moneytracker/app/
  data/         Room entities, DAOs, repository, settings (DataStore)
  reminders/    WorkManager bill reminders
  util/         money formatting/parsing, dates, CSV
  ui/           navigation shell, screens (home, transactions, reports, budgets, subscriptions, settings), theme
```
