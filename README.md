# Subscriptions

Keep track of your active subscriptions, what they cost, and when the next payment is due.

<p align="center">
  <img src="screenshots/1-list.png" width="32%" alt="The list of subscriptions, with the yearly and monthly totals">
  <img src="screenshots/2-detail.png" width="32%" alt="One subscription, with its next payment and cost">
  <img src="screenshots/5-settings.png" width="32%" alt="Settings, with the display currency and exchange rates">
</p>

**[Download Subscriptions for the Light Phone III](https://apps.hien.design/light-phone#subscriptions)**

## What it does

- **One list.** Your active subscriptions, sorted by next payment, by annual cost or by name.
- **The totals that matter.** What you spend per month and per year, at the top of the list.
- **Any billing period.** Every N days, weeks, months or years.
- **Any currency.** Each subscription keeps its own currency; totals are converted with the European Central Bank reference rates. A subscription in a currency the ECB does not publish stays in the list but is left out of the totals, never estimated.
- **Nothing more.** No charts, no reminders, no account.

## Privacy

Your subscriptions are stored only on your phone, in the tool's folder (visible in the Light Tool Manager). There is no account, no analytics and no tracking.

The only network request is a download of the public ECB reference rates file (`https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml`), at most once a day when the list opens, or when you tap UPDATE RATES in Settings. No user data is sent. Without a connection, the tool uses the last rates it downloaded, or a snapshot bundled with it, and works fully offline.

## Build from source

You need JDK 17 and the Android SDK, with `JAVA_HOME` and `ANDROID_HOME` set.

```bash
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
```

The APK is written to `tool/build/outputs/apk/debug/`. To put it on a Light Phone III, see [sideloading](docs/sideloading).

## Built with the Light SDK

Subscriptions is a community tool for LightOS, not made by Light. Its code is in [`tool/`](tool). The rest of this repository is the [Light SDK](https://github.com/lightphone/light-sdk) it is built against; to make your own tool, start there.

## License

MIT, see [LICENSE](LICENSE).
