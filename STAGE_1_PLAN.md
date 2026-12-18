# Stage 1 Implementation Plan: P2 + P3 (Production Hardening + State-of-the-Art)

## Overview
Complete P2 (Production Hardening) and P3 (State-of-the-Art Enhancements) for Acuity/Upmix Trainer.

---

## P2: Production Hardening (Weeks 1-3)

### Task P2.1: Instrumented Android Tests
**Files:** New test files in `app/src/androidTest/.../`
**Dependencies:** Already added in Stage 0

**Subtasks:**
- [ ] `AudioEngineInstrumentedTest.kt`: 
  - Latency measurement (round-trip via loopback)
  - Audio focus gain/loss/transient scenarios
  - Headset plug/unplug handling
  - Bluetooth SCO connect/disconnect
  - Wake lock acquisition/release
- [ ] `TrainingScreenTest.kt`:
  - Navigation flow (Start → Preferences → Train → Progress)
  - Category selection (focus vs mixed)
  - Answer selection + submit + next question
  - A/B comparison switching
  - Match control (notch sweep) interaction
  - Mix balance fader interaction
- [ ] `TrainerStoreDataStoreTest.kt`:
  - Settings load/save roundtrip
  - Statistics persistence across process death
  - CSV export/import validity
- [ ] `Benchmark` module:
  - Startup time (cold/warm)
  - Audio latency measurement
  - Memory allocation during training

### Task P2.2: Localization
**Files:** `app/src/main/res/values-*/strings.xml`
**Dependencies:** All string resources already use `titleKey`/`instructionKey` pattern

**Subtasks:**
- [ ] `values-de/strings.xml` (German)
- [ ] `values-fr/strings.xml` (French) 
- [ ] `values-es/strings.xml` (Spanish)
- [ ] `values-ja/strings.xml` (Japanese)
- [ ] `values-zh/strings.xml` (Chinese Simplified)
- [ ] `values-pt/strings.xml` (Portuguese)
- [ ] Verify RTL layout (Arabic/Hebrew) - optional

### Task P2.3: Accessibility Audit + Gold-Master Testing
**Files:** `TrainingScreen.kt`, `AppShell.kt`, theme files
**Dependencies:** P0.3 baseline

**Subtasks:**
- [ ] TalkBack gold-master test: full session navigation
- [ ] Switch Access test: all interactive elements reachable
- [ ] Font scaling test: 50%, 100%, 150%, 200%, 300%
- [ ] Contrast audit: automated check of all `AcuityColours` tokens
- [ ] Motion reduction: respect "Remove animations" setting
- [ ] Screen reader labels for all dynamic content (score, level, verdict)

### Task P2.4: R8 Minification + APK Size Optimization
**Files:** `app/build.gradle.kts`, `proguard-rules.pro`
**Dependencies:** `isMinifyEnabled = true` already set

**Subtasks:**
- [ ] Verify R8 doesn't strip DataStore/RxJava3/Serialization
- [ ] Add ProGuard rules for:
  - `kotlinx.serialization`
  - `androidx.datastore`
  - `io.reactivex.rxjava3`
  - Compose compiler generated code
- [ ] Profile APK size: target < 50MB
- [ ] Enable `shrinkResources = true`

### Task P2.5: Battery Profiling + Performance Benchmarks
**Tools:** Android Studio Profiler, Battery Historian, Perfetto
**Dependencies:** Physical device required

**Subtasks:**
- [ ] 1-hour training session battery drain measurement
- [ ] CPU profiling during DSP processing
- [ ] Memory allocation tracking (GC pressure)
- [ ] Thermal throttling test (30 min continuous)
- [ ] Document results in `PERFORMANCE_REPORT.md`

---

## P3: State-of-the-Art Enhancements (Weeks 4-8)

### Task P3.1: Headphone Calibration Wizard
**Files:** New calibration flow in `app/src/main/kotlin/com/upmixtrainer/app/ui/screens/CalibrationScreen.kt`
**Dependencies:** `ListeningProfile` already exists, `ChannelCheck` infrastructure exists

**Subtasks:**
- [ ] **Level calibration**: Pink noise at reference level (-20 dBFS RMS)
  - User adjusts volume to "comfortable working level"
  - Stores `referenceTrimDb` per profile
- [ ] **Frequency response sweep**: 20 Hz - 20 kHz
  - Per-ear (optional) or combined
  - Plays pure tones at 1/3-octave intervals
  - User responds "hear / don't hear" (method of limits)
  - Stores `EarRange` (lowest/highest audible)
- [ ] **Inverse EQ generation**: 
  - Compute minimum-phase inverse of measured response
  - Apply as pre-filter in `AudioEngine` (optional, user-enabled)
  - Profile-aware: each headphone gets its own calibration
- [ ] **Calibration UI**: Wizard flow with progress indicator
- [ ] **Persisted profiles**: Multiple named profiles (headphones, speakers, IEMs)

