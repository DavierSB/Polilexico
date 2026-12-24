package app.lexico.mock

import app.lexico.ui.classic.R as Bots

val BOT_GAMES = listOf(
  MockGame("Gitana", "", 233, 251, myTurn = true, left = "", bot = Bots.drawable.bot_gitana),
  MockGame("Sancho", "", 120, 96, myTurn = true, left = "", bot = Bots.drawable.bot_sancho),
)

data class Finished(val rival: String, val country: String, val mine: Int, val theirs: Int, val origin: String, val day: String, val bot: Int? = null) {
  val won: Boolean get() = mine > theirs
}

val FINISHED = listOf(
  Finished("Lucía", "AR", 371, 402, "🏆 Hiñendo · ida", "Hoy"),
  Finished("Ana", "MX", 455, 310, "✉ Correspondencia", "Ayer"),
  Finished("María M.", "", 388, 415, "🤖 Contra bot", "Ayer", Bots.drawable.bot_maria),
  Finished("Pedro", "CL", 402, 377, "⏱ Con tiempo", "1 dic"),
  Finished("Tomás", "ES", 366, 301, "🏆 Ñutas · vuelta", "28 nov"),
)

data class Ranked(val name: String, val country: String, val wins: Int, val played: Int)

val RANKING = listOf(
  Ranked("Lucía", "AR", 214, 301), Ranked("Marcos", "CU", 187, 290), Ranked("Davier", "CU", 165, 240),
  Ranked("Ana", "MX", 150, 260), Ranked("Pedro", "CL", 131, 233), Ranked("Rosa", "UY", 120, 198),
  Ranked("Carmen", "ES", 104, 190), Ranked("Tomás", "ES", 92, 180), Ranked("Elena", "PE", 77, 140),
  Ranked("Julián", "CO", 64, 131), Ranked("Raúl", "VE", 51, 99), Ranked("Sofía", "AR", 40, 85),
)

data class Minigame(val name: String, val letter: String, val value: Int)

val MINIGAMES = listOf(
  Minigame("Scrabble Sprint", "S", 1), Minigame("Finales", "F", 4), Minigame("¿Cuántas recuerdas?", "R", 1),
  Minigame("Anagrama", "A", 1), Minigame("PoliDuplicada", "D", 2),
)
