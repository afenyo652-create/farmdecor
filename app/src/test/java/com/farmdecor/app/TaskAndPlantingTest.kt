package com.farmdecor.app
import org.junit.Assert.*
import org.junit.Test

class TaskAndPlantingTest {
    private fun task(due: Long = 1000, title: String = "Water", done: Boolean = false) =
        FarmTask(title = title, category = "General", dueDate = due, completed = done)

    @Test fun identicalOpenTaskIsADuplicate() { assertTrue(isDuplicateTask(listOf(task()), task())) }
    @Test fun differentTimeOrTitleIsNotADuplicate() {
        assertFalse(isDuplicateTask(listOf(task()), task(due = 2000))); assertFalse(isDuplicateTask(listOf(task()), task(title = "Feed")))
    }
    @Test fun finishedTaskDoesNotBlockANewOne() { assertFalse(isDuplicateTask(listOf(task(done = true)), task())) }

    @Test fun plantingCostNowCountsAsSpending() {
        assertEquals(RecordKind.EXPENSE, templateById("crop_plant")!!.kind); assertEquals(RecordKind.EXPENSE, templateById("garden_plant")!!.kind)
        val r = FarmRecord(batchId = 1, kind = RecordKind.EXPENSE, templateId = "crop_plant", label = "Planting", amountPesewas = 15000, quantity = 0.0, unit = "", note = "", date = 0)
        assertEquals(15000L, spent(listOf(r)))
    }
    @Test fun pickingTimeKeepsTheDateAndPickingDateKeepsTheTime() {
        val base = withPickedTime(defaultDueMillis(), 6, 30)
        assertEquals(6, hourOf(base)); assertEquals(30, minuteOf(base))
        val moved = withPickedDate(base, localDateToPickerMillis(base + 3 * 86_400_000L))
        assertEquals(6, hourOf(moved)); assertEquals(30, minuteOf(moved)); assertTrue(moved > base)
    }
    @Test fun defaultDueIsInTheFutureOnTheHour() { val now = System.currentTimeMillis(); val d = defaultDueMillis(now); assertTrue(d > now); assertEquals(0, minuteOf(d)) }
}
