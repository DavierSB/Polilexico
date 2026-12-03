package app.lexico.ui.board

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.lexico.model.Bonus

@Immutable
data class BoardStyle(
  val name: String,
  val lines: Color,
  val lineWidth: Float = 0.04f,
  val square: Color,
  val doubleLetter: Color,
  val tripleLetter: Color,
  val doubleWord: Color,
  val tripleWord: Color,
  val center: Color = doubleWord,
  val bonusText: Color,
  val labels: Map<Bonus, String> = SHORT_LABELS,
  val tile: Color,
  val tileBorder: Color = Color.Transparent,
  val letter: Color,
  val blank: Color = letter,
  val value: Color = letter,
  val showValues: Boolean = true,
  val latest: Color? = null,
  val pending: Color,
  val arrow: Color = Color(0xFFFFB631),
  val arrowInk: Color = Color(0xFF2A140C),
  val scoreInk: Color = Color(0xFFFFB631),
  val highScoreInk: Color = Color(0xFFFF5252),
  val rounding: Float = 0.12f,
  val showCoordinates: Boolean = true,
  val coordinates: Color = bonusText,
  val backdrop: Color = lines,
  val tray: Color? = null,
  val fontFamily: FontFamily = FontFamily.SansSerif,
  val fontWeight: FontWeight = FontWeight.Bold,
) {
  fun bonusColor(p: Bonus): Color = when (p) {
    Bonus.NONE -> square
    Bonus.DOUBLE_LETTER -> doubleLetter
    Bonus.TRIPLE_LETTER -> tripleLetter
    Bonus.DOUBLE_WORD -> doubleWord
    Bonus.TRIPLE_WORD -> tripleWord
    Bonus.CENTER -> center
  }


  companion object {
    val SHORT_LABELS = mapOf(
      Bonus.DOUBLE_LETTER to "DL", Bonus.TRIPLE_LETTER to "TL",
      Bonus.DOUBLE_WORD to "DP", Bonus.TRIPLE_WORD to "TP", Bonus.CENTER to "★",
    )
    val STAR_ONLY = mapOf(Bonus.CENTER to "★")
    val NUMBER_LABELS = mapOf(
      Bonus.DOUBLE_LETTER to "2L", Bonus.TRIPLE_LETTER to "3L",
      Bonus.DOUBLE_WORD to "2P", Bonus.TRIPLE_WORD to "3P", Bonus.CENTER to "★",
    )
  }
}

