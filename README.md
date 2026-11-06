# E-KALINGA

E-KALINGA is an Android health-management application designed to help older adults and their families organize everyday health information. It brings medication schedules, prescription review, health records, appointments, reminders, and emergency contacts together in one mobile app.

## What the system does

- **Medication management:** Keep a medication list, set schedules and reminders, and track doses.
- **Prescription review:** Extract text from a prescription image, review recognized medicines, and configure each medicine's schedule separately. Scanned details are suggestions to verify against the original prescription.
- **Health records:** Store and review personal health records and measurements.
- **Appointments:** Organize upcoming appointments and reminders.
- **Family Connect:** Link a family account to a senior's account and share permitted health information.
- **AI health assistant:** Ask general questions or questions about the user's available health context. An authenticated Cloudflare Worker proxies requests to Gemini; the Gemini API key stays in a Worker secret rather than in the Android app.
- **Emergency support:** Send a concise SOS text from the senior's SIM and share an active incident with linked family members.

Health information and AI-generated answers are for informational support, not diagnosis or a substitute for care from a qualified clinician. The app does not prescribe medicines or decide medication doses.

## How it is organized

The Android client is written in Kotlin and uses Jetpack Compose for its interface. Its main application layers are:

- `ui/` — Compose screens, reusable components, navigation, and screen state.
- `controller/` — Feature-level coordination and business operations.
- `data/model/` — Application data models.
- `data/local/` — Room database and data-access objects for local persistence.
- `data/repository/` — Coordination between local storage and Firebase services.
- `data/remote/` — Network-backed services, including the authenticated Gemini proxy client.
- `di/` — Hilt dependency-injection configuration.
- `gemini-proxy/` — Cloudflare Worker that authenticates Firebase ID tokens, validates AI requests, rate-limits requests per user, and calls Gemini using a server-side secret.

Firebase Authentication and Cloud Firestore provide account and cloud data services. Firestore Security Rules govern the Family Connect one-time invite and linked family access without requiring Cloud Functions or a billing-enabled plan. Room supports local data storage. CameraX and ML Kit provide the prescription-image capture and text-recognition flow. The Gemini proxy is a separately deployed Cloudflare Worker.

## Technology

- Kotlin, Android SDK, and Jetpack Compose
- Room and Kotlin Coroutines/Flow
- Hilt dependency injection
- Firebase Authentication, Cloud Firestore, Firebase Messaging, and Firebase Analytics
- CameraX and Google ML Kit text recognition
- Cloudflare Workers and Gemini API for optional AI features

## Requirements

- Android Studio with a Java 17 runtime
- Android SDK 35; the app supports Android API 26 and later
- Node.js and npm to test or deploy the Gemini proxy
- Firebase CLI (`npm install --global firebase-tools`) to run the Firestore Emulator and deploy Firestore rules
- Firebase project configuration for app development and Firebase-backed features
- Cloudflare account access and a Gemini API key stored as a Worker secret to enable cloud AI

## Local Android setup

1. Clone this repository and open it in Android Studio.
2. Add the Firebase Android configuration file at `app/google-services.json`. This project-specific file is intentionally excluded from Git.
3. Create `local.properties` with your Android SDK path and, when using cloud AI, the HTTPS address of your deployed proxy:

   ```properties
   sdk.dir=C\:\\Users\\<YourUsername>\\AppData\\Local\\Android\\Sdk
   GEMINI_PROXY_URL=https://<your-worker>.<your-cloudflare-account>.workers.dev
   ```

   `local.properties` is local-only and ignored by Git. Do not put API keys, signing passwords, or other credentials in it for distribution builds.
4. Build and test with the Gradle wrapper:

   ```powershell
   .\gradlew.bat assembleDebug
   .\gradlew.bat testDebugUnitTest
   ```

   To create a release APK, configure a private release keystore locally and run:

   ```powershell
   .\gradlew.bat assembleRelease
   ```

Release signing files and credentials must remain outside source control.

## Deploying the Gemini proxy

The proxy source and deployment instructions are in [`gemini-proxy/`](./gemini-proxy/). The Worker checks Firebase ID tokens against the configured Firebase project, validates supported requests, enforces a per-user rate limit, and forwards prompts to Gemini. It dispatches family SOS and out-of-stock medication push alerts through FCM when its `FCM_SERVICE_ACCOUNT_JSON` Cloudflare secret is configured. Medication alerts are deduplicated in Firestore and reset when a refill takes stock above zero. Keep all service credentials in Worker secrets; never add them to Android `BuildConfig`, source files, command history, or Git.

Before deploying the proxy, set `FIREBASE_PROJECT_ID` in `gemini-proxy/wrangler.toml` to the same project ID configured in `app/google-services.json`; otherwise the Worker rejects that project's ID tokens.

See [`SETUP_GUIDE.md`](./SETUP_GUIDE.md) for the detailed Firebase, local configuration, and Worker setup steps. Cloudflare's free tier has usage limits, and Gemini usage may incur charges depending on the account's quota and billing settings.

## Family Connect security rules

Family Connect uses Firestore-only one-time invites, so it does not require Cloud Functions or Cloud Functions billing. Configure `firestore.rules` for the Firebase project and test the rules in the Firestore Emulator before deployment. Invite codes are high-entropy random values stored as document IDs; Firestore Rules cannot hash them or rate-limit guesses, so codes should only be shared with the intended family member and expire after 2 minutes.

SOS creates a Firestore incident visible to SOS-authorized linked family members, supports acknowledgement, sends a high-priority FCM alert through the Cloudflare Worker, and shares location while the senior's SOS foreground service runs. When a shared medication reaches zero, the Cloudflare Worker verifies the senior's current stock, records a per-medication alert marker to suppress duplicate pushes, and sends an FCM refill alert only to linked family members with medication access. Refilling above zero resets that marker for the next out-of-stock transition. The Family Dashboard displays the active SOS coordinates on an interactive OpenStreetMap map. Emergency-contact SMS contains a short call-for-help message without a map link; map access is available to linked family in the app. SMS uses Android's `SEND_SMS` permission and the senior's SIM; carrier charges may apply, and Android submission does not guarantee delivery. OpenStreetMap map tiles require internet access and follow the public tile service's usage policy. See [`SETUP_GUIDE.md`](./SETUP_GUIDE.md) for FCM service-account setup and Android distribution limitations.

## Tests

Run Android unit tests:

```powershell
.\gradlew.bat testDebugUnitTest
```

Run the proxy tests:

```powershell
cd gemini-proxy
npm ci
npm test
```

Run Firestore Security Rules tests in the local emulator (no project deployment or billing required):

```powershell
npm install --prefix firestore-tests
firebase emulators:exec --only firestore --project demo-ekalinga "npm test --prefix firestore-tests"
```

Automated unit tests do not replace device testing. Camera, reminders, Firebase rules, SMS handoff, and live AI behavior should be checked in their intended device and service environments.

## Privacy and security

- Do not commit `local.properties`, `google-services.json`, keystores, environment files, Worker state, or API credentials.
- Client-side family permissions are not a security boundary. Enforce authorization in Firestore Security Rules and validate those rules independently before production use.
- Health information is sensitive. Only use test accounts and data that you are authorized to process.
- AI responses can be incomplete or incorrect. Verify prescription details against the original document and consult a healthcare professional for medical decisions.
