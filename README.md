# InstaBot

### Take Control of Your Instagram Reels. Build Better Digital Habits.

InstaBot is an Android application designed to help users manage their Instagram Reels consumption through daily usage limits, monitoring features, progress tracking and a reward-based system.

The goal is simple: encourage more mindful social media usage by giving users greater control over their screen time.

---

## Features

- **Daily Reel Limits:** Set and manage daily Reel consumption limits.
- **Usage Monitoring:** Track Reel usage and monitoring coverage.
- **Floating Overlay:** A floating interface provides quick access to usage information.
- **Reward System:** Earn reward points based on eligible daily usage.
- **Membership:** Membership options with a renewal system.
- **User Authentication:** Account registration and login.
- **Admin Dashboard:** Manage administrative operations through a separate dashboard.
- **Backend API:** Server-side services for authentication, application data and billing-related functionality.

## How It Works

1. Create an account and access the application.
2. Configure your daily Reel consumption limit.
3. Monitor your Reel usage throughout the day.
4. Review your progress against your daily target.
5. Earn eligible reward points according to the configured reward rules.

Reward eligibility depends on monitoring coverage and other application conditions.

## Technology Stack

| Component | Technology |
|---|---|
| Android application | Android SDK, Gradle |
| Backend | Node.js, TypeScript |
| Admin dashboard | React, TypeScript, Vite |
| Database | PostgreSQL |
| API | REST API |
| Testing | Jest |
| Version control | Git and GitHub |

## Project Structure

```text
InstaBot/
│
├── android/
│   └── app/
│       └── src/
│
├── backend/
│   ├── src/
│   ├── tests/
│   └── .env.example
│
├── admin-dashboard/
│   └── src/
│
├── .gitignore
├── Build-Android.ps1
└── README.md
```

## Getting Started

### Prerequisites

Install the following before setting up the project:

- Node.js
- npm
- Java Development Kit (JDK)
- Android Studio
- Android SDK
- Git

### 1. Clone the Repository

```bash
git clone https://github.com/Bhushanpatil07iscwisv/InstaBot.git
cd InstaBot
```

### 2. Install Dependencies

```bash
npm run setup
```

This installs the backend and admin dashboard dependencies.

### 3. Configure Environment Variables

Create your backend environment file using the example:

```powershell
Copy-Item backend/.env.example backend/.env
```

Configure the required database connection, authentication secrets and other environment variables locally.

Never commit your actual `.env` file or credentials to GitHub.

### 4. Start the Backend

```bash
cd backend
npm run dev
```

Backend health endpoint:

```text
http://localhost:4000/health
```

### 5. Start the Admin Dashboard

Open another terminal:

```bash
cd admin-dashboard
npm run admin
```

Dashboard:

```text
http://localhost:3000
```

### 6. Build the Android Application

From the project root, run:

```powershell
powershell -ExecutionPolicy Bypass -File .\Build-Android.ps1
```

To build and install on a connected Android device:

```powershell
powershell -ExecutionPolicy Bypass -File .\Build-Android.ps1 -Install
```

The generated debug APK is available at:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

## Reward System

InstaBot includes a configurable reward-point system based on daily Reel usage.

Reward eligibility considers factors such as:

- Daily usage limits.
- Recorded Reel consumption.
- Monitoring coverage.
- Whether the daily limit was overridden.

The reward system is intended to encourage responsible usage habits.

**Note:** Reward points are not a guarantee of cash payment. Live cash payouts and wallet synchronization are not currently enabled.

## Membership and Payments

The application includes membership functionality and a Razorpay test-mode checkout integration.

- Membership registration and renewal functionality.
- Test-mode payment processing.
- Manual renewal workflow.

Live payment processing and production billing should not be assumed to be enabled.

## Testing

The backend includes automated tests covering API integration, billing, ledger services and validation.

Run the backend tests from the backend directory:

```bash
cd backend
npm test
```

## Current Development Status

InstaBot is an actively developed project.

Some functionality requires additional real-device testing and production integration.

Current limitations include:

- Reel detection and monitoring require further real-device validation.
- Live cash payouts are not enabled.
- Wallet synchronization is not enabled.
- Razorpay integration is currently in test mode.
- Production deployment and security hardening require further work.

## Future Improvements

- Improve real-device Reel detection accuracy.
- Enhance usage analytics and reporting.
- Complete production payment integration.
- Implement secure wallet synchronization.
- Improve the floating overlay experience.
- Expand administrative controls.
- Improve application performance and reliability.

## Contributing

Contributions, suggestions and bug reports are welcome.

If you find an issue, please open a GitHub issue with a clear description and steps to reproduce it.

## Author

**Bhushan Patil**

MCA Student | Software Developer

- GitHub: [Bhushanpatil07iscwisv](https://github.com/Bhushanpatil07iscwisv)
- LinkedIn: [Bhushan Patil](https://www.linkedin.com/in/bhushan-patil-24a00b3a2/)

---

*InstaBot – Use social media with intention, not by habit.*
