# Phone Multi-BT Connector (USB-C Wireless Mic + Bluetooth Earbuds)

An Android companion app built with **Kotlin** and **Jetpack Compose** that lets you **use a 2.4GHz USB-C wireless collar mic for speaking** and **Bluetooth earbuds for listening** at the same time—and verify the setup live before joining a **WhatsApp, Zoom, or Google Meet** call.

---

## Why This Exists
On Android, connecting **two Bluetooth Classic audio devices** (e.g., Bluetooth earbuds + a separate Bluetooth mic) at the same time fails during calls because Android's Audio HAL only allows **one active Bluetooth voice (HFP/SCO) route** in Call Mode (`MODE_IN_COMMUNICATION`).

**The Solution:**
Use a **2.4GHz wireless collar mic with a USB-C receiver** alongside **Bluetooth earbuds**:
- **Speaking (Input):** USB-C Wireless Collar Mic (recognized by Android as a `USB Audio` device)
- **Listening (Output):** Bluetooth Earbuds (recognized as `Bluetooth A2DP / SCO / LE Audio`)

Because the mic uses USB-C instead of Bluetooth, there is **zero Bluetooth profile conflict**.

---

## Tech Stack
- **Language:** Kotlin (`JVM 17`)
- **UI Framework:** Jetpack Compose + Material 3 (`androidx.compose.material3`)
- **Android Audio APIs:**
  - `AudioManager` & `AudioDeviceCallback` (real-time hot-plug detection)
  - `AudioDeviceInfo` (identifying USB-C vs. Bluetooth A2DP / SCO / LE Audio endpoints)
  - `AudioRecord.setPreferredDevice()` & `AudioTrack.setPreferredDevice()` (split input/output routing)
- **Concurrency:** Kotlin Coroutines & `StateFlow`
- **Build System:** Gradle (Kotlin DSL), AGP `8.5.2`, `minSdk 26`, `targetSdk 35`

---

## Features
- **Real-Time Device Detection:** Automatically detects when you plug in a USB-C wireless mic receiver or connect Bluetooth earbuds.
- **Readiness Status Card:** Immediately tells you if both **USB-C Wireless Mic** and **Bluetooth Earbuds** are connected and ready for WhatsApp, Zoom, or Google Meet.
- **Smart Auto-Selection:** Automatically selects the USB-C mic as the **Input (Speaking)** device and Bluetooth earbuds as the **Output (Listening)** device, with manual override options.
- **Live Mic → Earbuds Tester:** Streams audio in real time from your USB-C mic to your Bluetooth earbuds so you can test volume, clarity, and routing before a call.

---

## Where You Should Take Care (Important Notes)
1. **Permissions:** The app requires `RECORD_AUDIO` (for mic access and live testing) and `BLUETOOTH_CONNECT` (on Android 12+ to read connected Bluetooth device names).
2. **USB-C OTG:** Some Android phones (especially certain Realme, Oppo, or Vivo models) require **OTG Connection** to be enabled in Settings before a USB-C wireless mic receiver is powered and detected.
3. **Echo During Live Test:** When using the **Test Live Mic → Earbuds** button, keep your earbuds in your ears (not near the mic) to avoid audio feedback/echo.
4. **Charging While Calling:** Since the USB-C port is occupied by the mic receiver, use a **USB-C splitter/hub with PD passthrough** if you need to charge during long calls.

---

## Limitations
- **Does Not Split Two Bluetooth Classic Devices for External Calls:** A normal (non-rooted) Android app cannot force WhatsApp, Zoom, or Google Meet to use *two different Bluetooth Classic devices* simultaneously—Android's system Audio HAL enforces a single Bluetooth SCO/HFP communication device.
- **System-Wide Override:** `setPreferredDevice()` applies to audio streams created inside this app (such as the live tester). External apps (WhatsApp, Zoom, Meet) manage their own audio streams, which is why the **USB-C Mic + Bluetooth Earbuds** hardware combination is required.
- **Android Only:** iOS does not expose equivalent public APIs for third-party split audio routing.

---

## Getting Started
1. Clone this repository:
   ```bash
   git clone https://github.com/mr-boombanstic/Phone-Multi-BT-Connector.git
   ```
2. Open the project in **Android Studio** (Koala / Ladybug or newer).
3. Connect your Android phone (API 26+) via USB debugging or build an APK.
4. Plug in your **2.4GHz USB-C wireless mic receiver**, pair your **Bluetooth earbuds**, and tap **Test Live Mic → Earbuds**.
