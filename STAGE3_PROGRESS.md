# FarmDecor Stage 3 — Financial & Commercial Management

Version: 0.4.2 (versionCode 13)

## Implemented in this source candidate

- A commercial transaction ledger with four types: Sale, Purchase, Income and Expense.
- Transaction value and amount paid/received are stored separately in integer pesewas. Partial payments can be recorded against an outstanding balance.
- Buyer and supplier contact records, with optional phone and location details.
- Transactions can be linked to an enterprise, batch/season and production unit.
- Quantity, selling/purchase unit, payment method, reference and notes can be recorded.
- Current-month sales, purchases, other income, expenses, cash received, cash paid and net cash movement summaries.
- Recorded trading balances by enterprise and linked batch/season, based only on explicitly linked ledger entries.
- Batch margin and cost-per-output-unit reports using sale values, farmer-selected output metric/unit and only batch-linked purchase/expense entries explicitly marked as recognised production costs.
- Purchases are excluded from production costing by default (inventory stock is not automatically treated as consumed cost); eligible batch-linked costs can be included or excluded later from the transaction list.
- Outstanding receivables and payables, and cost totals grouped by category.
- Monthly category budgets with actual recorded purchase/expense comparisons.
- Farmer-entered market price observations with commodity, unit, market/location, source and observation date.
- Full JSON backup and restore now includes trading contacts, commercial transactions, budgets and market observations. These arrays are optional on import, so earlier version-1 full backups remain accepted.
- Room database migration 7 -> 8 adds the commercial tables and indexes; migration 8 -> 9 adds the cost-recognition flag without changing or deleting existing Stage 1/2 records.

## Accounting boundaries

- Existing `FarmRecord` entries remain unchanged and are not silently copied into the new commercial ledger. This avoids double-counting legacy records.
- Stage 3 summaries use only the new commercial ledger. Farmers should enter new commercial transactions there.
- Net cash movement means cash received minus cash paid in the selected period. It is not accounting profit.
- Sales/purchases values are transaction values; received/paid values are cash movements. Outstanding balances are the difference between those values.
- Batch reports show recorded margin (sales less explicitly recognised costs), not audited net profit. Unentered costs, own labour, depreciation, finance charges, stock valuation and other adjustments may be missing. Cost per output unit is calculated only after the farmer selects a specific positive output metric/unit recorded against that batch. The farmer must select an additive output measure (for example kg harvested or eggs collected); averages, per-animal weights, feed use and water-quality readings are not valid total-output denominators. Unit cost is withheld when no recognised costs exist, and recorded margin is withheld until both sales and recognised costs are present.
- Market prices are manually entered observations with provenance, not live feeds or independently verified quotations.

## Verification performed

- ZIP integrity check passed for the delivered source archive.
- SQLite smoke tests passed for the Stage 3 v7 -> v8 table/index SQL and v8 -> v9 cost-flag migration default/persistence; a sale row insert and `ON DELETE SET NULL` behavior for deleted trading contacts were also checked.
- Standalone Kotlin smoke tests passed for transaction-value vs cash movement, receivables/payables, reporting-period filtering, batch recorded margin, explicit cost recognition and cost-per-output-unit calculation.
- Kotlin source parsing was checked with `kotlinc`; no parser-level `expecting` errors were reported. Android/Compose/Room symbols could not be resolved by this standalone invocation.

## Outstanding acceptance checks

- Full Gradle Android build, KSP Room schema validation and JUnit execution.
- Device/emulator UI review, especially long transaction forms and narrow screens.
- End-to-end Room migration from an actual v7 database and full backup/restore on Android.
- Review financial categories, tax/accounting expectations and reporting terminology with a Ghana-based farm-accounting practitioner.


## 0.4.2 audit fixes

- Added the missing Records and Learn bottom-navigation string resources.
- Added explicit Lifecycle ViewModel KTX and Lifecycle Runtime Compose dependencies for `viewModelScope` and `collectAsStateWithLifecycle`.
- Corrected negative GHS balance formatting and made pesewa parsing reject fractional pesewas rather than silently rounding.
- Made date input strict, rejecting impossible calendar dates and trailing characters.
- Corrected record-template switching so a mismatched template cannot continue changing stock; stock and loss calculations now require the template's record kind to match.
- Corrected quick-pick unit switching and task editing; task and finance links now clear stale production-unit selections when the enterprise changes.
- Added finite/non-negative validation for inventory, production, animal-event, finance and restored numeric values; malformed restore files now return an error message rather than escaping as an uncaught import failure.
- Added repository-side checks for duplicate animal tags, invalid linked records and unsupported repeat rules.
