# Updating the original Money Tracker 1.0 app

Android only installs an update if it is signed with the **same key** as the app already on the phone.
The original 1.0 app was signed with the default debug key of the computer it was built on (Antigravity),
certificate SHA-256 `d2a5f09c55eaa29a5c9920be4cea38e9ad705f5dd356d85993dfd419cde26d1a`.

## Option A: update in place (keeps your data)

1. On that computer, find the file `debug.keystore`:
   - Windows: `C:\Users\<your name>\.android\debug.keystore`
   - macOS: `/Users/<your name>/.android/debug.keystore` (press Cmd+Shift+. in Finder to show hidden folders)
   - Linux: `~/.android/debug.keystore`
2. Build the plain release with it (default debug password and alias are assumed):

   ```
   ./gradlew :app:assemblePlainRelease -PsignStoreFile=/path/to/debug.keystore
   ```

   For a different keystore add `-PsignStorePassword=… -PsignKeyAlias=… -PsignKeyPassword=…`.
3. Check the signature matches before installing:

   ```
   apksigner verify --print-certs app/build/outputs/apk/plain/release/app-plain-release.apk
   ```

   The SHA-256 must be `d2a5f09c…` as above.
4. Install the APK on the phone. It updates the old app. On first launch your old transactions, budgets,
   bills, currency and name are brought across automatically, once.

Never commit the keystore to the repository.

## Option B: fresh install (if the key is lost)

1. In the old app, export your data as **CSV** and keep the file.
2. Uninstall the old app.
3. Install the new APK, then **Settings → Import from CSV** and pick that file.
