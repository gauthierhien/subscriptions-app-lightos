# Subscriptions for LightOS

This repo is a clone of [lightphone/light-sdk](https://github.com/lightphone/light-sdk) (remote `upstream`, SDK 0.4.4). The tool lives only in `tool/` (`com.gauthierhien.subscriptions`, label "Subscriptions"); everything else is the SDK and stays untouched so `git pull upstream main` keeps working. Always pass `-R gauthierhien/subscriptions-app-lightos` to `gh` (plain `gh` resolves to upstream). Commits use code@hien.design (repo-local git config).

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

## Data

`files/shared/subscriptions/subscriptions.json` and `settings.json`, through `LightFileShare.writeBytes` (atomic). Read them on the emulator with `adb shell run-as com.gauthierhien.subscriptions cat files/shared/subscriptions/...`.
