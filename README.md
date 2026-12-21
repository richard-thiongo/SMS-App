<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_sms_launcher_round.png" alt="SMS App Logo" width="88" />
</p>

<h1 align="center">SMS</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-2025.05.00-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Android-API%2026--36-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Gradle-9.4.1-02303A?style=for-the-badge&logo=gradle&logoColor=white" alt="Gradle" />
  <img src="https://img.shields.io/badge/AGP-9.0.1-0F9D58?style=for-the-badge" alt="AGP" />
  <img src="https://img.shields.io/badge/Material%203-Glassmorphism-FF0000?style=for-the-badge" alt="Material 3" />
</p>

A single-screen, glassmorphism-styled Android SMS client built with Kotlin and Jetpack Compose. Designed for dual-SIM and single-SIM phones with M-Pesa balance privVkacy blurring, quick OTP copying, inline notification replies, and full Default SMS app (`ROLE_SMS`) support.

---

## Features

### Dual-SIM & Single-SIM Messaging
- **Automatic SIM Detection**: Resolves subscription IDs, carrier names, and slot indices via `SubscriptionManager` for incoming and outgoing SMS.
- **Adaptive Swipeable Tabs**: Drag horizontally across active SIM tabs and **Archived** using `HorizontalPager` synced to a containerless stretchy pill indicator (`StretchyFilterBar`), while keeping `main_bg` stationary underneath. Single-SIM phones automatically hide the unused SIM tab (SIM 2-only devices open directly onto SIM 2).
- **Round Unread Tab Badges**: Displays centered circular unread message counts on each tab.
- **SIM Chooser Modal (Dual-SIM)**: Sending or resending dismisses the keyboard first, then opens a **"You are sending with ?"** modal listing only active SIM slots. Single-SIM devices bypass the modal and send directly.
- **Reliable Send & Resend**: Manifest-registered `SmsSentStatusReceiver` tracks sent/delivery outcomes by canonical `content://sms/<id>` URI (including multipart SMS). Failed messages show a plain red `Failed` label with no background; tapping a failed message triggers resend.

### Privacy & OTP Tools
- **M-Pesa Balance Blurring**: `MpesaBalanceParser` detects M-Pesa, M-Shwari, Fuliza, and Pochi la Biashara messages and blurs balance/limit amounts (`Ksh`, `KES`, `Tsh`, `USh`, `USD`, etc.) by default. Double-tap a message, tap the blurred pill, or toggle the global **Blur** switch in Settings to reveal.
- **Notification Redaction**: Incoming notification previews mask balances with `[Balance Hidden]`.
- **Quick OTP Copy**: `OtpCodeExtractor` detects 4–8 digit verification/OTP codes (supporting formats like `Your OTP is 482913`, `123456 is your verification code`, and `Code: 9042`) while ignoring currency amounts, calendar years, and date fragments. Displays a tap-to-copy pill below incoming messages and a **`Copy <code>`** action in the notification shade.

### Notifications & Direct Reply
- **Inline Reply (`RemoteInput`)**: Replyable senders (`AddressUtils.isReplyable`) include a **`Reply`** action straight from the notification shade using the SIM slot the message arrived on (handled via `goAsync()` in `NotificationActionReceiver`).
- **Action Buttons**: Includes **`Mark as read`** and **`Copy <code>`** (when an OTP is detected).
- **Deep-Linking & Auto-Dismiss**: Tapping a notification opens that sender's conversation directly, highlights newly opened unread messages, and clears that thread's notification automatically.
- **Clean Vector Icon**: Notifications use a single `24dp` monochrome chat vector (`ic_notification_chat`) with no duplicate large icon.

