package com.alalam.tv

import android.content.Context
import android.system.Os
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val PLAYLIST_REFRESH_INTERVAL_MS = 86_400_000L
internal const val PLAYLIST_REFRESH_WORK_NAME = "al_alam_playlist_refresh"

internal data class FuenteLista(
    val nombre: String,
    val url: String,
    val id: String = url
)

internal val FUENTES_IPTV = listOf(
    FuenteLista("IPTV-org", "https://iptv-org.github.io/iptv/index.country.m3u", "iptv-org"),
    FuenteLista("TDTChannels", "https://www.tdtchannels.com/lists/tv.m3u", "tdtchannels"),
    FuenteLista("M3U.cl", "https://www.m3u.cl/lista/total.m3u", "m3ucl")
)

internal data class ListaCacheada(
    val archivo: File,
    val baseUrl: String,
    val actualizadaEn: Long
)

internal object PlaylistCache {
    private const val PREFERENCIAS = "playlist_cache_metadata"

    private fun preferencias(context: Context) =
        context.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)

    private fun archivo(context: Context, fuente: FuenteLista) =
        File(context.filesDir, "${fuente.id}.m3u")

    private fun claveActualizacion(fuente: FuenteLista) = "last_success_${fuente.id}"
    private fun claveBaseUrl(fuente: FuenteLista) = "base_url_${fuente.id}"

    fun ultimaActualizacion(context: Context, fuente: FuenteLista): Long =
        preferencias(context).getLong(claveActualizacion(fuente), 0L)

    suspend fun cargarCache(
        context: Context,
        fuente: FuenteLista
    ): ListaCacheada? = withContext(Dispatchers.IO) {
        val archivo = archivo(context, fuente)
        if (!archivo.isFile || !contieneExtinf(archivo)) return@withContext null
        val prefs = preferencias(context)
        ListaCacheada(
            archivo = archivo,
            baseUrl = prefs.getString(claveBaseUrl(fuente), fuente.url) ?: fuente.url,
            actualizadaEn = prefs.getLong(claveActualizacion(fuente), 0L)
        )
    }

    suspend fun estaVencida(
        context: Context,
        fuente: FuenteLista,
        ahora: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        val ultima = preferencias(context).getLong(claveActualizacion(fuente), 0L)
        ultima <= 0L || ahora - ultima >= PLAYLIST_REFRESH_INTERVAL_MS
    }

    suspend fun actualizar(
        context: Context,
        fuente: FuenteLista
    ): Long = withContext(Dispatchers.IO) {
        val destino = archivo(context, fuente)
        val temporal = File(
            context.filesDir,
            "${fuente.id}.${UUID.randomUUID()}.m3u.tmp"
        )
        val conexion = URL(fuente.url).openConnection() as HttpURLConnection
        conexion.connectTimeout = 30_000
        conexion.readTimeout = 45_000
        conexion.instanceFollowRedirects = true
        conexion.setRequestProperty("User-Agent", "AlAlamTV/1.0")
        conexion.setRequestProperty("Accept", "audio/x-mpegurl, application/vnd.apple.mpegurl, */*")

        try {
            val statusCode = conexion.responseCode
            if (statusCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Playlist ${fuente.id} returned HTTP $statusCode")
            }

            conexion.inputStream.use { input ->
                FileOutputStream(temporal, false).use { output -> input.copyTo(output) }
            }
            if (!contieneExtinf(temporal)) {
                throw IOException("Playlist ${fuente.id} has no #EXTINF entries")
            }

            Os.rename(temporal.absolutePath, destino.absolutePath)
            val ahora = System.currentTimeMillis()
            val guardado = preferencias(context).edit()
                .putLong(claveActualizacion(fuente), ahora)
                .putString(claveBaseUrl(fuente), conexion.url.toString())
                .commit()
            if (!guardado) {
                Log.e("AlAlamTV", "Could not persist update metadata for ${fuente.id}")
            }
            ahora
        } finally {
            conexion.disconnect()
            if (temporal.exists() && !temporal.delete()) {
                Log.w("AlAlamTV", "Could not remove temporary playlist file ${temporal.name}")
            }
        }
    }

    private fun contieneExtinf(archivo: File): Boolean =
        archivo.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.any { it.trimStart().startsWith("#EXTINF", ignoreCase = true) }
        }
}

internal fun programarActualizacionPeriodica(context: Context) {
    val request = PeriodicWorkRequestBuilder<PlaylistRefreshWorker>(
        PLAYLIST_REFRESH_INTERVAL_MS,
        TimeUnit.MILLISECONDS
    )
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        )
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        PLAYLIST_REFRESH_WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        request
    )
}

class PlaylistRefreshWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        var fallos = 0
        for (fuente in FUENTES_IPTV) {
            try {
                PlaylistCache.actualizar(applicationContext, fuente)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("AlAlamTV", "Automatic playlist refresh failed for ${fuente.id}", error)
                fallos++
            }
        }
        return if (fallos == 0) Result.success() else Result.retry()
    }
}
