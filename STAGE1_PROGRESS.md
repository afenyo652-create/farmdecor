# FarmDecor Stage 1 — implementation handover

**Build:** 0.2.1 (versionCode 3)  
**Room schema:** v4

## Stage 1 functionality included

- Farm profile: farm name, owner, location, description and default GHS currency.
- Production units linked to farm activities: fields/plots, poultry houses, livestock pens, ponds, tanks, gardens, greenhouses and other locations.
- Production-unit creation, editing and deletion.
- Task and crop-calendar records with due dates, categories, activity and production-unit links.
- Task editing, completion, deletion and daily/weekly/monthly recurrence.
- Android task reminders delivered through WorkManager. The worker checks every 15 minutes for tasks due within the next 24 hours. Android 13+ notification permission is requested at app launch; reminders are not exact-time alarms.
- Farm inventory for feeds, seeds, fertiliser, veterinary medicines, crop protection, fuel, equipment and other supplies.
- Inventory item creation, editing and deletion; low-stock thresholds; stock-in and stock-out adjustments; adjustment reasons; and an auditable movement history.
- Full versioned JSON backup/restore covering farm profile, activities, batches, records, production units, tasks, inventory and inventory movements.
- Backward compatibility: the existing CSV backup importer remains available for earlier FarmDecor backups.
- New Manage navigation destination with Farm profile, Production units, Tasks & calendar and Inventory sections.

## Data preservation and migrations

- Existing FarmActivity, Batch and FarmRecord entities are retained.
- v1 -> v2 and v2 -> v3 migrations are retained.
- v3 -> v4 adds the InventoryMovement ledger without resetting existing inventory quantities or historical farm records.
- No destructive migration is configured.

## Acceptance checks still required

The source package is prepared, but Stage 1 must not be marked production-accepted until these checks are run on a machine with Android SDK and Gradle installed:

1. Compile the Android application and resolve any dependency/toolchain issues.
2. Run existing unit tests.
3. Add and run Room migration tests for v1 -> v2 -> v3 -> v4, including preservation of existing activities, batches and records.
4. Verify full JSON backup/restore on a clean install and on an existing database; verify legacy CSV restore.
5. Verify inventory opening balance, stock-in, stock-out, prevention of negative stock and movement history.
6. Verify task reminders on Android 13+ after notification permission is granted, and on older supported Android versions.
7. Verify recurring task creation and ensure completing a recurring task creates only one next occurrence.
8. Test layout and navigation on small-screen Android devices.

## Build environment limitation

The supplied project did not include a Gradle wrapper, and this execution environment does not have Gradle or an Android SDK configured. A standalone Kotlin compiler check cannot compile Android/Compose/Room sources without their platform dependencies. Therefore, this package is a source implementation handover, not a verified APK or a claim of successful Android compilation/device testing.
