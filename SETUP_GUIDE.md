# E-KALINGA (AI Health Manager) - Complete Setup & Running Guide

Welcome to **E-KALINGA**, an AI-powered health management mobile application built with **Kotlin**, **Jetpack Compose**, **Room Database**, **Firebase (Auth & Firestore)**, **Google Gemini AI**, and **Hilt Dependency Injection**.

---

## 🏛️ Architecture Overview (MVC Pattern)

The application adheres to the **Model-View-Controller (MVC)** architectural pattern:

```
                  ┌──────────────────────────────┐
                  │       VIEW (Compose UI)      │
                  │  HomeScreen, LoginScreen,    │
                  │  MedicationScreen, SOS...    │
                  └──────────────┬───────────────┘
                                 │ User Events / State Observation
                                 ▼
                  ┌──────────────────────────────┐
                  │      CONTROLLER LAYER        │
                  │ AuthController, ChatController│
                  │ HomeController, SOSController │
                  └──────────────┬───────────────┘
                                 │ Business Logic Execution
                                 ▼
                  ┌──────────────────────────────┐
                  │        MODEL LAYER           │
                  │ Repositories, Room DAOs,     │
                  │ Firestore, Gemini API        │
                  └──────────────────────────────┘
```

1. **Model (`com.capstone.ekalinga.data`)**:
   - `model/`: Domain data classes (`User`, `HealthRecord`, `Medication`, `Appointment`, `EmergencyContact`, `ChatMessage`).
   - `local/`: Room SQLite database (`AppDatabase`) and DAOs for offline persistence.
   - `repository/`: Repositories (`AuthRepository`, `HealthRecordRepository`, `ChatRepository`, etc.) managing local and remote data syncing.

2. **View (`com.capstone.ekalinga.ui`)**:
   - `screens/`: Pure Jetpack Compose UI functions (e.g. `HomeScreen.kt`, `LoginScreen.kt`, `AIAssistantScreen.kt`).
   - `components/`: Reusable UI elements (`BottomNavBar`, `ChatBubble`, `HealthMetricCard`).
   - ViewModels act as thin state-holders forwarding UI events to Controllers.

3. **Controller (`com.capstone.ekalinga.controller`)**:
   - Hilt-injected controllers (`AuthController`, `HomeController`, `RecordsController`, `MedicationController`, `AppointmentController`, `ChatController`, `ProfileController`, `SOSController`, `FamilyController`).
   - Encapsulates input validation, domain logic, metric calculations, and repository coordination.

---

## ⚙️ Prerequisites

Before setting up the project, make sure you have installed:

1. **Android Studio**: Ladybug (2024.2.1+) or latest stable version.
2. **JDK Version**: Java 17.
3. **Android SDK**: API Level 35 (`compileSdk = 35`, `minSdk = 26`).
4. **Node.js and npm**: Required for the Gemini proxy and Firestore Rules tests.
5. **Firebase CLI**: Install with `npm install --global firebase-tools` to run the Firestore Emulator and deploy rules.
6. **Gradle**: Use the version from the included Gradle wrapper (`gradlew.bat`).

---

## 🚀 Step-by-Step Setup Instructions

### Step 1: Open the Project in Android Studio
1. Launch **Android Studio**.
2. Click **Open** and select the folder containing this `SETUP_GUIDE.md` and `gradlew.bat`.
3. Allow Android Studio to sync the Gradle project.

### Step 2: Configure `local.properties`
1. In the project root, locate or create `local.properties`.
2. Add your Android SDK location and the deployed HTTPS Gemini proxy URL:
   ```properties
   sdk.dir=C\:\\Users\\<YourUsername>\\AppData\\Local\\Android\\Sdk
   GEMINI_PROXY_URL=https://<your-worker>.<your-cloudflare-account>.workers.dev
   ```
   Keep `local.properties` out of version control. Never put the Gemini API key in this file or in the Android build; the Worker reads it from its server-side secret.

