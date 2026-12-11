# SplitZoo — Smart Group Expense Splitter & Travel Wallet

**SplitZoo** (package `com.splitsmart`) is a full-stack Android application with a Node.js + SQLite backend designed for splitting group expenses, scanning bills, managing a UPI-style wallet, discovering nearby places, and converting currencies in real time.

---

## Table of Contents

1. [Overview](#overview)
2. [Key Features](#key-features)
3. [Tech Stack](#tech-stack)
4. [Project Structure](#project-structure)
5. [Architecture & Data Flow](#architecture--data-flow)
6. [Backend API Reference](#backend-api-reference)
7. [Setup & Installation](#setup--installation)
8. [Android Permissions](#android-permissions)
9. [Future Enhancements](#future-enhancements)

---

## Overview

Managing shared expenses during trips, hostel stays, or group outings often leads to confusion over who owes whom. **SplitZoo** simplifies this by combining:

- **Flexible Expense Splitting** (Equal, Unequal, Percentage, and Shares) with automatic net-balance simplification.
- **Receipt / Bill Scanning** via CameraX or gallery upload.
- **Digital Wallet & UPI QR** simulation for tracking credits, debits, and QR-based payments.
- **Live Currency Converter** powered by `open.er-api.com` with offline fallback rates.
- **Cloud Sync Backend** built with Express.js and SQLite so expenses and group members stay backed up.

---

## Key Features

### 1. Home Dashboard (`HomeFragment`)
- Quick overview and navigation shortcuts to Expense Splitter and Wallet modules.

### 2. Group Expense Splitter (`ExpenseFragment` & `SplitCalculator`)
- **4 Split Modes:**
  - `EQUAL` — divides total evenly across selected participants.
  - `UNEQUAL` — assigns exact custom amounts per participant.
  - `PERCENTAGE` — splits by percentage (validated to total 100%).
  - `SHARES` — splits proportionally by share weights.
- **Rounding Adjustment:** Automatically absorbs any paise/cent rounding remainder so split sums always match the total.
- **Expense Categories:** Food, Travel, Rent, Utilities, Entertainment, Shopping, Health, Education, and Other.
- **Multi-Currency Support in Expenses:** `INR (₹)`, `USD ($)`, `EUR (€)`, `GBP (£)`, `AED (د.إ)`.
- **Net Balance Simplification:** Cancels mutual debts between members (e.g., if A owes B ₹300 and B owes A ₹100, net balance is simplified to A → B ₹200) and computes per-member net balances.
- **Group & Member Management:** Add/manage group members and record settlements.

### 3. Bill & Receipt Scanner (`ScanFragment`)
- Live camera preview using **CameraX** (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`).
- Option to upload an existing receipt image from the device gallery.
- Built-in quick split calculator by number of people.

### 4. Digital Wallet & UPI QR (`WalletFragment`)
- Tracks wallet balance, total inflows (`CR`), total outflows (`DB`), and transaction history.
- Supports multiple payment methods (`GPAY`, `PHONEPE`, `PAYTM`, `BHIM`, `UPI`, `QR`, `CARD`, `NETBANKING`, `WALLET`).
- Generate and display personal UPI QR codes using **ZXing** (`com.google.zxing:core`).

### 5. Live Currency Converter (`CurrencyFragment` & `CurrencyRepository`)
- Fetches live exchange rates (INR base) from `https://open.er-api.com/v6/latest/INR`.
- Includes static fallback rates for 14 currencies (`USD`, `EUR`, `GBP`, `AED`, `JPY`, `AUD`, `CAD`, `SGD`, `CHF`, `CNY`, `THB`, `MYR`, `SAR`, `INR`) when offline.
- Displays quick-reference rates (`USD`, `EUR`, `GBP`, `AED`, `JPY`, `SGD`).

### 6. Nearby Places (`PlacesFragment`)
- Lists nearby restaurants, cafes, hotels, malls, monuments, and landmarks with ratings, distances, and open status, allowing quick expense association.

---

## Tech Stack

### Android App
| Component | Technology / Library |
|---|---|
| Language | Kotlin (`1.9.22`), JVM Target 17 |
| SDK | Min SDK `26` (Android 8.0), Compile/Target SDK `34` |
| UI & Architecture | ViewBinding, Fragments, Material Components (`1.11.0`), ConstraintLayout, RecyclerView, CardView |
| Async & Lifecycle | Kotlin Coroutines (`1.7.3`), Lifecycle ViewModel/LiveData/Runtime (`2.7.0`) |
| Camera & QR | AndroidX CameraX (`1.3.1`), ZXing Core (`3.5.3`) |
| Networking & JSON | Retrofit (`2.9.0`), Gson (`2.10.1`) |
| Local Persistence | `SharedPreferences` + Gson serialization |

### Backend Server
| Component | Technology |
|---|---|
| Runtime | Node.js |
| Framework | Express (`^4.18.2`) |
| Database | SQLite3 (`^5.1.7`) — stored in `splitzoo.db` |
| Middleware | `cors` (`^2.8.5`), `body-parser` (`^1.20.2`) |

---

## Project Structure

```text
SplitZoo_Full_App/
├── app/
│   ├── build.gradle
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/splitsmart/
│       │   ├── MainActivity.kt                  # Bottom navigation & fragment host
│       │   ├── data/
│       │   │   ├── model/
│       │   │   │   ├── ExpenseModels.kt         # Expense, SplitShare, GroupMember, SplitCalculator
│       │   │   │   └── Models.kt                # Transaction, Place, CurrencyRate
│       │   │   ├── remote/
│       │   │   │   ├── ApiClient.kt             # Retrofit client (http://10.0.2.2:3000/)
│       │   │   │   └── ApiService.kt            # /api/sync endpoints
│       │   │   └── repository/
│       │   │       ├── CurrencyRepository.kt    # Live + fallback currency rates
│       │   │       ├── ExpenseRepository.kt     # Local storage + cloud sync
│       │   │       └── WalletRepository.kt      # Wallet transactions & UPI prefs
│       │   ├── ui/
│       │   │   ├── home/HomeFragment.kt
│       │   │   ├── scan/ScanFragment.kt
│       │   │   ├── expense/                     # ExpenseFragment & adapters
│       │   │   ├── wallet/                      # WalletFragment & TransactionAdapter
│       │   │   ├── currency/CurrencyFragment.kt
│       │   │   └── places/                      # PlacesFragment & PlacesAdapter
│       │   └── utils/Utils.kt
│       └── res/                                 # Layouts, drawables, menus, values
├── backend/
│   ├── package.json
│   └── server.js                                # Express + SQLite sync server
├── build.gradle
├── gradle.properties
├── settings.gradle
└── README.md
```

---

## Architecture & Data Flow

1. **Offline-First Local Storage:**  
   `ExpenseRepository` and `WalletRepository` persist data locally in `SharedPreferences` as JSON via Gson so the app works seamlessly even without an internet connection.
2. **Background Cloud Sync:**  
   Whenever expenses or members are saved in `ExpenseRepository`, `pushToCloud()` sends a `POST /api/sync` request in a background coroutine (`Dispatchers.IO`) via Retrofit. On launch or refresh, `pullFromCloud()` fetches the latest state via `GET /api/sync`.
3. **Pure Domain Calculation:**  
   `SplitCalculator` in `ExpenseModels.kt` encapsulates all split math, validation, rounding correction, and debt-simplification logic with zero Android framework dependencies.

---

## Backend API Reference

Base URL (Android Emulator): `http://10.0.2.2:3000/`

| Method | Endpoint | Description | Request / Response Body |
|---|---|---|---|
| `POST` | `/api/sync` | Push local `expenses` and `members` arrays to SQLite `store` table | `{ "expenses": [...], "members": [...] }` → `{ "success": true, "message": "..." }` |
| `GET` | `/api/sync` | Pull stored `expenses` and `members` arrays from SQLite | `{ "success": true, "expenses": [...], "members": [...] }` |

---

## Setup & Installation

### 1. Start the Backend Server

```bash
cd backend
npm install
npm start
```

The server starts on port `3000` and creates `splitzoo.db` automatically.

> **Note:** For a physical Android device on the same Wi-Fi network, update `BASE_URL` in `app/src/main/java/com/splitsmart/data/remote/ApiClient.kt` from `http://10.0.2.2:3000/` to your machine's local IP (e.g., `http://192.168.x.x:3000/`).

### 2. Run the Android App

1. Open the project root in **Android Studio**.
2. Let Gradle sync (ensure Android SDK 34 and JDK 17 are configured).
3. Run the `app` configuration on an Android Emulator (API 26+) or physical device.

---

## Android Permissions

Declared in `app/src/main/AndroidManifest.xml`:

- `INTERNET` — Cloud sync with the Node.js backend and live currency rate fetching.
- `CAMERA` — CameraX preview for scanning bills/receipts.
- `ACCESS_FINE_LOCATION` & `ACCESS_COARSE_LOCATION` — Nearby places discovery.
- `VIBRATE` — Haptic feedback on actions/scans.

---

## Future Enhancements

- User authentication (JWT / OAuth) for multi-user cloud accounts.
- OCR integration (e.g., ML Kit) for automatic line-item extraction from scanned receipts.
- Real-time Places API integration (Google Places / OpenStreetMap) for dynamic location results.
- Deep-link UPI intent launching for live peer-to-peer settlements.
