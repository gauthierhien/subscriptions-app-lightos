# Subscriptions for LightOS

This repo is a clone of [lightphone/light-sdk](https://github.com/lightphone/light-sdk) (remote `upstream`, SDK 0.4.4). The tool lives only in `tool/` (`com.gauthierhien.subscriptions`, label "Subscriptions"); everything else is the SDK and stays untouched so `git pull upstream main` keeps working. Always pass `-R gauthierhien/subscriptions-app-lightos` to `gh` (plain `gh` resolves to upstream). Commits use code@hien.design (repo-local git config).

`README.md` (with `screenshots/`) presents the tool and is ours: keep our version on upstream merges.

Minimal port of the iOS app at `~/Projects/subscriptions-app` (recurrence, smoothing and currency rules come from its `docs/DATA-MODEL.md` and `docs/DECISIONS.md`). Spec: `spec.md` (French). Submission notes: `SUBMISSION.md`. Linear project: "Subscriptions App LightOS" (P-GAU-28), stories GAU-577 (S1 setup) to GAU-588 (S12 submission).

Conventions inherited from Countdowns, Trails and Babylog: command line only (no Android Studio), emulator AVD `LP3`, phone install with `tool/scripts/upload_tool.py` and the git-excluded `device/` keys, LightOS components first, bar labels in CAPS, no long-press, no animation, scroll wheel left to the system, plain JVM tests with `kotlin.test`, UI in US English only. Never use the em-dash character.

The repo stays private until submission; making it public and every publishing step need Gauthier's OK.

## Build and test

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17) ANDROID_HOME=$HOME/Library/Android/sdk
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
$ANDROID_HOME/emulator/emulator -avd LP3 -no-audio -no-snapshot-save &
$ANDROID_HOME/platform-tools/adb install -r tool/build/outputs/apk/debug/tool-debug.apk
```

Light Phone III (USB cable, Tool Manager open): `./gradlew :tool:assembleDebug && python3 tool/scripts/upload_tool.py http://lightphone-4422.local:54448 device/auth-key.txt`. Check the APK date before uploading. Quit and relaunch the phone's Tool Manager after an install. Shut the emulator down when done (`adb emu kill`).

## Code layout

- `model/` (Subscription, Settings), `logic/` (Schedule, Money/Totals/Sorting, Rates with the bundled ECB snapshot, Format, Currencies, Draft) and `store/` (Repository, RatesCache, RatesFetcher) have no `android.*` import: they are covered by the JVM tests.
- `ui/`: List (initial screen), Detail, Edit, Settings, pickers (date grid from Countdowns, amount keypad, interval), choice and delete screens.
- `SubscriptionsEntryPoint.kt`: Tool Manager folder, `VERSION` (kept equal to `lighttool.toml` by a test) and the shared repository.

## Exchange rates

ECB `eurofxref-daily.xml`, at most one request per calendar day when the list opens (UPDATE RATES in Settings forces one). The last download is cached in the tool's private `files/rates/` (not in the Tool Manager folder, not backed up); without it the snapshot in `logic/Rates.kt` is used. www.ecb.europa.eu chains to "Sectigo Public Server Authentication Root E46", missing from Android 14's store (checked on the emulator 2026-12-13): `store/EcbTrust` retries the request trusting the system roots plus that root. To refresh the snapshot before a release, paste the current feed's `<Cube>` lines into `Rates.kt` and update `snapshotHasTheEcbCurrencies`.

## Data

`files/shared/subscriptions/subscriptions.json` and `settings.json`, through `LightFileShare.writeBytes` (atomic). Read them on the emulator with `adb shell run-as com.gauthierhien.subscriptions cat files/shared/subscriptions/...`.
