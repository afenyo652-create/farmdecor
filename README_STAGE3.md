# FarmDecor 0.4.2 — Stage 3 source candidate

This package builds on the Stage 2 source candidate and adds financial and commercial management.

Open the project root (`FarmDecor/`) in Android Studio. The project uses the Gradle Android/Kotlin plugins declared in the build files. This archive does not include a Gradle wrapper.

## Stage 3 navigation

Open **Farm management → Finance & trade** to:

- Record a sale, purchase, other income or expense.
- Separate full transaction value from money already received/paid.
- Record subsequent partial payments against outstanding balances.
- Maintain buyer and supplier contacts.
- Link a transaction to an enterprise, batch/season and production unit.
- Review monthly cash movement, outstanding balances, cost categories and linked enterprise/batch trading balances.
- Mark batch-linked purchases/expenses as recognised production costs; purchases remain excluded by default unless stock was consumed/recognised.
- Select an output metric and unit for each batch to view recorded batch margin, cost per output unit, sales per output unit and margin per output unit.
- Set monthly cost budgets and compare them with recorded purchases/expenses.
- Capture sourced market price observations.

Money is stored in pesewas. The current user interface displays Ghana cedis (GH₵).

## Upgrade and backup

The Room database version advances from 7 through 9 using non-destructive migrations: v7→v8 creates the commercial tables, and v8→v9 adds the production-cost recognition flag. Existing Stage 1/2 tables and records are preserved. Full JSON backup format remains version 1; the Stage 3 arrays are optional during import, so earlier full backups remain readable.

## Important accounting note

The new ledger does not automatically import existing `FarmRecord` income/expense rows. This prevents accidental double counting. Existing finance entries upgraded from 0.4.0 default to not included in production costing; sellers can explicitly include eligible batch-linked purchase/expense entries. Use the new Finance & trade section for new Stage 3 commercial transactions. Reported cash movement and linked enterprise/batch balances are not audited profit. Batch margin and cost-per-output reporting use sale transaction values, purchase/expense rows explicitly marked as recognised production costs, and a farmer-selected production output metric/unit. They remain incomplete if costs or output are missing and are not audited net profit. Inventory valuation, full balance-sheet accounting, tax treatment, depreciation and owner-labour costing are not included in this release.

See `STAGE3_PROGRESS.md` and `STAGE3_ACCEPTANCE.md` for implementation details and outstanding verification gates.
