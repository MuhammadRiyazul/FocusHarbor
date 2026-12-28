# Wave + Home Screenshot Acceptance: v20

This is a source-level acceptance review of the seven supplied Android screenshots. It is **not** a device or build sign-off: this workspace has no Gradle executable/wrapper, Kotlin compiler, Android SDK, or JDK 17, so the app could not be built or exercised on the Honor test device.

| # | Screenshot-derived acceptance criterion | Source-level result | Main implementation |
|---|---|---|---|
| 1 | Wave library search remains reachable when the keyboard opens; the focused field is brought into view. | PASS: code path present | `WaveRouteScreen.kt`: `imePadding`, scrollable content, `BringIntoViewRequester` on `WaveSearchField`; manifest remains `adjustResize`. |
| 2 | Quran Surah search sheet can scroll above the IME rather than clipping its search/results. | PASS: code path present | `WaveQuranDialog` uses IME padding and vertical scrolling; it shares the bring-into-view search field. |
| 3 | The app bottom navigation and Wave mini-player do not sit over the keyboard. They return when the IME closes. | PASS: visibility dependency statically traced | `FocusHarborApp.kt`: `showBottomBar` is false while `WindowInsets.isImeVisible`; `showWaveMiniPlayer` requires `showBottomBar`, and `contentBottomPadding` becomes zero when the bar is hidden. The mini-player therefore hides with the IME in this composition path. Device behavior remains unverified. |
| 4 | Wave’s lower source/library rows can scroll clear of the persistent mini-player and bottom navigation when the IME is closed. | PASS: code path present | `WaveRouteScreen.kt`: scroll content reserves `contentPadding`’s bottom space; horizontal padding is retained. |
| 5 | A failed/unsupported My Audio selection stays in the app and presents a recoverable error with the actual document name where available. | PASS: static flow retained | `WaveRouteScreen.kt`: SAF display-name lookup, picker error sheet, and service-error observer; service catches Media3/picker failures. Device-level URI cases remain unverified. |
| 6 | Quran and My Audio play/pause indicators operate on the source, not on the combined source-plus-ambience `isPlaying` flag. | PASS: code path present | `WavePlaybackController.kt` keeps `sourceIsPlaying`; Wave source rows and source sheets call `toggleSourcePlayback()`. |
| 7 | Ambient layers and one Quran/My Audio source can coexist, with separate pause/resume/clear state and layer/master volume. | PASS: service/controller contract statically matched; playback unverified | `WavePlaybackController.kt` and `WaveMediaSessionService.kt`: source is the MediaSession player; ambient layers use independent auxiliary ExoPlayers when a source is active. Mixer exposes source and ambient controls separately. Source replacement preserves an unchanged ambient mix instead of reopening its streams. |
| 8 | The shared mini-player remains available under the existing Wave/Home/navigation rules, with source-aware open behavior and global pause/clear. | PASS: source logic preserved and statically reviewed | `FocusHarborApp.kt` and `WaveMiniPlayerBar.kt`; source kind selects Quran/My Audio, otherwise Wave mixer. IME-open behavior is intentionally hidden. |
| 9 | Home uses the bold two-tone Focus Harbor wordmark and working language/theme controls that persist through existing preferences. | PASS: code path present | `FocusHarborApp.kt`: forest/sage wordmark, EN/BN toggle, light/dark toggle; callbacks call `AppPreferencesRepository.setLanguage`/`setTheme`. |

## Static checks performed

- All controller-referenced `WaveMediaSessionService` actions/extras are declared in the service.
- All service playback-state callbacks are implemented by the controller; stale `reportPlaying` / `reportEnded` calls are absent.
- EN and BN `strings.xml` both parse, have 1,028 keys each, no duplicate keys, and exact key parity.
- Kotlin delimiter-balance checks passed for the edited controller, service, Wave route, and app shell.
- The IME visibility dependency is traced through `showBottomBar` → `showWaveMiniPlayer`, including the zero bottom content inset while the keyboard is shown.
- Source replacement with an unchanged ambient layer payload updates state/volume and preserves the existing auxiliary players; My Audio source errors leave the source descriptor available for a later resume attempt. These are source-level observations, not runtime retry/audio tests.

## Still required before calling this device-verified

- Build/sync in Android Studio with JDK 17 and Android SDK Platform 36.
- Run the nine screenshot flows on the designated Honor device, especially IME behavior, SAF provider failure/retry, and simultaneous source/ambient audio output and notification controls.
