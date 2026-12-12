# Tilscan

Tilscan is a pretend supermarket checkout for Android. Scan barcodes with a Zebra handheld to add products to a basket, then check out for a receipt with pretend prices.

## Build the debug APK

Install JDK 17 and Android SDK Platform 36 (Android 16). Set `JAVA_HOME` to your JDK 17 installation and `ANDROID_HOME` to your Android SDK directory. If you open the project in Android Studio, you can install Platform 36 through SDK Manager and let the IDE configure the SDK path. [Android build tool requirements](https://developer.android.com/build/releases/agp-8-13-0-release-notes)

Clone the repository and enter the project directory.

```sh
git clone https://github.com/512uk/tilscan.git
cd tilscan
```

On macOS or Linux, run the Gradle wrapper from the project root.

```sh
./gradlew :app:assembleDebug
```

On Windows, run this in PowerShell.

```powershell
.\gradlew.bat :app:assembleDebug
```

The build writes the APK to `app/build/outputs/apk/debug/app-debug.apk`.

## Install and scan

Install Android SDK Platform-Tools and make `adb` available on your `PATH`. Connect a Zebra handheld running Android 8.0 (API 26) or later with USB debugging enabled, then install the APK. [Android command-line build and installation guide](https://developer.android.com/build/building-cmdline)

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open **Tilsco Scan** on the handheld. With Zebra DataWedge enabled, the app requests a `Tilscan` profile on launch to receive scans from the built-in scanner. Scan a barcode to start shopping, then tap **Finish & pay** to check out.
