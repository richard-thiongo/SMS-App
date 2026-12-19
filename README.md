# SMS

![Kotlin](https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-2025.05.00-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-API%2026--36-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-9.4.1-02303A?style=for-the-badge&logo=gradle&logoColor=white)
![AGP](https://img.shields.io/badge/AGP-9.0.1-0F9D58?style=for-the-badge)
![Material 3](https://img.shields.io/badge/Material%203-Glassmorphism-FF0000?style=for-the-badge)

A single-screen, glassmorphism-styled Android SMS client built with Kotlin and Jetpack Compose. Designed for dual-SIM phones with M-Pesa balance privacy blurring, gesture-driven controls, and full Default SMS app (`ROLE_SMS`) support.

---

## Features

### Dual-SIM Messaging & Filtering
- **SIM 1 / SIM 2 Differentiation**: Automatically resolves subscription IDs and slot indices via `SubscriptionManager` for both incoming and outgoing SMS.
- **Swipeable Stretchy Tabs**: Drag horizontally across **SIM 1**, **SIM 2**, and **Archived** using `HorizontalPager` synced to a containerless stretchy pill indicator (`StretchyFilterBar`), while keeping `main_bg` stationary underneath.
- **Round Unread Tab Badges**: Displays centered circular unread message counts on each tab.
- **Backgroundless SIM Selector**: Inside replyable chat threads, switch between **SIM 1** and **SIM 2** directly above the message composer without enclosing boxes.

### M-Pesa & Financial Balance Privacy
- **Default Balance Blurring**: `MpesaBalanceParser` detects M-Pesa, M-Shwari, Fuliza, and Pochi la Biashara messages and locates balance and limit amounts (`Ksh`, `KES`, `Tsh`, `USh`, `USD`, etc.).
- **Quick Reveal Controls**: Double-tap a message (or tap the blurred balance pill directly) to toggle blur on an individual message, or use the global **Blur** switch in Settings.
- **Notification Redaction**: Automatically masks balances with `[Balance Hidden]` in incoming notification previews.

### Glassmorphism Single-Screen UI
- **Wallpaper-Synced Frosted Glass**: `GlassWallpaperRoot` and `GlassSurface` render a real-time position-aligned blur of `main_bg` directly beneath standalone floating components.
- **Time-Aware Greeting**: Greets by time of day (`Good morning`, `Good afternoon`, `Good evening`) with a subtle endless neon gradient on the name.
- **Containerless Home & Settings**: Home rows float directly on `main_bg` separated by subtle horizontal dividers; unopened conversations are highlighted with a translucent `#FF0000` gradient fading to transparent.
- **Replyable vs. Broadcast Threads**:
  - Personal/phone-number contacts open as left/right chat bubbles with send/delivery status and reply composer.
  - Alphanumeric service senders and shortcodes (e.g., `MPESA`, `Safaricom`, `40400`) render as borderless single cards with replies disabled.
- **Smart Relative Timestamps**: `TimeFormatter` displays `Now`, minutes (`14m`), hours (`3h`), `Yesterday`, and dates (`Dec 4`).

### Gestures, Multi-Select & Thread Management
- **Long-Press Multi-Select & Right Icon Rail**: Holding any Home row or thread message reveals side selection checkboxes with ticks and a vertical icon-only action rail on the right edge:
  - **Home**: Pin / Unpin (with backgroundless pin icon), Archive / Unarchive (with `SIM 1` / `SIM 2` labels inside Archived), Mark as Read, Block Spam source, Delete, and Clear selection.
  - **Inside Thread**: Copy text, Unblur / Blur balance, Delete message(s), and Clear selection.
- **Pinch-to-Zoom & Curved Text Size Dial**: Two-finger pinch anywhere inside a message thread scales message text size (`11sp`–`28sp`), synced with the draggable rotary arc ruler (`CurvedTextSizeDial`) in Settings.
- **Compose & Contact Browsing**: Tap the floating chat-plus button to type a name/number, filter phone contacts inline, or launch the system contact picker (`ActivityResultContracts.PickContact`).
- **Notification Deep-Linking**: Tapping an SMS notification redirects straight into that sender's conversation thread and highlights newly opened unread messages.
- **Splash Permission Gate**: A minimal splash screen (`SimpleSplashScreen`) waits for initial permission checks and inbox loading before showing the Home screen.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin `2.2.20` |
| UI Toolkit | Jetpack Compose (BOM `2025.05.00`), Material 3 |
| Architecture | Single-Activity (`ComponentActivity`) + `AndroidViewModel` + `StateFlow` |
| Async | Kotlin Coroutines (`Dispatchers.IO`, `Dispatchers.Default`) |
| Telephony & OS | `SmsManager`, `SubscriptionManager`, `RoleManager` (`ROLE_SMS`), `Telephony.Sms`, `ContactsContract` |
| Persistence | `SharedPreferences` (`SmsPreferences`) |
| Build System | Gradle `9.4.1`, Android Gradle Plugin `9.0.1`, Java 17 toolchain |
| SDK Targets | `minSdk 26` (Android 8.0), `compileSdk 36`, `targetSdk 36` |
| Testing | JUnit 4 (`4.13.2`), AndroidX JUnit, Espresso |

---

## Project Structure

```text
SMS/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/sms/app/
│       │   │   ├── MainActivity.kt                  # Single activity, permissions, role & intent handling
│       │   │   ├── data/
│       │   │   │   └── SmsPreferences.kt            # Blur, text size, pins, archives, spam, deleted/read state
│       │   │   ├── model/
│       │   │   │   ├── SmsModels.kt                 # SIM, message, conversation, contact & address utilities
│       │   │   │   └── TimeFormatter.kt             # Smart timestamp formatter (Now / m / h / Yesterday / MMM d)
│       │   │   ├── mpesa/
│       │   │   │   └── MpesaBalanceParser.kt        # M-Pesa balance span detection & notification redaction
│       │   │   ├── telephony/
│       │   │   │   ├── HeadlessSmsSendService.kt    # Quick-reply service for ROLE_SMS eligibility
│       │   │   │   ├── MmsWapPushReceiver.kt        # WAP push receiver for ROLE_SMS eligibility
│       │   │   │   ├── SmsDeliverReceiver.kt        # Default SMS incoming handler + deep-link notifications
│       │   │   │   ├── SmsEventBus.kt               # Live update bus & transient message cache
│       │   │   │   ├── SmsReceivedReceiver.kt       # Fallback incoming SMS listener when not default app
│       │   │   │   └── SmsRepository.kt             # Dual-SIM sending, inbox queries, contacts & read/delete ops
│       │   │   └── ui/
│       │   │       ├── GlassBackdrop.kt             # main_bg renderer & real-time backdrop-aligned blur
│       │   │       ├── SmsScreen.kt                 # Home, Settings, Compose & Thread screens
│       │   │       ├── SmsViewModel.kt              # Unread counts, tab filtering, actions & state management
│       │   │       ├── SmsWidgets.kt                # StretchyFilterBar, CurvedTextSizeDial, icon rail & icons
│       │   │       └── theme/Theme.kt               # #FF0000 opacity palette & Material 3 color scheme
│       │   └── res/
│       │       ├── drawable/                        # Adaptive launcher foreground & background
│       │       ├── drawable-nodpi/main_bg.jpg       # Full-screen wallpaper backdrop
│       │       └── mipmap-*/                        # Chat-icon launcher PNGs and adaptive XML
│       └── test/java/com/sms/app/
│           └── MpesaBalanceParserTest.kt            # Unit tests for parser, SIM slots, addresses, time & state
├── gradle/libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
└── .gitignore
```

---

## Permissions

Declared in [AndroidManifest.xml](app/src/main/AndroidManifest.xml):
- `READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`, `RECEIVE_MMS` — Read, receive, and send SMS messages and support Default SMS app role.
- `READ_PHONE_STATE`, `READ_PHONE_NUMBERS` — Differentiate active SIM 1 and SIM 2 subscriptions and carrier names.
- `READ_CONTACTS` — Resolve sender display names and browse contacts when composing.
- `POST_NOTIFICATIONS` — Show incoming SMS notifications on Android 13+.

---

## Getting Started

### Prerequisites
- Android Studio or Android SDK (`compileSdk 36`, `build-tools 36+`)
- JDK 17+ (project `gradle.properties` points `org.gradle.java.home` to Android Studio's JBR)
- Connected Android device with USB Debugging enabled (for dual-SIM hardware testing)

### Build, Test & Run on Device (PowerShell)

1. **Run unit tests and build the debug APK:**
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```

2. **Install onto a connected phone and launch:**
   ```powershell
   .\gradlew.bat installDebug
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell am start -n com.sms.app/.MainActivity
   ```

3. **Stream live app logs from your phone:**
   ```powershell
   $appPid = & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell pidof com.sms.app
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" logcat --pid=$appPid
   ```

4. **Set as Default SMS App (optional, recommended):**
   Open **Settings** (top-left gear icon) inside the app and tap **Set Default** so the app manages the system SMS inbox directly and displays tap-to-open notifications.
