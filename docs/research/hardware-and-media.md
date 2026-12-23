# Point-of-sale hardware and product photos

Checked on 11 December 2026 for the Lumio Android apps. Each fact links to the page it comes from. A sentence marked "assessment" is a judgement, not a sourced fact.

## Takeaway

- Sunmi has two printer libraries on Maven Central: `printerx` 1.0.20 (2026-06-24) and `printerlibrary` 1.0.24 (2025-05-06) ([PrinterX](https://repo1.maven.org/maven2/com/sunmi/printerx/maven-metadata.xml), [printerlibrary](https://repo1.maven.org/maven2/com/sunmi/printerlibrary/maven-metadata.xml)). No official PrinterX page could be read. Assessment: the spike must confirm on a real Sunmi device which library to use.
- The documented Sunmi cash-drawer call works only on desktop devices with a drawer ([Sunmi printer PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf)). iMin opens the drawer differently on the D4 Pro ([iMin docs](https://oss-sg.imin.sg/docs/en/_sources/GeneralFunctionModules.rst.txt)). Assessment: put printing, drawer opening and scan input behind small Kotlin interfaces with one strategy per device.
- The generic ESC/POS library from DantSu has had no release since 23 October 2023 ([releases](https://api.github.com/repos/DantSu/ESCPOS-ThermalPrinter-Android/releases?per_page=6)). Assessment: plan to fork it or write a small own encoder.
- Sunmi GMS is only on Android-only devices ([Sunmi V3 page](http://www.sunmi.com/en/v3-family)), and iMin lists GMS for some models only ([iMin model list](https://www.imin.com/mobile-pos-systems/)). Assessment: every hardware path must work without Google Play services.
- Barcode scanning has three paths: keyboard-style key events, vendor broadcasts and the camera. Sunmi and iMin use different broadcast action strings ([Sunmi guide](https://file.cdn.sunmi.com/SUNMIDOCS/Barcode-Scanner-User-Guide-20201202.pdf), [iMin docs](https://oss-sg.imin.sg/docs/en/_sources/GeneralFunctionModules.rst.txt)). The bundled ML Kit model works without Play services ([ML Kit](https://developers.google.com/ml-kit/vision/barcode-scanning/android)).
- Coil 3.7.0 is stable and Compose-first. Glide's Compose artifact is still beta ([Maven](https://repo1.maven.org/maven2/com/github/bumptech/glide/compose/maven-metadata.xml)). Coil 3.7.0 needs Kotlin language 2.3 or newer ([changelog](https://coil-kt.github.io/coil/changelog/)).
- Coil ignores Cache-Control by default and always saves responses to its disk cache ([Coil network](https://coil-kt.github.io/coil/network/)). Assessment: a replaced product photo needs a new URL or key.
- On low-RAM devices the Android guide says oversized decodes are the main failure ([memory guide](https://developer.android.com/topic/performance/memory/bitmaps)). Assessment: ask the server for thumbnail-sized photos and test on a real 3 GB tablet.

## Versions checked

| Component | Latest stable | Released | Pre-release status |
|---|---|---|---|
| Sunmi PrinterX (`com.sunmi:printerx`) | 1.0.20 | 2026-06-24 | no pre-release suffix on Maven |
| Sunmi printerlibrary (`com.sunmi:printerlibrary`) | 1.0.24 | 2025-05-06 | no pre-release suffix on Maven |
| iMin IminPrinterLibrary | V2.0.0.18 (Android 13 and above), V1.0.0.15 (Android 11 and below) | not established | no pre-release suffix in the version names |
| DantSu ESCPOS-ThermalPrinter-Android | 3.4.0 | 2023-10-23 | not checked. Assessment: unmaintained |
| ML Kit Barcode Scanning, bundled (`com.google.mlkit:barcode-scanning`) | 17.3.0 | not shown on the ML Kit page (see section) | no pre-release suffix on Maven |
| ML Kit Barcode Scanning, Play services model | 18.3.1 | not established (Maven last-updated 2024-08-07) | no pre-release suffix on Maven |
| Google code scanner (`play-services-code-scanner`) | 16.1.0 | not established (Maven last-updated 2023-08-01) | no pre-release suffix on Maven |
| CameraX (`androidx.camera`) | 1.7.0 | 2026-11-18 | stable per the release page |
| Coil 3 (`io.coil-kt.coil3:coil-compose`) | 3.7.0 | 2026-12-08 | no pre-release suffix on Maven |
| Glide (`com.github.bumptech.glide:glide`) | 5.0.10 (Compose artifact 1.0.0-beta11 is pre-release) | 2026-11-16 | core has no pre-release suffix |

## Findings

### Sunmi PrinterX SDK (`com.sunmi:printerx`)

Newer Sunmi library for the built-in printer on Sunmi handhelds and desktops.

- Maven Central lists 1.0.20 as latest and release ([metadata](https://repo1.maven.org/maven2/com/sunmi/printerx/maven-metadata.xml)).
- The directory listing shows 1.0.18 on 2025-05-06, 1.0.19 on 2026-05-29 and 1.0.20 on 2026-06-24, a 12-month gap between the first two ([listing](https://repo1.maven.org/maven2/com/sunmi/printerx/)).
- The POM is an Android AAR under Apache 2.0. The description is only "Sunmi printer ibrary" and the POM has no dependencies section ([POM](https://repo1.maven.org/maven2/com/sunmi/printerx/1.0.20/printerx-1.0.20.pom)).
- The only PrinterX wrapper documentation that could be read is a third-party Flutter plugin ([pub.dev](https://pub.dev/packages/sunmi_printerx)).

Concerns:
- No official PrinterX documentation page could be opened, so the API, the device list and Kotlin usage are not confirmed from Sunmi.
- Release cadence is irregular: 1.0.17 on 2024-08-12, 1.0.18 on 2025-05-06, 1.0.19 on 2026-05-29 ([listing](https://repo1.maven.org/maven2/com/sunmi/printerx/)).

Assessment: PrinterX is likely the better long-term Sunmi path because it was released this year. Sunmi's own docs that could be read still show `printerlibrary`, so the spike must confirm on a real device which library the current Sunmi OS expects.

Alternatives: `com.sunmi:printerlibrary`, or generic ESC/POS bytes over the built-in virtual Bluetooth printer that Sunmi documents.

### Sunmi printerlibrary (`com.sunmi:printerlibrary`, AIDL service binding)

The documented route to the Sunmi built-in printer: bind to the print service and call text, bitmap and cash-drawer methods.

- Maven Central lists 1.0.24 as the release, last updated 2025-05-06 ([metadata](https://repo1.maven.org/maven2/com/sunmi/printerlibrary/maven-metadata.xml)).
- Binding is a service call with a callback, shown in Java: `InnerPrinterManager.bindService`, then `SunmiPrinterService`. The docs bind in the Application class and warn to null-check the service ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf)).
- The document describes two printer specs (80 mm with cutter, compatible with 58 mm, and 58 mm without cutter) and two routes: the print service interface and a built-in virtual Bluetooth device ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf)).
- The PDF revision table ends on 2021/08/07. The same later revision removed the H5 JavaScript call method ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf)). Assessment: the H5 route is web-based and not needed for a Kotlin and Compose app.
- The service has `openDrawer`, `getOpenDrawerTimes` and `getDrawerStatus`, but the PDF limits cash-drawer calls to desktop devices with a drawer ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf)).
- The example dependency in that PDF body is `printerlibrary:1.0.13`, while Maven Central's latest is 1.0.24 ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf), [metadata](https://repo1.maven.org/maven2/com/sunmi/printerlibrary/maven-metadata.xml)).

Concerns:
- The PDF limits `openDrawer` to desktop devices with a cash drawer. Assessment: a handheld such as the V2s is therefore likely not to open a drawer this way, to be confirmed on a device.
- Docs, samples and the PDF are Java-first and old (revisions to 2021). No official Kotlin sample could be read.
- The Sunmi portal pages could not be read, so current device coverage is not confirmed.

Assessment: workable for Sunmi handhelds if the app wraps it in one small Kotlin interface and limits the drawer call to desktop models. It should sit behind the same print interface as the generic ESC/POS path.

Alternatives: `com.sunmi:printerx`, or generic ESC/POS over the virtual Bluetooth printer (slower to set up per device).

### Sunmi built-in scanner interface

How the scan engine of a Sunmi handheld delivers barcodes to the cashier app.

- Sunmi's developer portal lists a Barcode Scanning Service, but the pages are script-rendered and gave no API detail ([portal](https://developer.sunmi.com/en/)).
- Sunmi's scanner guide, dated 2020-12-02, covers USB and serial scanners. They behave like a keyboard, KeyEvent is the default, and a broadcast mode can be switched on with an intent ([guide](https://file.cdn.sunmi.com/SUNMIDOCS/Barcode-Scanner-User-Guide-20201202.pdf)).
- In broadcast mode the app listens for a fixed action string and reads a "data" extra. In that mode text does not go into input fields ([guide](https://file.cdn.sunmi.com/SUNMIDOCS/Barcode-Scanner-User-Guide-20201202.pdf)).
- A search summary of the Sunmi L2 manual says broadcast output is on by default and that an AIDL service in package `com.sunmi.scanner` exists. The L2 is a different model from the V2s ([manual](https://manualmachine.com/sunmi/l2/20169095-user-manual)).

Concerns:
- No official page for the built-in scan engine of the V2s or other handhelds could be read. The guide covers external USB and serial scanners, so its use on built-in scanners is unconfirmed.

Assessment: plan for two input paths, key events that act like a text field and a broadcast receiver. Check the exact built-in scanner settings on a real Sunmi unit.

Alternatives: camera scanning with ML Kit.

### iMin IminPrinterLibrary (V1 and V2 print SDK)

Official SDK for the built-in printer of iMin devices.

- The iMin Printer page shows two Gradle coordinates, one per SDK line. V2.0 is for Android 13 and above and V1.0 is for Android 11 and below. The repository URL is not on the page ([iMin Printer](https://oss-sg.imin.sg/docs/en/Printer.html)).
- The page was read as saying V1.0 needs the iMinprinterplugin app for its web and JavaScript routes ([iMin Printer](https://oss-sg.imin.sg/docs/en/Printer.html)). The reading that V2.0 needs no plugin was not rechecked (see Not established). Assessment: the web and JavaScript routes are web-based and not needed for a Kotlin and Compose app.
- The version history gives dates only for old entries (V1.0.0.13 on May 17, 2024). The newest entries have no date. A download link named for V2.0.0.19 contains 20260422 ([iMin Printer](https://oss-sg.imin.sg/docs/en/Printer.html)).
- V2.0 connects by Bluetooth (device name InnerPrinter) and AIDL. V1.0 uses SPI or USB depending on the model ([iMin Printer](https://oss-sg.imin.sg/docs/en/Printer.html)).
- PrinterSDK page examples are Java only. Status codes include -1 not connected, 0 normal, 7 no paper and 8 paper running out ([PrinterSDK](https://oss-sg.imin.sg/docs/en/PrinterSDK.html)).
- The PrinterSDK page limits transactional printing to M2-202, M2-203 and M2 Pro ([PrinterSDK](https://oss-sg.imin.sg/docs/en/PrinterSDK.html)).

Concerns:
- Two SDK lines split by Android version. A device on Android 12 is not covered by either statement.
- The repository that hosts the artifact is not named on the page, and release dates for the newest versions are not shown.
- Documentation is Java only.

Assessment: usable, but it needs a per-device-class adapter and a real-device test for each SDK line. Treat iMin as a second-tier printer driver behind the common Kotlin interface.

Alternatives: generic ESC/POS over USB or Bluetooth, which is vendor-neutral.

### iMin built-in scanner broadcast and cash drawer

How an iMin device delivers scans and opens a cash drawer.

- iMin documents a default scan-result broadcast named `com.imin.scanner.api.RESULT_ACTION`, with the text under the key `decode_data_str` ([iMin docs](https://oss-sg.imin.sg/docs/en/_sources/GeneralFunctionModules.rst.txt)).
- The cash box uses an RJ12 port and has open and status operations. The D4 Pro must use `IminSDKManager.OpencashBox(Context)` ([iMin docs](https://oss-sg.imin.sg/docs/en/_sources/GeneralFunctionModules.rst.txt)).

Concerns:
- The page points to a separate scanner engine PDF that was not read, so the keyboard-output setting is not confirmed.

Assessment: the scan broadcast is simple to handle in Kotlin with a receiver. Drawer opening differs by model, so test it per device.

Alternatives: none listed.

### DantSu ESCPOS-ThermalPrinter-Android

A Java library that builds ESC/POS bytes and sends them over Bluetooth, USB or TCP to generic 58 mm and 80 mm thermal printers, with image and QR printing and a cash-drawer pulse.

- Release 3.4.0 is dated 23 Oct 2023, and the newest master commit seen is also 23 Oct 2023 ([releases page](https://github.com/DantSu/ESCPOS-ThermalPrinter-Android/releases)). The previous release, 3.3.0, is dated 2023-05-03 ([releases API](https://api.github.com/repos/DantSu/ESCPOS-ThermalPrinter-Android/releases?per_page=6)).
- The README still shows 3.3.0 in its install lines, one release behind ([README](https://raw.githubusercontent.com/DantSu/ESCPOS-ThermalPrinter-Android/master/README.md)).
- It is distributed through JitPack, targets SDK 16 and above, and handles Bluetooth, TCP and USB ([README](https://raw.githubusercontent.com/DantSu/ESCPOS-ThermalPrinter-Android/master/README.md)).
- The README lists the Android 12 Bluetooth permissions and branches on `Build.VERSION_CODES.S` in its sample ([README](https://raw.githubusercontent.com/DantSu/ESCPOS-ThermalPrinter-Android/master/README.md)).
- The cash drawer is supported through print-and-open methods such as `printFormattedTextAndOpenCashBox` ([README](https://raw.githubusercontent.com/DantSu/ESCPOS-ThermalPrinter-Android/master/README.md)).
- Issues are still being opened. The newest seen is #572 on Jul 19, 2026, including a Bluetooth half-print report, with no maintainer reply visible on the list page ([issues](https://github.com/DantSu/ESCPOS-ThermalPrinter-Android/issues)).

Concerns:
- No release for over three years. The "unmaintained" label is a judgement from release and commit age, not a statement from the project.
- The library is Java, and its docs cover the classic Bluetooth serial profile. Nothing read covers BLE printers.

Assessment: good as a starting point or a reference for ESC/POS commands. With a three-year-old release and the newest commit from October 2023, the team should be ready to fork it or write a small own encoder. Sharing an encoder with the Windows and Linux cashier depends on a stack that is not decided. On 11 December 2026 the owner chose GPUI, a Rust UI framework, for that cashier, so a Kotlin encoder is not shared with it.

Alternatives: escpos4k (Kotlin, release 0.3.0 marked Latest with the date "06 Apr" and no year, so its age is unknown), escpos-coffee (Java, 4.1.0 last updated 2021-06-21, no Android transports), or an own ESC/POS encoder plus Android transports. Assessment: the own encoder is probably a few hundred lines of Kotlin.

### Android Bluetooth permissions for printers

Runtime permissions needed to find, pair with and write to Bluetooth Classic or BLE receipt printers.

- Apps targeting Android 12 (API 31) or higher declare `BLUETOOTH_SCAN` to look for devices and `BLUETOOTH_CONNECT` to talk to paired devices ([Android docs](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)).
- These are runtime permissions shown to the user as the Nearby devices prompt ([Android docs](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)).
- Legacy `BLUETOOTH` and `BLUETOOTH_ADMIN` should be capped to API 30 ([Android docs](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)).
- Location permission is needed only when scan results derive location. Otherwise use `neverForLocation` on `BLUETOOTH_SCAN` and `maxSdkVersion` 30 on `ACCESS_FINE_LOCATION` ([Android docs](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)).
- On Android 11 and lower, `ACCESS_FINE_LOCATION` is still needed for Bluetooth scans ([Android docs](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)).
- Companion Device Manager can pair without the location permission on Android 8.0 and up ([Android docs](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)).

Concerns:
- The project minimum is Android 10, so the app needs both permission sets (legacy with `maxSdkVersion` 30 and the new ones) and a runtime request path for API 31 and above.

Assessment: a one-time pairing screen that stores the printer address avoids repeated scans. Pairing through system settings and then connecting needs only `BLUETOOTH_CONNECT` on Android 12 and later.

Alternatives: CompanionDeviceManager pairing.

### Android USB host for USB receipt printers

Platform API for talking to USB ESC/POS printers from Kotlin.

- A USB device attached through a matching intent filter gives the app permission until the device is disconnected ([Android docs](https://developer.android.com/develop/connectivity/usb/host)).
- Otherwise the app must call `requestPermission` and handle a broadcast result ([Android docs](https://developer.android.com/develop/connectivity/usb/host)).
- Writes use `bulkTransfer` on a claimed interface and must not run on the main thread ([Android docs](https://developer.android.com/develop/connectivity/usb/host)).
- The manifest should declare the `android.hardware.usb.host` feature ([Android docs](https://developer.android.com/develop/connectivity/usb/host)).

Concerns:
- Without the attach intent filter, a printer re-plugged during a shift can prompt the cashier again.

Assessment: a simple, stable platform API. Use the attach filter with the printer vendor and product IDs so permission is granted once per plug event.

Alternatives: none listed.

### Opening a cash drawer through the printer

The drawer is wired to the printer's RJ port and opened by a command to the printer.

- The DantSu library offers print-and-open-drawer methods ([README](https://raw.githubusercontent.com/DantSu/ESCPOS-ThermalPrinter-Android/master/README.md)).
- Sunmi's `openDrawer` is limited to desktop devices with a drawer ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf)).
- The iMin cash box uses RJ12, and the D4 Pro uses a separate SDK call ([iMin docs](https://oss-sg.imin.sg/docs/en/_sources/GeneralFunctionModules.rst.txt)).
- The docs.sunmi.com navigation has a "Cash Drawer Development" topic, but its content was not readable ([docs.sunmi.com](https://docs.sunmi.com/en-US/cdixeghjk491/xmafeghjk535)).

Concerns:
- No official description of the ESC/POS drawer pulse command itself was read, only library and vendor APIs.

Assessment: keep the drawer behind one "open drawer" function with a per-device strategy (vendor call or ESC/POS pulse), chosen in device settings.

Alternatives: none listed.

### Hardware scanners as keyboard wedge or broadcast

USB, Bluetooth HID and built-in scan engines either type the code like a keyboard or send a broadcast.

- Sunmi scanners act as a keyboard by default, KeyEvent is the default output, and broadcast is an alternative ([Sunmi guide](https://file.cdn.sunmi.com/SUNMIDOCS/Barcode-Scanner-User-Guide-20201202.pdf)).
- In broadcast mode, data cannot be filled onto the input box ([Sunmi guide](https://file.cdn.sunmi.com/SUNMIDOCS/Barcode-Scanner-User-Guide-20201202.pdf)).
- iMin documents a scan broadcast named `com.imin.scanner.api.RESULT_ACTION` ([iMin docs](https://oss-sg.imin.sg/docs/en/_sources/GeneralFunctionModules.rst.txt)).

Concerns:
- The two vendors use different action strings and keys, so the app needs one scan-input abstraction.

Assessment: support keyboard-wedge input through key events first because it works on any scanner. Then add Sunmi and iMin receivers, then the camera.

Alternatives: none listed.

### ML Kit Barcode Scanning (bundled model and Play services model)

On-device barcode decoding in the cashier app with a custom camera screen.

- The bundled model is `com.google.mlkit:barcode-scanning:17.3.0`, and it adds about 2.4 MB to the app. It requires Android API level 23 or above ([ML Kit](https://developers.google.com/ml-kit/vision/barcode-scanning/android)).
- The Play services variant is `play-services-mlkit-barcode-scanning:18.3.1` ([ML Kit](https://developers.google.com/ml-kit/vision/barcode-scanning/android)). Its model downloads at first use unless the manifest asks for download at install time, and requests before that return nothing ([ML Kit](https://developers.google.com/ml-kit/vision/barcode-scanning/android)).
- The newest barcode change in the release notes is 7 Aug 2024 (16 KB page size support). Every later release table, up to 8 Dec 2026, marks barcode-scanning 17.3.0 as not updated ([release notes](https://developers.google.com/ml-kit/release-notes)).
- The ML Kit release notes mark 17.3.0 as updated on 7 Aug 2024. The ML Kit page itself shows no date ([release notes](https://developers.google.com/ml-kit/release-notes), [ML Kit page](https://developers.google.com/ml-kit/vision/barcode-scanning/android)).
- Google Maven metadata gives latest 17.3.0 with a last-updated date of 2024-08-07 ([metadata](https://dl.google.com/android/maven2/com/google/mlkit/barcode-scanning/maven-metadata.xml)).

Concerns:
- No barcode release since 7 Aug 2024, more than two years, though the library still appears in release tables through Dec 2026.
- The Play services model depends on Google Play services and a first download, which is a risk on devices without Play services and for a first use made offline.

Assessment: the bundled model is the right choice when target devices may lack Google Play services, because it works offline with no download. 2.4 MB is small for this project. The Play services model is a poor fit as the only path for Sunmi and iMin devices.

Alternatives: hardware scanners through keyboard or broadcast, which are faster at a retail counter, with the camera as a fallback.

### Google code scanner (`play-services-code-scanner`)

A ready-made scanning screen provided by Google Play services, with no camera permission and no own UI.

- The dependency is `play-services-code-scanner:16.1.0` ([code scanner](https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner)).
- The app does not need to request camera permission ([code scanner](https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner)).
- It uses an unbundled library that must be downloaded before use ([code scanner](https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner)).
- Google Maven shows 16.1.0 as latest, last updated 2023-08-01 ([metadata](https://dl.google.com/android/maven2/com/google/android/gms/play-services-code-scanner/maven-metadata.xml)).

Concerns:
- It requires Google Play services and a module download, which fails the "no Play services" case.

Assessment: quick to add as an optional "scan with camera" button on devices with Play services. It cannot be the only scanning path.

Alternatives: CameraX with the bundled ML Kit model.

### CameraX (`androidx.camera`)

Camera preview and image analysis that feed ML Kit for in-app barcode scanning.

- Main artifacts (camera-core, camera2, lifecycle, view, compose, mlkit-vision) are stable at 1.7.0, dated November 18, 2026. `camera-viewfinder` has no stable release ([CameraX releases](https://developer.android.com/jetpack/androidx/releases/camera)).
- The default minSdk moved from API 21 to API 23 since 1.5.0-rc01 ([CameraX releases](https://developer.android.com/jetpack/androidx/releases/camera)).
- The Camera2Interop V1 classes are deprecated ([CameraX releases](https://developer.android.com/jetpack/androidx/releases/camera)).
- The ML Kit analyzer artifact `camera-mlkit-vision` is part of the group ([CameraX releases](https://developer.android.com/jetpack/androidx/releases/camera)).

Concerns:
- The notes about compileSdk 37 and AGP 9.2.0 come from the 1.7.0-alpha02 section (July 2026). In that section a line also says the compileSdk 37 requirement was removed, so it is unclear whether 1.7.0 final still needs AGP 9.2.0 for Compose ([CameraX releases](https://developer.android.com/jetpack/androidx/releases/camera)).

Assessment: CameraX stays the standard way to run a preview with ML Kit. For a barcode screen on a 3 GB device, keep the analysis resolution low and close each ImageProxy. Check the AGP and compileSdk requirement on the real 1.7.0 build before the toolchain is fixed.

Alternatives: Google code scanner, which needs no camera code but needs Google Play services.

### Google Play services on Sunmi and iMin devices

Decides whether features that depend on Play services can be assumed.

- Sunmi says GMS is only on its Android-only devices, not on dual-system devices ([Sunmi V3 family](http://www.sunmi.com/en/v3-family)).
- The Sunmi V2s page says the product is discontinued and gives no Android version, RAM or GMS line ([V2s](http://www.sunmi.com/en/v2s/)).
- The Sunmi V2s Plus page also says discontinued. It states Android 11 and has a "GMS" product tab, but gives no Play Store statement ([V2s Plus](http://www.sunmi.com/en/v2s-plus/)).
- iMin says it became a GMS licensee in 2024 ([iMin about](https://www.imin.com/about-us)).
- The iMin model list labels some models GMS (for example Swift 2 Pro and Falcon 2). Others do not mention it (for example Swift 2, Swan 1 Pro and Lark 1) ([model list](https://www.imin.com/mobile-pos-systems/)).
- The Swift 2 product page lists GMS in its certifications, while the model list does not mention GMS for Swift 2. The two iMin pages disagree ([Swift 2](https://www.imin.com/product/swift-2/)).
- The Swift 2 is Android 13 with a 32-bit OS and 2 GB RAM ([Swift 2](https://www.imin.com/product/swift-2/)).

Concerns:
- The project's 64-bit and 3 GB RAM minimums exclude the iMin Swift 2, and the V2s family is end-of-sale.
- GMS depends on the exact model, so the cashier app cannot assume Google Play services.

Assessment: design every hardware path (print, scan, photo picking) to work without Google Play services. Keep Play-services features optional.

Alternatives: none listed.

### Coil 3 (`io.coil-kt.coil3:coil-compose`)

Loads and caches product photos in Compose, with memory and disk caches and a network layer.

- 3.7.0 is the newest release, published 2026-12-08. 3.6.3 came on 2026-09-18 ([releases](https://api.github.com/repos/coil-kt/coil/releases?per_page=6), [Maven](https://repo1.maven.org/maven2/io/coil-kt/coil3/coil-compose/maven-metadata.xml)).
- 3.7.0 raises Android minSdk to 24, adds an HttpEngine network artifact and bumps Kotlin and Compose Multiplatform. The changelog summary gives Kotlin language 2.3 as the minimum ([changelog](https://coil-kt.github.io/coil/changelog/)).
- Coil 3 moved to a new Maven group and package, and network loading is no longer built in ([upgrade guide](https://coil-kt.github.io/coil/upgrading_to_coil3/)).
- Artifacts are `coil-compose` plus a network artifact: `coil-network-okhttp`, ktor, or HttpEngine (API 34 and up, or S extension 7 on 31 to 33) ([getting started](https://coil-kt.github.io/coil/getting_started/)).
- Memory and disk caches are configured in `ImageLoader.Builder` with percent or byte limits and a cache directory ([image loaders](https://coil-kt.github.io/coil/image_loaders/)).
- Coil 3 does not respect Cache-Control by default and always saves responses to its disk cache. An optional artifact changes that ([network](https://coil-kt.github.io/coil/network/)).
- Hardware bitmaps are on by default on API 26 and above ([Android memory guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- Coil 3 keeps 100% of its memory cache when the UI is hidden unless `memoryCacheMaxSizePercentWhileInBackground` is set ([Android memory guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- Java 11 bytecode is required for `coil-compose` since 3.2.0 ([FAQ](https://coil-kt.github.io/coil/faq/)).
- The previous major line, Coil 2, ended at 2.7.0, last updated 2024-07-17 ([Maven](https://repo1.maven.org/maven2/io/coil-kt/coil-compose/maven-metadata.xml)).

Concerns:
- Coil 3.7.0 needs Kotlin language 2.3 or newer, so the app's Kotlin version has to match. Its minSdk 24 is lower than the project's Android 10 floor, so it causes no conflict.
- The Coil docs pages show 3.6.3 in code samples while 3.7.0 is current, so check versions against Maven.
- Because Cache-Control is ignored by default, replaced product photos must use new URLs or keys.

Assessment: a good fit. It is Compose-first, has a small API, explicit cache sizing and a one-line background-eviction setting for 3 GB devices. Use one shared ImageLoader for the whole app. The disk cache may help offline display, but its size and eviction were not established, so the 7-day offline requirement needs its own photo storage test.

Alternatives: Glide 5.0.10.

### Glide (`com.github.bumptech.glide:glide` and `:compose`)

An alternative image loader for View and Compose.

- Core 5.0.10 is the newest release, dated 2026-11-16 (`v5.0.10 2026-11-16T21:59:09Z`). The Compose artifact is at 1.0.0-beta11 ([Maven](https://repo1.maven.org/maven2/com/github/bumptech/glide/compose/maven-metadata.xml), [releases](https://api.github.com/repos/bumptech/glide/releases?per_page=6)).
- Glide's own page calls its Compose integration beta and says several APIs are being rolled back ([Glide Compose](https://bumptech.github.io/glide/int/compose.html)).
- Glide 5.0.x targets minSdk 23 ([releases](https://github.com/bumptech/glide/releases)).
- Hardware bitmaps are disabled by default in Glide ([Android memory guide](https://developer.android.com/topic/performance/memory/bitmaps)).

Concerns:
- Compose support is still beta, which matters for a Compose-only UI.
- Android's memory guide says Glide trims only part of its caches when the UI is hidden and does not use hardware bitmaps by default ([Android memory guide](https://developer.android.com/topic/performance/memory/bitmaps)).

Assessment: a safe loader from the View era. For a Compose app Coil is the closer fit, and Glide's Compose beta status is the deciding fact.

Alternatives: Coil 3.

### Android photo picker (`PickVisualMedia`)

Lets staff pick a product photo from the gallery without a storage permission.

- Jetpack Activity 1.7.0 or newer provides `PickVisualMedia` and a fallback to the document picker when the system picker is missing ([photo picker](https://developer.android.com/training/data-storage/shared/photo-picker)).
- The fallback works on Android 4.4 and up ([photo picker](https://developer.android.com/training/data-storage/shared/photo-picker)).
- The picker is native on Android 11 or higher with module updates. Android 4.4 to 10 get a backport through Google Play services, installed by a manifest entry ([photo picker](https://developer.android.com/training/data-storage/shared/photo-picker)).
- Access to selected items lasts until restart unless `takePersistableUriPermission` is used, with at most 5,000 grants ([photo picker](https://developer.android.com/training/data-storage/shared/photo-picker)).
- The maximum-items limit is ignored on the document-picker fallback ([photo picker](https://developer.android.com/training/data-storage/shared/photo-picker)).

Concerns:
- On Android 10 without Google Play services the picker falls back to the document picker, with a different look.

Assessment: use it for catalogue photo upload on an online-only edit screen. No storage permission is needed, which suits a minimal-permission goal.

Alternatives: camera capture with CameraX, for taking a product photo in the shop.

### Resizing and compressing product photos before upload

Decode a chosen photo at a small size and re-encode it before sending it to the API.

- WebP can be encoded on Android 4.0 and up, and lossless on Android 10 and up ([supported formats](https://developer.android.com/media/platform/supported-formats)).
- AVIF decodes on Android 12 and up. Encoding is only on Android 14 and up through `MediaCodec`, not through `Bitmap.compress` ([supported formats](https://developer.android.com/media/platform/supported-formats)).
- HEIF encoding is Android 10 and up through `MediaCodec` or `HeifWriter` only ([supported formats](https://developer.android.com/media/platform/supported-formats)).
- `Bitmap.CompressFormat.WEBP` is deprecated from API 30 in favour of `WEBP_LOSSY` and `WEBP_LOSSLESS`. On Q and later, quality 100 on the old constant gives lossless ([CompressFormat](https://developer.android.com/reference/android/graphics/Bitmap.CompressFormat)).
- From API 28, use `ImageDecoder` with an `OnHeaderDecodedListener` to scale during decode. `BitmapFactory` with `inJustDecodeBounds` and a power-of-two `inSampleSize` is the documented path for API 27 and lower ([load bitmap](https://developer.android.com/topic/performance/graphics/load-bitmap)).
- `inSampleSize` must be a power of two. A 2048x1536 image at sample 4 uses 0.75 MB instead of 12 MB in ARGB_8888 ([load bitmap](https://developer.android.com/topic/performance/graphics/load-bitmap)).
- `ImageDecoder` offers `setTargetSize` and `setTargetSampleSize`, a low-RAM memory policy that can trade image quality for memory, and a default per-decode limit of 0.5 GiB ([ImageDecoder](https://developer.android.com/reference/android/graphics/ImageDecoder)).
- `ImageDecoder` decode calls can take seconds and belong on a worker thread ([ImageDecoder](https://developer.android.com/reference/android/graphics/ImageDecoder)).

Concerns:
- With a minimum of Android 10, WebP is the only modern format that `Bitmap.compress` can write on every supported device. AVIF writing would need `MediaCodec` and Android 14 or newer.
- `ImageDecoder` needs API 28 or newer, which the Android 10 floor satisfies, so `BitmapFactory` sampling is only a fallback.

Assessment: decode with `ImageDecoder` to a target size near the largest displayed size, then compress to lossy WebP, or JPEG where the server needs it. AVIF upload would be an extra for newer devices only.

Alternatives: JPEG through `Bitmap.compress`, the most compatible output if the backend or other clients cannot read WebP.

### Official bitmap memory guidance for low-RAM devices

Platform rules and numbers for keeping product photos from causing out-of-memory kills on 3 GB devices. All facts below come from the [Android memory guide](https://developer.android.com/topic/performance/memory/bitmaps) unless another link is given.

- Memory depends on pixel size, not file size. Most UI images use 4 bytes per pixel ([guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- The guide has a tier for devices of 4 GB or 3 GB or less (`isLowRamDevice`), where oversized decodes and lmkd kills are the main failure ([guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- Bounded dimensions let the loader downsample. Decoding at full screen width for a two-column grid uses four times the pixel memory ([guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- The guide says to run one shared image loader per process ([guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- Android 14 stopped sending most trim callbacks. Apps must rely on `TRIM_MEMORY_UI_HIDDEN` and `TRIM_MEMORY_BACKGROUND` ([guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- A foreground service keeps the process at high priority and the BACKGROUND trim is never sent, so caches can stay pinned. The guide suggests `ProcessLifecycleOwner` ([guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- Android vitals bitmap thresholds are 200 MB for background and user-perceived services and 400 MB for cached ([guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- The cache formula caps the in-memory cache at two window-sized frames or a fraction of the memory class, and shows 0.12 of heap when `isLowRamDevice` is true ([guide](https://developer.android.com/topic/performance/memory/bitmaps)).
- Hardware bitmaps and the large WebView heap are separate memory concerns. WebView memory is mostly native and is not capped by the Java heap ([WebView memory](https://developer.android.com/develop/ui/views/layout/webapps/manage-webview-memory)). Assessment: WebView memory is not a concern for a Kotlin and Compose app.

Concerns:
- The page is guidance, not a hard limit. The thresholds are Android vitals levels for Play-distributed apps.

Assessment: set a bounded memory cache from the guide's formula, request thumbnail-sized photos from the server for the product grid, and test on a real 3 GB tablet.

Alternatives: none listed.

## Changed since the earlier project research

- The earlier research said Sunmi's printer document history ends in December 2019 with example dependency `printerlibrary:1.0.13`. That is true for the older PDF (EN-0224). A later Sunmi PDF has revisions to 2021/08/07, and its body still shows `printerlibrary:1.0.13`. Maven Central's latest is 1.0.24 from 2025-05-06 ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf), [Maven](https://repo1.maven.org/maven2/com/sunmi/printerlibrary/maven-metadata.xml)). A claim that Sunmi's current web docs show 1.0.23 was not reproduced (see Not established).
- The earlier research said Sunmi has three printer routes: AIDL service, virtual Bluetooth device and a JavaScript bridge for H5. Now the AIDL service and virtual Bluetooth are still described, and the 2021/08/07 PDF revision removed the H5 call method ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf)).
- The earlier research said the Sunmi developer portal has no cash drawer page. Now the docs.sunmi.com navigation has a "Cash Drawer Development" topic, whose content could not be read ([docs.sunmi.com](https://docs.sunmi.com/en-US/cdixeghjk491/xmafeghjk535)).
- The earlier research said the iMin SDK 2.0 coordinates and device matrix were not found. Now the iMin Printer page shows V2.0.0.18 (Android 13 and above) and V1.0.0.15 (Android 11 and below) as `com.github.iminsoftware:IminPrinterLibrary` coordinates. The repository URL and release dates are still not shown ([iMin Printer](https://oss-sg.imin.sg/docs/en/Printer.html)).
- The earlier research said iMin has a JavaScript printer SDK and that iMin's own App Store distributes the printer plugin. Now the page is read as saying V1.0 web and JavaScript routes need the iMinprinterplugin app from the iMin App Store. The reading that V2.0 does not need it was not rechecked ([iMin Printer](https://oss-sg.imin.sg/docs/en/Printer.html)).
- The earlier research said the iMin Swift 2 and Falcon 2 list GMS on the manufacturer pages. Now the Swift 2 product page lists "Google GMS", but the iMin model list marks Swift 2 Pro and Falcon 2 as GMS and shows no GMS mention for Swift 2. iMin's About page says it became a GMS licensee in 2024 ([model list](https://www.imin.com/mobile-pos-systems/), [Swift 2](https://www.imin.com/product/swift-2/), [iMin about](https://www.imin.com/about-us)).
- The earlier research said the Sunmi V2s Plus page says the product is discontinued and does not state Google Play. Now the V2s Plus page says discontinued, states Android 11 and has a "GMS" product tab, but gives no exact Play Store statement ([V2s Plus](http://www.sunmi.com/en/v2s-plus/)).
- The earlier research said Kotlin can call the Sunmi and iMin SDKs directly. Both are Android libraries, but the vendor pages read show only Java examples and neither states Kotlin support ([Sunmi PDF](https://file.cdn.sunmi.com/SUNMIDOCS/SunmiPrinter-Developer-Docs-1-1.pdf)).

## Not established

- Whether Sunmi's current docs.sunmi.com page shows `printerlibrary` 1.0.23. Only a web search summary mentions it, and the page itself returned no dependency line.
- Which Sunmi library (`printerx` or `printerlibrary`) the current Sunmi OS expects, and which Sunmi models `printerx` supports. The Sunmi developer and docs portals are script-rendered and could not be read.
- Whether either vendor supports Kotlin. No vendor page says so. A folder named `sample-ktx` exists in the PrinterX sample repository, but this was not re-checked and it shows no language or version ([sample repo](https://github.com/shangmisunmi/SunmiPrinterXSample)).
- Whether the iMin V2.0 SDK needs no helper app. The page text read did not confirm that statement.
- The built-in scanner interface of the Sunmi V2s family, and the iMin scanner engine PDF. Neither was read.
- The iMin artifact repository URL, and the release dates of V2.0.0.18 and V1.0.0.15. A V2.0.0.19 download link containing 20260422 is not a confirmed Gradle coordinate.
- An official Google Play statement for the Sunmi V2s. The page is silent. The V2s Plus has a "GMS" tab but no exact statement.
- The ESC/POS cash drawer pulse command, from an official source.
- Bluetooth LE printing from Kotlin. No maintained library with BLE evidence was read.
- The DantSu last-push date of 2024-05-14. It could not be reproduced. The release 3.4.0 and the newest master commit are both dated 23 Oct 2023.
- Other ESC/POS libraries, including Kotlin Multiplatform ones, were seen only in search results and were not checked. The escpos4k release year is not shown.
- Whether the 16 KB page-size note in the ML Kit release notes affects the bundled 17.3.0 model, and whether a 2026 barcode release exists.
- Whether CameraX 1.7.0 final still needs compileSdk 37 and AGP 9.2.0 for Compose users.
- EXIF orientation handling when decoding and re-encoding product photos. The `androidx.exifinterface` release page was not read.
- Whether the backend accepts WebP or AVIF uploads.
- Coil default memory and disk cache sizes, and its disk cache eviction. Only the configuration code was read.
- CameraX barcode-scanning latency on 3 GB devices. No performance numbers exist for any component here.
