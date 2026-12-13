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

## Pretend contactless checkout

After any spot check, hold a compatible NFC tag or card near the handheld's NFC antenna while the payment screen is open. A beep and short vibration signal that the handheld detected the tap. You can move the card away as the four lights turn green. After 1.5 seconds of simulated authorisation, the scanner shows a green approval screen and then the receipt. You can also choose cash or return to the basket before tapping. Cash works with NFC off or on a handheld without NFC.

Any compatible tag can trigger checkout. The app ignores the tag's contents and identifier, and never requests payment details or charges money. A phone or watch may not respond to a generic NFC reader. A simple NFC sticker works well for a homemade play card.
