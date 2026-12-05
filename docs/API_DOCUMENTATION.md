# Insta Bot • REST API & Ledger Protocol Documentation

**Base URL (Local):** `http://localhost:4000/api`  
**Authentication:** HTTP Bearer Header (`Authorization: Bearer <jwt_token>`)

---

## 1. Authentication Endpoints

### `POST /auth/register`
Creates a user account.
```json
{
  "email": "user@example.com",
  "password": "strongPassword123",
  "role": "USER"
}
```
**Response (201 Created):**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsIn...",
  "user": {
    "id": "c1f7b029-...",
    "email": "user@example.com",
    "role": "USER"
  }
}
```

### `POST /auth/login`
Authenticates existing account.

---

## 2. Telemetry & Reward Verification

### `POST /telemetry/sync`
Submits aggregated daily usage for reward ledger evaluation.
*Requires Bearer Token*
```json
{
  "rewardDate": "2026-10-11",
  "committedLimit": 50,
  "observedCount": 38,
  "goalType": "REELS_COUNT",
  "overrideUsed": false,
  "monitoringCoveragePercent": 95.0
}
```
**Evaluation Logic:**
- If `observedCount <= committedLimit` and `!overrideUsed` and `coverage >= 80%`:
  - `coins = (committedLimit == 0) ? 10 : (11 - (committedLimit / 10))`
- Appends entry into `coin_ledger` atomically.
**Response (200 OK):**
```json
{
  "awarded": true,
  "coins": 6,
  "reason": "Successfully awarded 6 coins for 2026-10-11"
}
```

---

## 3. Wallet & Payout Operations

### `GET /wallet/balance`
Retrieves live integer coin balances computed directly from the append-only ledger.
```json
{
  "balance": {
    "availableCoins": 120,
    "reservedCoins": 0,
    "totalEarnedCoins": 120,
    "balancePaise": 120
  }
}
```

### `POST /wallet/redeem`
Initiates an atomic redemption request with coin reservation.
```json
{
  "coins": 1000,
  "payoutAddress": "user@okhdfcbank",
  "idempotencyKey": "redemption_req_8921"
}
```
- **Threshold Rule:** Fails with `400 Bad Request` if `coins < 1000`.
- **Atomic Reservation:** Deducts 1,000 coins from `AVAILABLE` and moves into `RESERVED`.

---

## 4. Subscription Management

### `POST /subscription/verify-play-token`
Validates Google Play billing token and provisions membership.
```json
{
  "purchaseToken": "inapp_play_tok_xyz123",
  "subscriptionId": "instabot_monthly_intro"
}
```
- Automatically sets 1st month to introductory ₹10 rate (`INTRODUCTORY` status), with ₹100 auto-renewal schedule.

---

## 5. Admin & Command Endpoints
*Requires Admin Bearer Token*

### `GET /admin/metrics`
Returns system KPIs: active subscribers, introductory cohorts, gross billings, reward liabilities, and detector verification rates.

### `GET /admin/ledger`
Returns complete append-only ledger audit trail.

### `POST /admin/payouts/:id/reconcile`
Simulates sandbox provider response:
```json
{
  "action": "APPROVE" // or "REJECT", with optional "failureReason"
}
```
If rejected: atomically releases hold and creates a compensating entry restoring coins to user.
