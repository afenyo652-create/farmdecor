package com.farmdecor.app
import org.junit.Assert.*
import org.junit.Test

class TodayActionsTest {
    @Test fun everyQuickActionPointsAtARealTemplateOfThatType() {
        QUICK_ACTIONS.forEach { (type, list) -> list.forEach { a -> assertNotNull("${a.templateId} missing for $type", templatesFor(type).find { it.id == a.templateId }) } }
    }
    @Test fun actionsThatChangeStockAlwaysRequireAQuantity() {
        QUICK_ACTIONS.forEach { (type, list) -> list.forEach { a -> val t = templatesFor(type).first { it.id == a.templateId }
            if (t.effect != StockEffect.NONE || t.kind == RecordKind.PRODUCTION || t.kind == RecordKind.HOME_USE) assertEquals("${t.id} needs a quantity", Req.REQUIRED, a.qty) } }
    }
    @Test fun costActionsAlwaysRequireAnAmount() {
        QUICK_ACTIONS.forEach { (type, list) -> list.forEach { a -> val t = templatesFor(type).first { it.id == a.templateId }
            if (t.kind == RecordKind.EXPENSE) assertEquals("${t.id} needs an amount", Req.REQUIRED, a.amount) } }
    }
}
