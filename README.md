# Codex Meter Widgets

Based on [Codex Meter by Bennett](https://github.com/BenItBuhner/Codex-Meter). This is an independent source repository, not an official Codex Meter or OpenAI release. The original copyright and MIT license are preserved in [LICENSE](LICENSE). See [the original README](README.upstream.md) for the upstream project.

The Android edition adds Material You home widgets for Codex limits, ChatGPT shortcuts, and daily token activity. The activity widget uses the daily totals from the signed-in Codex profile. It is not a billing report, and upstream usage totals can lag. The original clients for other platforms are included; the new home widgets are Android-only.

## Android and Wear OS builds

Use JDK 25 and the Android SDK versions requested by the Gradle modules. For dependencies not available from public Maven repositories, use the Maven cache provided by the original project at the base revision. It is intentionally not redistributed in this repository.

```powershell
git clone https://github.com/BenItBuhner/Codex-Meter.git Codex-Meter-upstream
git -C Codex-Meter-upstream checkout cf65b82e
cd codex-meter-widgets/android
$vendor = (Resolve-Path ../../Codex-Meter-upstream/android/vendor/m2).Path
gradle "-PupstreamVendorMaven=$vendor" :app:assembleDebug :wear:assembleDebug
```

On Windows, install the Gradle version in `android/gradle/wrapper/gradle-wrapper.properties`. On Linux/macOS, use `./gradlew` and pass the same property with the appropriate path. Third-party dependencies retain their respective licenses.

No signing keys, account data, prebuilt APKs, or publishing workflows are included. The app package ID remains the upstream one. A debug build cannot update an app signed with a different key.