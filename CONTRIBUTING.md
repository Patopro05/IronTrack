# Contributing to IronTrack

Contributions that respect IronTrack's core constraints are welcome.

## Non-Negotiable Constraints

1. **100% Offline**: Never add `android.permission.INTERNET`, analytics, crash reporters, or cloud SDKs. CI enforces this automatically.
2. **Ponytail Engineering**: Prefer the smallest clean implementation using the Kotlin standard library and native Android SDK. Do not introduce heavy UI or persistence frameworks.
3. **Caveman Style**: Keep code comments, commit messages, and documentation concise and free of filler or emojis.
4. **Target Performance**: Keep the APK lightweight and smooth on entry-level Android devices (e.g., MediaTek Helio G85 / 720p displays).

## Development Workflow

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

## Commit Convention

Use clean Conventional Commits without emojis:

- `feat: add cable pullover to back catalog`
- `fix: preserve completed day when backdating older session`
- `test: cover hourly recovery decay edge cases`
- `docs: update MEV/MAV table in SPORTS_SCIENCE.md`
