# Insta Bot 1.3.1: Razorpay test payments and hosting

## What this build does

- Pricing tab: save backend URL, create account/sign in, see membership status, open a real Razorpay TEST checkout in the browser, refresh status, sign out.
- A verified captured test payment buys one calendar month (Asia/Kolkata month boundaries). First payment is ₹20; subsequent payments are ₹50. Early renewals extend from the existing expiry.
- Renewals are MANUAL. This is not Razorpay Subscriptions/AutoPay. Closing a checkout does not cancel an already-captured payment; it also does not activate membership by itself.
- No real money, automatic debits, UPI payouts or cash withdrawal is enabled. Live API keys are rejected. Local tracking remains available while this test version evaluates payments; there is no subscription paywall yet.
- Membership accounts are connected to the backend. Local goal history/demo coins are still local and are NOT synchronized into a redeemable wallet.
- Admin dashboard has a Billing tab showing test orders only. Historical Google Play placeholder endpoints remain disabled.

## Files to upload to GitHub

Extract the ZIP. Open its inner `InstaBot` directory. Upload the CONTENTS of that directory so your repository root contains:

```
android/
backend/
admin-dashboard/
render.yaml
DEPLOY_TEST_MODE.md
```

Do not put the ZIP on Render. Render needs a source repository. This deployment archive excludes `.env`, local databases, signing keys, node_modules and build output. Keep your old working folder/data as a private backup. Do not copy secrets or databases into GitHub.

## 1. Razorpay test setup

1. Create/sign into your Razorpay merchant dashboard and switch to Test Mode.
2. Generate a TEST Key ID and Key Secret. The ID starts with `rzp_test_`.
3. Keep the Key Secret on the backend only. Do not put it in Android, Vercel frontend variables, GitHub, chat, or screenshots.
4. Configure payment capture to Automatic in the Razorpay dashboard. Membership is granted only for captured payments, not an authorization alone.
5. Configure the webhook after Render has supplied your API URL (step 3 below).

## 2. Free hosting: Neon database + Render API

This build supports PostgreSQL for hosting and SQLite for local development. The Blueprint now selects Render's FREE instance with no disk. Accounts, payment orders and membership data live in Neon, outside Render's temporary filesystem. Hosting remains free within provider quotas; do not upgrade plans or add paid resources for this test.

### A. Create an isolated database

1. Open https://console.neon.tech and select the Free plan.
2. Create a new project named `instabot-test`. Do not reuse the database of Cantea or another app.
3. Open Connect and copy the PostgreSQL connection string with pooling enabled. Keep its SSL parameters. It starts with `postgresql://`.
4. Keep that string private. Paste it only into Render's DATABASE_URL environment variable. Never put it in the APK, frontend, GitHub or a screenshot.

This is a NEW test database. Existing local SQLite accounts/payment records are not automatically imported. Keep your old folder as a backup; register a fresh test account after deployment. Phone-local goals and coins are separate from this backend migration.

### B. Deploy on Render

1. Upload the contents of the inner `InstaBot` folder to a GitHub repository. The root must contain `render.yaml`, `backend` and `android`.
2. Open https://dashboard.render.com and choose New > Blueprint. Connect that repository.
3. Confirm the service plan is **Free**, with no disk or Render Postgres service.
4. Set the requested environment variables:

| Variable | Value |
| --- | --- |
| DATABASE_URL | The private Neon pooled PostgreSQL connection string, including SSL parameters |
| RAZORPAY_KEY_ID | Your `rzp_test_...` Key ID |
| RAZORPAY_KEY_SECRET | Your test Key Secret |
| RAZORPAY_WEBHOOK_SECRET | A new long random secret, also entered into Razorpay webhook settings |
| PUBLIC_BASE_URL | Your actual Render HTTPS service URL, without `/api` |
| CORS_ORIGINS | Your dashboard's exact origin, or `http://localhost:3000` while testing locally |

The Blueprint generates JWT_SECRET and sets NODE_VERSION, NODE_ENV and CASH_PILOT_ENABLED=false. If your service URL is not known yet, use `https://example.invalid` temporarily for PUBLIC_BASE_URL, then replace it with Render's real URL before testing checkout. Save and redeploy after changing variables. Missing test payment keys leave billing unavailable; they do not prevent the health endpoint from working.

For manual Web Service creation, set Root Directory `backend`, runtime Node, instance Free, build command `npm ci --include=dev && npm run build`, start command `npm start`, health path `/health`. Copy all variables from render.yaml; set JWT_SECRET to a private random value of at least 32 characters. Never select a disk.

The backend creates its tables at startup. Open `https://YOUR-SERVICE.onrender.com/health`: expect `status: "ok"` and `database: "postgresql"`. Database startup failures should be diagnosed through Render logs and DATABASE_URL settings, without sharing the connection string.

### Free-tier behavior

