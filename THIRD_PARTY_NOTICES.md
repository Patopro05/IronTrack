# Third-Party Notices

IronTrack bundles a minimal set of open-source datasets for 100% offline execution.

## 1. Anatomical Vector Paths (`app/src/main/assets/body_paths.json`)
- **Source**: `HichamELBSI/react-native-body-highlighter`
- **License**: MIT License
- **Usage**: Anterior and posterior male SVG path coordinates, normalized for AndroidX `PathParser` rendering and `Region` hit-testing.

## 2. Offline Exercise Demonstrations (`app/src/main/assets/demos/`)
- **Source**: `yuhonas/free-exercise-db`
- **Data License**: The Unlicense (Public Domain)
- **Usage**: Downscaled 2-frame Start/Peak motion references for the 63 built-in gym exercises, compressed for personal offline use.

## 3. AndroidX Core KTX
- **Library**: `androidx.core:core-ktx`
- **License**: Apache License 2.0
- **Usage**: Single runtime dependency, used strictly for `NotificationCompat`, `WindowInsetsCompat`, and `PathParser`.
