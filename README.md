# OpenWebRX Remote

This Android app connects to existing OpenWebRX and OpenWebRX+ receivers. It keeps a short list of recent receiver addresses and opens the receiver's own web interface in an embedded browser, so tuning, waterfall, audio, authentication, and server-side behavior continue to use the receiver's supported interface.

The minimum supported Android version is Android 5.0 (API 21). Older Android versions may not support the current Receiverbook and Google Maps pages; devices also need an up-to-date system WebView.

The Receiverbook button opens its live OpenWebRX-filtered directory. Its map/list toggle keeps the OpenWebRX filter active in both views. On the map, choose the device's approximate current location or a country to center the view; country selection fits the country's OpenStreetMap bounds in view, and all receivers remain available. Selecting a receiver opens it in the app and adds it to the recent list.

Open this directory in Android Studio with JDK 17 and Android SDK 36 installed. On Windows, build a debug APK and run unit tests with:

```text
gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

On macOS or Linux, use `./gradlew` with the same tasks. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. A signed release APK can be built with:

```text
gradlew.bat :app:assembleRelease
```

Release signing credentials and the keystore are kept outside the repository in the user's `.openwebrx-release` directory. Back up that directory securely; future APK updates must use the same key. The release APK is written to `app/build/outputs/apk/release/app-release.apk`. HTTP is enabled for receivers on local networks; HTTPS certificate validation is left to Android WebView.

## License

This project uses the custom non-commercial license in `LICENSE`. It allows personal use and limited reuse of code in non-commercial projects with attribution, but prohibits commercial use and distributing a complete or substantially similar copy. It is source-available, not an OSI-approved Open Source license.
