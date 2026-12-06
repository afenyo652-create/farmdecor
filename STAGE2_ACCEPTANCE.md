# FarmDecor Stage 2 — acceptance checklist

This checklist separates software implementation from domain validation and release verification.

## Product-owner functional review

- [ ] Create and edit crop, poultry, livestock and fish production measurements.
- [ ] Associate measurements with the correct enterprise, batch/season and production unit.
- [ ] Add/edit livestock profiles and confirm duplicate tags are rejected within the same enterprise.
- [ ] Add dated animal events and confirm sale/death updates status.
- [ ] Confirm animal profiles and histories survive full JSON backup/restore.
- [ ] Add a crop variety, fish species or breed descriptor to a production unit and confirm backup/restore retains it.
- [ ] Filter records by all time, 7 days, 30 days and 90 days.
- [ ] Export CSV and verify the date, enterprise, batch, production unit, measurement, quantity, unit and notes.
- [ ] Confirm reports do not combine unlike units or separate production units.
- [ ] Confirm full JSON backup and restore retains production measurements and their associations.

## Agricultural domain review

- [ ] Ghanaian crop extension professional reviews crop guidance, planting/harvest record assumptions and yield-per-area interpretation.
- [ ] Qualified veterinary professional reviews poultry/livestock health prompts and mortality, breeding, pregnancy and weight indicators.
- [ ] Qualified aquaculture professional reviews fish survival, biomass, feed-conversion and water-quality guidance.
- [ ] Reviewer names, qualifications, review date, recommendations and approved wording are documented before public release.

## Android technical verification

- [ ] Gradle sync succeeds using the declared Android Gradle Plugin/Kotlin/KSP versions.
- [ ] KSP generates Room implementation without schema errors.
- [ ] All JUnit tests pass.
- [ ] Fresh install creates the expected database schema.
- [ ] Upgrade from each supported prior schema migrates without data loss.
- [ ] Full JSON backup/restore succeeds on a device.
- [ ] CSV export opens correctly in a spreadsheet application.
- [ ] Offline production entry and subsequent app restart preserve records.
- [ ] Test on a low-memory Android device and smaller screen.

## Sign-off

Agricultural extension reviewer: ____________________  Date: __________

Veterinary reviewer: ______________________________  Date: __________

Aquaculture reviewer: _____________________________  Date: __________

Technical QA reviewer: ____________________________  Date: __________

Project Owner: ___________________________________  Date: __________
