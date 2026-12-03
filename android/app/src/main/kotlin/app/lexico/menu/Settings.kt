package app.lexico.menu

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import app.lexico.ui.board.AppTheme
import app.lexico.ui.board.AppThemes
import app.lexico.ui.board.BoardLook

@Stable
class Settings(ctx: Context) {
  private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

  var theme: AppTheme by mutableStateOf(AppThemes.ALL.random())
    private set

  var boardLook: BoardLook by mutableStateOf(savedLook())
    private set

  var liveScore: Boolean by mutableStateOf(prefs.getBoolean(LIVE_SCORE_KEY, true))
    private set

  var showUnseen: Boolean by mutableStateOf(prefs.getBoolean(SHOW_UNSEEN_KEY, true))
    private set

  var sounds: Boolean by mutableStateOf(prefs.getBoolean(SOUNDS_KEY, true))
    private set

  var vibration: Boolean by mutableStateOf(prefs.getBoolean(VIBRATION_KEY, true))
    private set

  var hidden: Boolean by mutableStateOf(prefs.getBoolean(HIDDEN_KEY, false))
    private set

  var noChallenges: Boolean by mutableStateOf(prefs.getBoolean(NO_CHALLENGES_KEY, false))
    private set

  var statsSince: Long by mutableLongStateOf(prefs.getLong(STATS_SINCE_KEY, 0L))
    private set

  fun chooseTheme(chosen: AppTheme) {
    theme = chosen
  }

  fun useBoardLook(look: BoardLook) {
    boardLook = look
    prefs.edit { putString(BOARD_LOOK_KEY, look.name) }
  }

  fun showLiveScore(on: Boolean) {
    liveScore = on
    prefs.edit { putBoolean(LIVE_SCORE_KEY, on) }
  }

  fun showUnseenTiles(on: Boolean) {
    showUnseen = on
    prefs.edit { putBoolean(SHOW_UNSEEN_KEY, on) }
  }

  fun useSounds(on: Boolean) {
    sounds = on
    prefs.edit { putBoolean(SOUNDS_KEY, on) }
  }

  fun useVibration(on: Boolean) {
    vibration = on
    prefs.edit { putBoolean(VIBRATION_KEY, on) }
  }

  fun hideOnline(on: Boolean) {
    hidden = on
    prefs.edit { putBoolean(HIDDEN_KEY, on) }
  }

  fun refuseChallenges(on: Boolean) {
    noChallenges = on
    prefs.edit { putBoolean(NO_CHALLENGES_KEY, on) }
  }

  fun adoptStatsSince(at: Long) {
    if (at <= statsSince) return
    statsSince = at
    prefs.edit { putLong(STATS_SINCE_KEY, at) }
  }

  fun resetStats() {
    statsSince = System.currentTimeMillis()
    prefs.edit { putLong(STATS_SINCE_KEY, statsSince) }
  }

  private fun savedLook(): BoardLook {
    val saved = prefs.getString(BOARD_LOOK_KEY, null)
    return BoardLook.entries.find { it.name == saved } ?: legacyLook()
  }

  private fun legacyLook(): BoardLook =
    if (prefs.getBoolean(LIGHT_BOARD_KEY, false)) BoardLook.LIGHT else BoardLook.DARK

  private companion object {
    const val BOARD_LOOK_KEY = "boardLook"
    const val LIGHT_BOARD_KEY = "lightBoard"
    const val LIVE_SCORE_KEY = "liveScore"
    const val SHOW_UNSEEN_KEY = "showUnseen"
    const val SOUNDS_KEY = "sounds"
    const val VIBRATION_KEY = "vibration"
    const val STATS_SINCE_KEY = "statsSince"
    const val NO_CHALLENGES_KEY = "noChallenges"
    const val HIDDEN_KEY = "hidden"
  }
}
