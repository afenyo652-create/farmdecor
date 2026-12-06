package com.farmdecor.app
import org.junit.Assert.*
import org.junit.Test

class DomainTest {
    private fun rec(tid: String?, kind: RecordKind, qty: Double = 0.0, amt: Long = 0, label: String = "x", date: Long = 0, id: Long = 0) =
        FarmRecord(id = id, batchId = 1, kind = kind, templateId = tid, label = label, amountPesewas = amt, quantity = qty, unit = "", note = "", date = date)

    @Test fun pesewasParsing() {
        assertEquals(1250L, toPesewas("12.50")); assertEquals(1000L, toPesewas("10")); assertEquals(5L, toPesewas("0.05"))
        assertNull(toPesewas("abc")); assertNull(toPesewas("-5")); assertNull(toPesewas("1.234"))
    }
    @Test fun recountResetsStockAndReportsMissing() {
        val r = listOf(rec("poultry_bought", RecordKind.STOCK, 30.0, date = 1), rec("poultry_died", RecordKind.EVENT, 2.0, date = 2),
            rec("poultry_count", RecordKind.EVENT, 25.0, date = 3), rec("poultry_sold", RecordKind.INCOME, 5.0, date = 4))
        val s = stockResult(r); assertEquals(20.0, s.count, 0.0001); assertEquals(3.0, s.unrecorded, 0.0001)
    }
    @Test fun homeUseReducesStockButIsNotIncome() {
        val r = listOf(rec("poultry_bought", RecordKind.STOCK, 10.0, 5000), rec("poultry_home", RecordKind.HOME_USE, 2.0))
        assertEquals(8.0, stockCount(r), 0.0001); assertEquals(0L, earned(r)); assertEquals(1, homeUsed(r).size)
    }
    @Test fun sameDayEntriesFollowEntryOrder() {
        val r = listOf(rec("poultry_count", RecordKind.EVENT, 8.0, date = 5, id = 3), rec("poultry_bought", RecordKind.STOCK, 10.0, date = 5, id = 1), rec("poultry_died", RecordKind.EVENT, 2.0, date = 5, id = 2))
        val s = stockResult(r); assertEquals(8.0, s.count, 0.0001); assertEquals(0.0, s.unrecorded, 0.0001)
    }
    @Test fun ownLabourIsCountedSeparately() {
        val r = listOf(rec("common_own_labour", RecordKind.EXPENSE, amt = 2000), rec("common_labour", RecordKind.EXPENSE, amt = 3000))
        assertEquals(5000L, spent(r)); assertEquals(2000L, ownLabour(r))
    }
    @Test fun everyActivityHasCommonCosts() { ActivityType.entries.forEach { assertTrue(templatesFor(it).any { t -> t.id == "common_housing" }) } }
    @Test fun backupRoundTripKeepsClosedAndEmptyBatches() {
        val a = FarmActivity(1, "Layers, \"A\"", ActivityType.POULTRY); val b1 = Batch(1, 1, "Batch 1", 0, true); val b2 = Batch(2, 1, "Batch 2", 0, false)
        val rc = FarmRecord(1, 1, RecordKind.STOCK, "poultry_bought", "Birds purchased/hatched", 30000, 30.0, "birds", "note, with comma", 86_400_000L * 20000)
        val (rows, bad) = parseBackup(toCsv(listOf(a), listOf(b1, b2), listOf(rc)))
        assertEquals(0, bad); assertEquals(2, rows.size)
        val r1 = rows.first { it.kind != null }
        assertEquals("Layers, \"A\"", r1.activity); assertTrue(r1.closed); assertEquals(30000L, r1.amountPesewas); assertEquals("note, with comma", r1.note)
        val empty = rows.first { it.kind == null }; assertEquals("Batch 2", empty.batch); assertFalse(empty.closed)
    }
    @Test fun csvFarmNameMatchingHeaderIsNotMistakenForHeaderRow() {
        val activity = FarmActivity(1, "activity", ActivityType.POULTRY)
        val batch = Batch(1, 1, "Batch 1", 1L, false)
        val (rows, bad) = parseBackup(toCsv(listOf(activity), listOf(batch), emptyList()))
        assertEquals(0, bad)
        assertEquals(1, rows.size)
        assertEquals("activity", rows.single().activity)
    }
    @Test fun backupRejectsImpossibleCalendarDates() {
        val csv = CSV_HEADER + "\nA,POULTRY,B,2026-02-30,EXPENSE,poultry_other,Other,1.00,1,bags,,0"
        val (rows, bad) = parseBackup(csv)
        assertTrue(rows.isEmpty())
        assertEquals(1, bad)
    }
    @Test fun backupSkipsBadRowsAndAcceptsOldFormat() {
        val csv = CSV_HEADER + "\nx,POULTRY,B,2026-01-01,BAD,,l,1.00,1,,,0\nonly,two\nOld,CROPS,Season 1,2026-01-02,EXPENSE,crop_seed,Seeds,5.00,1.0,bags,"
        val (rows, bad) = parseBackup(csv)
        assertEquals(2, bad); assertEquals(1, rows.size); assertEquals(500L, rows[0].amountPesewas); assertFalse(rows[0].closed)
    }
    @Test fun moneyDisplayFormat() {
        assertEquals("GH₵ 0.05", money(5)); assertEquals("GH₵ 125.50", money(12550)); assertEquals("GH₵ 12,500.00", money(1_250_000)); assertEquals("GH₵ 1,234,567.89", money(123_456_789))
    }
    @Test fun moneyRoundTrip() { assertEquals("12.05", plainMoney(1205)); assertEquals(1205L, toPesewas(plainMoney(1205))) }
    @Test fun negativeBalancesFormatCorrectly() {
        assertEquals("GH₵ -12.50", money(-1250))
        assertEquals("-12.50", plainMoney(-1250))
    }
    @Test fun strictDateParserRejectsInvalidAndTrailingText() {
        assertEquals(null, parseIsoDateAtNoon("2026-02-30"))
        assertEquals(null, parseIsoDateAtNoon("2026-01-01junk"))
        assertTrue(parseIsoDateAtNoon("2026-01-01") != null)
    }
    @Test fun mismatchedTemplateKindDoesNotChangeStock() {
        val invalid = rec("poultry_bought", RecordKind.EXPENSE, 20.0)
        assertEquals(0.0, stockCount(listOf(invalid)), 0.0001)
        assertEquals(0.0, lossCount(listOf(rec("poultry_died", RecordKind.INCOME, 2.0))), 0.0001)
    }

