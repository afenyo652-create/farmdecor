# Stage 3 acceptance checklist

## Functional checks

- [ ] Create buyer, supplier and combined trading contacts.
- [ ] Record sales and purchases with full transaction value, paid amount, quantity and unit.
- [ ] Record other income and operating expenses.
- [ ] Link transactions to the correct enterprise, batch/season and production unit.
- [ ] Confirm enterprise and batch trading balances include only explicitly linked entries and are labelled as non-final recorded balances.
- [ ] Mark batch-linked purchase/expense entries as production costs and verify they can be included or excluded after saving.
- [ ] Confirm purchases are excluded from production costing by default until explicitly marked as consumed/recognised.
- [ ] Select an output metric/unit for a batch and verify sales, recognised costs, recorded margin, cost per output unit and margin per output unit.
- [ ] Confirm no output metric is silently assumed; the farmer must select the production measure used as the denominator.
- [ ] Record one or more partial payments; ensure paid amount never exceeds transaction value.
- [ ] Confirm outstanding receivable/payable balances reduce after each payment.
- [ ] Confirm month summaries separate sales/purchases value from cash received/paid.
- [ ] Create monthly category budgets and compare them with recorded purchase/expense values.
- [ ] Record market prices with source, market/location, unit and date.
- [ ] Export and restore a full backup containing all Stage 3 data.
- [ ] Restore an older Stage 2 full backup without Stage 3 arrays.

## Data integrity

- [ ] Upgrade an actual version 0.3.6 / Room v7 database through v8 to v9 without data loss.
- [ ] Confirm v8 finance entries migrate with `includeInProfitability = false`.
- [ ] Confirm deleting a trading contact leaves its transaction and sets party link to null.
- [ ] Confirm deleting an enterprise/batch/production unit does not delete its finance entries.
- [ ] Confirm old FarmRecord rows are not duplicated into the new finance ledger.

## Release gates still requiring Android environment / review

- [ ] Run Gradle assembleDebug and KSP Room schema generation (the current environment did not have Gradle or the Android SDK).
- [ ] Run the complete JUnit suite.
- [ ] Test migration and backup/restore on emulator or physical device.
- [ ] Review financial workflows and wording with a local accounting practitioner.
