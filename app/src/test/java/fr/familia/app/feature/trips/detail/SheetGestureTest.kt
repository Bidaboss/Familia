package fr.familia.app.feature.trips.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetGestureTest {
    @Test
    fun aShortDragOrAFlickGoesToTheNextHeight() {
        // E-59: 32 dp, or 600 dp/s, are enough; up is negative.
        assertEquals(2, sheetLevelAfterDrag(1, -32f, 0f))
        assertEquals(0, sheetLevelAfterDrag(1, 32f, 0f))
        assertEquals(1, sheetLevelAfterDrag(0, -10f, -700f))
        assertEquals(1, sheetLevelAfterDrag(2, 5f, 900f))
        // Too small and too slow: it stays where it is.
        assertEquals(1, sheetLevelAfterDrag(1, -20f, -100f))
        // Never past the ends.
        assertEquals(2, sheetLevelAfterDrag(2, -80f, 0f))
        assertEquals(0, sheetLevelAfterDrag(0, 80f, 0f))
    }

    @Test
    fun aTouchOnTheHandleGoesToTheNextHeight() {
        // E-59: low → middle → whole screen, whole screen → middle.
        assertEquals(1, sheetLevelAfterTap(0))
        assertEquals(2, sheetLevelAfterTap(1))
        assertEquals(1, sheetLevelAfterTap(2))
    }

    @Test
    fun theSheetLetGoUnderTheFingerGoesToTheNextHeightInItsWay() {
        // AUDIT-8: 22 / 48 / 100 % of a screen of 800 dp.
        val anchors = listOf(176f, 384f, 800f)
        // Back to where it was: less than 32 dp and slow.
        assertEquals(1, sheetLevelAfterLiveDrag(anchors, 1, 400f, 0f))
        // 32 dp up from the middle: the whole screen; 32 dp down: low.
        assertEquals(2, sheetLevelAfterLiveDrag(anchors, 1, 420f, 0f))
        assertEquals(0, sheetLevelAfterLiveDrag(anchors, 1, 350f, 0f))
        // From low, the finger already past the middle: the whole screen, not the middle.
        assertEquals(2, sheetLevelAfterLiveDrag(anchors, 0, 500f, 0f))
        // From the whole screen, the finger already under the middle: low.
        assertEquals(0, sheetLevelAfterLiveDrag(anchors, 2, 300f, 0f))
        // A quick flick down from the whole screen barely moved: the middle.
        assertEquals(1, sheetLevelAfterLiveDrag(anchors, 2, 790f, 900f))
        // Never past the ends.
        assertEquals(2, sheetLevelAfterLiveDrag(anchors, 2, 800f, -900f))
        assertEquals(0, sheetLevelAfterLiveDrag(anchors, 0, 176f, 900f))
    }

    @Test
    fun theBottomOfTheListNoLongerLiftsTheSheet() {
        // AUDIT-8: what the list leaves of a finger going up (negative) stays with the list.
        assertEquals(0f, sheetTakesAfterList(-40f), 0f)
        // At the top of the list, a finger going down pulls the sheet down.
        assertEquals(40f, sheetTakesAfterList(40f), 0f)
        assertEquals(0f, sheetTakesAfterList(0f), 0f)
    }

    @Test
    fun theHandleTakesTheWholeWidthOver72Dp() = assertEquals(72f, SHEET_HANDLE_HEIGHT.value, 0f)
}
