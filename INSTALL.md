# Installing Money Tracker (phone only)

There are two builds:

- **MoneyTracker-…-plain.apk** (recommended): no SMS or notification reading. Installs like any app:
  open the APK, allow "Install unknown apps" if asked, tap Install. **You can skip everything below.**
- **MoneyTracker-…-autodetect.apk**: also detects payments from bank SMS and UPI app notifications.
  Needs the steps below.

To install over the **original 1.0 app** and keep its data, see [UPDATING.md](UPDATING.md).

## Auto-detect build

The auto-detect build can read bank SMS to spot payments. Android treats SMS access as sensitive, so an app
installed outside the Play Store needs a few extra taps. In India, Google Play Protect also blocks
installing such apps from a browser, WhatsApp or a file manager. That's why the earlier build would
not install.

## 1. Pause Play Protect for the install

1. Open the **Play Store**, tap your **profile picture** (top right) → **Play Protect**.
2. Tap the **⚙ gear** (top right) and turn off **Scan apps with Play Protect**.

## 2. Install

1. Open the downloaded `MoneyTracker-v2.8.0-autodetect.apk`.
2. If asked, allow **Install unknown apps** for the app you opened it from (Chrome, Files…).
3. Tap **Install**. If you already have Money Tracker 2.x from these builds, it updates in place and keeps your data.

## 3. Turn Play Protect back on

Go back to **Play Store → profile → Play Protect → ⚙** and switch **Scan apps with Play Protect** on again.
If it later shows a warning about Money Tracker, you can choose to keep the app.

## 4. Allow SMS access

1. Open Money Tracker → **⚙ Settings → Read bank SMS → Continue → Allow**.
2. If Android says **Restricted setting**:
   - Open **Settings → Apps → Money Tracker**.
   - Tap **⋮** (top right) → **Allow restricted settings** and confirm.
   - Tap **Permissions → SMS → Allow**.
   - Return to Money Tracker and turn on **Read bank SMS**.
3. **Xiaomi / Redmi / POCO:** in App info → **Other permissions**, also allow **Notification SMS**.
4. Optional: **Settings → Scan last 90 days** to fill in recent payments for review.

## 5. Allow UPI app notifications (optional)

This catches Google Pay, PhonePe, Paytm, BHIM, CRED, Amazon Pay, MobiKwik, Freecharge and Navi payments,
including **UPI Lite**, which doesn't send bank SMS.

1. Money Tracker → **⚙ Settings → Read UPI app notifications → Continue**.
2. Android opens **Notification access**. Turn on **Money Tracker** and confirm.
3. If it's greyed out, do the **Allow restricted settings** step from section 4 first, then try again.

If a payment shows up as both a bank SMS and a UPI notification, you only get one prompt.

Allow notifications when asked.

## How auto-add works

- New UPI and bank payments are **added automatically** with a guessed category. A notification says
  "₹450 to Zomato added · Food & Dining" with **Undo** (removes it) and **Change** (opens it to edit).
- Change a category once and the app remembers it for that merchant next time.
- A bank SMS and a UPI notification for the same payment are added only once.
- UPI AutoPay set-ups are added to Bills the same way.
- **Scan last 90 days** puts past payments in **To review** instead of adding them all.
- Prefer to approve each one? Turn off **Settings → Add automatically**.

## What stays private

- The app has **no internet permission**. Android itself blocks it from sending anything off the phone.
- **Cloud backup and device transfer are off**, so nothing goes to Google Drive either.
- Only SMS from bank sender IDs (like `AX-HDFCBK`) are read. Texts from normal phone numbers are skipped.
- Only notifications from the UPI apps listed above are read. Every other app's notifications are ignored unread.
- SMS and notification text is **never saved**, only the amount, merchant, date and last digits of the account.
- Every automatic add can be undone from its notification.

Because there is no cloud backup, use **Settings → Export to CSV** now and then, and before reinstalling.
