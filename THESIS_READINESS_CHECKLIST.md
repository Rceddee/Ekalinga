# E-KALINGA Thesis Readiness Checklist

Status distinguishes repository implementation from real-device, deployment, and clinical validation. A passing unit test does not establish live service delivery or clinical accuracy.

## Implemented and checked in the repository

- [x] Improved senior-facing readability, touch targets, form spacing, and E-KALINGA Chatbot branding.
- [x] Added a Family Dashboard summary of shared health access while retaining permission-gated views.
- [x] Aligned family invite generation and Firestore rules on 10-character codes, one-time redemption, and a two-minute expiry.
- [x] Added medication quantity tracking and zero-stock family alerts through the existing Worker/FCM path; the Worker verifies current stock and linked-family permissions.
- [x] Added a Firestore alert marker to suppress duplicate zero-stock pushes and a server-verified reset when medication stock is refilled above zero.
- [x] Added Material/platform date and time picker flows for appointments and medication schedule times. Health-record dates also use a date picker.
- [x] Removed the appointment map action; SOS location sharing remains separate.
- [x] Expanded prescription shorthand parsing and kept missing OCR quantity unknown rather than converting it to zero.
- [x] Added SOS acknowledgment dispatch checks for active incident state, acknowledged user, family membership, and SOS permission. Persistent family notifications clear on acknowledgment/resolution and when SOS access is revoked.
- [x] Kept emergency SMS concise and without a map URL; app status does not claim that carrier delivery is guaranteed.
- [x] Health records have a stored event date and display it in the record UI.

## Automated validation completed

- [x] Android unit tests: `gradlew.bat testDebugUnitTest` passed after the latest code changes.
- [x] Cloudflare Worker tests: `npm test` passed, including authorized SOS acknowledgment, denied acknowledgment cases, zero-stock duplicate suppression, and refill/reset behavior.
- [x] Deployed the current Worker to `ekalinga-gemini-proxy` on 2026-11-06 20:48 UTC (Cloudflare version `671305e2-aeab-4deb-a6ec-6719fe1c95ab`). The live endpoint responds to GET with 405 and rejects an invalid bearer token with 401.
- [x] Confirmed Cloudflare has `GEMINI_API_KEY` and `FCM_SERVICE_ACCOUNT_JSON` secret names configured; secret values were not accessed.
- [x] Firestore Emulator rules tests: 18 passed in the last rules-validation run. Firestore rules were not changed in the latest SOS/stock-alert pass.
- [x] `git diff --check` passed; Git reported existing LF/CRLF conversion warnings.

## Remaining before thesis-defense claims

- [ ] Verify the Worker service account's actual IAM permissions and run an authenticated production check. Secret presence does not establish Firestore write or FCM send permission; do not share or print the secret value during verification.
- [ ] Run end-to-end tests with the actual Firebase project and at least one senior and linked Family account, including access revocation, acknowledgment, refill, and repeat zero-stock transitions.
- [ ] Test on supported Android devices: notification permission/channel behavior, background FCM delivery, SOS foreground location sharing, SMS permission/fallback, and reminder scheduling.
- [ ] Do not claim a specific OCR accuracy (including 90%) until a representative, consented benchmark dataset and repeatable scoring procedure exist; the parser changes are not an accuracy benchmark.
- [ ] Validate dosage entries with representative clinician-approved examples. The form requires a nonblank dosage but does not clinically validate prescriptions or determine a safe dose.
- [ ] Confirm whether the specification requires a separate upload/creation timestamp in addition to the health-record event date. The current model stores and displays the event date; a separate upload timestamp is not established by this checklist.

## Evidence boundary

Automated tests establish the tested code paths only. Live push/SMS delivery, device-specific notification behavior, production IAM configuration, and OCR accuracy remain unverified until the corresponding external tests above are completed.