object BoardStyles {
  val Polimita = BoardStyle(
    name = "Polimita",
    lines = Color(0xFF1B1411),
    square = Color(0xFF2A201B),
    doubleLetter = Color(0xFF80601C),
    tripleLetter = Color(0xFF763B19),
    doubleWord = Color(0xFFDE5445),
    tripleWord = Color(0xFFE6320A),
    bonusText = Color(0xFFFFF1DE),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFFF5E6CC),
    letter = Color(0xFF2A140C),
    blank = Color(0xFFD9522A),
    latest = Color(0xFFFFC85A),
    pending = Color(0xFFF7B27A),
    arrow = Color(0xFFE2A146),
    scoreInk = Color(0xFFE2A146),
    highScoreInk = Color(0xFFFF6B4A),
    rounding = 0.18f,
    coordinates = Color(0xFF9E8A7A),
  )

  val Leaf = BoardStyle(
    name = "Hoja",
    lines = Color(0xFF0E140D),
    square = Color(0xFF1A2419),
    doubleLetter = Color(0xFF4DAC55),
    tripleLetter = Color(0xFF138626),
    doubleWord = Color(0xFFBB547F),
    tripleWord = Color(0xFFAA1855),
    bonusText = Color(0xFFF2F6EE),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFFF6F3E6),
    letter = Color(0xFF10200C),
    blank = Color(0xFFD9457F),
    latest = Color(0xFFF2D36B),
    pending = Color(0xFFF3B6CC),
    arrow = Color(0xFF8FD46A),
    arrowInk = Color(0xFF10200C),
    scoreInk = Color(0xFF8FD46A),
    highScoreInk = Color(0xFFFF6B9A),
    rounding = 0.18f,
    coordinates = Color(0xFF8A9A80),
  )

  val Sky = BoardStyle(
    name = "Celeste",
    lines = Color(0xFF0F1620),
    square = Color(0xFF1C2733),
    doubleLetter = Color(0xFF5D97C6),
    tripleLetter = Color(0xFF1257A5),
    doubleWord = Color(0xFFBE8E46),
    tripleWord = Color(0xFFE09600),
    bonusText = Color(0xFFE8F0F8),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFFF4F7FA),
    letter = Color(0xFF0B1E33),
    blank = Color(0xFF34597A),
    latest = Color(0xFFF6D26B),
    pending = Color(0xFFA9CFEF),
    arrow = Color(0xFF74ACDF),
    arrowInk = Color(0xFF0B1E33),
    scoreInk = Color(0xFF74ACDF),
    highScoreInk = Color(0xFFFF6B5A),
    rounding = 0.18f,
    coordinates = Color(0xFF8595A6),
  )

  val PolimitaLight = BoardStyle(
    name = "Polimita clara",
    lines = Color(0xFFE6D3B3),
    square = Color(0xFFF8EDD6),
    doubleLetter = Color(0xFFF2CF8A),
    tripleLetter = Color(0xFFC67D10),
    doubleWord = Color(0xFFEAB8A9),
    tripleWord = Color(0xFFF0340A),
    bonusText = Color(0xFF4A2A18),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFF3B2418),
    letter = Color(0xFFFFF1D6),
    blank = Color(0xFFE2A146),
    latest = Color(0xFF8A3B12),
    pending = Color(0xFFB8741E),
    arrow = Color(0xFFE2A146),
    scoreInk = Color(0xFFE2A146),
    highScoreInk = Color(0xFFE0402A),
    rounding = 0.18f,
    coordinates = Color(0xFF8A6E58),
    tray = Color(0xFFE6D3B3),
  )

  val LeafLight = BoardStyle(
    name = "Hoja clara",
    lines = Color(0xFFDCD6BE),
    square = Color(0xFFF5F2E3),
    doubleLetter = Color(0xFFBBE2A7),
    tripleLetter = Color(0xFF218329),
    doubleWord = Color(0xFFEBB2CA),
    tripleWord = Color(0xFFB81E5E),
    bonusText = Color(0xFF1E2A18),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFF1F3A1A),
    letter = Color(0xFFF6F3E6),
    blank = Color(0xFFF07AA8),
    latest = Color(0xFF4A7A1E),
    pending = Color(0xFFA8336A),
    arrow = Color(0xFF8FD46A),
    arrowInk = Color(0xFF10200C),
    scoreInk = Color(0xFF8FD46A),
    highScoreInk = Color(0xFFFF6B9A),
    rounding = 0.18f,
    coordinates = Color(0xFF7A8A70),
    tray = Color(0xFFDCD6BE),
  )

  val SkyLight = BoardStyle(
    name = "Celeste clara",
    lines = Color(0xFFDCD8CC),
    square = Color(0xFFF6F2E7),
    doubleLetter = Color(0xFFA9CFEA),
    tripleLetter = Color(0xFF185CAA),
    doubleWord = Color(0xFFECD09C),
    tripleWord = Color(0xFFE69900),
    bonusText = Color(0xFF1A2838),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFF163252),
    letter = Color(0xFFF4F7FA),
    blank = Color(0xFFF6B40E),
    latest = Color(0xFF2F5F94),
    pending = Color(0xFF8A6A10),
    arrow = Color(0xFF74ACDF),
    arrowInk = Color(0xFF0B1E33),
    scoreInk = Color(0xFF74ACDF),
    highScoreInk = Color(0xFFFF6B5A),
    rounding = 0.18f,
    coordinates = Color(0xFF75808C),
    tray = Color(0xFFDCD8CC),
  )

  val Green = BoardStyle(
    name = "Verde",
    lines = Color(0xFF0C4128),
    square = Color(0xFF1F7A4C),
    doubleLetter = Color(0xFF62B5DE),
    tripleLetter = Color(0xFF1C6DB5),
    doubleWord = Color(0xFFE9849C),
    tripleWord = Color(0xFFD7262E),
    bonusText = Color(0xFFFFFFFF),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFFF4EBD3),
    letter = Color(0xFF1B1B1B),
    blank = Color(0xFFD7262E),
    latest = Color(0xFFFFD666),
    pending = Color(0xFFCDEBD6),
    arrow = Color(0xFFFFD666),
    arrowInk = Color(0xFF0C2A1A),
    scoreInk = Color(0xFFFFD666),
    highScoreInk = Color(0xFFFF5A5A),
    rounding = 0.18f,
    coordinates = Color(0xFFA9CDB4),
  )

  val Isc = BoardStyle(
    name = "ISC",
    lines = Color(0xFF9E9E8E),
    square = Color(0xFFD9D9C4),
    doubleLetter = Color(0xFF9BC4E2),
    tripleLetter = Color(0xFF3C78B4),
    doubleWord = Color(0xFFF2B6B6),
    tripleWord = Color(0xFFD23C3C),
    bonusText = Color(0xFF3A3A30),
    labels = emptyMap(),
    tile = Color(0xFFFFEE88),
    tileBorder = Color(0xFF8C7A2A),
    letter = Color(0xFF111111),
    blank = Color(0xFFB02020),
    latest = Color(0xFFBFF0A0),
    pending = Color(0xFFFFFFFF),
    rounding = 0f,
  )

  val Classic = BoardStyle(
    name = "Clásico",
    lines = Color(0xFFF4F1E4),
    lineWidth = 0.06f,
    square = Color(0xFFC9C3A5),
    doubleLetter = Color(0xFFB9DCEB),
    tripleLetter = Color(0xFF2E86C1),
    doubleWord = Color(0xFFF5B7B1),
    tripleWord = Color(0xFFC0392B),
    bonusText = Color(0xFF2B2B2B),
    tile = Color(0xFFF3DDAE),
    tileBorder = Color(0xFFB08D57),
    letter = Color(0xFF2B2014),
    blank = Color(0xFF9A6B2F),
    latest = Color(0xFFFFD27A),
    pending = Color(0xFFFFF7E6),
    fontFamily = FontFamily.Serif,
  )

  val Night = BoardStyle(
    name = "Noche",
    lines = Color(0xFF1B1E24),
    square = Color(0xFF2B2F37),
    doubleLetter = Color(0xFF5B8AB9),
    tripleLetter = Color(0xFF1C519C),
    doubleWord = Color(0xFFB65D6C),
    tripleWord = Color(0xFFA02233),
    bonusText = Color(0xFFB9C0CC),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFFE9E4D4),
    letter = Color(0xFF1B1E24),
    blank = Color(0xFF3E7FC1),
    latest = Color(0xFFFFD166),
    pending = Color(0xFF9FE3B0),
    arrow = Color(0xFF7FA6E8),
    arrowInk = Color(0xFF0A1A33),
    scoreInk = Color(0xFF7FA6E8),
    rounding = 0.18f,
    coordinates = Color(0xFF8A93A3),
  )

  val NightLight = BoardStyle(
    name = "Noche clara",
    lines = Color(0xFFD8D1BF),
    square = Color(0xFFF3EEE1),
    doubleLetter = Color(0xFFB5CAE8),
    tripleLetter = Color(0xFF27519B),
    doubleWord = Color(0xFFE6B7BD),
    tripleWord = Color(0xFFA32939),
    bonusText = Color(0xFF1B1E24),
    labels = BoardStyle.NUMBER_LABELS,
    tile = Color(0xFF1E2A44),
    letter = Color(0xFFF2ECDA),
    blank = Color(0xFFE8D9B5),
    latest = Color(0xFF4A6FB0),
    pending = Color(0xFF2F6E4E),
    arrow = Color(0xFF7FA6E8),
    arrowInk = Color(0xFF0A1A33),
    scoreInk = Color(0xFF7FA6E8),
    rounding = 0.18f,
    coordinates = Color(0xFF7A8090),
    tray = Color(0xFFD8D1BF),
  )

  val Paper = BoardStyle(
    name = "Papel",
    lines = Color(0xFFBDBDBD),
    square = Color(0xFFFFFFFF),
    doubleLetter = Color(0xFFE8E8E8),
    tripleLetter = Color(0xFFBDBDBD),
    doubleWord = Color(0xFFD6D6D6),
    tripleWord = Color(0xFF9E9E9E),
    bonusText = Color(0xFF616161),
    tile = Color(0xFF212121),
    letter = Color(0xFFFFFFFF),
    blank = Color(0xFFBDBDBD),
    pending = Color(0xFF757575),
    scoreInk = Color(0xFFB85A0F),
    highScoreInk = Color(0xFFD32F2F),
    rounding = 0.08f,
  )

  val ALL = listOf(Polimita, PolimitaLight, Leaf, LeafLight, Sky, SkyLight, Night, NightLight, Green, Isc, Classic, Paper)

  fun byName(name: String?): BoardStyle = ALL.find { it.name == name } ?: Polimita

  fun next(style: BoardStyle): BoardStyle = ALL[(ALL.indexOf(style) + 1) % ALL.size]
}
