package app.lexico.online

import app.lexico.ui.common.RankItem
import app.lexico.ui.common.TourDetail
import app.lexico.ui.common.TourItem
import app.lexico.ui.common.TourMatch
import app.lexico.ui.common.TourPlayer
import app.lexico.ui.common.TourStanding
import org.json.JSONArray
import org.json.JSONObject

internal fun tourItems(a: JSONArray?): List<TourItem> = jsonObjects(a).map(::tourItem)

internal fun tourItem(o: JSONObject): TourItem = TourItem(
  o.optString("id"), o.optString("name"), o.optBoolean("test"), o.optString("state"), o.optInt("players"), o.optBoolean("joined"),
  o.optString("champion"), o.optString("leader"), o.optInt("myPlace"), o.optDouble("myPoints", 0.0), o.optInt("myLeft"),
  o.optLong("closesAt"), o.optLong("endsAt"), o.optLong("endedAt"), o.optBoolean("blocked"),
)

internal fun tourDetail(o: JSONObject): TourDetail = TourDetail(
  tourItem(o), jsonObjects(o.optJSONArray("entrants")).map { TourPlayer(it.optString("name"), it.optString("country")) },
  jsonObjects(o.optJSONArray("standings")).map(::standing), jsonObjects(o.optJSONArray("games")).map(::match),
)

private fun standing(o: JSONObject): TourStanding = TourStanding(
  o.optString("name"), o.optString("country"), o.optDouble("points", 0.0), o.optInt("played"), o.optInt("left"),
  o.optDouble("berger", 0.0), o.optInt("spread"), o.optBoolean("champion"),
)

private fun match(o: JSONObject): TourMatch = TourMatch(
  o.optString("id"), o.optInt("a"), o.optInt("b"), o.optInt("leg"), o.optInt("scoreA"), o.optInt("scoreB"),
  o.optString("result"), o.optString("reason"), o.optBoolean("aToMove"), o.optBoolean("view"),
)

data class TourGameSnap(val save: String, val names: List<String>, val countries: List<String>)

internal fun tourGameSnap(o: JSONObject): TourGameSnap =
  TourGameSnap(o.optString("save"), strings(o.optJSONArray("names")), strings(o.optJSONArray("countries")))

private fun strings(a: JSONArray?): List<String> = a?.let { arr -> List(arr.length()) { arr.optString(it) } }.orEmpty()

internal fun rankItems(a: JSONArray?): List<RankItem> =
  jsonObjects(a).map { RankItem(it.optString("name"), it.optString("country"), it.optInt("games"), it.optInt("wins")) }

private fun jsonObjects(a: JSONArray?): List<JSONObject> = (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it) }
