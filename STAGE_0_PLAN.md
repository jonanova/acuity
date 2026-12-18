# Stage 0 Implementation Plan: P0 + P1

## Overview
Complete P0 (Ship to Device) and P1 (Complete Category Set) for Acuity/Upmix Trainer.

---

## P0: Ship to Device (Weeks 1-3)

### Task P0.1: AudioEngine Low-Latency + Focus + Routing
**Files:** `app/src/main/kotlin/com/upmixtrainer/app/audio/AudioEngine.kt`
**Dependencies:** None

**Subtasks:**
- [ ] Replace `AudioTrack` with `AudioTrack.Builder` using `PERFORMANCE_MODE_LOW_LATENCY`
- [ ] Implement `AudioManager.OnAudioFocusChangeListener` 
- [ ] Add `BroadcastReceiver` for `ACTION_HEADSET_PLUG` and Bluetooth SCO
- [ ] Add `PARTIAL_WAKE_LOCK` via `PowerManager`
- [ ] Implement `MediaSessionCompat` + `MediaStyle` notification for background playback
- [ ] Query device optimal sample rate via `AudioManager.getProperty(PROPERTY_OUTPUT_SAMPLE_RATE)`
- [ ] Add buffer size tuning via `AudioTrack.getMinBufferSize()`

### Task P0.2: TrainerStore Persistence + CSV Export
**Files:** 
- `core-training/src/main/kotlin/com/upmixtrainer/training/TrainerStore.kt` (modify)
- `app/src/main/kotlin/com/upmixtrainer/app/media/` (new: `TrainerStoreImpl.kt`)
- `app/src/main/kotlin/com/upmixtrainer/app/media/CsvExporter.kt` (new)

**Dependencies:** P0.1 (for context)

**Subtasks:**
- [ ] Define `TrainerStore` interface in core-training (move from concrete to interface)
- [ ] Implement `DataStoreTrainerStore` using `PreferencesProtoDataStore` for:
  - Per-category level ladders (`Map<String, Int>`)
  - Lifetime statistics (`TrainingStatistics`)
  - Session history (`List<SessionSummary>`)
  - User preferences (compensateLevel, questionCount, etc.)
- [ ] Implement `CsvExporter` with RFC 4180 compliance:
  - Session export (one row per question)
  - Statistics export (summary)
  - Confusion matrix export
- [ ] Add import/backup/restore functionality
- [ ] Wire into `AppViewModel` and `MainActivity`

### Task P0.3: Accessibility (TalkBack + Semantics + Contrast)
**Files:** `app/src/main/kotlin/com/upmixtrainer/app/ui/screens/TrainingScreen.kt`, theme files

**Dependencies:** None (can parallelize)

**Subtasks:**
- [ ] Add `contentDescription` to all interactive elements:
  - `ComparisonButton` (A/B)
  - `AnswerGrid` buttons
  - `MixFaderBank` sliders
  - `MatchControl` slider
  - `PlaybackChip` elements
  - `StatusStrip` buttons
- [ ] Add semantic roles: `Modifier.semantics { role = Role.Slider }` for faders
- [ ] Verify contrast ratios in `AcuityColours.kt` meet WCAG AA (4.5:1)
- [ ] Test at 200% font scaling
- [ ] Add haptic feedback on answer selection

### Task P0.4: Device Testing Harness
**Files:** 
- `app/src/androidTest/.../AudioEngineInstrumentedTest.kt` (new)
- `app/src/androidTest/.../TrainingScreenTest.kt` (new)

**Dependencies:** P0.1, P0.3

**Subtasks:**
- [ ] Add androidTest dependencies to `app/build.gradle.kts`
- [ ] Write `AudioEngineInstrumentedTest`: latency measurement, focus gain/loss, routing
- [ ] Write `TrainingScreenTest`: Compose UI test for navigation, answer flow
- [ ] Add `Benchmark` module for startup/latency

---

## P1: Complete Category Set (Weeks 4-8)

### Task P1.1: Stereo Categories 4, 5, 12 (No Binaural Needed)
**Files:** `core-training/src/main/kotlin/com/upmixtrainer/training/SpectralCategories.kt`, `CategoryRegistry.kt`

**Dependencies:** Core DSP already has `ShelfEffect`, `CascadedFilterEffect`

**Subtasks:**
- [ ] **Category 4: EQ Depth & Q** (`cat04-eq-depth-q`)
  - Parameter: gain (dB) + Q at shown frequency
  - TaskType: IDENTIFY (later MATCH for depth)
  - Levels: varying gain (1-12 dB), Q (0.5-10), frequency positions
- [ ] **Category 5: Spectral Tilt / Shelves** (`cat05-spectral-tilt`)
  - Parameter: low/high shelf gain + corner frequency
  - TaskType: IDENTIFY
  - Levels: varying shelf gain, corner frequency
- [ ] **Category 12: Bass Management / LFE** (`cat12-bass-management`)
  - Parameter: crossover frequency + slope to LFE
  - TaskType: IDENTIFY
  - Levels: crossover 40-200 Hz, slopes 12/24/48 dB/oct
