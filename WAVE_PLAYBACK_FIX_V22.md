# Wave independent source-volume correction: v22

## Implemented in source

- Added a dedicated **Quran volume** slider to the floating mixer when Quran is loaded, and a **My Audio volume** slider when a local source is loaded.
- Routed source-level changes through a separate controller state/action/Media3 path. Moving that slider changes only the active Quran/My Audio player's gain; it does not overwrite ambient layer levels.
- Kept the existing per-ambient-layer sliders and global Master volume. Ambient layer levels continue to set their own player gains; Master remains a separate global output level and is not being treated as a substitute for the source slider.
- Kept Quran and My Audio trims separate in controller state. My Audio's trim is saved using the existing `myAudioVolume` preference; Quran's trim is retained in playback-controller state while that app process is alive.
- Added a preference clamp test and EN/BN labels.

## Static checks only

- 12 targeted source-contract assertions passed for separate state, UI visibility, service action/extra wiring, channel gain paths, preference wiring, and state preservation across clear/reset flows.
- Lightweight Kotlin delimiter scans passed on the seven edited Kotlin files.
- English and Bengali resource XML parsed and had 1,030 matching keys.

These checks do **not** prove Kotlin compilation, playback, or acoustic independence.

## Not verified / still open

- No Android build or Honor-device playback test was run. The workspace has Java 11, no system Gradle, no `gradlew`/wrapper JAR, and no configured Android SDK/JDK 17.
- The earlier user-reported playback issues beyond the missing independent source control remain **unconfirmed and not signed off**. v21's static checks are not device acceptance.

## Required device acceptance

1. Play Quran and a multi-layer ambient mix together. Move the Quran slider from low to high and confirm only Quran changes audibly; verify the mix continues without restarting.
2. Move one ambient layer slider and confirm only that layer changes. Move other layer sliders and confirm the Quran level remains unchanged.
3. Move Master and confirm it remains a global level on top of both independent channel trims.
4. Pause/resume Quran only, ambience only, and both globally; clear Quran only, ambience only, and all; repeat after changing the source level.
5. Repeat with My Audio. Confirm its source slider changes only the local file, the ambient mix remains audible, and the saved My Audio trim is restored after reopening the app.
6. Continue the remaining previously reported playback checks on the Honor device (URI/provider, decoder/codec, background/media notification, and recovery paths) and record the observed results before calling the playback issues resolved.
