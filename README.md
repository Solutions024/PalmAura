# Aura — Palm Biometric Payment Terminal

A native Android application that enables palm-vein biometric payments for point-of-sale terminals. Customers register their palms once, then pay by simply holding their hand over a USB palm scanner — no card, phone, or PIN required.

Built for **Nagad** (`aura.nagad.com.bd`) using Kotlin, Jetpack Navigation, Hilt, Room, and a third-party palm-recognition SDK.

---

## Features

- **Palm Registration** — Enrol a new customer by scanning their left and right palms, then linking to their account via QR code.
- **Palm Payment** — Authenticate a payment by matching a live palm scan against the registered biometric template.
- **Admin / Key Sync** — Authenticate the terminal with the middleware server and sync cryptographic keys used to sign API requests.
- **Secure Token Management** — JWT access/refresh tokens encrypted via Android Keystore (AES-256-GCM). Background auto-refresh via WorkManager.
- **Encrypted API Requests** — All outgoing payment and registration calls are signed with HMAC-SHA256 and AES-GCM encrypted.
- **Transaction History** — Local Room database stores all past transactions; the home screen shows today's counts and the 10 most recent entries.
- **Lottie Animations** — Smooth loading, success, and failure animations throughout.
- **Dev / Prod Build Flavours** — Separate server configurations for development and production environments.

---

## Screenshots

> _(Add screenshots of the Home, Payment, and Registration screens here)_

---

## Architecture

The app follows a single-Activity, multi-Fragment architecture with Jetpack Navigation.

```
MainActivity (NavHostFragment)
│
├── HomeFragment                  — Dashboard: connection status, today's stats, recent transactions
│
├── Payment Flow
│   ├── PaymentFragment           — Enter payment amount
│   ├── PaymentScanFragment       — Capture palm via USB scanner
│   ├── PaymentLoadingFragment    — Match palm + call payment API
│   ├── PaymentSuccessFragment    — Confirmed receipt
│   └── PaymentFailureFragment    — Error details + retry
│
├── Registration Flow
│   ├── RegistrationFragment      — Scan left + right palms
│   ├── RegistrationLoadingFragment — SDK registration + feature check API
│   ├── RegistrationQrScanFragment — Link bank account via QR
│   ├── RegistrationSuccessFragment
│   └── RegistrationFailedFragment
│
└── Admin Flow
    ├── AdminFragment
    ├── AdminOptionsFragment
    └── KeySync Flow
        ├── KeySyncFragment       — Enter merchant credentials
        ├── SyncLoadingFragment   — Obtain tokens + schedule refresh
        ├── SyncSuccessFragment
        └── SyncFailureFragment
```

### Layer overview

| Layer | Package | Responsibility |
|-------|---------|----------------|
| UI | `ui/` | Fragments, view binding, Lottie animations |
| Device | `device/` | USB palm scanner lifecycle (open, scan, register, match, release) |
| Repository | `repository/` | In-memory state (Palm, User, Transaction) + Room DB history |
| Data | `data/` | Immutable domain models (`Palm`, `User`, `TransactionDetails`) |
| Network | `external/http/`, `external/webSockets/` | OkHttp REST client, WebSocket client, `ApiResult` sealed class |
| Encryption | `encryption/` | AES-GCM payload encryption, HMAC-SHA256 request signing |
| Managers | `managers/` | `SecretManager` (Android Keystore), `TokenManager` (JWT lifecycle) |
| DI | `di/` | Hilt modules for database and repository bindings |
| Background | `workers/`, `schedulers/` | `TokenRefreshWorker` (WorkManager), `TokenRefreshScheduler` |
| Factory | `factory/` | Builds server config objects and API endpoint URLs from resources |

---

## Tech Stack

| Library | Version | Purpose |
|---------|---------|---------|
| Kotlin | 2.x | Primary language |
| Jetpack Navigation (Safe Args) | — | Type-safe screen navigation |
| Hilt | — | Dependency injection |
| Room | — | SQLite persistence for transaction history |
| OkHttp | — | HTTP networking |
| WorkManager | — | Background token refresh |
| Lottie | — | JSON-based animations |
| ZXing (zxing-android-embedded) | — | QR code scanning |
| Kotlinx Serialization | — | JSON deserialization of API responses |
| Android Keystore (AES-GCM) | — | Secure encrypted storage |
| Palm Android SDK | 1.3.14 | Palm vein recognition (bundled `.jar` + native `.so`) |

---

## Requirements

