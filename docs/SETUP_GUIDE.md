# Insta Bot • Complete System Setup Guide

This guide details how to build and run the entire Insta Bot ecosystem on Windows:
1. **Android App (`/android`)**: Native Kotlin, Jetpack Compose, Room, WorkManager, Accessibility & Floating Overlay.
2. **Backend (`/backend`)**: Node.js, TypeScript, SQLite/PostgreSQL, Append-only Ledger, Google Play Billing & Sandbox Payouts.
3. **Admin Dashboard (`/admin-dashboard`)**: React, TypeScript, Vite, Tailwind-grade Dark Mode Theme.

---

## Prerequisites
- **OS**: Windows 10/11
- **Node.js**: v20+ or v24+ (Node v24.14 installed)
- **Java**: JDK 17, 21, or 25 (Bundled in Android Studio JBR at `C:\Program Files\Android\Android Studio\jbr`)
- **Android SDK**: Build-Tools 34+, Platforms Android 34/35/37 (installed at `%LOCALAPPDATA%\Android\Sdk`)

---

## 1. Running the Android Application

### Option A: Via Command Line (PowerShell)
```powershell
# Set JAVA_HOME to Android Studio JBR
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

cd C:\Users\pdpat\Desktop\InstaBot\android

# Run unit test suite
.\gradlew.bat testDebugUnitTest

# Assemble Debug APK
.\gradlew.bat assembleDebug
```
The output APK is generated at:
`android/app/build/outputs/apk/debug/app-debug.apk`

### Option B: Via Android Studio
1. Open Android Studio.
2. Select **Open an Existing Project** and choose `C:\Users\pdpat\Desktop\InstaBot\android`.
3. Let Gradle sync project files.
4. Select target device or AVD (`Medium_Phone_API_37.0`) and press **Run (Shift + F10)**.

---

## 2. Running the Backend API Server

```powershell
cd C:\Users\pdpat\Desktop\InstaBot\backend

# Install dependencies (already executed)
npm install

# Run backend test suite
npm test

# Start API server in development mode
npm run dev
```
- API will start on: `http://localhost:4000`
- Health check: `http://localhost:4000/health`
- Database file `instabot.db` is automatically created with WAL mode enabled.

---

## 3. Running the Admin Dashboard

```powershell
cd C:\Users\pdpat\Desktop\InstaBot\admin-dashboard

# Install dependencies (already executed)
npm install

# Build production bundle
npm run build

# Start local dev server
npm run dev
```
- Dashboard will open at: `http://localhost:3000`
- Access Overview metrics, Ledger live logs, Sandbox Payout approvals, and Sponsor challenges.

---

## 4. Testing End-to-End Workflow

1. **Start Backend**: `npm run dev` in `backend/`.
2. **Start Admin Dashboard**: `npm run dev` in `admin-dashboard/`.
3. **Install Android APK**: Sideload onto device via `adb install -r app-debug.apk`.
4. Follow the steps in [REAL_DEVICE_CHECKLIST.md](file:///c:/Users/pdpat/Desktop/InstaBot/docs/REAL_DEVICE_CHECKLIST.md) to grant accessibility and overlay permissions.
5. Watch Reels in Instagram: Verify the Dynamic Island-style floating pill counts observed reel transitions and activates mindful pause at cap!
