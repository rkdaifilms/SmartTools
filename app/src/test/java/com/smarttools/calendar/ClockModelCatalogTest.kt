package com.smarttools.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockModelCatalogTest {
    @Test
    fun containsExactlyTwoHundredDistinctModelsAndLayouts() {
        assertEquals(200, ClockModelCatalog.models.size)
        assertEquals(200, ClockModelCatalog.models.map { it.id }.toSet().size)
        assertEquals(200, ClockModelCatalog.models.map { it.layoutCode }.toSet().size)
        assertEquals(200, ClockModelCatalog.models.map { it.mazeTopology }.toSet().size)
    }

    @Test
    fun everyCollectionHasFortyModels() {
        assertEquals(
            listOf(40, 40, 40, 40, 40),
            ClockModelCatalog.models.groupingBy { it.collection }.eachCount().values.sorted()
        )
        assertTrue(ClockModelCatalog.models.all { it.gearCount >= 6 && it.ringCount in 2..6 })
    }
}
