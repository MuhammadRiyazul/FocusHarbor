# Wave foreground-service timeout mitigation (v24 source)

## Crash evidence

The device DropBox report contains repeated `android.app.RemoteServiceException$ForegroundServiceDidNotStartInTimeException` entries. The newest entries are at 2026-12-16 18:29:59 and 18:32:22. The service named in the exception is `WaveMediaSessionService`.

The ambient call path is:

`WaveRouteScreen.startAmbient()` -> `WavePlaybackController.playAmbient()` -> `startAmbientMedia()` -> `ContextCompat.startForegroundService()`.

The archive also contains an older Quran playback crash through `startMedia()`, so the mitigation applies to both playback entry points.

## Source change

`WavePlaybackController.startAmbientMedia()` and `startMedia()` now start the service with `Context.startService()` for commands initiated from the visible Wave UI. This avoids creating a foreground-start deadline before the MediaSessionService has processed the player item. Media3 remains responsible for publishing its media notification and promoting active playback to foreground.

## Verification status

Static source review only. This workspace cannot build the Android app or install it on the device, so this is **not a verified fix**. Build and device verification are required before treating the crash as resolved.

## Device acceptance checks

1. Install the APK built from this source.
2. Start an ambient mix, then switch to another mix several times.
3. Start Quran playback, scroll the sound list, and switch an ambient mix while Quran continues.
4. Confirm playback notification and background playback still work.
5. After the tests, check `dumpsys activity exit-info com.focusharbor`; no new `APP CRASH(EXCEPTION)` should be recorded.

The DropBox report also contains an older, separate `IllegalArgumentException: Can only use lower 16 bits for requestCode` from the audio-picker path. This v24 change does not address that separate issue.
