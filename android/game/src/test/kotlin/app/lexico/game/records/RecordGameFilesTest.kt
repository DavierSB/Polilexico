package app.lexico.game.records

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecordGameFilesTest {
  @get:Rule val folder = TemporaryFolder()

  @Test fun recordGameIsReadableButNotListed() = runBlocking {
    val games = FinishedGames(folder.root)
    val path = games.keepRecordGame(9, "log", "gcg")
    assertEquals("log" to "gcg", games.record(path))
    assertTrue(games.list().isEmpty())
  }

  @Test fun openingItAgainReusesTheFile() = runBlocking {
    val games = FinishedGames(folder.root)
    assertEquals(games.keepRecordGame(9, "a", "a"), games.keepRecordGame(9, "b", "b"))
    assertEquals(2, folder.root.listFiles().orEmpty().size)
    assertEquals("b", File(folder.root, "watched-record-9-log.json").readText())
  }
}
