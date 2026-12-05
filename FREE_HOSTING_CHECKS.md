# Free hosting update 1.3.1

## Changes

- Render Blueprint now selects Free, no persistent disk, external DATABASE_URL.
- Hosted mode requires PostgreSQL and refuses ephemeral SQLite.
- Async database calls cover auth, billing, ledger, admin and telemetry routes.
- PostgreSQL transactions use one checked-out connection and a transaction-scoped advisory lock for financial updates. Duplicate payment callbacks and simultaneous renewals are tested.
- SQLite remains available for local development with serialized transactions.
- SQL timestamps use BIGINT for millisecond epochs; safe integer parsing preserves monetary/timestamp values.
- HTTP handlers catch asynchronous errors; startup and health checks require a reachable database.
- Database test pools close cleanly after each suite.
- Android membership HTTP read timeout is now 120 seconds for free-server cold starts. Android version is 1.3.1 (code 5).
- Deployment guide uses Neon SQL editor for admin promotion because free Render has no shell.

## Verification

- Backend TypeScript build passed.
- All 51 backend tests passed with in-memory SQLite.
- All 51 backend tests passed using the node-postgres driver over TCP against PGlite with pglite-socket 0.2.18, a local PostgreSQL-compatible test engine. This checks SQL compatibility and the payment/account flows, but does not validate Neon's TLS, connection pooler, production locking behavior or network interruptions.
- Razorpay provider responses were mocked. No merchant test transaction was performed.
- No Neon, Render or Vercel account resource was created or deployed.
- Android source changes in this update are limited to the timeout and version. The APK was not rebuilt in this update; build it with Build-Android.ps1. The preceding 1.3 Android build and its 15 Kotlin tests passed.

## First hosted smoke test

1. Deploy with a new isolated Neon project and confirm /health reports postgresql.
2. Register a test account, sign in, complete a Razorpay test checkout, and refresh membership.
3. Restart/redeploy Render and sign in again. Verify the same membership expiry remains.
4. Inspect test webhook delivery and exercise a test refund.
5. Keep CASH_PILOT_ENABLED=false. Rewards remain demo coins; no payouts or automatic subscriptions are enabled.

Old SQLite backend data is not imported. Do not delete your private old project folder. The deployment ZIP intentionally excludes local databases, secrets and build products.
