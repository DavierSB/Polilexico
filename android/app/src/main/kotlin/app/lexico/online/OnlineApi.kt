package app.lexico.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import app.lexico.ui.common.RankItem
import app.lexico.ui.common.TourDetail
import app.lexico.ui.common.TourItem

internal const val OFFLINE = "No se pudo conectar con el servidor."

class OnlineError(message: String) : Exception(message)

sealed interface PhotoReply {
  class Fresh(val bytes: ByteArray, val etag: String?) : PhotoReply
  data object Same : PhotoReply
  data object None : PhotoReply
  data object Unreachable : PhotoReply
}

data class AccountForm(val name: String, val country: String, val password: String, val email: String = "")

data class RecordHolder(val name: String, val country: String, val value: Int, val word: String, val game: Long? = null)

data class RecordPeriod(val label: String, val holders: List<RecordHolder?>)

data class RecordGame(val log: String, val gcg: String)

private val RECORD_KEYS = listOf("games", "wins", "bingo", "plain", "score")

private val RECORD_PERIODS = listOf("all" to "Histórico", "month" to "Mensual", "week" to "Semanal", "day" to "Diario")

data class OnlineStatsRow(
  val mode: String, val games: Int, val wins: Int, val losses: Int, val draws: Int,
  val bestBingo: Int, val bestPlay: Int, val avgScore: Double, val avgEfficiency: Double?,
)

class OnlineApi(private val server: () -> String, private val http: OkHttpClient) {
  suspend fun signUp(form: AccountForm): Result<OnlineSession> = call("POST", "/signup", form.json()).map(::session)

  suspend fun logIn(form: AccountForm): Result<OnlineSession> = call("POST", "/login", form.json()).map(::session)

  suspend fun refresh(refreshToken: String): Result<OnlineSession> =
    call("POST", "/refresh", JSONObject().put("refreshToken", refreshToken)).map(::session)

  suspend fun stats(token: String): Result<List<OnlineStatsRow>> = call("GET", "/stats", token = token).map { statsRows(it.optJSONArray("rows")) }

  suspend fun profile(token: String, name: String, country: String): Result<List<OnlineStatsRow>> =
    call("GET", "/profile?name=${enc(name)}&country=${enc(country)}", token = token).map { statsRows(it.optJSONArray("rows")) }

  private fun enc(text: String): String = java.net.URLEncoder.encode(text, "UTF-8")

  suspend fun account(token: String): Result<AccountForm> = call("GET", "/account", token = token).map(::accountForm)

  suspend fun updateAccount(token: String, form: AccountForm): Result<AccountForm> =
    call("PUT", "/account", form.json(), token).map(::accountForm)

  suspend fun deleteAccount(form: AccountForm): Result<Unit> = call("POST", "/account/delete", form.json()).map { }

  private fun accountForm(json: JSONObject): AccountForm =
    AccountForm(json.getString("name"), json.getString("country"), "", json.optString("email"))

  suspend fun savePhoto(token: String, base64: String): Result<Unit> =
    call("PUT", "/photo", JSONObject().put("data", base64), token).map { }

  suspend fun photo(name: String, country: String, etag: String?): PhotoReply = photo(mapOf("name" to name, "country" to country), etag)

  suspend fun photoById(id: String, etag: String?): PhotoReply = photo(mapOf("id" to id), etag)

  private suspend fun photo(query: Map<String, String>, etag: String?): PhotoReply = withContext(Dispatchers.IO) {
    runCatching { http.newCall(photoRequest(query, etag)).execute() }.fold({ r -> r.use(::photoReply) }) { PhotoReply.Unreachable }
  }

  private fun photoRequest(query: Map<String, String>, etag: String?): Request =
    Request.Builder().url(photoUrl(query)).apply { etag?.let { header("If-None-Match", it) } }.build()

  private fun photoUrl(query: Map<String, String>) =
    "${server()}/photo".toHttpUrl().newBuilder().apply { query.forEach { (k, v) -> addQueryParameter(k, v) } }.build()

  private fun photoReply(r: Response): PhotoReply = when (r.code) {
    200 -> PhotoReply.Fresh(r.body?.bytes() ?: ByteArray(0), r.header("ETag"))
    304 -> PhotoReply.Same
    404 -> PhotoReply.None
    else -> PhotoReply.Unreachable
  }

