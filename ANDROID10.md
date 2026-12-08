# Android 10 branch

This branch is upstream `develop` plus the changes needed to run on Android 10–12
head units (tested target: UIS8581A / SC9863A, MCU ZA001, real API 29).

## What differs from upstream

- `minSdk` 29 instead of 33.
- Fallbacks for API 30–33 calls: PackageManager `*Flags` overloads
  (`data/common/PackageManagerCompat.kt`), `PlaybackState.isActive()` (music card),
  Material You colours, `TelephonyCallback`, GNSS status callback, Wi-Fi RSSI,
  `Geocoder` listener, Bluetooth / notification permissions, installer
  `setPackageSource`, and the Diagnostics collectors (display metrics, thermal
  headroom, exit history, SoC, location providers).
- The in-app updater is off (it follows upstream's API 33 releases); updates come
  from this fork's releases.

Part of the compat work comes from
[Liga1231/femto-car-launcher-ru](https://github.com/Liga1231/femto-car-launcher-ru) (commit `0584f30`).

## Fork additions

- **Music sources panel** (`ui/musicsources/`, `data/music/MusicSources.kt`): a dashboard panel above the music card with one-tap shortcuts to the music apps you pick (pencil/+ button) plus the app that played last (marked with a dot). A tap pauses the current player, then starts the chosen app in the background through the launcher's resume chain; apps without a media browser service (a head unit's radio or Bluetooth music) are opened instead. Toggle under Settings → Panels → Music sources. Kept in its own files so upstream merges stay conflict-free; the only hooks are one call in `FloatingCardColumn.kt` and one row in `PanelsSection.kt`.

- **Phone button on head units** (`data/apps/HeadUnitPhoneApps.kt`): upstream's Phone button sends `ACTION_DIAL` and falls back to the contacts app; on these units neither exists, so the button did nothing. The fork tries the head unit's Bluetooth phone app in between (`com.autochips.bluetooth/.MainBluetoothActivity` on the UIS8581A/ZA001). The only hook is a few lines in `ui/launch/ExternalIntents.launchDialer`.

- **Voice button opens Google voice search** (`ui/launch/ExternalIntents.launchGoogleVoiceSearch`): the dock's voice button first opens the Google app's voice search (`ACTION_VOICE_ASSIST` pinned to `com.google.android.googlequicksearchbox`, then its `VoiceSearchActivity`) instead of the launcher's own speech-to-text. `ACTION_VOICE_COMMAND` is avoided: the Google app sends it to a hands-free screen that closes itself at once on a head unit. Without the Google app it falls back to upstream's behaviour (system assistant or the in-app voice sheet, per Settings). The only hook is the `OpenAssistant` branch in `MainActivity`.
- **Voice button opens the assistant panel** (`ui/launch/AssistantPanel.kt`): before the full-screen voice search, the voice button opens the default assistant's compact panel (Gemini / Google Assistant at the bottom of the screen) by injecting `KEYCODE_ASSIST` into the launcher's own window. When the panel does not appear within about 0.7 s, the full-screen voice search opens instead. The HengCheng firmware clears the default assistant at every boot, so the launcher restores the Google app as default assistant on every resume. That needs a one-time grant over adb: `adb shell pm grant io.github.seijikohara.femto android.permission.WRITE_SECURE_SETTINGS`.

## Device requirements

- Android System WebView 101 or newer for the map. Stock UIS8581A firmware ships Chromium 90, which leaves the map blank (Diagnostics → Map shows `map-init-exception: unexpected token '{'`). Install a recent Android System WebView (`com.google.android.webview`) from APKMirror: https://www.apkmirror.com/apk/google-inc/android-system-webview/
  - Pick a variant marked `minAPI29` with `arm64-v8a`; `minAPI32` builds refuse to install on Android 10.
  - The Play Store does not list WebView on these units and will not update it, so repeat this now and then.
  - If the map still fails, select the new WebView under Developer options → WebView implementation, then check Diagnostics → WebView → Chromium major (should be 101 or higher).
- arm64-v8a.

## How the build works

`.github/workflows/android10.yml` runs nightly and on every push to `android10`:

1. Merges upstream `develop` (a plain merge: a conflict stops the run and opens an issue).
2. Runs `lintStableRelease`. Lint's NewApi check fails the build when upstream adds a
   call newer than Android 10, so a crashing APK is never published; the lint report is
   attached to the failed run.
3. Builds `assembleStableRelease`, signed with the key from the repository secrets, and
   publishes it as a GitHub release.

### One-time signing setup

```sh
keytool -genkeypair -v -keystore femto-release.jks -alias femto \
  -keyalg RSA -keysize 4096 -validity 36500
base64 -w0 femto-release.jks   # PowerShell: [Convert]::ToBase64String([IO.File]::ReadAllBytes("femto-release.jks"))
```

Add these repository secrets: `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`,
`RELEASE_KEY_ALIAS` (`femto`), `RELEASE_KEY_PASSWORD`. Keep the `.jks` file safe: if the key
changes, the next APK cannot be installed over the old one without uninstalling it first.
