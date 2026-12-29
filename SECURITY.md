# Security & Privacy Policy

## Offline-First Guarantee

IronTrack is architected to eliminate network attack surfaces entirely:

- **No Network Access**: The app does not declare `android.permission.INTERNET` or `ACCESS_NETWORK_STATE`.
- **CI Enforcement**: `.github/workflows/android-ci.yml` inspects the merged `AndroidManifest.xml` on every push and pull request to verify no network permissions were added.
- **Local-Only Storage**: Workout history and equipment preferences are stored solely in Android's sandboxed `filesDir/irontrack.json`.

## Reporting a Vulnerability

If you discover a security issue, permission leak, or local data corruption bug:

1. Open a private security advisory on GitHub (`Security -> Advisories -> Report a vulnerability`), or
2. Open a minimal issue describing the reproduction steps without sharing personal data.