### Task P3.2: Weak-Spot Driven Practice Recommendations
**Files:** `WeakSpotAnalysis.kt` (enhance), `StartScreen.kt`, `PreferencesScreen.kt`
**Dependencies:** `TrainingStatistics` already tracks per-category accuracy

**Subtasks:**
- [ ] Enhanced `WeakSpotAnalysis`:
  - Track per-category accuracy trend (improving/declining)
  - Identify "stuck" categories (no level progress in N sessions)
  - Weight by session recency (recent performance matters more)
- [ ] **Start Screen recommendation card**:
  - "You're weak at Band ID (62%) - practice 10 min?"
  - One-tap start for recommended category
- [ ] **Practice mode auto-selection**:
  - "Smart Practice" rotation mode picks weakest categories
  - Balances novelty vs. drilling
- [ ] **Progress screen insights**:
  - Per-category trend lines (accuracy over time)
  - "Most improved" / "Needs attention" badges

### Task P3.3: Plugin System for Community Categories
**Files:** New `core-plugins` module + KSP processor
**Dependencies:** Kotlin Symbol Processing (KSP) already available

**Subtasks:**
- [ ] **Plugin annotation**: `@TrainingCategory` for Exercise implementations
- [ ] **KSP processor**: 
  - Generates `CategoryRegistry` extensions
  - Validates required methods (id, levels, createEffect, etc.)
  - Produces `META-INF/services/...` for auto-discovery
- [ ] **Plugin manifest**: JSON describing category metadata
- [ ] **Loader**: Dynamic class loading from plugin JARs
- [ ] **Example plugin**: "Vinyl Emulation" category (wow/flutter, rumble)

### Task P3.4: Android Spatializer / Media3 Integration
**Files:** `AudioEngine.kt` extension, feature flag
**Dependencies:** Android 13+ (API 33) for `Spatializer`, Media3 ExoPlayer

**Subtasks:**
- [ ] Detect `Spatializer` availability via `MediaController.getSpatializer()`
- [ ] **Head-tracked mode**: Feed `RotationVector` sensor to `Spatializer`
- [ ] **Binaural fallback**: Use our `BinauralRenderer` when Spatializer unavailable
- [ ] **Feature flag**: `usePlatformSpatializer` in preferences
- [ ] **Comparison**: A/B test platform vs. custom renderer

### Task P3.5: Multi-Device Sync (Local-First)
**Files:** New `SyncManager` + `ImportExportScreen.kt`
**Dependencies:** CSV export already exists

**Subtasks:**
- [ ] **Export bundle**: ZIP containing:
  - `statistics.json` (full TrainingStatistics)
  - `settings.json` (TrainerSettings)  
  - `calibrations.json` (ListeningProfile per device)
  - `sessions.csv` (full session history)
- [ ] **Import with conflict resolution**:
  - Merge statistics (sum sessions, max levels)
  - Newer settings win (with timestamp)
  - Profile merge by name + device fingerprint
- [ ] **Share sheet integration**: "Export Acuity Data" → save/share
- [ ] **QR code transfer**: Encode bundle as QR for phone-to-phone

---

## Cross-Cutting

### Code Quality
- [ ] Split `TrainingViewModel` (877 lines) into:
  - `SessionVm` (session lifecycle)
  - `AudioVm` (audio engine bridge)
  - `UiStateVm` (UI state flow)
- [ ] Extract `RenderCore` interface for testability
- [ ] Add `ktlint` + `detekt` to CI

### CI/CD
- [ ] GitHub Actions workflow:
  - Unit tests (core-dsp, core-training, core-media, desktop)
  - Instrumented tests (on Firebase Test Lab or self-hosted)
  - APK build + size check
  - Dependency vulnerability scan

---

## Execution Order

```
Week 1: P2.1 (Instrumented tests) + P2.2 (Localization) [parallel]
Week 2: P2.3 (A11y audit) + P2.4 (R8/APK) [parallel]
Week 3: P2.5 (Battery/Perf) + integration testing

Week 4: P3.1 (Calibration wizard - core)
Week 5: P3.1 (Calibration wizard - UI + inverse EQ)
Week 6: P3.2 (Weak-spot recommendations)
Week 7: P3.3 (Plugin system)
Week 8: P3.4 (Spatializer) + P3.5 (Multi-device sync)
```

---

## Success Criteria

**P2 Complete When:**
- [ ] All instrumented tests pass on 3+ device configurations (API 26, 30, 34)
- [ ] 6 languages localized, verified by native speakers
- [ ] TalkBack gold-master passes 100% task completion
- [ ] Release APK < 50MB, R8 minification working
- [ ] Battery drain < 5% per hour on Pixel 7a equivalent

**P3 Complete When:**
- [ ] Calibration wizard produces measurable inverse EQ improvement
- [ ] Weak-spot recommendations increase session completion rate > 20%
- [ ] Plugin system loads 3rd-party category without app update
- [ ] Platform Spatializer used when available, transparent fallback
- [ ] Multi-device sync restores full history on new device