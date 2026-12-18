package com.alalam.tv

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal const val SPORTS_SCORE_REFRESH_INTERVAL_MS = 30_000L

internal data class MetricaDeportiva(
    val clave: String,
    val visitante: String,
    val local: String
)

internal data class EquipoDeportivo(
    val nombre: String,
    val sigla: String,
    val logo: String,
    val marcador: String,
    val recorde: String,
    val local: Boolean,
    val metricas: Map<String, String>
)

internal data class EventoDeportivo(
    val id: String,
    val deporte: String,
    val liga: String,
    val inicio: Long?,
    val estado: String,
    val detalleEstado: String,
    val sede: String,
    val visitante: EquipoDeportivo,
    val local: EquipoDeportivo,
    val metricas: List<MetricaDeportiva>
)

internal data class ResultadoEventosDeportivos(
    val eventos: List<EventoDeportivo>,
    val fuentesFallidas: Int,
    val fuentesConsultadas: Int
)

private data class FuenteDeportiva(
    val deporte: String,
    val ruta: String,
    val ligaPredeterminada: String
)

private val FUENTES_DEPORTIVAS = listOf(
    FuenteDeportiva("soccer", "soccer/eng.1", "Premier League"),
    FuenteDeportiva("soccer", "soccer/esp.1", "LaLiga"),
    FuenteDeportiva("soccer", "soccer/col.1", "Liga BetPlay"),
    FuenteDeportiva("soccer", "soccer/mex.1", "Liga MX"),
    FuenteDeportiva("basketball", "basketball/nba", "NBA"),
    FuenteDeportiva("football", "football/nfl", "NFL"),
    FuenteDeportiva("baseball", "baseball/mlb", "MLB"),
    FuenteDeportiva("hockey", "hockey/nhl", "NHL")
)

internal suspend fun cargarEventosDeportivos(): ResultadoEventosDeportivos = coroutineScope {
    val resultados = FUENTES_DEPORTIVAS.map { fuente ->
        async(Dispatchers.IO) { cargarEventosDeLiga(fuente) }
    }.awaitAll()

    ResultadoEventosDeportivos(
        eventos = resultados.flatMap { it.eventos }
            .distinctBy(EventoDeportivo::id)
            .sortedWith(
                compareBy<EventoDeportivo> {
                    when (it.estado) {
                        "in" -> 0
                        "pre" -> 1
                        else -> 2
                    }
                }.thenBy { it.inicio ?: Long.MAX_VALUE }
            ),
            fuentesFallidas = resultados.count { it.fallo },
            fuentesConsultadas = resultados.size
    )
}

private data class ResultadoLiga(
    val eventos: List<EventoDeportivo> = emptyList(),
    val fallo: Boolean = false
)

private fun cargarEventosDeLiga(fuente: FuenteDeportiva): ResultadoLiga {
    var connection: HttpURLConnection? = null
    return try {
        connection = URL(
            "https://site.api.espn.com/apis/site/v2/sports/${fuente.ruta}/scoreboard"
        ).openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 10_000
        connection.useCaches = false
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Cache-Control", "no-cache")
        connection.setRequestProperty("Pragma", "no-cache")
        connection.setRequestProperty("User-Agent", "AlAlamTV/1.0 (Android TV)")
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            throw IOException("Scoreboard request returned HTTP $responseCode")
        }
        val json = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
            JSONObject(it.readText())
        }
        val liga = json.optJSONArray("leagues")
            ?.optJSONObject(0)
            ?.optString("name")
            ?.takeIf(String::isNotBlank)
            ?: fuente.ligaPredeterminada
        val eventos = json.optJSONArray("events")
            ?.let { lista ->
                (0 until lista.length()).mapNotNull { indice ->
                    lista.optJSONObject(indice)?.let { evento ->
                        parsearEvento(evento, fuente, liga)
                    }
                }
            }
            .orEmpty()
        ResultadoLiga(eventos)
    } catch (error: IOException) {
        Log.w("AlAlamTV", "Could not load ${fuente.ligaPredeterminada} scoreboard", error)
        ResultadoLiga(fallo = true)
    } catch (error: JSONException) {
        Log.w("AlAlamTV", "Invalid ${fuente.ligaPredeterminada} scoreboard response", error)
        ResultadoLiga(fallo = true)
    } finally {
        connection?.disconnect()
    }
}

