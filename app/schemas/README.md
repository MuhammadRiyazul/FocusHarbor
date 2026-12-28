Room schema JSON exports (`exportSchema = true`, configured via `ksp { arg("room.schemaLocation", "$projectDir/schemas") }` in `app/build.gradle.kts`).

Exported schemas:
- `com.focusharbor.data.db.FocusHarborDatabase/2.json`: Room database version 2 schema snapshot (21 entities; adds `app_preferences.pinUnlockFirstMethod TEXT NOT NULL DEFAULT 'pin'` via explicit `FocusHarborDatabase.MIGRATION_1_2`, keeping existing installs non-destructive and defaulting to `pin`).
- `com.focusharbor.data.db.FocusHarborDatabase/3.json`: Room database version 3 schema snapshot, including the allowance clock columns and pause-log index added by `FocusHarborDatabase.MIGRATION_2_3`.
- `com.focusharbor.data.db.FocusHarborDatabase/4.json`: Room database version 4 schema snapshot (21 entities; adds `app_preferences.homeBackgroundOption INTEGER NOT NULL DEFAULT 1` via explicit `FocusHarborDatabase.MIGRATION_3_4`).

Note: KSP re-verifies/regenerates these snapshots when `gradle assembleDebug` runs with `room.schemaLocation` enabled.
