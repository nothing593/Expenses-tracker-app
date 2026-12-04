# Money Tracker

A fast, offline expense tracker for Android, built with Kotlin and Jetpack Compose (Material 3).
₹ (INR) is the default currency, with Indian digit grouping (₹1,00,000).

| Phone | Tablet |
|---|---|
| ![Home](app/screenshots/small_phone_home.png) | ![Tablet](app/screenshots/tablet_home.png) |

## Features

- **Playful illustrated design**: warm cream / charcoal paper-grain themes, flat coral, forest, pink, cobalt and sun colours, hand-drawn doodle outlines, editorial serif headlines (Instrument Serif, OFL) and a floating pill navigation bar whose coral dot follows your finger.
- **Penny, your spending buddy**: sits on the hero card, changes colour, shape and face with your budget pace, catches a coin when you add an expense, jumps for income, and quips about your real numbers when tapped.
- **Frosted-glass dock**: the floating navigation blurs whatever scrolls behind it (Haze; real blur on Android 12+, tinted glass on older phones), over a faint hand-drawn doodle wallpaper.
- **This week & spending calendar**: Monday–Sunday day bubbles that fill with how much you spent (tap a day for its entries), and a month heatmap (tap a day for its total).
- **Loud home screen**: giant odometer-rolling balance, the month name printed huge across the card, crossing ticker bands of categories and upcoming bills, overlapping sticker tiles, and cards that tilt under your finger.
- **Extras**: a streak for days spent within your daily budget, and confetti when you finish a month under budget.
- **Two builds**: `plain` (default, no SMS or notification access) and `autodetect` (adds the detection below).
- **Month rolls over by itself**: if the app stays open across the 1st, it moves to the new month, so totals, charts and budgets start fresh.
- **Upgrades from the original 1.0 app**: installed over it with the same signing key, the old transactions, budgets, bills, currency and name are imported once on first launch. See [UPDATING.md](UPDATING.md).
- **Auto-detect payments from bank SMS** (autodetect build): on-device parsing of HDFC, SBI, ICICI, Axis, Kotak and similar formats. New payments are added automatically with an Undo / Change notification (or, with Add automatically off, arrive as "Add it?" prompts); past-SMS scans wait in a review list; categories are guessed from the merchant and learned from your choices. Credits (salary, refunds, UPI received) become income. Optional one-time scan of the last 90 days.
- **UPI apps**: reads payment notifications from Google Pay, PhonePe, Paytm, BHIM, CRED, Amazon Pay, MobiKwik, Freecharge and Navi (only those apps), catching UPI Lite payments too. A bank SMS and a UPI notification for the same payment are merged into one prompt. UPI AutoPay set-ups become "Add to Bills?" prompts, and later AutoPay debits mark the bill paid. See [INSTALL.md](INSTALL.md) for installing and allowing SMS access.
- **Swipe between tabs**: the page follows your finger; tapping a tab slides the same way. Back returns to Home.
- **Quick add/edit**: expense or income, amount, category, date (Today/Yesterday shortcuts), payment method (UPI, cash, card, bank) and a note. Tap a transaction to edit it; long-press for Edit / Delete (with Undo).
- **Motion**: numbers count up, cards and list items slide in, forms slide up from the bottom, buttons give press feedback, and saving or paying a bill shows an animated check mark with a haptic tick. Animations follow the system "Remove animations" setting.
- **History**: grouped by day with daily totals; search notes, categories and amounts across all months; filter by type and category.
- **Budgets**: an overall monthly budget and per-category budgets, with a safe-to-spend-per-day figure and a month-end projection.
- **Reports**: category donut, daily spending chart (tap a bar), last 6 months income vs expenses, payment-method split, and a comparison with the same period last month.
- **Bills & subscriptions**: weekly, monthly, quarterly or yearly bills. Mark one paid to log the expense and move it to the next due date (month-end dates stay at month-end). Daily reminder notifications are sent at around 9 AM.
- **Settings**: light, dark or system theme; optional Material You colors; 9 currencies; CSV export and import (backup and restore); sample data; delete all data.
- **Works on every screen**: edge-to-edge with correct status bar, navigation bar and keyboard insets. Phones use a bottom bar; tablets, foldables and landscape use a side rail with multi-column cards.

**Privacy:** the app has no internet permission, so Android blocks it from sending anything anywhere. Cloud backup and device transfer are disabled. Bank SMS are parsed on the phone; the message text is never stored. Data lives in a local Room (SQLite) database; export to CSV for your own backups.

## Build

Open the project in Android Studio (Ladybug or newer) and run it, or use the command line:

```
./gradlew :app:assemblePlainRelease        # app/build/outputs/apk/plain/release/app-plain-release.apk
./gradlew :app:assembleAutodetectRelease   # with SMS + UPI notification detection
./gradlew :app:assemblePlainDebug
./gradlew :app:testPlainDebugUnitTest      # unit tests + screenshot tests (writes app/screenshots/)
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
