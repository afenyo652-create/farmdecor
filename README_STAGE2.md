# FarmDecor 0.3.6 — Stage 2 production management and intelligence

This source build completes the Stage 2 feature implementation carried forward from 0.3.0–0.3.5. It includes enterprise-specific crop, poultry, livestock and fish production observations; performance indicators; editing and period filtering; CSV reports; a farm-wide dashboard; data-aware farm-intelligence prompts; individual livestock profiles and event histories; and crop variety / fish species / breed descriptors on production units.

## 0.3.6 additions

- Individual livestock registry with unique tag validation within each livestock enterprise, optional name, species/breed, sex, birth date, production-unit assignment, status and notes.
- Dated animal event histories for weight, feeding, vaccination, treatment, breeding, pregnancy checks, confirmed pregnancy, birth, sale, death and other events.
- Sale and death events update the animal status to Sold or Deceased.
- Production units can store a crop variety, fish species or livestock/poultry breed descriptor.
- Room database migrations v5→v6 (livestock profiles and events) and v6→v7 (production-unit variety/species/breed descriptor).
- Full JSON backup and restore includes livestock profiles, animal event histories and production-unit descriptors. Older full backups remain importable because new arrays/fields are optional.

## Calculation and data-quality safeguards

- Crop yield per area is not estimated across multiple unlinked plots.
- Poultry/livestock mortality rates and fish survival estimates are withheld when recorded deaths exceed recorded stock additions/stocking.
- Feed-conversion calculations require comparable biomass observations from the same production unit and feed observations from that unit and interval.
- Dashboard comparisons and CSV grouped totals distinguish enterprise, batch, production unit, measurement and unit.
- Indicators remain descriptive estimates based on farmer-entered records, not audited agronomic, veterinary or aquaculture outcomes.

## Acceptance status

Stage 2 feature implementation is complete in this source candidate. Formal acceptance remains conditional on review of agricultural metric definitions and guidance by Ghanaian crop-extension, veterinary and aquaculture professionals; full Android Gradle/KSP compilation and JUnit execution; Room migration and backup/restore testing on Android; and device testing. No professional validation or full Android build is claimed by this package.