- Android Studio **Ladybug (2024.2)** or newer
- JDK **18**
- Android SDK **API 35** (compileSdk), minimum **API 27** (Android 8.1)
- Physical Android device (API ≥ 27) — the palm scanner is a real USB peripheral
- USB palm-scan device compatible with the Palm SDK v1.3.14

---

## Getting Started

### 1. Clone the repository

```bash
git clone [repo_link]
cd Aura
```

### 2. Configure server endpoints

Edit the appropriate config file for your environment:

**Development** — `app/src/dev/res/values/config.xml`
**Production** — `app/src/main/res/values/config.xml`

```xml
<string name="SERVER_IP">your.server.address</string>
<string name="REST_PORT">443</string>
<string name="WS_PORT">443</string>
<string name="REST_PROTOCOL">https</string>
<string name="WS_PROTOCOL">wss</string>

<string name="PALM_SERVER_IP">your.palm.server</string>
<string name="PALM_SERVER_PORT">8888</string>
<string name="PALM_SERVER_COMPANY_ID">your_company_id</string>
<string name="PALM_SERVER_SN">your_device_serial</string>
```

### 3. Open in Android Studio

`File → Open → select the Aura/ folder`

Wait for Gradle sync to complete.

### 4. Select a build variant

In **Build Variants** (bottom-left panel), choose `devDebug` for development.

| Variant | App name | Backend |
|---------|----------|---------|
| `devDebug` | PalmAura Dev | dev config |
| `prodDebug` | PalmAura (debug) | prod config |
| `prodRelease` | PalmAura | prod config, minified |

### 5. Run

Connect a physical device (USB Debugging enabled) and click **Run ▶**.

---

## API Endpoints

All endpoints are under the base URL configured in `config.xml`.

| Endpoint | Path | Used in |
|----------|------|---------|
| Token obtain | `POST /api/v1/terminal/token/obtain` | Key Sync |
| Token refresh | `POST /api/v1/terminal/token/refresh` | `TokenRefreshWorker` |
| Feature check | `POST /api/v1/customer/check/feature-id` | Registration Loading |
| Registration init | `POST /api/v1/customer/registration/init` | Registration Loading |
| Payment process | `POST /api/v1/payment/process` | Payment Loading |

All requests go through `makeSecurePostRequest()`, which encrypts the payload with AES-GCM and adds an HMAC-SHA256 signature header.

---

## Security

- **Android Keystore** — all secrets (tokens, encryption keys) are stored using hardware-backed AES-256-GCM encryption; they cannot be extracted from the device.
- **Encrypted API payloads** — request bodies are encrypted before transmission.
- **HMAC request signing** — each request includes a tamper-evident signature computed from the payload and a shared secret.
- **Hostname pinning** — `ApiClient` verifies that the TLS hostname matches `aura.nagad.com.bd`.
- **Biometric data safety** — `Palm` objects return defensive copies of feature byte arrays; sensitive fields are never printed to logs.

---

## Building for Release

1. Create a keystore:

```bash
keytool -genkey -v -keystore app/keystore/release.jks \
  -alias your-key-alias -keyalg RSA -keysize 2048 -validity 10000
```

2. Fill in the signing config in `app/build.gradle`:

```groovy
signingConfigs {
    release {
        storeFile file("keystore/release.jks")
        storePassword "your-store-password"
        keyAlias "your-key-alias"
        keyPassword "your-key-password"
    }
}
```

3. Build:

```bash
./gradlew assembleProdRelease
```

The signed APK will be at `app/build/outputs/apk/prod/release/`.

---

## Project Structure

```
app/src/main/java/com/palm/aura/
├── AuraApplication.kt
├── MainActivity.kt
├── data/                  # Domain models
├── db/                    # Room database + DAO
├── device/                # DeviceController (USB palm scanner)
├── di/                    # Hilt DI modules
├── encryption/            # AES-GCM + HMAC signing
├── external/
│   ├── http/              # OkHttp client + ApiResult
│   └── webSockets/        # WebSocket client
├── factory/               # Server config + URL builder
├── managers/              # SecretManager, TokenManager
├── repository/            # Data access (in-memory + Room)
├── schedulers/            # TokenRefreshScheduler
├── ui/
│   ├── admin/             # Admin + KeySync fragments
│   ├── home/              # HomeFragment
│   ├── payment/           # Payment flow fragments
│   └── registration/      # Registration flow fragments
├── utils/                 # Helpers, QR utils, custom views
└── workers/               # TokenRefreshWorker
```

---

## License

_Add your license here._