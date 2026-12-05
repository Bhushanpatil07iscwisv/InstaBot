# Real-Device Verification Checklist & Calibration Guide

Use this checklist when sideloading Insta Bot onto a physical Android device or emulator to test the feasibility prototype, floating assistant, and mindful interventions.

---

## 1. Pre-Flight Device Requirements
- [ ] Android OS: Android 8.0 (API 26) through Android 15 (API 35).
- [ ] Instagram App: Official Instagram build installed from Google Play Store (`com.instagram.android`).
- [ ] USB Debugging enabled or APK transferred to device storage.

---

## 2. Permission Provisioning & Onboarding
1. **Welcome Screen**
   - [ ] Verify positioning disclosures appear (intentional habits, not addiction cure, rewards are small loyalty tokens).
   - [ ] Verify 1,000 coins = ₹10 (1 coin = 1 paise) explanation is displayed.
2. **Accessibility Service**
   - [ ] Tap **Enable** under "Reels Detector".
   - [ ] Android Settings opens `Accessibility` -> select `Insta Bot Reels Detector` -> turn ON.
   - [ ] Verify disclosure: *"Insta Bot uses accessibility events solely to observe reel view transitions locally without collecting messages, passwords, or captions."*
3. **Floating Overlay (System Alert Window)**
   - [ ] Tap **Enable** under "Floating Assistant".
   - [ ] Toggle "Allow display over other apps" for Insta Bot.
4. **Usage Access**
   - [ ] Tap **Enable** under "Usage Access".
   - [ ] Grant permission in Android "Apps with usage access".
5. **OEM Battery Optimization Exemption**
   - [ ] On Samsung: Settings -> Apps -> Insta Bot -> Battery -> set to **Unrestricted**.
   - [ ] On Xiaomi (MIUI/HyperOS): Settings -> Apps -> Manage Apps -> Insta Bot -> Autostart -> turn ON; Battery saver -> **No restrictions**.
   - [ ] On OnePlus/Oppo: Settings -> Battery -> More settings -> App battery management -> Allow foreground & background activity.

---

## 3. Floating Assistant Pill Verification
- [ ] Launch Instagram.
- [ ] Confirm the compact Dynamic Island-style pill appears near the top of the screen (respecting front camera cutout).
- [ ] Drag pill left and right: Confirm smooth repositioning without lag.
- [ ] Tap the pill: Confirm it expands into a card showing:
  - Active tracking status (`● Tracking Active`).
  - Remaining reel allowance for today.
  - "Take a break" button.
- [ ] Tap "Take a break": Confirm gentle haptic feedback and redirection to Insta Bot app.
- [ ] Switch to a non-Instagram app (e.g. Chrome, WhatsApp): Confirm the floating pill automatically hides.

---

## 4. Reel Transition & Deduplication Testing
Navigate to the **Diagnostics & Feasibility Lab** in Insta Bot:
- [ ] Open Instagram Reels viewer:
  - First reel detected: Counter increments by 1.
  - Let the reel replay 3 times: Confirm the counter **does NOT** increment (replay loops deduplicated).
  - Tap Comments button: Confirm the counter **does NOT** increment while comments bottom sheet is open.
  - Close Comments button: Confirm the counter remains unchanged.
  - Scroll down to Reel 2: Counter increments by 1.
  - Scroll back up to Reel 1: Counter increments by 1 (deliberate return recorded).
  - Rapidly flick past 5 reels within 1 second: Confirm debounce filters flick scrolls below 350ms dwell.

---

## 5. Daily Limit Intervention Testing
- [ ] Set daily limit to **10 reels** (or test in Zero-Reel mode).
- [ ] Watch 10 reels.
- [ ] On the 10th reel:
  - Confirm Floating Pill changes color to amber (80%), then rose (100%).
  - Confirm Mindful Intervention Dialog appears: *"You have reached your daily limit of 10 reels today."*
  - Tap "Exit Instagram": Confirm immediate return to Android Home launcher.
  - Tap "Override limit for today": Confirm 10-second reflection countdown dialog appears with clear warning that overriding forfeits today's coin rewards.
  - Wait 10 seconds and confirm override: Confirm Instagram is accessible, but today's dashboard reflects *"Override Used (No Coins)"*.

---

## 6. Daily Midnight Reset & Timezone Rollover
- [ ] Declared Timezone: `Asia/Kolkata`.
- [ ] Advance system clock past 00:00:00 local time:
  - Open Insta Bot: Confirm usage count resets to 0.
  - Confirm yesterday's stats are preserved in Weekly Insights.
  - Confirm scheduled tomorrow goal becomes today's committed limit.
  - Confirm wallet balance is preserved.
