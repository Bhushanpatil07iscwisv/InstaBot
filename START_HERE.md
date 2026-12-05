# Update 1.3.1: start here for payments and deployment

Read **DEPLOY_TEST_MODE.md** for Razorpay TEST checkout, free Render API hosting with Neon PostgreSQL and the optional Vercel dashboard. New membership login is in the Pricing/star tab. Renewals are manual; cash payouts and wallet sync are not enabled. This section supersedes older notes saying all membership login/checkout is disconnected.

# Insta Bot repaired source

Use Node 24 LTS and Android Studio. From the extracted InstaBot folder:

```powershell
npm run setup
npm run dev
```
Leave the backend open; in another terminal run `npm run admin` and visit http://localhost:3000. Health: http://localhost:4000/health.

Build an APK without a phone:
```powershell
powershell -ExecutionPolicy Bypass -File .\Build-Android.ps1
```
Install on an authorized phone/emulator:
```powershell
powershell -ExecutionPolicy Bypass -File .\Build-Android.ps1 -Install
```
APK: android/app/build/outputs/apk/debug/app-debug.apk. No connected devices is an installation prerequisite, not a compilation error. The script sets this terminal's Java to Android Studio's bundled JDK and discovers the standard SDK path.

## Administrator
Register a normal account via POST /api/auth/register with JSON email/password. From backend run `npm run admin:promote -- your@email.com`, then sign in through the dashboard. Public registration no longer grants administrator access.

## Fixes
- Restored an empty dashboard App.tsx with actual API login and metrics/ledger/payout/sponsor views; added development API proxy.
- Removed public admin self-assignment; added explicit local administrator command.
- Validates telemetry types, counts, coverage and completed dates.
- Validates redemption amounts and prevents cross-user idempotency-key reuse.
- Loads database environment configuration consistently and rejects unsupported database URLs rather than silently using SQLite.
- Isolates tests from the application's database.
- Carries Android goals into subsequent days and refreshes displayed day after midnight.
- Disabled fake Android sign-in that previously accepted any credentials. Offline mode remains available.
- Added root npm commands and Android build/install prerequisite script.

## Limits and verification
Backend TypeScript compilation and tests, and dashboard production build were checked in the repair environment. Android build/device verification must be performed on your machine; no Android SDK or physical device is available here. This remains a prototype: Android account networking, wallet syncing, store billing and real payouts are not implemented end to end. Reel detection needs real-device validation. Server telemetry is client supplied and is not evidence suitable for real-money rewards. Do not enable live cash payouts. The dashboard is an operational sandbox, not a production finance system.

Original data and environment files were retained in this private archive. Do not publish those files. See docs for the original design, but this file supersedes older claims that every feature has been tested.

## Update 1.1: rewards, permissions and monthly pricing

The reward conversion remains 100 coins = ₹1. Rewards are daily, based on actual
observed reels after a completed eligible day, and require staying within the
committed limit, no override, reel-count mode and at least 80% monitoring coverage.
Existing wallet entries are not recalculated. Android wallet sync remains unfinished.

| Daily reels | Coins | Rupees |
| --- | ---: | ---: |
| 0–49 | 8,000 | 80 |
| 50–99 | 5,500 | 55 |
| 100 | 5,000 | 50 |
| 101–150 | 4,500 | 45 |
| 151–200 | 4,000 | 40 |
| 201–250 | 3,500 | 35 |
| 251–300 | 3,000 | 30 |
| 301–350 | 2,500 | 25 |
| 351–400 | 2,000 | 20 |
| 401–450 | 1,500 | 15 |
| 451–500 | 1,000 | 10 |
| Above 500 | 0 | 0 |

The unspecified 50–99 range is assumed to pay ₹55. Goal previews show rewards at
the selected limit, while settlement uses actual count. Under 50 is strictly less
than 50. The maximum illustrative 30-day reward is ₹2,400, exceeding subscription
income per user; external funding and verified tracking are necessary before cash launch.