### Step 3: Deploy the Gemini proxy
Complete Step 4 first. Set `FIREBASE_PROJECT_ID` in `gemini-proxy/wrangler.toml` to the exact project ID shown in Firebase Console and used by `app/google-services.json`. The Worker validates Firebase ID-token issuer and audience against this value; a mismatch causes authenticated AI requests to be rejected.

1. Install Node.js, then open a terminal in `gemini-proxy/`.
2. Install the proxy dependencies and authenticate Wrangler:
   ```powershell
   npm install
   npx wrangler login
   ```
3. Store the Gemini API key as a Cloudflare Worker secret. Enter the value at Wrangler's prompt; do not put it in a command, source file, or `local.properties`:
   ```powershell
   npx wrangler secret put GEMINI_API_KEY
   ```
4. Deploy the Worker:
   ```powershell
   npx wrangler deploy
   ```
5. Copy the `workers.dev` HTTPS URL printed by Wrangler into `GEMINI_PROXY_URL` in `local.properties`, then build the Android app.

The Worker verifies Firebase ID tokens, applies a per-user request limit, validates input sizes, and sends prompts directly to Gemini without logging them. The Cloudflare Workers free tier has usage limits, and Gemini API usage may incur charges depending on the Google account's quota and billing settings. Rotate any Gemini API key that was previously included in a distributed APK before storing its replacement as a Worker secret.

The Worker is placed near Google Cloud's Singapore region (`asia-southeast1`), an option available on Cloudflare Workers Free. This keeps the proxy's upstream request near the Philippines and other supported Southeast Asian locations. It does not override Google API account or regional eligibility.

### SOS push configuration (after completing Firebase setup)

The Worker sends Firebase Cloud Messaging (FCM) alerts to linked Family accounts with SOS or medication access. Medication alerts are recorded in a per-medication Firestore marker to suppress duplicate pushes; the Android app asks the Worker to clear that marker after stock is refilled above zero. FCM itself has no per-message Firebase charge and this flow does not use Cloud Functions. The Worker needs a Google service-account credential stored only as a Cloudflare secret so it can read Firestore links and device tokens, write/delete alert markers, and send FCM messages.

1. In Google Cloud Console for the Firebase project, enable the **Firebase Cloud Messaging API**.
2. Create a dedicated service account and grant the permissions needed to read/write Firestore (`Cloud Datastore User`) and send FCM (`Firebase Cloud Messaging API Admin`). Firestore write access is required for the deduplication marker. Do not use a user account key or the Firebase Admin SDK credential in the Android app.
3. Create a JSON key for that service account, then store the entire JSON securely as a Cloudflare Worker secret from `gemini-proxy/`:

   ```powershell
   npx wrangler secret put FCM_SERVICE_ACCOUNT_JSON
   ```

   Paste the JSON only into Wrangler's interactive prompt. Do not commit it, add it to `wrangler.toml`, or include it in the Android app. Remove any temporary local copy after upload and rotate/revoke the key if it is exposed.
4. Run the Firestore rules tests first, then deploy the rules and Worker:

   ```powershell
   firebase emulators:exec --only firestore --project demo-ekalinga "npm test --prefix firestore-tests"
   firebase deploy --only firestore:rules --project <your-firebase-project-id>
   npx wrangler deploy
   ```

   The app uses the same `GEMINI_PROXY_URL`; the Worker routes SOS dispatch separately from AI requests. Build a new Android release after the Worker and rules are ready.

Family members must sign in to the app, have notifications enabled, and have SOS access granted by the senior to receive push alerts. FCM is not SMS and needs internet connectivity. Persistent sound depends on each device's notification permission, channel settings, Do Not Disturb, and battery/background restrictions.

The senior's phone can submit SMS directly through its SIM after the user grants Android's SMS permission. Carrier SMS charges may apply; submission by Android is not proof of delivery. This `SEND_SMS` permission is intended for direct Firebase App Distribution testing. Google Play restricts SMS permissions and would require a separate policy review/approval before any Play Store release.

### Step 4: Set Up Firebase (`google-services.json`)
1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Create or select the Firebase project that will be used by this app and the Gemini proxy.
3. Add an **Android Application** with:
   - Package Name: `com.capstone.ekalinga`
