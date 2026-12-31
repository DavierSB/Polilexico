package app.lexico.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class RecordsPagerTest {
  @Test
  fun `rotation goes through every period and starts again`() {
    assertEquals(1, nextPage(listOf(false, false, false), 0))
    assertEquals(0, nextPage(listOf(false, false, false), 2))
  }

  @Test
  fun `rotation skips empty periods`() {
    assertEquals(0, nextPage(listOf(false, false, true), 1))
    assertEquals(0, nextPage(listOf(false, true, true), 0))
  }
}