- [ ] Register all three in `CategoryRegistry` as `AVAILABLE`
- [ ] Add unit tests in `core-training/src/test/.../Category4_5_12Test.kt`

### Task P1.2: Binaural Renderer Foundation
**Files:** 
- `core-dsp/src/main/kotlin/com/upmixtrainer/dsp/BinauralRenderer.kt` (new)
- `core-dsp/src/main/kotlin/com/upmixtrainer/dsp/HrtfProvider.kt` (new)
- `core-dsp/src/main/resources/hrtf/` (new: SOFA files)
- `core-dsp/build.gradle.kts` (add dependencies)

**Dependencies:** Core DSP `StereoEffect`, `Signal` infrastructure

**Subtasks:**
- [ ] Add `sofa` library dependency (or custom SOFA parser) for HRTF loading
- [ ] Implement `HrtfProvider` interface:
  - `loadHrtf(sofaFile: InputStream): HrtfSet`
  - `getHrir(azimuth: Double, elevation: Double): Pair<FloatArray, FloatArray>`
  - Interpolation between measured directions (VBAP or bilinear)
- [ ] Implement `BinauralRenderer` as `StereoEffect`:
  - Partitioned FFT convolution (overlap-save) for low latency
  - Support static binaural (fixed HRTF) + head-tracked (dynamic HRTF)
  - Mono/stereo input → binaural stereo output
  - Configurable FFT size (256/512/1024) for latency/quality tradeoff
- [ ] Add MIT KEMAR or CIPIC HRTF dataset (SOFA format) to resources
- [ ] Unit test: impulse response correctness, latency measurement

### Task P1.3: Binaural Categories 9, 10, 11
**Files:** `core-training/src/main/kotlin/com/upmixtrainer/training/SpatialCategories.kt` (extend), `CategoryRegistry.kt`

**Dependencies:** P1.2 complete

**Subtasks:**
- [ ] **Category 9: Ambience Level** (`cat09-ambience-level`)
  - Parameter: rear-channel ambience level (0-100%)
  - Rendering: decorrelated noise + early reflections via binaural
  - TaskType: IDENTIFY → DISCRIMINATE at threshold
- [ ] **Category 10: Centre Extraction** (`cat10-centre-extraction`)
  - Parameter: centre level + focus (width of centre image)
  - Rendering: phantom centre manipulation via binaural
  - TaskType: IDENTIFY
- [ ] **Category 11: Surround Delay** (`cat11-surround-delay`)
  - Parameter: rear-channel delay relative to front (0-50ms)
  - Rendering: delayed rear channels via binaural
  - TaskType: IDENTIFY → DISCRIMINATE
- [ ] Register all three in `CategoryRegistry` as `AVAILABLE`
- [ ] Add binaural-specific unit tests

### Task P1.4: Head Tracking (Optional Enhancement)
**Files:** 
- `app/src/main/kotlin/com/upmixtrainer/app/sensors/HeadTracker.kt` (new)
- `core-dsp/.../BinauralRenderer.kt` (extend)

**Dependencies:** P1.2, P1.3

**Subtasks:**
- [ ] Implement `HeadTracker` using `SensorManager` + `TYPE_ROTATION_VECTOR`
- [ ] Convert quaternion → yaw/pitch/roll
- [ ] Feed to `BinauralRenderer` for dynamic HRTF selection
- [ ] Add fallback to static binaural when sensor unavailable
- [ ] Battery optimization: sensor batching, low update rate (30Hz)

---

## Cross-Cutting Concerns

### Code Quality
- [ ] Split `TrainingViewModel` (877 lines) into `SessionVm`, `AudioVm`, `UiStateVm`
- [ ] Enable R8 minification: `isMinifyEnabled = true` in release build
- [ ] Add ProGuard rules for DataStore, SOFA parser, Compose

### Documentation
- [ ] Update README with Stage 0 completion status
- [ ] Document binaural renderer architecture
- [ ] Add CSV export format specification

---

## Execution Order

```
Week 1: P0.1 (AudioEngine) + P0.3 (A11y) [parallel]
Week 2: P0.2 (TrainerStore) + P0.4 (Tests) [parallel after P0.1]
Week 3: Device testing, bug fixes, integration

Week 4: P1.1 (Categories 4, 5, 12)
Week 5-6: P1.2 (Binaural Renderer)
Week 7: P1.3 (Categories 9, 10, 11)
Week 8: P1.4 (Head tracking), integration testing, polish
```

---

## Success Criteria

**P0 Complete When:**
- [ ] App runs on physical Android device with <20ms round-trip latency
- [ ] Audio survives phone calls, headset unplug, Bluetooth connect/disconnect
- [ ] Levels/stats persist across app restarts
- [ ] CSV export produces valid RFC 4180 files
- [ ] TalkBack navigates entire training flow
- [ ] Instrumented tests pass on device

**P1 Complete When:**
- [ ] All 13 upmix categories implemented and registered
- [ ] Categories 9-11 use binaural rendering
- [ ] Binaural renderer latency <10ms additional
- [ ] Unit tests cover all new categories
- [ ] Head tracking works (optional but targeted)