4. Download the generated `google-services.json` file.
5. Place `google-services.json` inside the `app/` folder.
6. Enable the following services in Firebase Console:
   - **Authentication**: Email/Password Sign-In method.
   - **Cloud Firestore**: Database in production/test mode.

### Step 5: Configure secure Family Connect rules

Family linking uses Firestore-only one-time invites; Cloud Functions and Cloud Functions billing are not required. The senior creates a high-entropy invite code that expires after 2 minutes. A family member redeems it in one atomic Firestore batch that marks the invite used, creates the membership and limited senior summary, and updates the family link. The rules permit family members to read and upload senior records, appointments, medications, and active SOS incident data only when the senior has enabled the corresponding sharing permission. With FCM service-account credentials configured for the Cloudflare Worker, linked family members who have medication access receive a push alert when a shared medication reaches zero stock.

1. Review `firestore.rules` and test it with the Firestore Emulator:

   ```powershell
   npm install --prefix firestore-tests
   firebase emulators:exec --only firestore --project demo-ekalinga "npm test --prefix firestore-tests"
   ```
2. Select the Firebase project you administer and deploy only Firestore rules when ready:

   ```powershell
   firebase deploy --only firestore:rules --project <your-firebase-project-id>
   ```

   This does not deploy functions or require Cloud Functions billing. Rules changes affect the live app, so verify the project and emulator tests before deploying. Firestore Rules cannot hash invite codes or rate-limit guesses; codes use a high-entropy random value, are one-use, and expire quickly. Never share an invite code publicly.

---

## 📱 Running the Application

### Option A: Via Android Studio (Recommended)
1. Connect an Android device (via USB with USB Debugging enabled) or start an **Android Virtual Device (AVD)** emulator (API 26 or higher).
2. Click **Sync Project with Gradle Files** (elephant icon in the top toolbar).
3. Select `app` in the run configurations dropdown.
4. Click the **Run** button (green play icon `Shift + F10`).

### Option B: Via Command Line (Terminal)
Open PowerShell or Command Prompt inside `AIHealthManager/`:

```bash
# Build Debug APK
.\gradlew.bat assembleDebug

# Install and run on connected device/emulator
.\gradlew.bat installDebug
```

---

## 🧪 Application Features Summary

| Module | Features |
| :--- | :--- |
| **Authentication** | Senior Citizen & Family Member sign up / login via Firebase Auth & Firestore. |
| **Home Dashboard** | Real-time health metrics (Heart Rate, Steps, Calories, Sleep) extracted via `HomeController`. |
| **AI Health Assistant** | Natural-language assistance using the configured Gemini model via `ChatController`; when no API key is configured, limited offline health responses are available. |
| **Health Records** | Vitals and lab result tracking with Room database offline caching & Firestore sync via `RecordsController`. |
| **Medication Manager** | Inventory warnings, editable medication schedules, reminders, and RxNorm name matching. RxNorm suggestions require user confirmation and do not validate or change prescribed doses. |
| **Prescription Scanner** | Scan a prescription image (JPG or PNG) and review/correct each detected medicine, strength, frequency, quantity, and suggested times. Set up each medication schedule separately and confirm its details before saving. |
| **Appointments** | Doctor visit scheduling and location reminders via `AppointmentController`. |
| **Emergency (SOS)** | Prepares an emergency message with location for the user's SMS app; the user must review and send it. The app cannot confirm delivery. |
| **Family Dashboard** | Linking family accounts to monitor senior citizen health data via `FamilyController`. |

### Medication and prescription review

Medication inventory entries can be edited; changes are saved locally and synchronized to Firestore when connected, and scheduled reminders are reconciled when times change. The prescription scanner can identify multiple medicines in one prescription. Review each recognized item against the original prescription before creating its medication schedule. Missing scan details are not inferred as treatment instructions.

The medication form can query the public RxNorm API for possible drug-name matches. Selecting a suggestion records its RxCUI; this is an identification aid only, not a prescription, dosage, interaction, or safety check. The feature requires network access. If lookup is unavailable, users can still enter and save the medication manually.