### Glassmorphism Single-Screen UI
- **Wallpaper-Synced Frosted Glass**: `GlassWallpaperRoot` and `GlassSurface` render a real-time position-aligned blur of `main_bg` with a subtle contrast veil for readable text across the home screen and threads.
- **Time-Aware Greeting**: Greets by time of day (`Good morning`, `Good afternoon`, `Good evening`) with a subtle continuous neon gradient on the name.
- **Containerless Home & Settings**: Conversation rows float directly over `main_bg` separated by subtle dividers; unopened threads use a translucent `#FF0000` fade. Settings has no enclosing card containers.
- **Replyable vs. Broadcast Threads**:
  - Personal/phone-number contacts render as left/right chat bubbles with send/delivery status and an enlarged reply composer.
  - Alphanumeric senders and shortcodes (e.g., `MPESA`, `Safaricom`, `40400`) render as borderless cards with replies disabled.
- **Date Headers, Auto-Scroll & Jump-to-Bottom**: Long threads display `Today`, `Yesterday`, and `MMM d` (`Dec 4`, `Dec 4, 2025`) date headers, animate new messages into view, and show a borderless circular down arrow when scrolled up to jump back to the newest message.
- **Smart Relative Timestamps**: `TimeFormatter` formats list timestamps as `Now`, minutes (`14m`), hours (`3h`), `Yesterday`, or dates (`Dec 4`).

### Gestures, Multi-Select & Thread Management
- **Long-Press Multi-Select & Right Icon Rail**: Holding Home rows or thread messages reveals selection checkboxes and a vertical icon-only action rail on the right edge:
  - **Home**: Pin / Unpin (backgroundless pin icon), Archive / Unarchive (shows `SIM 1` / `SIM 2` labels inside Archived), Mark as Read, Block Spam source, Delete, and Clear selection.
  - **Inside Thread**: Resend (for a single failed message), Copy text (via `LocalClipboard` + `ClipEntry`), Unblur / Blur balance, Delete message(s), and Clear selection.
