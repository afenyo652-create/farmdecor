package com.farmdecor.app
import org.junit.Assert.*
import org.junit.Test

class UseStockTest {
    @Test fun usingStockIsLimitedToWhatIsOnHand() {
        assertTrue(canUseStock(10.0, 10.0)); assertTrue(canUseStock(10.0, 0.5))
        assertFalse(canUseStock(10.0, 10.5)); assertFalse(canUseStock(10.0, 0.0)); assertFalse(canUseStock(10.0, -1.0))
    }
    @Test fun badNumbersAreRejected() { assertFalse(canUseStock(10.0, null)); assertFalse(canUseStock(10.0, Double.NaN)); assertFalse(canUseStock(10.0, Double.POSITIVE_INFINITY)) }
    @Test fun movementCarriesAnOptionalActivityTag() {
        assertNull(InventoryMovement(inventoryItemId = 1, movementType = "STOCK_OUT", quantity = 1.0).activityId)
        assertEquals(7L, InventoryMovement(inventoryItemId = 1, movementType = "STOCK_OUT", quantity = 1.0, activityId = 7).activityId)
    }
}
