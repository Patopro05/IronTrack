## Summary

Describe the change concisely (what changed and why).

## Type of Change

- [ ] Bug fix
- [ ] Feature (sports science / UI / gear catalog)
- [ ] Refactor / performance optimization
- [ ] Tests / documentation / CI

## Engineering Checklist

- [ ] `./gradlew testDebugUnitTest` passes locally
- [ ] `./gradlew assembleDebug` compiles cleanly
- [ ] **Offline Invariant**: Zero `INTERNET` permission added
- [ ] **Ponytail Rule**: Minimal change, zero unnecessary dependencies or bloat
- [ ] **Caveman Rule**: Concise comments, no emojis in code/comments/commits
- [ ] Verified on physical Android device (if UI or AlarmManager changed)
