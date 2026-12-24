package app.lexico.game.records

import android.content.Context
import app.lexico.game.modes.duplicate.DuplicateSetup

class DuplicateRecords(context: Context, name: String = "records_duplicate") {
  private val store = RecordStore(context, name)

  fun best(setup: DuplicateSetup): Int = store.best(key(setup))

  fun submit(setup: DuplicateSetup, efficiencyTenths: Int): SeriesRecord = store.submit(key(setup), efficiencyTenths)

  private fun key(setup: DuplicateSetup): String =
    "${setup.maxRounds}_${setup.turnMs}_" + checkName(setup)

  private fun checkName(setup: DuplicateSetup): String = when {
    setup.revealAtEnd -> "end"
    setup.invalidLosesTurn -> "single"
    else -> "void"
  }
}
