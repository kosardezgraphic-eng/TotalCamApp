# Verification and build guide

## Required toolchain

- JDK 17
- Android SDK Platform 35 and an SDK installation accepted by AGP 8.7.3
- Gradle 8.9 (the committed wrapper selects this version)
- Kotlin 2.0.21
- Network access to Gradle, Google Maven and Maven Central for the first build

No network permission or runtime service is required by the installed application.

## Normal verification

```sh
./gradlew :core:surveying:test :core:domain:test :app:assembleDebug :app:lintDebug
```

Reports:

```text
core/surveying/build/reports/tests/test/index.html
core/domain/build/reports/tests/test/index.html
app/build/reports/lint-results-debug.html
```

Debug APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Open the root directory in Android Studio, select JDK 17 for Gradle, allow SDK/dependency installation, and run the `app` configuration on API 26 or newer. Do not commit `local.properties`, signing keys, APKs or local SDK/cache directories.

## Verification performed in the coding environment

The sandbox initially had no Java, Gradle or Android SDK. A temporary Java 17 runtime and Kotlin 2.0.21 compiler were obtained outside the repository through the allowed package registries. No toolchain binaries or package caches were added to Git.

The following commands were executed successfully:

```sh
JAVA_HOME=/path/to/java17 KOTLIN_HOME=/path/to/kotlin-2.0.21 tools/test-engine.sh
JAVA_HOME=/path/to/java17 KOTLIN_HOME=/path/to/kotlin-2.0.21 tools/test-domain.sh
```

Results:

- **24 engine assertion tests passed.**
- **7 domain assertion tests passed.**
- Engine coverage includes 500 deterministic coordinate round trips in one property-style test, both faces, backsight, angular wrap, circular mean, atmosphere/prism cancellation, curvature sign, seeded noise, range failures, compensator range, Bowditch, exact/noisy resection, degenerate geometry, COGO, stakeout and obstacle intersection.
- Domain tests verify correct setup, intentionally wrong station/HI/HR, encoder pointing bias, missing the prism, and blocked line of sight.

The offline scripts compile the same test sources after removing only the JUnit `@Test` annotation/import. Kotlin assertion bodies are executed by a small reflection runner. They are a transparent fallback, **not a claim that Gradle or the Android app was built locally**. Normal CI uses the actual JUnit 5 runner.

A temporary stub-assisted compile was also used to check ViewModel syntax. It does not validate Android API signatures or Compose and is not a substitute for an Android build.

## GitHub Actions

`.github/workflows/android.yml` performs the normal engine/domain JUnit tests, debug assembly and Android lint. On success it uploads `field-station-debug`; verification logs/reports are uploaded separately. Inspect the workflow run matching the latest commit, not an older successful run.

Initial CI attempts exposed an SDK-setup action failure and a Room constant import error. The unnecessary SDK action was removed (the runner already has the Android SDK), and foreign keys now use `ForeignKey.CASCADE`. Failure summaries are surfaced as check annotations so compiler diagnostics remain visible even when log-artifact downloads are restricted in the coding sandbox.

The current CI outcome is reported in the delivery message; this document does not treat the mere presence of a workflow as proof of a passing build.

## Manual acceptance matrix (not claimed executed)

| Area | Procedure | Expected |
|---|---|---|
| Fresh install | Start without connectivity | Model picker opens; no permission prompts |
| Basic survey | Follow the README exercise | Point and observation saved in selected Job |
| Reference coordinates | Noise/curvature off; correct setup | CP1 ≈ E1000/N1100/H100 |
| Incorrect HI | Add 0.300 m to user HI | Recorded H increases by 0.300 m |
| Incorrect HR | Add 0.300 m to entered HR only | Recorded H decreases by 0.300 m |
| Pointing | Aim outside prism acceptance | Measurement rejected |
| Obstacles | Aim at an occluded target | Line-of-sight error; no record |
| Face set | Measure same target in I/II | Mean returned in Face I convention |
| Atmosphere | Match entered and true atmosphere/constant | Geometric distance recovered without noise |
| Free station | Collect three non-collinear controls | Solved station near truth without noise |
| Persistence | Force-stop after recording, reopen Job | Job, scene, setup, points and history recovered |
| Rotation | Rotate during aiming | ViewModel state retained; UI remains scrollable |
| Tablet | Width over 700 dp in scope | Telescope and plan appear side by side |
| Localization | Switch Persian/English | Direction changes; Job dates use Persian/Gregorian calendar |
| Export | Share CSV/TXT/DXF/GSI/PDF | A receiving app can read the granted content URI |
| Deletion | Cancel then confirm Job deletion | Cancel preserves it; confirm cascades its owned records |

## Release readiness

A debug APK is not a signed production release. Device/emulator smoke tests, performance profiling, accessibility review, database migration tests and third-party format compatibility checks remain necessary before public distribution. See the roadmap for mathematical and workflow limitations.