    @Test fun stockFollowsTemplateIds() {
        val r = listOf(rec("poultry_bought", RecordKind.STOCK, 30.0), rec("poultry_died", RecordKind.EVENT, 2.0), rec("poultry_sold", RecordKind.INCOME, 5.0))
        assertEquals(23.0, stockCount(r), 0.0001); assertEquals(2.0, lossCount(r), 0.0001)
    }
    @Test fun customLabelsDoNotAffectStock() { assertEquals(0.0, stockCount(listOf(rec(null, RecordKind.INCOME, 9.0, label = "Birds sold"))), 0.0001) }

    @Test fun purchaseCostCountsAsSpending() {
        val r = listOf(rec("poultry_bought", RecordKind.STOCK, 30.0, 30000), rec("poultry_feed", RecordKind.EXPENSE, 0.0, 5000), rec("poultry_sold", RecordKind.INCOME, 5.0, 12000))
        assertEquals(35000L, spent(r)); assertEquals(12000L, earned(r))
    }
    @Test fun templateIdsAreUnique() {
        TEMPLATES.values.forEach { l -> val ids = l.map { it.id }; assertEquals(ids.size, ids.toSet().size) }
    }
    @Test fun csvQuotesAndCommas() {
        assertEquals(listOf("a", "b,c", "d\"e", ""), csvFields("a,\"b,c\",\"d\"\"e\","))
    }
}


class TaskRecurrenceDateTest {
    private fun localDate(year: Int, month: Int, day: Int): Long =
        java.util.Calendar.getInstance().apply {
            clear()
            set(year, month, day, 9, 30, 0)
        }.timeInMillis

    private fun parts(timestamp: Long): List<Int> =
        java.util.Calendar.getInstance().apply { timeInMillis = timestamp }.let {
            listOf(it.get(java.util.Calendar.YEAR), it.get(java.util.Calendar.MONTH), it.get(java.util.Calendar.DAY_OF_MONTH))
        }

    @Test fun monthlyRecurrenceClampsJanuaryThirtyFirstToFebruaryEnd() {
        val next = nextRecurringDueDate(localDate(2025, java.util.Calendar.JANUARY, 31), "MONTHLY")
        assertNotNull(next)
        assertEquals(listOf(2025, java.util.Calendar.FEBRUARY, 28), parts(next!!))
    }

    @Test fun monthlyRecurrenceKeepsFebruaryLeapDay() {
        val next = nextRecurringDueDate(localDate(2024, java.util.Calendar.JANUARY, 31), "MONTHLY")
        assertNotNull(next)
        assertEquals(listOf(2024, java.util.Calendar.FEBRUARY, 29), parts(next!!))
    }

    @Test fun monthlyRecurrencePreservesDayWhenFollowingMonthHasIt() {
        val next = nextRecurringDueDate(localDate(2025, java.util.Calendar.JANUARY, 15), "MONTHLY")
        assertNotNull(next)
        assertEquals(listOf(2025, java.util.Calendar.FEBRUARY, 15), parts(next!!))
    }

    @Test fun dailyAndWeeklyRecurrenceRemainSupported() {
        val start = localDate(2025, java.util.Calendar.JANUARY, 31)
        assertEquals(listOf(2025, java.util.Calendar.FEBRUARY, 1), parts(nextRecurringDueDate(start, "DAILY")!!))
        assertEquals(listOf(2025, java.util.Calendar.FEBRUARY, 7), parts(nextRecurringDueDate(start, "WEEKLY")!!))
        assertNull(nextRecurringDueDate(start, "NONE"))
        assertNull(nextRecurringDueDate(start, "UNSUPPORTED"))
    }
}
