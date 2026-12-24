> # 🌐 USER WEBSITE
> **Official Orfeusz Gateway website:** [szotsy.github.io/Zello-Android-Radio-Gateway](https://szotsy.github.io/Zello-Android-Radio-Gateway/)
>
> **Downloads, installation guide and user documentation in one place.**
> [**➡️ OPEN THE WEBSITE**](https://szotsy.github.io/Zello-Android-Radio-Gateway/)

---

# Orfeusz Gateway

> **Development:** I develop and maintain Orfeusz Gateway independently.

![Orfeusz Gateway – Android, Zello és rádió](images/Orfeuszbanner.png)

Android-based two-way Zello ↔ radio gateway application. **Now also compatible with CH914x Bluetooth BLE–UART adapters – no USB cable or OTG connection required.**

> **OPERATING REQUIREMENT:** Always enable **Do Not Disturb** on the Android device running Orfeusz Gateway. Otherwise, notification sounds from the device – including message and system alerts – may be transmitted over the radio.
>
> **RADIO FREQUENCY USE – AT THE USER'S OWN RESPONSIBILITY!** Users are responsible for selecting radio frequencies and bands that may legally be used in their country. Before installation and transmission, check the local frequency regulations, licensing and equipment-use requirements, and any applicable power limits. If in doubt, contact the relevant national communications authority.

![Android](https://img.shields.io/badge/ANDROID-3D3D3D?style=for-the-badge&logo=android&logoColor=white) ![Zello](https://img.shields.io/badge/ZELLO-F36C21?style=for-the-badge&logoColor=white) ![Radio Gateway](https://img.shields.io/badge/RADIO_GATEWAY-171717?style=for-the-badge&logoColor=white) ![Version](https://img.shields.io/github/v/release/szotsy/Zello-Android-Radio-Gateway?display_name=tag&style=for-the-badge&label=VERSION&color=F36C21)

**[📚 HU / EN documentation and knowledge base](wiki/README.md)**


## ⬇️ Orfeusz Gateway – Download APK

**[⬇️ DOWNLOAD APK – direct, one-click download](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest/download/Orfeusz.Gateway.apk)**

The link above always downloads the installer from the latest stable release. You do not need to search through the GitHub Assets list.

[View all releases and previous versions](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases)

> **Licence:** starting with version **1.10.75**, the source code is distributed under **GNU GPL-3.0-only**. You may use, modify and redistribute covered code under that licence, including its source-code and notice requirements when distributing binaries. Versions 1.10.75–1.10.74 and earlier releases remain under the terms that accompanied their original publication. See [LICENSE](LICENSE), [licensing scope](LICENSING.md), the [Hungarian guide](LICENC_HU.md), [third-party notices](THIRD_PARTY_LICENSES.md), and [trademark policy](TRADEMARK.md). The Orfeusz Gateway name and logo are not licensed by the GPL.


<details>

<summary><strong>Download and installation</strong></summary>


**Most users do not need to clone the source code or use Android Studio.** Download the ready-to-install APK from the official GitHub Releases page.

### 1. Download the APK

1. Open the [latest Orfeusz Gateway release on GitHub](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest).
2. Under **Assets** in the latest release, find the installer file with the `.apk` extension. Its name looks like `Orfeusz.Gateway_v1.10.63.apk`.
3. Tap the APK file to download it to your phone.
4. Only install APKs from the official project page above. The **Source code (zip)** and **Source code (tar.gz)** files contain developer source code; they are not the installer intended for regular users.

### 2. Install on Android

1. Open the downloaded APK from the notification shade or your phone's **Downloads** folder.
2. If Android asks, allow the app you used to open the file – such as your browser or file manager – to install apps from that source. Depending on the Android version and manufacturer, this setting may be called **Install unknown apps** or similar.
3. Return to the installer and tap **Install**.
4. When installation is complete, open **Orfeusz Gateway**.

**Important – one-time migration to the official 1.10.67 release:** The signing key changed when the project moved from debug-signed test builds to the official release-signing key. Android cannot install the 1.10.67 official APK as an update over an older installation signed with the previous debug key. Before installing 1.10.67 from the official project website, **uninstall the currently installed Orfeusz Gateway app**, then install the downloaded 1.10.67 APK. Uninstalling removes the app's local data and settings; make a note of any settings you need to restore before proceeding. This is a one-time migration: subsequent releases signed with the same official release key should install as normal updates.

### 3. First launch and radio connection

1. On first launch, review and grant the Android permissions actually requested by the application.
2. Select the adapter and operating mode. In addition to traditional USB-UART, **version 1.11.7 adds CH914x Bluetooth BLE–UART support**: the app discovers and connects to BLE adapters and handles RTS transmit control and CTS feedback. This also helps on Android devices where simultaneous USB/OTG data connection and charging is difficult. Zello VOX is also available without a UART adapter, using a suitable audio cable.
3. The 1.11.3 VOX feature is currently a **pre-release test feature**, not a stable release. [Download and details: Orfeusz Gateway 1.11.3](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/tag/1.11.3). A compatible USB–UART adapter is still required for traditional UART/CTS–RTS mode. Radio choice is not limited to UV-5R or BF-888S; other radios can be used with correctly identified connections and suitable electrical interfacing. See the [English wiring guide](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring-en.html) for details.
4. The Zello app must also be installed and configured for use on the Android device.
5. Check the connection status indicators in Orfeusz Gateway before starting radio traffic.

**Important:** installing the app alone does not create a working radio gateway. Compatible and correctly wired radio hardware, the Zello app, reliable power and an internet connection are also required.

### Security notice

Because the app is installed directly from GitHub rather than the Google Play Store, Android or Play Protect may display a warning. This alone does not prove that the app is malicious, but **do not ignore a specific malware detection**. Always verify the download source and use only files published on the official [GitHub Releases](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest) page.

</details>

<details>

<summary><strong>OG Remote – browser-based remote monitoring</strong></summary>

**OG Remote** lets you monitor and manage an Orfeusz Gateway station from another device's browser over your local network. No separate app is required on the monitoring device.

In version 1.11.7, the remote interface also provides **BLE adapter controls and BLE device signal strength**, plus signal-quality information for the Gateway's active network (Wi-Fi or mobile data). Updated status indicators and remote controls make it easier to monitor the station.

The Gateway can run on a phone, tablet or permanently installed Android device. Check its status from a PC, laptop or another phone without physically accessing the Android device.

[**OG Remote – full guide and details**](https://szotsy.github.io/Zello-Android-Radio-Gateway/remote-en.html)

![OG Remote – Gateway overview](images/OGR1.jpg)

![OG Remote – device and connection status](images/OGR2.jpg)

![OG Remote – remote controls](images/OGR3.jpg)

![OG Remote – diagnostics](images/OGR4.jpg)

</details>

<details>

<summary><strong>What is Orfeusz Gateway for?</strong></summary>


**Orfeusz Gateway** is an Android-based radio gateway application that enables two-way communication between conventional radio traffic and the Zello network.

Radio transmissions received from a conventional radio can be forwarded to Zello users, while audio coming from Zello can be transmitted through the connected radio. This allows users of the two different communication systems to communicate with one another.

It also means that people who do not own a handheld radio can take part in radio communication: all they need is an internet-connected smartphone running the Zello app.

And the possibilities do not stop there. If another Zello gateway is operating in a different location, the two gateways can carry conventional radio traffic across enormous distances – potentially to the other side of the world.

**The more gateway stations connected to the same Zello channel, the more locations your transmission can reach.** Imagine sitting on your sofa at home, holding your little handheld radio, and reaching radio users in another city, another country or even another continent – provided that a suitably configured gateway is operating there too.

Orfeusz Gateway therefore **combines the simplicity of conventional radio with the geographical reach of the internet**, creating a genuine two-way communication link between radio and Zello.

> **Important – radio selection and electrical interfacing:** Orfeusz Gateway is not limited to the Baofeng UV-5R or BF-888S. **In principle, any radio can be used if its wiring points are known and its audio and control signals can be correctly interfaced with the radio interface.** Identify the microphone input (MIC), speaker output, PTT and, where required, squelch signal; also verify signal levels, common ground and electrical compatibility. Do not connect an unknown radio directly without checking its pinout and electrical characteristics. The UV-5R wiring shown below is one example, not a mandatory radio model. The current status of verified and under-test USB–UART adapters is published in the [USB–UART compatibility list](https://szotsy.github.io/Zello-Android-Radio-Gateway/usb-uart-compatibility-en.html); make sure CTS, GND and RTS are physically exposed on the exact adapter board. The radio interface wiring diagram and parts list are available in the [English wiring guide](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring-en.html); the [Hungarian guide](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring.html) is also available.

</details>

<details>

<summary><strong>USB–UART adapter compatibility and testing requests</strong></summary>


Adapter names, identifiers, test status and notes are supplied by the [central USB–UART compatibility registry](https://szotsy.github.io/Zello-Android-Radio-Gateway/usb-uart-compatibility-en.html). This is the single source of truth; always check it before purchasing.

Request an evaluation through the [USB–UART compatibility request form](https://github.com/szotsy/Zello-Android-Radio-Gateway/issues/new?template=usb_uart_compatibility.yml). Requests are tracked as GitHub Issues.

</details>

<details>

<summary><strong>Replacing legacy PC-based Zello gateways</strong></summary>


Orfeusz Gateway is an Android-based alternative to legacy radio gateways built around the PC version of the Zello client. With the retirement of the old PC client, you do not necessarily have to abandon a radio gateway you already own: Orfeusz Gateway can bring a compatible existing setup back into service by moving the gateway operation to an Android device.

This lets you continue using your previously built radio system without relying on the PC-based Zello client, provided that its radio and interface hardware are compatible. **Important:** direct reuse depends on the existing hardware design. The radio model itself is not a restriction; the key requirements are identifying the correct audio and control points, providing proper electrical interfacing, and using a compatible USB–UART adapter.

</details>

<details>

<summary><strong>Compact, self-contained mobile gateway – no PC required</strong></summary>


One of the key advantages of Orfeusz Gateway is that the gateway does not require a separate laptop or desktop computer for operation. **The Android phone itself runs the application and performs the gateway's computing, networking and control tasks.** The radio interface and a compatible radio are connected to the phone; a suitable power source and internet connection are still required.

This makes it possible to build a simpler, compact mobile gateway. The host computer, display, battery and mobile network connection are already integrated into a single device. Compared with a Raspberry Pi-based setup, this can reduce the number of separate computer components and accessories that need to be assembled. This does not mean it is physically smaller than every Raspberry Pi: for example, the Raspberry Pi Zero 2 W is itself extremely small. The advantage is the integration of these functions into the phone and the simpler overall setup.

The mobile design supports several practical deployment scenarios:

- **Vehicle-mounted gateway:** during field deployments or events, the gateway can remain in a vehicle, turning it into a mobile communications node.
- **Portable unit:** the phone, radio and interface can be installed in a compact, properly secured and protected enclosure.
- **Temporary field deployment:** during hikes, operations across large areas or events, the gateway can be placed at a suitable location where stable power, internet access and radio coverage are available.

For field use, the equipment must be protected against rain, dust, overheating and mechanical damage. The phone-based design simplifies deployment, but it does not replace a suitable radio antenna, reliable power and an internet connection at the operating location.

### Continuous 24/7 operation – power and battery protection

If the Android device running the Gateway is powered continuously or operates 24/7, and it has a battery-protection or charge-limit feature, **it is recommended to set the charging limit to 80%**. This can reduce the stress associated with keeping the battery at a high state of charge for extended periods. The feature name and availability vary by manufacturer, model and Android version; look in the device settings for options such as Battery protection, Charging protection or Charge limit.

To keep the Android device charging while the USB–UART adapter remains connected, use a **USB-C OTG hub that supports USB Power Delivery (PD) pass-through charging**. The hub provides the USB data connection for the USB–UART adapter while its PD input supplies charging power to the phone or tablet. Useful search terms include *USB-C OTG hub PD pass-through*, *USB-C OTG hub with charging* and *USB-C hub with PD charging*.

For older devices with a micro-USB port, the equivalent accessory is an **OTG Y-cable with a charging input**. Before buying, verify that the exact hub or cable supports simultaneous USB-host/data operation and charging, and that the Android device itself supports this mode. Not every OTG adapter or Android device supports simultaneous host operation and charging. Use a reliable power supply with suitable output for the device.

</details>

<details>

<summary><strong>Required hardware and upcoming documentation</strong></summary>


- A suitable radio – use is not limited to the Baofeng UV-5R or BF-888S.
- An audio/PTT radio interface or suitable direct cable connection adapted to the selected radio.
- **USB–UART mode:** a compatible USB adapter with CTS, GND and RTS physically exposed.
- **Bluetooth BLE–UART mode:** a WCH CH914x BLE-UART adapter, providing the UART data connection over Bluetooth with RTS transmit control and CTS feedback.
- **Zello VOX mode:** the 1.11.3 pre-release experimentally supports operation without a USB–UART adapter, using a suitable audio cable between the phone and radio. This is currently a test feature, not part of the stable release.
- Verified and under-test USB–UART models are listed in the [public compatibility registry](https://szotsy.github.io/Zello-Android-Radio-Gateway/usb-uart-compatibility-en.html).

**Wiring documentation:** the radio interface diagram and detailed parts list are available in the [English wiring guide](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring-en.html). The [Hungarian guide](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring.html) is also available.

### Wiring example: Baofeng UV-5R – mainboard points

The following is one specific wiring example for the **Baofeng UV-5R 5R-ver22 / 160402 mainboard revision**. For other radios, identify the correct microphone, speaker, PTT and, where required, squelch connections on the actual device and interface them appropriately.

| Pin | Wire colour | Function |
|---:|---|---|
| 1 | Green | Radio squelch |
| 2 | Black | GND |
| 3 | Red | PTT |
| 4 | White | Radio speaker |
| 5 | Yellow | Radio microphone (MIC) |

![Baofeng UV-5R 5R-ver22 160402 mainboard wiring – photo 1](images/BF-UV5Rwiring.jpg)

![Baofeng UV-5R 5R-ver22 160402 mainboard wiring – photo 2](images/BF-UV5Rwiring2.jpg)

**Important:** wiring points may differ between mainboard revisions. Always identify and verify the points on your own radio before soldering. The radio’s original microphone and speaker must be removed.

### Optional cooling – for continuous 24/7 operation

Optional cooling can be added to the radio interface. Consider it if the gateway is intended to run continuously, including around the clock (24/7). It is not a required part of the basic circuit.

**External power supply:** for a system configured for 24/7 operation, the UV-5R radio requires a separate external **8.4 V / 2 A** power supply.

![Orfeusz Gateway optional cooling – image 1](images/Opcionális1.jpg)

![Orfeusz Gateway optional cooling – image 2](images/Opcionális2.jpg)

See the [English wiring guide](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring-en.html) for the images and additional details.

**Don't be intimidated by the build!** If you have soldered before, you should be able to assemble it by following the wiring diagrams with only basic soldering and electronics knowledge. You do not need advanced electronics skills – just a little patience and basic hands-on ability.

**Repository:** `szotsy/Zello-Android-Radio-Gateway`  
**Default branch:** `main`  
**Package:** `com.videotourzala.zellogateway`


</details>

<details>

<summary><strong>Hardware gallery</strong></summary>


The following presentation images were AI-re-rendered from photographs of the original Orfeusz Gateway system. They illustrate the appearance and general layout of the real system; however, due to the AI re-rendering, **the electrical circuit, wiring and small electronic details may not be accurate**. The radio interface wiring diagram and parts list are available in the [English wiring guide](https://szotsy.github.io/Zello-Android-Radio-Gateway/wiring-en.html). Use the verified diagram and check the actual pinout of your own components before assembly.

| Complete system | Radio interface | Internal electronics detail |
|---|---|---|
| ![Orfeusz Gateway complete system concept](images/Gateway-system-illustration.png) | ![Radio interface concept](images/Radio-interface-illustration.png) | ![Radio interface internal detail concept](images/Radio-interface-detail-illustration.png) |

</details>

<details>

<summary><strong>Screenshots</strong></summary>


The following current application screenshots show the main gateway states and settings.

| Receive gateway | No connection |
|---|---|
| ![Receive gateway](images/Vetelezakapu.jpg) | ![No connection](images/Nincskapcsolat.jpg) |

| Additional menu | Connected |
|---|---|
| ![Additional menu](images/Egyebekmenü.jpg) | ![Connected](images/Csatlakozva.jpg) |

| Settings | Transmitting |
|---|---|
| ![Settings](images/Beállítások.jpg) | ![Transmitting](images/Adásbanakapu.jpg) |

</details>

<details>

<summary><strong>Android security warnings and permissions</strong></summary>


### If Android displays a security warning

Orfeusz Gateway is distributed through GitHub Releases rather than the Google Play Store. For that reason, Android or Google Play Protect may display a security notice during installation or request an additional scan. **Such a notice alone does not prove that an application is malicious.**

I develop this app specifically to provide two-way audio communication between Zello and a connected radio, and to control the USB–UART connection to the radio interface. It is not designed to damage the device or deceive the user. Before installing, make sure you downloaded the APK from the project's official [GitHub Releases page](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest). I do not recommend installing renamed, modified or third-party APK files. If Android identifies a specific threat, do not dismiss the alert automatically; verify the file's origin and the authenticity of the release.

### Do Not Disturb – required operating setting

Keep **Do Not Disturb** enabled on the Android device running Orfeusz Gateway throughout radio operation. If it is disabled, notification sounds from the phone – including message alerts, app notifications and system sounds – may be routed to the radio audio output and transmitted. This can disrupt radio traffic and put unintended audio on the radio network.

Enable Do Not Disturb before starting the gateway and make sure it does not turn off automatically during operation. The exact menu path may vary by Android version and device manufacturer.

### Required Android permissions

For the application to work correctly, grant the Android permissions that it actually requests. Denying or later revoking permissions may restrict certain functions, such as audio handling or background operation, and can prevent the Zello-to-radio connection from working as intended.

- On first launch, review the Android permission prompts and grant the permissions requested for the app's operation.
- When connecting the USB–UART adapter, also allow the USB-device access prompt displayed by Android.
- If you previously denied a permission, review it under **Android Settings → Apps → Orfeusz Gateway → Permissions**. Menu names may vary by Android version and device manufacturer.
- Grant permissions only to the official app, and approve only prompts that Android actually displays.

</details>

<details>

<summary><strong>Current release and source status</strong></summary>


- The latest stable release version is available automatically on the [GitHub Releases page](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest).
- Version Code: **100**.
- The latest APK is available on the [GitHub Releases page](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest).
- Publish a new GitHub Release only after the APK has been built and verified.

</details>

<details>

<summary><strong>1.10.57 – Release notes</strong></summary>


- Updated the foreground service notification title to **Orfeusz Gateway active**.
- Tapping the notification opens the Orfeusz Gateway application.
- The Zello connection status panel is clickable: it launches Zello or brings it to the foreground if it is already running.
- A warning is displayed if Zello cannot be launched.
- Notifications are available in Hungarian, English, German and Russian.
- Existing USB–UART, RTS, CTS and PTT control logic remains unchanged.

</details>

<details>

<summary><strong>Update architecture</strong></summary>


### Legacy migration path

The root `update.json` is retained for compatibility with installations that still use the legacy JSON-based updater. It is retained unchanged for legacy compatibility; the current updater uses the GitHub Releases API.

### Current updater

Starting with 1.10.46, the app checks the latest stable GitHub Release through the GitHub Releases API:

`https://api.github.com/repos/szotsy/Zello-Android-Radio-Gateway/releases/latest`

Newer app versions do not need `update.json` to discover subsequent releases. The app compares the release tag with its installed Gradle version and only looks for an APK asset when a newer release is available.

</details>

<details>

<summary><strong>Publishing a release</strong></summary>


See [RELEASE_PROCESS.md](RELEASE_PROCESS.md) for the build, device-verification and publishing checklist. The release workflow validates the versioned APK, creates the stable-name download asset and publishes a SHA-256 checksum.

</details>

<details>

<summary><strong>Release asset naming</strong></summary>


For a release tag such as `1.10.50`, the APK asset must be named exactly:

`Orfeusz.Gateway_v1.10.50.apk`

The release tag and APK asset filename are separate values and both must match the intended release.

</details>

<details>

<summary><strong>Tested devices</strong></summary>


I have tested the application on the following Android devices:

<!-- TESTED_DEVICES_TABLE_START -->
| Device | Test status |
|---|---|
| Samsung Galaxy S23 | Tested |
| Samsung Galaxy Tab A7 | Tested |
| Xiaomi Redmi Note 8 | Tested |
| Xiaomi Redmi A5 | Tested |
<!-- TESTED_DEVICES_TABLE_END -->

This list includes devices that have actually been tested. Compatibility with other devices and Android versions is not implied.

</details>

<details>

<summary><strong>Android version compatibility</strong></summary>


- **Minimum supported Android version: Android 6.0 (Marshmallow, API 23).**
- The source project's minSdk setting allows installation on Android 6.0 and newer versions.
- Zello package visibility queries are declared in the manifest for Android 11 and later; this does not restrict operation on older Android versions.
- The minimum Android version is a project configuration requirement, not a claim that every Android release or device has been individually tested. See “Tested devices” for the devices actually tested.

</details>

<details>

<details>

<summary><strong>1.11.7 – Release notes</strong></summary>

- WCH CH914x Bluetooth BLE–UART support: device discovery, connection, RTS transmit control and CTS feedback.
- Unified BLE/USB adapter handling while preserving existing USB-UART operation and supporting adapter switching.
- BLE connection and signal monitoring, more reliable GATT communication and PTT state recovery.
- OG Remote: BLE controls, BLE device signal level, and the Gateway's active Wi-Fi/mobile network signal quality.
- Improved VOX guidance, headset detection and more precise PTT/CTS/RTS timing diagnostics.
- Papagaj mode: AGC, look-ahead limiter, noise reduction, and speech/digital-radio audio profiles.
- Improved Bluetooth and location permission handling, first-launch guidance and stability.

**Minimum Android:** 6.0 (API 23)

[Orfeusz Gateway 1.11.7 release and APK](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/tag/1.11.7).

</details>

<summary><strong>1.10.63 – Release notes</strong></summary>


- Added a guided first-launch permission assistant with clear explanations.
- Guides microphone and notification permissions and battery-optimization exemption.
- Missing permissions can be checked and granted later; USB/USB–UART access remains separate.
- Permission guidance is available in Hungarian, English, German and Russian.
- Existing USB–UART, RTS, CTS and PTT control logic remains unchanged.

**Version Code:** 100 · **Minimum Android:** 6.0 (API 23)

APK: [Orfeusz.Gateway_v1.10.63.apk](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/download/1.10.63/Orfeusz.Gateway_v1.10.63.apk).

</details>

<details>

<summary><strong>1.10.62 – Release notes</strong></summary>


- Large screens (available width of at least 700 dp) use a two-column layout: USB–UART, radio and Zello status indicators on the left; action buttons on the right.
- Narrow phone screens retain the original single-column layout.
- The scroll-down arrow is shown only when additional scrollable content exists.
- Zello installation state refresh is event-driven; no continuous polling is used.
- The Zello Play Store link uses the `com.loudtalks` package ID.
- USB–UART, RTS, CTS and PTT control logic remains unchanged.

**Version Code:** 99 · **Minimum Android:** 6.0 (API 23)

APK: [Orfeusz.Gateway_v1.10.62.apk](https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/download/1.10.62/Orfeusz.Gateway_v1.10.62.apk).

</details>

<details>

<summary><strong>Hardware compatibility</strong></summary>


### 🇬🇧 English

**Bluetooth BLE–UART adapter:** version 1.11.7 supports the WCH CH914x family, including BLE discovery, connection, RTS transmit control and CTS feedback. Check the exact adapter variant and wiring before use.

**USB–UART adapters:** see the compatibility list for verified, under-test and not-yet-verified models.

Always check the [public USB–UART compatibility list](https://szotsy.github.io/Zello-Android-Radio-Gateway/usb-uart-compatibility-en.html) before purchasing. The exact breakout board must physically expose CTS, GND and RTS.

### 🇩🇪 Deutsch

**USB–UART-Adapter-Kompatibilität:** Den aktuellen Prüfstatus finden Sie in der öffentlichen Kompatibilitätsliste.

Der aktuelle Prüfstatus der USB–UART-Adapter ist in der öffentlichen Kompatibilitätsliste dokumentiert. Vor dem Kauf bitte die Liste und die tatsächlich herausgeführten CTS-/RTS-Anschlüsse des konkreten Adapterboards prüfen.

### 🇷🇺 Русский

**Совместимость USB–UART адаптеров:** актуальный статус проверки приведён в публичном списке совместимости.

Актуальный статус проверки USB–UART адаптеров указан в публичном списке совместимости. Перед покупкой проверьте список и наличие реально выведенных линий CTS/RTS на конкретной плате адаптера.

</details>

<details>

<summary><strong>Radio gateway safety</strong></summary>


- USB–UART RTS/CTS and PTT control are safety-critical to the gateway operation.
- Do not change the radio-control logic as part of unrelated UI, updater or documentation work.
- The Zello installation reminder is not proof of a live Zello server connection.
- Updates are manually initiated; automatic background update checks and automatic installation are intentionally not used.

</details>

<details>

<summary><strong>Development notes</strong></summary>


The AndroidIDE source project is prepared separately as a versioned ZIP package. The source project is versioned separately; release build and device verification are completed before publication. Keep the Gradle `versionName`, `versionCode`, in-app version display, diagnostic output and release notes synchronized.



</details>

<details>

<summary><strong>Licence and contributions</strong></summary>


The GitHub repository is public, but **public visibility does not grant permission to modify or build derivative versions**. This project uses a custom licence and is not distributed under an OSI-approved open-source licence. The source code may be viewed and downloaded; modification, adaptation and distribution of modified versions require the rights holder's prior written permission. Use and unchanged redistribution of the unmodified APK are governed by the terms in the LICENSE file.

</details>

<details>

<summary><strong>Trademark disclaimer and independence</strong></summary>


**Orfeusz Gateway is an independent third-party project**, distributed free of charge. No purchase price or licence fee is charged for the application. The project is not affiliated with Zello, Inc., is not an official Zello product, and is not sponsored, endorsed or officially supported by Zello.

The **Zello** name and related trademarks are the property of Zello, Inc. The name is used solely to describe compatibility and related functionality accurately. The Orfeusz Gateway name, branding and project are independent and do not imply an official partnership or endorsement.

</details>