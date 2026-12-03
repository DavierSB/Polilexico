package app.lexico.ui.recall

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerBoardTest {
  private fun word(tiles: String, fixed: Set<Int>, rack: String) =
    WordToRecall(tiles.map { it.toString() }, 10, fixed, rack.map { it.toString() })

  @Test fun placesClearsAndResets() {
    var b = AnswerBoard.start(word("LOBO", emptySet(), "OLBO"))
    b = b.place(1).place(0).place(0)
    assertEquals(listOf("L", "O", null, null), b.letters)
    b = b.place(2).place(3)
    assertTrue(b.isComplete)
    assertEquals(listOf("L", "O", "B", "O"), b.letters)
    b = b.clear(0)
    assertFalse(b.isComplete)
    assertEquals(setOf(0, 2, 3), b.used)
    assertEquals(listOf("L", "O", "B", "O"), b.place(1).letters)
    assertEquals(AnswerBoard.start(word("LOBO", emptySet(), "OLBO")), b.reset())
  }

  @Test fun fixedTilesStayAndAreSkipped() {
    var b = AnswerBoard.start(word("LOBO", setOf(1, 3), "BL"))
    assertEquals(listOf(null, "O", null, "O"), b.letters)
    b = b.place(1).place(0)
    assertEquals(listOf("L", "O", "B", "O"), b.letters)
    assertTrue(b.isComplete)
    assertEquals(b, b.clear(1))
    assertEquals(listOf(null, "O", null, "O"), b.reset().letters)
  }

  @Test fun putsInAnySlotSwapsAndReordersThePool() {
    var b = AnswerBoard.start(word("LOBO", setOf(1), "OLB"))
    b = b.put(2, 3).put(1, 0)
    assertEquals(listOf("L", "O", null, "B"), b.letters)
    assertEquals(b, b.put(0, 1))
    b = b.swap(3, 2)
    assertEquals(listOf("L", "O", "B", null), b.letters)
    assertEquals(b, b.swap(1, 2))
    b = b.movePool(0, 2)
    assertEquals(listOf("L", "B", "O"), b.pool)
    assertEquals(listOf("L", "O", "B", null), b.letters)
    assertEquals(setOf(0, 1), b.used)
  }
}
