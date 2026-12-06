# FarmDecor 0.2.1 — Stage 1 implementation

This source release completes the Stage 1 feature implementation described in `STAGE1_PROGRESS.md`.

## Build prerequisites

- Android Studio with Android Gradle Plugin 8.5.2 support
- JDK 17
- Android SDK Platform 34
- Gradle 8.7 (or a compatible Gradle installation)

The archive does not include a Gradle wrapper. Open the `FarmDecor` directory in Android Studio and allow Gradle sync to complete.

## Important implementation notes

- Room database version: 4. Existing v1/v2/v3 migration paths are retained and v3->v4 adds inventory movement history.
- Core records remain local-first.
- Full backup is versioned JSON and includes profile, farm activities, batches, records, production units, tasks, inventory and inventory movements. Older CSV backups remain importable for the original farm activity/batch/record data.
- Task reminders use WorkManager periodic checks (15-minute interval) for tasks due within the next 24 hours. They are not exact-time alarms. Android 13+ requires notification permission.
- Recurring tasks support daily, weekly and monthly intervals. Completing a recurring task creates its next occurrence.

## Before production release

Run the acceptance checks in `STAGE1_PROGRESS.md`, especially Android compilation, Room migration tests, backup/restore tests and physical-device notification testing. This source archive has not been compiled into an APK in the current environment because Android SDK and Gradle are unavailable here.
