# Farm Decor

Android app for practical, sustainable farming: crops, poultry, livestock, fish and gardens.

Grow. Manage. Learn.

## Build

The Android build workflow is defined in `.github/workflows/android-build.yml`. It runs on pushes to `main`, `fix/**`, and `feature/**`, on pull requests targeting `main` or `fix/**`, and can be started manually from GitHub Actions.

The workflow assembles a debug APK, publishes the Room schema snapshots, and runs the unit tests. Download the APK and inspect the test report from the corresponding workflow run's artifacts.

For a local build, open this folder in Android Studio or run:

```bash
./gradlew assembleDebug
```

Use JDK 17 with the Gradle wrapper supplied in this repository.

## Project status

Farm Decor is pre-release software. A successful CI build verifies the source at the specific commit tested; it does not replace testing on supported physical devices. Check the GitHub Actions history for the latest verified commit and the project progress/audit documents for historical development context.

## Database and backups

The app uses two Room databases. Their schema snapshots are stored under `app/schemas/` and should be committed whenever database schemas change. The main farm database and Grow Assistant database use explicit migrations; do not enable destructive migrations.

Full Farm Decor backups are versioned separately from the on-device Room database schema. Preserve backward compatibility when changing the backup format.
