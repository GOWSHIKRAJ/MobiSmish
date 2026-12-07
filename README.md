# MobiSmish - Intelligent Phishing SMS Detection System

**Final-Year College Project** | **Android 12+** | **Kotlin + Jetpack Compose**

## Overview

MobiSmish is a native Android application that automatically detects and quarantines phishing SMS messages. The app analyzes incoming SMS messages using on-device machine learning and rule-based classification, routing suspicious messages to a secure Quarantine while keeping genuine messages in your Safe Inbox.

## Features

### Core Functionality
- **Automatic SMS Classification**: Real-time analysis of incoming messages
- **Safe Inbox**: Genuine messages appear normally
- **Quarantine**: Suspicious messages isolated for review
- **Message Restoration**: Move falsely flagged messages back to Safe Inbox
- **Detection Explanations**: Understand why a message was flagged
- **Multi-language Support**: English, Tamil, and Tanglish (Romanized Tamil)

### Detection Capabilities
- Urgency and threat language detection
- KYC/account verification impersonation
- Suspicious URL pattern matching
- OTP manipulation detection
- Fake reward/prize notifications
- Risk scoring (0.0 - 1.0)

### Privacy & Security
- **100% On-device processing** - No data leaves your phone
- Local Room database storage
- No cloud dependencies for core detection
- Transparent permission explanations

## Technical Stack

| Component | Technology |
|-----------|------------|
| Language | Kotlin 1.9 |
| UI Framework | Jetpack Compose (Material 3) |
| Database | Room (SQLite) |
| Architecture | Clean Architecture (MVVM) |
| Build System | Gradle (KTS) |
| CI/CD | GitHub Actions |
| Minimum SDK | Android 12 (API 31) |
| Target SDK | Android 13 (API 33) |

## Project Structure

```
com.mobismish/
├── data/
│   ├── database/          # Room database setup
│   ├── dao/              # Data Access Objects
│   ├── entity/           # Database entities
│   └── repository/       # Repository implementations
├── domain/
│   ├── model/            # Domain models
│   └── usecase/          # Business logic
├── detection/
│   ├── preprocessing/    # Text preprocessing
│   ├── classifier/       # ML classification (future)
│   └── explanation/      # Explanation generation
├── service/
│   ├── sms/              # SMS receiving & processing
│   └── notification/     # Notification handling
├── ui/
│   ├── dashboard/        # Main dashboard
│   ├── inbox/            # Safe Inbox
│   ├── quarantine/       # Quarantine screen
│   ├── details/          # Message details
│   ├── history/          # Detection history
│   ├── settings/         # Settings
│   ├── about/            # About screen
│   └── theme/            # Material 3 theming
├── navigation/           # Navigation graph
└── utils/                # Utility functions
```

## Screens

1. **Splash Screen** - App launch experience
2. **Onboarding** - Permissions & feature explanation
3. **Dashboard** - Protection status & quick actions
4. **Safe Inbox** - Genuine messages
5. **Quarantine** - Suspicious messages with restore/delete
6. **Message Details** - Full content & classification reasoning
7. **Detection History** - All past detections
8. **Settings** - Protection, sensitivity, language, privacy
9. **About** - Project information

## Building & Running

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or later
- JDK 17
- Android SDK 33

### Local Build
```bash
# Clone repository
git clone <repository-url>
cd mobismish

# Build debug APK
./gradlew assembleDebug

# APK location: app/build/outputs/apk/debug/app-debug.apk
```

### Cloud Build (GitHub Actions)
The repository includes a GitHub Actions workflow (`.github/workflows/build-apk.yml`) that:
1. Sets up JDK 17 & Android SDK
2. Caches Gradle dependencies
3. Builds debug APK
4. Uploads APK as downloadable artifact

## Installation on Android 12 Device

1. Download the debug APK from GitHub Actions artifacts
2. Enable "Install from unknown sources" in Settings
3. Install APK on device
4. **Important**: Set MobiSmish as default SMS app for full functionality
   - Settings → Apps → Default apps → SMS app → MobiSmish

## How It Works

### SMS Reception Flow
```
Incoming SMS
    ↓
SmsReceiver (BroadcastReceiver)
    ↓
SmsIntentService (processes message)
    ↓
SmsPreprocessor (cleans text, extracts features)
    ↓
Classification Engine (risk scoring)
    ↓
Safe Inbox  ←→  Quarantine
    ↓
Room Database (persisted)
    ↓
UI Updates (LiveData/Flow)
```

### Detection Signals
| Signal | Weight | Description |
|--------|--------|-------------|
| Urgency language | 0.20 | "Immediately", "blocked", "expire" |
| KYC impersonation | 0.25 | "KYC", "verify account" |
| Suspicious URLs | 0.30 | URL shorteners, login/verify URLs |
| OTP manipulation | 0.15 | "OTP", "verification code" |
| Fake rewards | 0.20 | "winner", "prize", "lottery" |

**Threshold**: ≥ 0.3 = Suspicious, < 0.3 = Safe

## Limitations & Future Work

### Current Limitations
- Rule-based classifier (not ML-based yet)
- No ML model (ONNX/TFLite) integrated
- Limited Tamil/Tanglish training data
- Requires default SMS app permission

### Planned Enhancements
- [ ] Train TF-IDF + Logistic Regression model
- [ ] Export to ONNX/TFLite for on-device inference
- [ ] Collect multilingual dataset
- [ ] Add unit/integration tests
- [ ] Implement ML model integration
- [ ] Improve Tanglish detection accuracy

## Privacy Statement

MobiSmish processes all SMS messages **locally on your device**. No message content, sender information, or personal data is transmitted to external servers. All data is stored in your device's local SQLite database via Room.

## License

Academic project - Information Technology Department

## Contact

Project: MobiSmish - Final Year Project
Repository: [GitHub Repository URL]