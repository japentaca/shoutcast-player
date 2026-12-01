# AGENTS.md

## Build
- `./gradlew assembleDebug` — builds the debug APK
- `./gradlew test` — runs unit tests (none exist yet)
- Use `./gradlew.bat` on Windows
- The gradle-wrapper.jar was manually installed; no `gradle wrapper` task expected

## Project structure
- **Single-module** Android app (`:app` only), package `dev.jape.shoutcastplayer`
- **Version catalog**: all dependency versions live in `gradle/libs.versions.toml`
- **KSP** for annotation processing (Room + Hilt), NOT kapt
- **Compose compiler**: version `1.5.8` set in `app/build.gradle.kts` composeOptions, NOT via Kotlin compiler plugin

## Architecture
- **MVVM** with a single `RadioViewModel` shared across all screens (scoped to NavHost via `hiltViewModel()`)
- **Hilt** DI: three modules in `di/` — NetworkModule, PlayerModule, DatabaseModule (all `@Singleton`)
- **Radio Browser API** at `https://all.api.radio-browser.info/` — public, no auth

## Key quirks
- **Station filtering**: `RadioRepository.filterPlayableStations()` silently drops stations that lack HTTPS or have bitrate ≤ 64kbps or `lastCheckOk != 1`. This means some stations returned by the API are never shown.
- **Stream URL resolution**: `StationDto.urlResolved` is preferred; falls back to `StationDto.url` if blank. Always update both paths together.
- **Logcat tag**: All logs use the tag `"SHOUTCAST"`. Filter with `adb logcat -s SHOUTCAST`.
- **ExoPlayer is owned by `RadioService`**, created in `onCreate` and released in `onDestroy`. Do NOT provide it as a Hilt `@Singleton`: the service is destroyed/recreated while the process lives, and a singleton would hand the new service an already-released player.
- **API JSON is parsed with null-safe deserializers** (`data/model/NullSafeDeserializers.kt`), because Gson ignores Kotlin nullability. New fields on `StationDto`/`TagDto` must be added there too.
- **Pagination offsets are in unfiltered API items** (`StationPage.rawCount`), not in the number of stations shown after filtering.
- **Media3 uses `@UnstableApi`**: many Media3 classes require `@OptIn(UnstableApi::class)`. This is intentional — the library APIs are still evolving.
- **No proguard-rules.pro** exists despite being referenced in `app/build.gradle.kts`; `isMinifyEnabled = false` so it's inert.
- **No test sources** exist yet. Test dependencies are declared but `app/src/test/` and `app/src/androidTest/` directories don't exist.

## Formatting / lint
- No lint config, no CI, no pre-commit hooks exist. No enforced style conventions beyond what Android Studio defaults provide.