Render sleeps after about 15 idle minutes and can take about a minute to wake. Open `/health` and wait before the first phone test. The Android membership request timeout was increased to accommodate startup; if it still times out, wait and use Refresh. Do not repeatedly submit payments. Webhook delivery may be delayed by cold starts, so inspect Razorpay's test webhook delivery status if membership remains pending.

Free Render has no dashboard shell. Use the Neon SQL editor for the one-time admin step below. Free Render Postgres expires after 30 days; this setup uses Neon instead. Keep both accounts within their free quotas and monitor usage. No keep-alive bot is required.

## 3. Configure Razorpay's test webhook

In the TEST dashboard, add:

- URL: `https://YOUR-SERVICE.onrender.com/api/billing/webhook`.
- Secret: exactly the same value as RAZORPAY_WEBHOOK_SECRET on Render.
- Events: `payment.captured` and `refund.processed`.

The handler verifies the signature over the raw request body, fetches the provider payment before granting access, and handles duplicates without extending a membership twice. A processed full or partial refund revokes the affected purchased period; other independent purchased periods remain. Failed callbacks are retried; inspect webhook delivery status in Razorpay if membership is pending.

The browser callback also verifies the server-stored order ID and payment signature and fetches the payment. Amount, INR currency, captured status and refunded amount are checked before a transaction updates membership.

## 4. Deploy admin dashboard on Vercel (optional)

The mobile payment flow does not require Vercel; checkout is served by Render.

1. Import the same GitHub repository into Vercel.
2. Set Root Directory to `admin-dashboard`.
3. Select Vite. Build command: `npm run build`. Output directory: `dist`.
4. Add `VITE_API_BASE_URL=https://YOUR-SERVICE.onrender.com`.
5. Deploy. Put the resulting dashboard origin in Render's CORS_ORIGINS. Redeploy the dashboard after changing its VITE_API_BASE_URL because it is embedded at build time.
6. Create a normal account in the Android Pricing tab. Open the SQL editor in the **instabot-test Neon project**. Replace the example email below with your account's email and run:

```sql
UPDATE users SET role = 'ADMIN'
WHERE email = 'your-email@example.com'
RETURNING id, email, role;
```

Exactly your intended account should be returned. Do not change any other user's role.

Sign in again on the dashboard to get an admin token. Never permit public registration to select an administrator role.

## 5. Install and connect the updated APK

From the inner InstaBot project folder on your Windows computer:

```powershell
powershell -ExecutionPolicy Bypass -File .\Build-Android.ps1 -Install
```

Keep the phone connected and unlocked. Open the app's Pricing/star tab:

1. Paste your Render backend HTTPS address and choose Save backend address.
2. Create an account using a valid email and a password of at least 8 characters. No email verification or password-reset flow is implemented yet; this is test setup.
3. Tap Start month · ₹20. Checkout opens in your browser with TEST MODE displayed.
4. Use Razorpay's documented test payment details. Do not use real payment details for this test.
5. Return to the app and tap Refresh membership. It should show an active TEST membership and an expiry date.
6. Repeat with Extend month · ₹50 to check a manual renewal. No automatic renewal mandate is created.

The backend address is a setup field while hosting is being configured. Once you choose a permanent address it can be built into a later APK. Session tokens are encrypted with an Android Keystore key; passwords are not saved by the app. Saving a different backend address signs out of the old one.

## Test checklist

- Success: captured ₹20 activates once, next price becomes ₹50.
- Failed/cancelled checkout: no activation unless a payment was actually captured.
- Reopening/refreshing the same payment: expiry does not extend twice.
- Wrong signature, wrong amount, non-INR payment, authorized-only payment: no activation.
- Webhook arrives after browser closes: membership updates after a captured payment.
- Processed refund: corresponding purchased period loses access.
- Backend restart/redeploy: users and payment records persist in Neon.
- Browser CORS: only the configured dashboard origin accesses authenticated admin APIs.

Run backend tests with `npm ci --prefix backend` then `npm test --prefix backend`.
Automated gateway tests mock Razorpay responses; they do not replace a transaction against YOUR merchant test account.

## What is not done for you

No Render/Vercel project has been deployed, no paid hosting has been purchased, and no Razorpay account/keys have been created. Those require your account setup. This archive supplies the application changes and deployment configuration, not a live URL.

Before a public production release, recurring billing (if wanted), refund policy, secure password recovery/email verification, abuse controls, subscription feature enforcement, and production operations need further work. Switching to live keys alone is deliberately unsupported.

## Official references

- https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/integration-steps/
- https://razorpay.com/docs/webhooks/validate-test/
- https://render.com/docs/free
- https://neon.com/pricing
- https://render.com/docs/blueprint-spec
- https://vercel.com/docs/frameworks/frontend/vite

## Verification for this package

See FREE_HOSTING_CHECKS.md for the checks run on this update and their limitations.