Membership pricing is ₹20 for the first month, then ₹50/month. This update changes
the pricing screen and API, not payment processing. Checkout and restore are disabled
with an explicit notice. The old backend accepted arbitrary purchase tokens; its
verification and unauthenticated webhook endpoints now return 503 until real Play
verification is implemented. There is no fake membership activation or charge.
To finish payments: configure a monthly Google Play subscription with a ₹50 base
plan and eligible first-month ₹20 offer, integrate BillingClient with authenticated
Android accounts, verify tokens/expiry on the backend, acknowledge verified purchases,
and handle authenticated renewal notifications. This requires your Play Console setup.

Permission status now reads Android state initially and on every ON_RESUME. Opening
Settings never grants a permission in local state. Accessibility and usage access
use the same refresh. The overlay service refuses to create its window without access.

Device checks after rebuilding:
1. In the permission screen, open overlay settings, deny access, and return. It must
   show Not enabled, with no granted checkmark.
2. Grant overlay access and return. It must show Enabled. Revoke it in Settings and
   return again; it must return to Not enabled.
3. Repeat for Accessibility and Usage Access. Open the floating pill only after
   granting overlay permission and check actual behavior over Instagram.
4. Check goal previews at 40, 50, 100, 450 and 500 reels and the Pricing tab.

Keep your previous folder as a backup. Extract this update into a new directory,
run npm run setup, and use Build-Android.ps1 as above. Install over the existing app
using the same computer/debug signing key to retain phone data. Android version is
1.1.0 (versionCode 2). Android SDK is unavailable in the repair environment, so compile
and on-device checks must run on your computer.

## Update 1.2: functional audit and local workflow repairs

This section supersedes older descriptions of goal scheduling and local rewards.
The APK version is 1.2.0, code 3.

Confirmed defects repaired in source:
- Apply Goal Today now writes today's goal. Changing an already-used limit forfeits
  that day's demo reward and does not erase the counted reels.
- Accessibility observes normal limit events, checks the active Instagram surface,
  and opens the intervention screen with a cooldown. Scroll events now trigger analysis.
- The overlay starts/stops, follows Instagram foreground status, and stops if access
  is revoked. The dashboard reports detector connection state.
- Settings reopens the permission checklist; JSON export writes a file using Android's
  document picker; confirmed data deletion clears Room tables and timer preferences.
- Focus timer deadlines persist across navigation/reopening. No background notification
  or app-blocking feature is claimed for the timer.
- Completed days settle once into a LOCAL DEMO ledger. Monitoring coverage now accrues
  from the connected service, rather than defaulting to 100%. Coverage is measured over
  the full 24-hour day; new installations may not meet the 80% requirement on day one.
- Simulated diagnostic transitions forfeit that day's reward. Unsupported time mode,
  checkout and redemption are disabled instead of pretending to complete.

Remaining incomplete: actual Android sign-in/backend sync, payment collection,
verified cash rewards/payouts, and reliable detection across Instagram versions.
Source tests and compilation do not prove device compatibility.

Functional check on your authorized phone (test database is in memory):
```powershell
powershell -ExecutionPolicy Bypass -File .\Build-Android.ps1 -Test
```
This runs unit tests and connected Android tests for goal/count/export/deletion and
one-time daily settlement. It does not automate Instagram itself. Then install:
```powershell
powershell -ExecutionPolicy Bypass -File .\Build-Android.ps1 -Install
```
Open Settings > Check permissions & tracking setup. Enable the Reels Detector and
Overlay permission, return, start the floating pill, then open Instagram Reels.
Check that 3 deliberate reel changes update the count, that feed scrolling does
not, and that reaching the limit opens the pause screen. Test goal saving, exported
JSON, and timer navigation separately. If behavior fails, run Diagnose-Android.ps1
and share the relevant device-errors.txt lines after reviewing them.

### Verification of update 1.2
Android assembleDebug, testDebugUnitTest and assembleDebugAndroidTest completed
successfully in the repair environment. All 15 JVM tests passed. The new Android
instrumentation tests compiled, but were NOT executed because no connected device
or emulator is available. Instagram recognition, overlay display and intervention
must still be verified on a real device. Earlier SDK-unavailable notes refer to
previous revisions; an SDK and JDK were installed for this build check.