- **Pinch-to-Zoom & Curved Text Size Dial**: Two-finger pinch inside threads scales text size (`11sp`–`28sp`), synced with the draggable rotary arc dial (`CurvedTextSizeDial`) in Settings.
- **Compose & Contact Browsing**: Tap the floating chat-plus button to type a name/number, filter inline contacts, or launch the system contact picker (`ActivityResultContracts.PickContact`).
- **Splash Permission Gate**: `SimpleSplashScreen` holds until initial permission checks and inbox loading finish so an empty banner never flashes on launch.
- **Bounded Preferences**: `SmsPreferences` caps persisted read/deleted message ID lists at 500 entries (with automatic migration from legacy `StringSet` keys).

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin `2.2.20` |
| UI Toolkit | Jetpack Compose (BOM `2025.05.00`), Material 3 |
| Architecture | Single-Activity (`ComponentActivity`) + `AndroidViewModel` + `StateFlow` |
| Async | Kotlin Coroutines (`Dispatchers.IO`, `Dispatchers.Default`) |
| Telephony & OS | `SmsManager`, `SubscriptionManager`, `RoleManager` (`ROLE_SMS`), `Telephony.Sms`, `ContactsContract`, `RemoteInput` |
| Persistence | `SharedPreferences` (`SmsPreferences`, bounded ID tracking) |
| Build System | Gradle `9.4.1`, Android Gradle Plugin `9.0.1`, Java 17 target |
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
│       │   │   ├── MainActivity.kt                  # Single activity, permissions, ROLE_SMS & deep links
│       │   │   ├── data/
│       │   │   │   └── SmsPreferences.kt            # Blur, text size, pins, archives, spam & bounded read/deleted lists
│       │   │   ├── model/
│       │   │   │   ├── OtpCodeExtractor.kt          # 4-8 digit OTP/verification code extractor
│       │   │   │   ├── SmsModels.kt                 # SIM, message, conversation, contact & address utilities
│       │   │   │   └── TimeFormatter.kt             # Relative timestamps, date headers & same-day checks
│       │   │   ├── mpesa/
│       │   │   │   └── MpesaBalanceParser.kt        # M-Pesa balance span detection & notification redaction
│       │   │   ├── telephony/
│       │   │   │   ├── HeadlessSmsSendService.kt    # Quick-reply service for ROLE_SMS eligibility
│       │   │   │   ├── MmsWapPushReceiver.kt        # WAP push receiver for ROLE_SMS eligibility
│       │   │   │   ├── NotificationActionReceiver.kt# Direct Reply, Copy OTP & Mark-as-Read notification actions
│       │   │   │   ├── SmsDeliverReceiver.kt        # Default SMS incoming handler & notification builder
│       │   │   │   ├── SmsEventBus.kt               # Live update bus & transient message cache
│       │   │   │   ├── SmsReceivedReceiver.kt       # Fallback incoming SMS listener when not default app
│       │   │   │   ├── SmsRepository.kt             # Dual-SIM sending, inbox queries, contacts & read/delete ops
│       │   │   │   └── SmsSentStatusReceiver.kt     # Canonical URI sent/delivery status & multipart failure tracking
│       │   │   └── ui/
│       │   │       ├── GlassBackdrop.kt             # main_bg renderer, contrast veil & aligned blur
│       │   │       ├── SmsScreen.kt                 # Home, Settings, Compose, Thread, OTP pill & SIM modal
│       │   │       ├── SmsViewModel.kt              # Adaptive tabs, unread counts, actions & state management
│       │   │       ├── SmsWidgets.kt                # StretchyFilterBar, CurvedTextSizeDial, icon rail & vector icons
│       │   │       └── theme/Theme.kt               # #FF0000 opacity palette & readable Material 3 typography colors
│       │   └── res/
│       │       ├── drawable/
│       │       │   ├── ic_launcher_background.xml   # Solid #FF0000 adaptive icon background
│       │       │   ├── ic_launcher_foreground.xml   # White chat bubble launcher foreground
│       │       │   └── ic_notification_chat.xml     # Monochrome 24dp notification chat icon
│       │       ├── drawable-nodpi/main_bg.jpg       # Full-screen wallpaper backdrop
│       │       ├── mipmap-*/                        # ic_sms_launcher & ic_sms_launcher_round icons
│       │       └── values/                          # strings.xml & themes.xml
│       └── test/java/com/sms/app/
│           └── MpesaBalanceParserTest.kt            # Unit tests (M-Pesa, OTP, SIM tabs, addresses, time & dates)
├── gradle/libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
└── .gitignore
```

---

## Permissions

Declared in [AndroidManifest.xml](app/src/main/AndroidManifest.xml):
- `READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`, `RECEIVE_MMS` — Read, receive, and send SMS messages and qualify for Default SMS app (`ROLE_SMS`).
- `READ_PHONE_STATE`, `READ_PHONE_NUMBERS` — Differentiate active SIM 1 and SIM 2 subscriptions and carrier names.
- `READ_CONTACTS` — Resolve sender display names and browse contacts when composing.
- `POST_NOTIFICATIONS` — Show incoming SMS notifications on Android 13+.

---

## Getting Started

### Prerequisites
- Android Studio or Android SDK (`compileSdk 36`, `build-tools 36+`)
- JDK 17+ (`gradle.properties` points `org.gradle.java.home` to Android Studio's JBR)
- Connected Android device with USB Debugging enabled

### Build, Test & Run on Device (PowerShell)

1. **Run unit tests and build the debug APK:**
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```

2. **Install onto a connected phone without losing data and launch:**
   ```powershell
   $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   & $adb install -r "app\build\outputs\apk\debug\app-debug.apk"
   & $adb shell am start -n com.sms.app/.MainActivity
   ```

3. **Stream live app logs from your phone:**
   ```powershell
   $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   $appPid = & $adb shell pidof com.sms.app
   & $adb logcat --pid=$appPid
   ```

4. **Set as Default SMS App (recommended):**
   Open **Settings** (top-left gear icon) inside the app and tap **Set Default** so the app handles incoming SMS, inline replies, and notifications directly.