private fun parsearEvento(
    evento: JSONObject,
    fuente: FuenteDeportiva,
    liga: String
): EventoDeportivo? {
    val competencia = evento.optJSONArray("competitions")?.optJSONObject(0) ?: return null
    val equiposJson = competencia.optJSONArray("competitors") ?: return null
    val equipos = (0 until equiposJson.length()).mapNotNull { indice ->
        equiposJson.optJSONObject(indice)?.let(::parsearEquipo)
    }
    val visitante = equipos.firstOrNull { !it.local } ?: equipos.getOrNull(1) ?: return null
    val local = equipos.firstOrNull { it.local } ?: equipos.firstOrNull() ?: return null
    if (visitante.nombre.isBlank() || local.nombre.isBlank()) return null

    val status = competencia.optJSONObject("status")
        ?.optJSONObject("type")
    val estado = status?.optString("state").orEmpty()
    val detalle = status?.let {
        it.optString("shortDetail").takeIf(String::isNotBlank)
            ?: it.optString("detail").takeIf(String::isNotBlank)
            ?: it.optString("description")
    }.orEmpty()
    val venue = competencia.optJSONObject("venue")
        ?.optString("fullName")
        .orEmpty()
    val metricas = metricasEvento(fuente.deporte, estado, visitante, local)

    return EventoDeportivo(
        id = "${fuente.ruta}:${evento.optString("id")}",
        deporte = fuente.deporte,
        liga = liga,
        inicio = parsearFechaEvento(evento.optString("date")),
        estado = estado,
        detalleEstado = detalle,
        sede = venue,
        visitante = visitante,
        local = local,
        metricas = metricas
    )
}

private fun parsearEquipo(equipoJson: JSONObject): EquipoDeportivo {
    val team = equipoJson.optJSONObject("team") ?: JSONObject()
    val metricas = linkedMapOf<String, String>()
    val stats = equipoJson.optJSONArray("statistics")
    if (stats != null) {
        for (index in 0 until stats.length()) {
            val stat = stats.optJSONObject(index) ?: continue
            val key = stat.optString("name")
            val value = stat.optString("displayValue")
            if (key.isNotBlank() && value.isNotBlank()) metricas[key] = value
        }
    }
    val recordes = equipoJson.optJSONArray("records")
    val recorde = recordes?.let { lista ->
        (0 until lista.length())
            .mapNotNull { lista.optJSONObject(it) }
            .firstOrNull {
                it.optString("type") == "total" || it.optString("name") == "overall"
            }
            ?.optString("summary")
            ?.takeIf(String::isNotBlank)
    }.orEmpty()
    return EquipoDeportivo(
        nombre = team.optString("displayName")
            .takeIf(String::isNotBlank)
            ?: team.optString("name"),
        sigla = team.optString("abbreviation"),
        logo = team.optString("logo"),
        marcador = equipoJson.optString("score").takeIf(String::isNotBlank) ?: "-",
        recorde = recorde,
        local = equipoJson.optString("homeAway") == "home",
        metricas = metricas
    )
}

private fun metricasEvento(
    deporte: String,
    estado: String,
    visitante: EquipoDeportivo,
    local: EquipoDeportivo
): List<MetricaDeportiva> {
    val candidatas = when (deporte) {
        "soccer" -> listOf("possessionPct", "shotsOnTarget", "totalShots", "wonCorners")
        "basketball" -> if (estado == "pre") {
            listOf("avgPoints", "avgRebounds", "avgAssists")
        } else {
            listOf("points", "rebounds", "assists")
        }
        "football" -> listOf("totalYards", "passingYards", "rushingYards", "firstDowns")
        "baseball" -> listOf("hits", "runs", "errors", "homeRuns")
        "hockey" -> listOf("shots", "shotsOnGoal", "goals", "powerPlayGoals")
        else -> emptyList()
    }
    val obtenidas = candidatas.mapNotNull { clave ->
        val valorVisitante = visitante.metricas[clave] ?: return@mapNotNull null
        val valorLocal = local.metricas[clave] ?: return@mapNotNull null
        MetricaDeportiva(clave, valorVisitante, valorLocal)
    }.take(3)
    if (obtenidas.isNotEmpty()) return obtenidas
    return if (visitante.recorde.isNotBlank() && local.recorde.isNotBlank()) {
        listOf(MetricaDeportiva("record", visitante.recorde, local.recorde))
    } else {
        emptyList()
    }
}

private fun parsearFechaEvento(valor: String): Long? {
    if (valor.isBlank()) return null
    return try {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(valor)?.time
    } catch (_: ParseException) {
        null
    }
}
