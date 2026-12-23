package com.zooid.app.ui.components.home

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Kayıtlar sekmesinde parmağı kaydırarak toplu takip aralık seçimi testleri.
 */
class BulkFollowDragSelectionTest {

    @Test
    fun testForwardAndBackwardDragRangeSelection() {
        val orderedIds = listOf("TR_01", "TR_02", "TR_03", "TR_04", "TR_05")

        val forwardSelection = ComputeDragRangeSelection(
            startIndex = 1,
            currentIndex = 3,
            orderedAnimalIds = orderedIds,
            initialSelectionSnapshot = setOf("TR_01")
        )
        assertEquals(setOf("TR_01", "TR_02", "TR_03", "TR_04"), forwardSelection)

        val backwardSelection = ComputeDragRangeSelection(
            startIndex = 4,
            currentIndex = 2,
            orderedAnimalIds = orderedIds,
            initialSelectionSnapshot = emptySet()
        )
        assertEquals(setOf("TR_03", "TR_04", "TR_05"), backwardSelection)
    }

    @Test
    fun testEmptyListAndOutOfBoundsIndicesHandledSafely() {
        val emptySelection = ComputeDragRangeSelection(
            startIndex = 0,
            currentIndex = 3,
            orderedAnimalIds = emptyList(),
            initialSelectionSnapshot = setOf("KEEP")
        )
        assertEquals(setOf("KEEP"), emptySelection)

        val clampedSelection = ComputeDragRangeSelection(
            startIndex = -5,
            currentIndex = 99,
            orderedAnimalIds = listOf("A", "B"),
            initialSelectionSnapshot = emptySet()
        )
        assertEquals(setOf("A", "B"), clampedSelection)
    }
}
