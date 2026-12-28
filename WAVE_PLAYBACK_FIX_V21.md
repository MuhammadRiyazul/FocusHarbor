# Wave playback reliability follow-up: v21

## Implemented

- **My Audio picker/access path:** keeps the SAF `OpenDocument` flow and persistable URI grant, checks the selected document can be opened on `Dispatchers.IO`, resolves MIME from the provider (with a filename-extension fallback), and passes that audio MIME through the controller to Media3. The service intent also carries a read grant for `content://` URIs.
- **Correct error attribution:** source and ambient errors now have separate state flags. An ambient-stream error can no longer open My Audio’s “Could not open that audio file” sheet. A failure in one auxiliary ambient layer drops that layer without stopping healthy layers or Quran/My Audio.
- **Co-play handoff:** when Quran/My Audio starts over an ambient-only mix, the service establishes/reuses the independent ambient players before replacing the session player’s ambient lead. When ambience is added to a playing source, the source player is left untouched. Unchanged ambient players are reused rather than reopened.
- **Pause/clear handoff:** source and ambient pause/resume stay independent; global pause/resume affects both. Clearing the source keeps the ambient sidecars alive while the MediaSession player takes over the lead layer; clearing the mix or all playback remains scoped to the requested action.

## Source-level checks performed

- 47 targeted source-contract and delimiter assertions passed for the picker grant/preflight/MIME path, source-vs-ambient error routing, both co-play branches, auxiliary-player reuse/isolation, clear-source promotion, single audio-focus ownership, controller/service action/extra declarations, and balanced delimiters in all three edited Kotlin files.
- English and Bengali string XML parsed successfully and still have 1,028 matching keys.

## Device/build status

This is **not** an Android build or device sign-off. The workspace has Java 11 only and no runnable Gradle wrapper/system Gradle, Android SDK, or JDK 17. The Honor/device checks below remain required:

1. Start an ambient mix, then start Quran; verify both remain audible and independently pausable.
2. Start Quran, then add/change an ambient mix; verify Quran continues and both streams remain audible.
3. Repeat both orders with My Audio where applicable; verify MP3/M4A/WAV and another supported local format from the device picker.
4. Pause/resume the source only, ambient only, both globally; clear source only, mix only, then clear all.
5. Try a provider that denies persistent access and an unsupported/corrupt file; confirm the app remains open and the error is attributed to the selected source.

Source-level flow is improved and checked, but actual simultaneous sound output and provider/codec behavior still need device verification.