  suspend fun presence(): Result<Int> = call("GET", "/presence").map { it.optInt("online") }

  suspend fun records(): Result<List<RecordPeriod>> = call("GET", "/records/periods").map(::recordPeriods)

  private fun recordPeriods(json: JSONObject): List<RecordPeriod> =
    RECORD_PERIODS.mapNotNull { (key, label) -> json.optJSONObject(key)?.let { RecordPeriod(label, holders(it)) } }

  private fun holders(json: JSONObject): List<RecordHolder?> = RECORD_KEYS.map { holder(json.optJSONObject(it)) }

  private fun holder(o: JSONObject?): RecordHolder? = o?.let {
    RecordHolder(it.optString("name"), it.optString("country"), it.optInt("value"), it.optString("word"), it.optLong("game").takeIf { id -> id > 0 })
  }

  suspend fun recordGame(id: Long): Result<RecordGame> =
    call("GET", "/records/game?id=$id").map { RecordGame(it.getString("log"), it.optString("gcg")) }

  suspend fun tournaments(token: String): Result<List<TourItem>> =
    call("GET", "/tournaments", token = token).map { tourItems(it.optJSONArray("tournaments")) }

  suspend fun tournament(token: String, id: String): Result<TourDetail> = call("GET", "/tournament?id=${enc(id)}", token = token).map(::tourDetail)

  suspend fun tourGame(token: String, tour: String, id: String): Result<TourGameSnap> =
    call("GET", "/tournament/game?tour=${enc(tour)}&id=${enc(id)}", token = token).map(::tourGameSnap)

  suspend fun joinTournament(token: String, id: String): Result<Unit> = call("POST", "/tournament/join", JSONObject().put("id", id), token).map { }

  suspend fun leaveTournament(token: String, id: String): Result<Unit> = call("POST", "/tournament/leave", JSONObject().put("id", id), token).map { }

  suspend fun ranking(query: String): Result<List<RankItem>> = call("GET", "/ranking?q=${enc(query)}").map { rankItems(it.optJSONArray("players")) }

  suspend fun backup(token: String): Result<String> = call("GET", "/backup", token = token).map { it.optString("data") }

  suspend fun saveBackup(token: String, data: String): Result<Unit> =
    call("PUT", "/backup", JSONObject().put("data", data), token).map { }

  private suspend fun call(method: String, path: String, body: JSONObject? = null, token: String? = null): Result<JSONObject> =
    withContext(Dispatchers.IO) {
      runCatching { http.newCall(request(method, path, body, token)).execute() }
        .fold({ response -> response.use { parsed(it.code, it.body?.string().orEmpty()) } }) { Result.failure(OnlineError(OFFLINE)) }
    }

  private fun request(method: String, path: String, body: JSONObject?, token: String?): Request =
    Request.Builder().url(server() + path)
      .method(method, body?.toString()?.toRequestBody(JSON))
      .apply { token?.let { header("Authorization", "Bearer $it") } }
      .build()

  private fun parsed(code: Int, text: String): Result<JSONObject> {
    val json = runCatching { JSONObject(text) }.getOrNull() ?: return Result.failure(OnlineError(OFFLINE))
    return if (code in 200..299) Result.success(json) else Result.failure(OnlineError(json.optString("error", OFFLINE)))
  }

  private fun session(json: JSONObject): OnlineSession = OnlineSession(
    json.getString("accessToken"), json.getString("refreshToken"),
    System.currentTimeMillis() + json.optLong("expiresIn", 3600) * 1000, json.getString("name"), json.getString("country"),
  )

  private fun statsRows(rows: JSONArray?): List<OnlineStatsRow> = (0 until (rows?.length() ?: 0)).map { i ->
    val r = rows!!.getJSONObject(i)
    OnlineStatsRow(
      r.getString("mode"), r.optInt("games"), r.optInt("wins"), r.optInt("losses"), r.optInt("draws"),
      r.optInt("best_bingo"), r.optInt("best_play"), r.optDouble("avg_score", 0.0),
      r.optDouble("avg_efficiency").takeUnless { it.isNaN() },
    )
  }

  private fun AccountForm.json(): JSONObject =
    JSONObject().put("name", name).put("country", country).put("password", password).put("email", email)

  private companion object {
    val JSON = "application/json".toMediaType()
  }
}
