# FarmDecor 0.3.6 — Stage 2 completion candidate

## Stage 2 feature scope delivered in source

- Crop, poultry, livestock and fish production observations and enterprise-specific measurement choices.
- Production record creation, editing, deletion and period filtering.
- Batch/season and production-unit association.
- Production-unit metadata for crop variety, fish species or livestock/poultry breed.
- Individual livestock registry with tag, name, species/breed, sex, birth date, status, notes and production-unit assignment.
- Individual animal event history for weight, feeding, vaccination, treatment, breeding, pregnancy checks, confirmed pregnancy, birth, sale, death and other events.
- Crop harvest and yield-per-area indicators with safeguards against unlinked multi-plot aggregation.
- Poultry mortality, egg collection and conditional feed-conversion indicators.
- Livestock mortality, milk, breeding, pregnancy-check, pregnancy-confirmation, births and weight-change indicators.
- Fish stocking/survival, biomass, feed-conversion and harvest indicators.
- Farm-wide production dashboard and comparable 30-day period comparisons.
- CSV production reports with grouped totals separated by batch and production unit.
- Record-aware review prompts, enterprise-specific general record-keeping guidance and weather-based advice.
- Full JSON backup/restore support for production observations, livestock profiles, animal events and production-unit descriptors.

## 0.3.6 database changes

- Database schema version 7.
- Migration v5→v6 creates `LivestockAnimal` and `AnimalEvent` with foreign keys and indexes.
- Migration v6→v7 adds `ProductionUnit.varietySpeciesBreed` with an empty-string default.
- Existing records are retained; no destructive migration is used.
- Older full backups remain importable; new backup sections are optional during import.

## Calculation safeguards

- Yield per area is not estimated across multiple unlinked production plots.
- Mortality rates and survival estimates are withheld when recorded deaths exceed recorded stock additions/stocking.
- Feed conversion requires first/latest biomass observations from the same production unit and feed observations from that same unit and interval.
- Dashboard comparisons and CSV summaries keep enterprise, batch, production unit, metric and unit distinct.
- Explanations disclose important limitations of each calculated indicator.

## Verification performed

- Source archive integrity check.
- Four standalone Kotlin metric smoke checks passed: same-unit FCR, cross-unit FCR rejection, multi-plot yield safeguard and mortality inconsistency prompt.
- Regression tests added for these safeguards and existing enterprise calculations.
- Static inspection of updated source, version configuration, database migration definitions and backup mapping.

## External acceptance gates still required

- Ghanaian crop-extension review of crop guidance and yield metric assumptions.
- Qualified veterinary review of poultry/livestock health prompts and metric definitions.
- Qualified aquaculture review of fish metrics and water-quality guidance.
- Full Android Gradle/KSP compilation and complete JUnit execution.
- Room migration v5→v6→v7 and full backup/restore tests on Android.
- Physical-device testing, including notifications, offline operation and small screens.

**Status:** Stage 2 feature implementation is complete in this source candidate. It is not yet a formally accepted or release-verified Android build. This package does not claim professional validation or successful full Android compilation.
