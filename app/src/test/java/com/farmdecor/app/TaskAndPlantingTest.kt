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
    @Test fun editingTheSameTaskDoesNotCountItselfAsDuplicate() { val existing = task().copy(id = 42); assertFalse(isDuplicateTask(listOf(existing), existing.copy(title = "Water the field"))) }
    @Test fun editingOneTaskCannotDuplicateAnotherOpenTask() { val first = task().copy(id = 1); val second = task(due = 2000, title = "Feed").copy(id = 2); assertTrue(isDuplicateTask(listOf(first, second), second.copy(title = first.title, dueDate = first.dueDate))) }

    @Test fun completionDoesNotChangeChronologicalTaskPosition() {
        val first = task(due = 1_000).copy(id = 1L)
        val second = task(due = 2_000).copy(id = 2L)
        val third = task(due = 3_000).copy(id = 3L)
        val before = taskListOrder(listOf(first, second, third)).map { it.id }
        val after = taskListOrder(listOf(first, second.copy(completed = true), third)).map { it.id }
        assertEquals(listOf(1L, 2L, 3L), before)
        assertEquals(before, after)
    }

    @Test fun sameCalendarTaskOnDifferentCropCyclesIsNotADuplicate() {
        val firstCycleTask = task().copy(cropProductionCycleId = 101L)
        val secondCycleTask = task().copy(cropProductionCycleId = 202L)
        assertFalse(isDuplicateTask(listOf(firstCycleTask), secondCycleTask))
        assertTrue(isDuplicateTask(listOf(firstCycleTask), firstCycleTask.copy(id = 0L)))
    }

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
