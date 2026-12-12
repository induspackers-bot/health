FIELD TEST – CONSENT-BASED ANDROID LOCATION TEST APP

Open this folder in Android Studio and let Gradle sync.

What this version does:
- Requests location permission only after the user taps Start.
- Starts location updates only after an explicit Start action.
- Shows an ongoing foreground-service notification while tracking.
- Provides Stop in both the app and the notification.
- Uses balanced-power location updates approximately every 30 seconds.
- Uploads nothing unless LOCATION_URL is configured in TestMonitorService.kt.

Before enabling uploads:
1. Set LOCATION_URL to your own HTTPS endpoint.
2. Make sure the endpoint is authenticated and accepts the JSON fields in the code.
3. Tell test participants what is collected and obtain their permission.

Intentionally removed:
- Calculator disguise (app is clearly labelled Field Test).
- Microphone recording and screen capture permissions/functions.
- Remote commands to activate sensors.
- Boot receiver, watchdog alarms, and automatic service restarts.
- Hidden/persistent tracking without a user action.

Build:
Android Studio > Open > select this folder > Sync Project with Gradle Files > Build APK(s).

This project uses Android Gradle Plugin 8.5.2, Kotlin 2.0.10, compileSdk 34,
Java 17, minSdk 26.
