# Historical audit — FarmDecor 0.4.2

> Historical record only. This audit reviewed a supplied FarmDecor 0.4.1 source archive and must not be treated as a current audit of the consolidated branch or current app version. Its findings and checks describe that earlier snapshot.

## Scope
Reviewed the exact FarmDecor 0.4.1 source archive supplied in this conversation, including Kotlin source, Android resources, Gradle configuration, database entities/migrations, finance calculations, backup/restore and the main Compose workflows. Stage 4 remains on hold; this audit changes only the existing Stage 1–3 app.

## Defects found and corrected

1. **Build resource failure:** bottom navigation referenced `tab_records` and `tab_learn`, but neither string resource existed. Added both.
2. **Lifecycle dependency declaration:** added explicit `lifecycle-runtime-compose` and `lifecycle-viewmodel-ktx` dependencies for lifecycle-aware Flow collection and `viewModelScope`.
3. **Negative currency display:** negative balances could be formatted as malformed values such as `GH₵ -1.-50`. Currency formatting now uses `BigDecimal` and renders signed values correctly.
4. **Pesewa precision:** the core money parser previously rounded values with more than two decimal places. It now rejects fractional pesewas.
5. **Invalid dates:** date parsing was lenient and could accept impossible dates by rolling them into another month. Added strict ISO date parsing for task, livestock and CSV date input.
6. **CSV header collision:** a farm actually named `activity` could have its first row skipped as if it were the CSV header. Header detection now checks both header column names.
7. **Stock-template mismatch:** changing a quick-pick record's kind could leave the old stock template ID attached and incorrectly change stock. Template changes now clear incompatible IDs, template units reset with each quick pick, and stock/loss calculations verify template-kind consistency.
8. **Task management:** task records could be created and deleted but had no edit action despite an edit form existing. Added the edit action. Production-unit links are now filtered to the selected enterprise.
9. **Stale cross-enterprise links:** changing the enterprise in finance/task forms could leave a production unit from the previous enterprise selected. These selections now reset and repository validation checks links.
10. **Invalid numeric input:** inventory, finance, production, animal-event and restore paths now reject non-finite or negative quantities where inappropriate.
11. **Restore error handling:** malformed full backups could throw out of the import coroutine. Import now reports a restore failure to the user instead of allowing an uncaught exception.
12. **Repeat-task duplication:** recurring-task duplicate detection now includes enterprise and production unit, so unrelated tasks with the same title/date do not block each other.

## Checks performed

- All Android XML files parsed successfully.
- All referenced `R.string` resources now exist.
- Kotlin parser scan reported no parser-level syntax errors.
- Standalone Kotlin smoke tests passed for currency formatting, strict pesewa parsing, strict date parsing, stock-template consistency and CSV header/date edge cases.
- Standalone finance/profitability smoke tests passed for cash/value separation and batch margin/cost-per-unit calculations.
- SQLite smoke test passed for the v7→v8 commercial tables and v8→v9 cost flag, including default value and `ON DELETE SET NULL` behavior.

## Not verified in this environment

A full Android build, KSP Room schema validation, JUnit execution and emulator/device testing could not be run because this environment has no Gradle executable, Gradle wrapper or Android SDK. The archive does not include a Gradle wrapper. These remain release gates and should be run in Android Studio with JDK 17 and Android SDK 34. The app has not been represented as a compiled APK.
