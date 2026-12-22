# Dukaan Khata

Offline udhar ledger for small shops (Kotlin, Jetpack Compose, Room). English and Hindi.

## Build
    gradle testDebugUnitTest assembleDebug     # unit tests + debug APK
    gradle connectedDebugAndroidTest           # persistence test, needs an emulator/device

CI (.github/workflows/build.yml) runs the unit tests and publishes the APK as a GitHub release.

## Design notes
- Money is stored as integer paise. Balances are never stored: they are derived from ledger entries (`domain/Ledger.kt`).
- Opening balance is an explicit ledger entry. Adjustments are signed. Corrections are done by voiding (kept in history), never by deleting.
- Overpayment is blocked in v1 (no advance/credit balance); the maximum payable is shown.
- No INTERNET permission. Data stays on the phone. Backups are user-chosen files, optionally AES-GCM encrypted.
- `allowBackup=false` so Android cloud backup does not copy the ledger.
- Room schema is version 1 with no destructive migration. Add a Migration for every future schema change.
- Release signing keys are not in this repo. CI builds a debug-signed APK.
