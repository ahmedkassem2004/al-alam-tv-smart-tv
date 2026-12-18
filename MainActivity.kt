package com.alalam.tv

import android.net.Uri
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.media.MediaPlayer
import android.net.wifi.WifiManager
import android.util.Log
import android.util.Xml
import android.view.WindowManager
import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import android.speech.RecognizerIntent
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.File
import java.io.BufferedInputStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.net.URLDecoder
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream

// ==========================================
// PALETA BLANCO Y ROJO (AL ALAM TV)
// ==========================================
private val RojoPrincipal = Color(0xFFD21F32)
private val RojoIntenso = Color(0xFFAA1728)
private val BlancoPuro = Color(0xFFFFFFFF)
private val FondoPrincipal = Color(0xFF090D14)
private val BlancoSuave = Color(0xFF121925)
private val RojoSuaveFondo = Color(0xFF30151C)
private val BordeRojoClaro = Color(0xFF5C2932)
private val BordeSutil = Color(0xFF283243)
private val GrisTexto = Color(0xFFA8B1C2)
private const val FAVORITOS_PREFERENCIAS = "al_alam_tv_favorites"
private const val FAVORITOS_CLAVES = "channel_urls"
internal const val PLAYER_DEFAULT_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
private const val PLAYER_MAX_ALTERNATIVE_STREAMS = 3
private val EPG_FALLBACK_URLS = listOf(
    "https://www.tdtchannels.com/epg/TV.xml.gz",
    "https://epg.kanya.io/us/guide.xml.gz",
    "https://broadcastatlas.com/guide.xml.gz"
)

private data class CanalesAgrupados(
    val total: Int = 0,
    val grupos: List<Pair<String, List<Int>>> = emptyList(),
    val paises: List<String> = emptyList()
)

// ==========================================
// 1. MODELO DE DATOS
// ==========================================
data class Canal(
    val nombre: String,
    val grupo: String,
    val logo: String,
    val url: String,
    val pais: String = "",
    val epgId: String = "",
    val epgName: String = "",
    val userAgent: String = "",
    val referer: String = "",
    val requestHeaders: Map<String, String> = emptyMap()
)

private data class ClaveFuenteCanal(
    val url: String,
    val userAgent: String,
    val referer: String,
    val headers: Map<String, String>
)

private fun claveFuenteCanal(canal: Canal) = ClaveFuenteCanal(
    url = canal.url,
    userAgent = canal.userAgent,
    referer = canal.referer,
    headers = canal.requestHeaders
)

private fun esMismaEmision(canal: Canal, candidato: Canal): Boolean {
    val idCanal = normalizarIdentificadorEpg(canal.epgId)
    val idCandidato = normalizarIdentificadorEpg(candidato.epgId)
    if (idCanal.isNotBlank() && idCandidato.isNotBlank()) {
        return idCanal == idCandidato
    }

    val nombresCanal = setOf(canal.nombre, canal.epgName)
        .map(::normalizarIdentificadorEpg)
        .filter(String::isNotBlank)
        .toSet()
    val nombresCandidato = setOf(candidato.nombre, candidato.epgName)
        .map(::normalizarIdentificadorEpg)
        .filter(String::isNotBlank)
        .toSet()
    val mismoPais = canal.pais.equals(candidato.pais, ignoreCase = true)
    return mismoPais && nombresCanal.intersect(nombresCandidato).isNotEmpty()
}

private data class ProgramaEpg(
    val titulo: String,
    val inicio: String,
    val fin: String
)

private data class ProgramacionEpg(
    val actual: ProgramaEpg? = null,
    val siguiente: ProgramaEpg? = null
)

private data class ListaM3u(
    val canales: List<Canal>,
    val epgUrls: List<String>
)

private val CODIGOS_PAIS = Locale.getISOCountries().toSet()
private val CODIGOS_POR_NOMBRE_PAIS by lazy {
    buildMap {
        CODIGOS_PAIS.forEach { codigo ->
            put(Locale("", codigo).getDisplayCountry(Locale.ENGLISH).normalizarPais(), codigo)
            put(Locale("", codigo).getDisplayCountry(Locale.getDefault()).normalizarPais(), codigo)
        }
        put("UK", "GB")
        put("USA", "US")
        put("UNITEDSTATESOFAMERICA", "US")
        put("SOUTH KOREA".normalizarPais(), "KR")
        put("RUSSIA", "RU")
        put("BOLIVIA", "BO")
        put("VENEZUELA", "VE")
    }
}

private fun String.normalizarPais(): String =
    uppercase(Locale.ROOT).filter(Char::isLetterOrDigit)

private fun codigoPais(valor: String): String? {
    val nombre = valor.trim().substringBefore(',').substringBefore(';')
        .substringBefore('|').normalizarPais()
    if (nombre.length == 2 && nombre in CODIGOS_PAIS) return nombre
    return CODIGOS_POR_NOMBRE_PAIS[nombre]
}

private fun nombrePais(codigo: String): String =
    Locale("", codigo).getDisplayCountry(Locale.getDefault()).ifBlank { codigo }

private fun paisPredeterminadoDeLista(url: String): String =
    when {
        url.contains("tdtchannels.com", ignoreCase = true) -> "ES"
        url.contains("m3u.cl", ignoreCase = true) -> "CL"
        else -> ""
    }

// ==========================================
// 2. ACTIVIDAD PRINCIPAL
// ==========================================
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        programarActualizacionPeriodica(applicationContext)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = RojoPrincipal,
                    onPrimary = BlancoPuro,
                    background = FondoPrincipal,
                    onBackground = BlancoPuro,
                    surface = BlancoSuave,
                    onSurface = BlancoPuro
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape
                ) {
                    AppConPantallaInicial()
                }
            }
        }
    }
}

@Composable
private fun AppConPantallaInicial() {
    var mostrarPantallaInicial by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(2_750)
        mostrarPantallaInicial = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AlAlamTvApp()
        if (mostrarPantallaInicial) {
            PantallaInicial()
        }
    }
}

@Composable
private fun PantallaInicial() {
    val progresoMarco = remember { Animatable(0f) }
    var logoVisible by remember { mutableStateOf(false) }
    val logoAlpha by animateFloatAsState(
        targetValue = if (logoVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 900),
        label = "splashLogoAlpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (logoVisible) 1f else 0.94f,
        animationSpec = tween(durationMillis = 900),
        label = "splashLogoScale"
    )

    LaunchedEffect(Unit) {
        delay(850)
        progresoMarco.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850)
        )
        delay(100)
        logoVisible = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RojoPrincipal),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(248.dp)) {
            val inset = 2.dp.toPx()
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(
                            left = inset,
                            top = inset,
                            right = size.width - inset,
                            bottom = size.height - inset
                        ),
                        cornerRadius = CornerRadius(22.dp.toPx())
                    )
                )
            }
            val pathMeasure = PathMeasure().apply {
                setPath(path, forceClosed = false)
            }
            val visiblePath = Path()
            pathMeasure.getSegment(
                startDistance = 0f,
                stopDistance = pathMeasure.length * progresoMarco.value,
                destination = visiblePath,
                startWithMoveTo = true
            )
            drawPath(
                path = visiblePath,
                color = BlancoPuro.copy(alpha = 1f - logoAlpha),
                style = Stroke(width = 3.dp.toPx())
            )
        }
        Image(
            painter = painterResource(R.drawable.al_alam_logo),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(176.dp)
                .graphicsLayer {
                    alpha = logoAlpha
                    scaleX = logoScale
                    scaleY = logoScale
                }
        )
    }
}

// ==========================================
// 3. ESTADO PRINCIPAL Y NAVEGACIÓN
// ==========================================
@Composable
fun AlAlamTvApp() {
    val context = LocalContext.current
    val activity = context as? AppCompatActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val preferenciasFavoritos = remember(context) {
        context.getSharedPreferences(
            FAVORITOS_PREFERENCIAS,
            android.content.Context.MODE_PRIVATE
        )
    }
    var favoritos by remember(preferenciasFavoritos) {
        mutableStateOf(
            preferenciasFavoritos.getStringSet(FAVORITOS_CLAVES, emptySet())
                .orEmpty()
                .toSet()
        )
    }
    val fuentesBase = FUENTES_IPTV
    val fuentes = fuentesBase
    var fuenteSeleccionada by remember { mutableStateOf(fuentesBase.first()) }
    var canales by remember { mutableStateOf<List<Canal>>(emptyList()) }
    var epgUrls by remember { mutableStateOf<List<String>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var errorMensaje by remember { mutableStateOf<String?>(null) }
    var canalActual by remember { mutableStateOf<Canal?>(null) }
    var filtroBusqueda by rememberSaveable { mutableStateOf("") }
    var paisSeleccionado by rememberSaveable { mutableStateOf("ALL") }
    var intentoCarga by remember { mutableIntStateOf(0) }
    var ultimoReintentoProcesado by remember { mutableIntStateOf(0) }
    var fechasActualizacion by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var fuentesActualizando by remember { mutableStateOf<Set<String>>(emptySet()) }
    var erroresActualizacion by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var mostrarConfiguracion by rememberSaveable { mutableStateOf(false) }
    var mostrarAlAlamSports by rememberSaveable { mutableStateOf(false) }
    var reanudarTrasDeportes by remember { mutableStateOf(false) }
    var pantallaCompleta by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(activity, pantallaCompleta) {
        val window = activity?.window
        val controller = window?.let {
            WindowInsetsControllerCompat(it, it.decorView)
        }
        val orientacionAnterior = activity?.requestedOrientation
        val comportamientoBarrasAnterior = controller?.systemBarsBehavior

        if (pantallaCompleta) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            if (pantallaCompleta) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                if (comportamientoBarrasAnterior != null) {
                    controller?.systemBarsBehavior = comportamientoBarrasAnterior
                }
                if (orientacionAnterior != null) {
                    activity?.requestedOrientation = orientacionAnterior
                }
            }
        }
    }
    var sonidoCargaIniciado by rememberSaveable { mutableStateOf(false) }
    var reproductorSonidoCarga by remember { mutableStateOf<MediaPlayer?>(null) }
    var reproductor by remember { mutableStateOf<VlcPlayback?>(null) }
    var errorReproduccion by remember { mutableStateOf<String?>(null) }
    var reintentoPermitido by remember { mutableStateOf(true) }
    var cargandoReproduccion by remember { mutableStateOf(false) }
    var programacionEpg by remember { mutableStateOf(ProgramacionEpg()) }
    var cargandoEpg by remember { mutableStateOf(false) }
    var intentoReproduccion by remember { mutableIntStateOf(0) }
    var fuentesAlternativas by remember { mutableStateOf<List<Canal>>(emptyList()) }
    var fuentesIntentadas by remember { mutableStateOf<Set<ClaveFuenteCanal>>(emptySet()) }
    var buscandoAlternativa by remember { mutableStateOf(false) }
    var usarDecodificacionSoftware by remember { mutableStateOf(false) }
    val errorActual by rememberUpdatedState(errorReproduccion)

    fun alternarFavorito(canal: Canal) {
        val nuevosFavoritos = if (canal.url in favoritos) {
            favoritos - canal.url
        } else {
            favoritos + canal.url
        }
        favoritos = nuevosFavoritos
        preferenciasFavoritos.edit()
            .putStringSet(FAVORITOS_CLAVES, nuevosFavoritos)
            .apply()
    }

    fun seleccionarCanal(canal: Canal) {
        val claveSeleccionada = claveFuenteCanal(canal)
        fuentesAlternativas = canales.asSequence()
            .filter { alternativa ->
                esMismaEmision(canal, alternativa) &&
                    claveFuenteCanal(alternativa) != claveSeleccionada
            }
            .distinctBy(::claveFuenteCanal)
            .take(PLAYER_MAX_ALTERNATIVE_STREAMS)
            .toList()
        fuentesIntentadas = setOf(claveSeleccionada)
        buscandoAlternativa = false
        usarDecodificacionSoftware = false
        canalActual = canal
    }

    fun intentarFuenteAlternativa(): Boolean {
        val siguiente = fuentesAlternativas.firstOrNull {
            claveFuenteCanal(it) !in fuentesIntentadas
        } ?: run {
            buscandoAlternativa = false
            return false
        }
        fuentesIntentadas = fuentesIntentadas + claveFuenteCanal(siguiente)
        buscandoAlternativa = true
        usarDecodificacionSoftware = false
        canalActual = siguiente
        return true
    }

    fun reintentarReproduccion() {
        canalActual?.let { canal ->
            fuentesIntentadas = setOf(claveFuenteCanal(canal))
            buscandoAlternativa = false
        }
        usarDecodificacionSoftware = false
        intentoReproduccion++
    }

    val intentarFuenteAlternativaActual by rememberUpdatedState {
        intentarFuenteAlternativa()
    }

    LaunchedEffect(Unit) {
        if (!sonidoCargaIniciado) {
            sonidoCargaIniciado = true
            delay(950)
            val player = MediaPlayer.create(context, R.raw.loading_startup)
            if (player == null) {
                Log.w("AlAlamTV", "Could not create the loading sound player")
            } else {
                reproductorSonidoCarga = player
                player.setOnCompletionListener {
                    it.release()
                    if (reproductorSonidoCarga === it) reproductorSonidoCarga = null
                }
                player.setOnErrorListener { failedPlayer, what, extra ->
                    Log.e("AlAlamTV", "Loading sound failed: $what/$extra")
                    failedPlayer.release()
                    if (reproductorSonidoCarga === failedPlayer) reproductorSonidoCarga = null
                    true
                }
                try {
                    player.start()
                } catch (e: IllegalStateException) {
                    Log.e("AlAlamTV", "Could not start the loading sound", e)
                    player.release()
                    reproductorSonidoCarga = null
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            reproductorSonidoCarga?.release()
            reproductorSonidoCarga = null
        }
    }

    LaunchedEffect(fuenteSeleccionada.id, intentoCarga) {
        val fuente = fuentes.firstOrNull { it.id == fuenteSeleccionada.id } ?: fuentesBase.first()
        fuenteSeleccionada = fuente
        errorMensaje = null
        val forzarActualizacion = intentoCarga != ultimoReintentoProcesado
        ultimoReintentoProcesado = intentoCarga

        var cacheDisponible = false
        suspend fun cargarCache(fuenteCache: FuenteLista): Boolean {
            return try {
                val cache = PlaylistCache.cargarCache(context, fuenteCache) ?: return false
                val lista = parsearM3uCacheada(cache, fuenteCache)
                if (lista.canales.isEmpty()) return false
                canales = lista.canales
                epgUrls = lista.epgUrls
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AlAlamTV", "Could not parse cached playlist ${fuenteCache.id}", e)
                false
            }
        }

        try {
            cacheDisponible = cargarCache(fuente)
            if (cacheDisponible) {
                cargando = false
            }

            if (!cacheDisponible) {
                canales = emptyList()
                epgUrls = emptyList()
                cargando = true
            }

            val cacheVencida = PlaylistCache.estaVencida(context, fuente)
            if (cacheDisponible && (forzarActualizacion || cacheVencida)) {
                try {
                    PlaylistCache.actualizar(context, fuente)
                    if (!cargarCache(fuente)) {
                        throw IOException("Updated playlist contains no playable channels")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("AlAlamTV", "Could not refresh playlist ${fuente.id}", e)
                }
            }

            if (!cacheDisponible) {
                cargando = true
                val candidatas = (listOf(fuente) + fuentes)
                    .distinctBy { it.id }
                for (candidata in candidatas) {
                    try {
                        PlaylistCache.actualizar(context, candidata)
                        if (!cargarCache(candidata)) {
                            throw IOException("Updated playlist contains no playable channels")
                        }
                        cacheDisponible = true
                        fuenteSeleccionada = candidata
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("AlAlamTV", "Could not load playlist ${candidata.id}", e)
                    }
                }
            }

            if (!cacheDisponible && errorMensaje == null) {
                errorMensaje = context.getString(R.string.load_error, fuente.nombre)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AlAlamTV", "Could not load cached playlist ${fuente.id}", e)
            if (canales.isEmpty()) {
                errorMensaje = context.getString(R.string.load_error, fuente.nombre)
            }
        } finally {
            cargando = false
            fechasActualizacion = withContext(Dispatchers.IO) {
                fuentes.associate { it.id to PlaylistCache.ultimaActualizacion(context, it) }
            }
        }
    }

    LaunchedEffect(Unit) {
        fechasActualizacion = withContext(Dispatchers.IO) {
            fuentes.associate { it.id to PlaylistCache.ultimaActualizacion(context, it) }
        }
    }

    fun actualizarFuenteManualmente(fuente: FuenteLista) {
        if (fuente.id in fuentesActualizando) return
        fuentesActualizando = fuentesActualizando + fuente.id
        erroresActualizacion = erroresActualizacion - fuente.id
        scope.launch {
            try {
                val timestamp = PlaylistCache.actualizar(context, fuente)
                fechasActualizacion = fechasActualizacion + (fuente.id to timestamp)
                if (fuente.id == fuenteSeleccionada.id) {
                    val cache = PlaylistCache.cargarCache(context, fuente)
                        ?: throw IOException("Updated playlist cache is invalid")
                    val lista = parsearM3uCacheada(cache, fuente)
                    if (lista.canales.isEmpty()) {
                        throw IOException("Updated playlist contains no playable channels")
                    }
                    canales = lista.canales
                    epgUrls = lista.epgUrls
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AlAlamTV", "Manual playlist refresh failed for ${fuente.id}", e)
                erroresActualizacion = erroresActualizacion +
                    (fuente.id to context.getString(R.string.cache_update_failed))
            } finally {
                fuentesActualizando = fuentesActualizando - fuente.id
            }
        }
    }

    DisposableEffect(
        canalActual?.url,
        canalActual?.userAgent,
        canalActual?.referer,
        canalActual?.requestHeaders,
        intentoReproduccion,
        usarDecodificacionSoftware
    ) {
        var player: VlcPlayback? = null
        var multicastLock: WifiManager.MulticastLock? = null
        val canal = canalActual
        errorReproduccion = null
        reintentoPermitido = true
        cargandoReproduccion = canal != null

        if (canal != null) {
            try {
                val nuevoPlayer = VlcPlayback(
                    context = context.applicationContext,
                    canal = canal,
                    forceSoftwareDecoding = usarDecodificacionSoftware,
                    onLoadingChanged = { cargando ->
                        cargandoReproduccion = cargando
                        if (!cargando) buscandoAlternativa = false
                    },
                    onPlaybackError = {
                        cargandoReproduccion = false
                        buscandoAlternativa = false
                        if (!usarDecodificacionSoftware) {
                            Log.w(
                                "AlAlamTV",
                                "VLC hardware decoding failed for ${canal.nombre}; retrying with software decoding"
                            )
                            usarDecodificacionSoftware = true
                            cargandoReproduccion = true
                            errorReproduccion = null
                        } else if (intentarFuenteAlternativaActual()) {
                            Log.w(
                                "AlAlamTV",
                                "VLC playback failed for ${canal.nombre}; trying a configured alternative"
                            )
                            cargandoReproduccion = true
                            errorReproduccion = null
                        } else {
                            Log.e("AlAlamTV", "VLC playback failed for ${canal.nombre}")
                            reintentoPermitido = true
                            errorReproduccion = context.getString(
                                R.string.player_error,
                                "VLC"
                            )
                        }
                    }
                )
                player = nuevoPlayer
                reproductor = nuevoPlayer
                if (esUdpMulticast(Uri.parse(canal.url))) {
                    val wifiManager = context.applicationContext
                        .getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    if (wifiManager != null) {
                        multicastLock = wifiManager
                            .createMulticastLock("AlAlamTV:udp-multicast")
                            .apply {
                                setReferenceCounted(false)
                                acquire()
                            }
                    }
                }
                nuevoPlayer.playWhenReady = true
            } catch (error: Exception) {
                Log.e("AlAlamTV", "Could not initialize VLC playback for ${canal.url}", error)
                player?.release()
                if (!usarDecodificacionSoftware && error is UnsupportedOperationException) {
                    Log.w(
                        "AlAlamTV",
                        "VLC hardware decoder is unsupported for ${canal.nombre}; retrying with software decoding",
                        error
                    )
                    usarDecodificacionSoftware = true
                    cargandoReproduccion = true
                    errorReproduccion = null
                } else if (intentarFuenteAlternativaActual()) {
                    cargandoReproduccion = true
                    errorReproduccion = null
                } else {
                    cargandoReproduccion = false
                    errorReproduccion = context.getString(
                        R.string.player_error,
                        error.message ?: error.javaClass.simpleName
                    )
                }
            }
        } else {
            reproductor = null
            cargandoReproduccion = false
            errorReproduccion = null
        }

        onDispose {
            player?.release()
            if (reproductor === player) reproductor = null
            multicastLock?.let { lock ->
                if (lock.isHeld) lock.release()
            }
        }
    }

    DisposableEffect(lifecycleOwner, reproductor, canalActual?.url) {
        val player = reproductor
        var reanudarAlVolver = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    reanudarAlVolver = player?.playWhenReady == true && errorActual == null
                    player?.playWhenReady = false
                    player?.stop()
                }
                Lifecycle.Event.ON_START -> {
                    if (reanudarAlVolver && player?.hasMedia == true) {
                        reanudarAlVolver = false
                        player.playWhenReady = true
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(canalActual?.url, epgUrls) {
        val canal = canalActual
        if (canal == null) {
            programacionEpg = ProgramacionEpg()
            cargandoEpg = false
            return@LaunchedEffect
        }

        cargandoEpg = true
        programacionEpg = ProgramacionEpg()
        try {
            programacionEpg = cargarProgramacionEpg(
                context = context,
                canal = canal,
                urls = (epgUrls + EPG_FALLBACK_URLS).distinct()
            )
            cargandoEpg = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AlAlamTV", "Could not load EPG for ${canal.nombre}", e)
            cargandoEpg = false
        }
    }

    fun cambiarCanal(direccion: Int) {
        if (canales.isEmpty()) return
        val indiceActual = canales.indexOfFirst {
            it.url == canalActual?.url && it.nombre == canalActual?.nombre
        }
        val indiceSiguiente = if (indiceActual < 0) {
            if (direccion > 0) 0 else canales.lastIndex
        } else {
            (indiceActual + direccion + canales.size) % canales.size
        }
        seleccionarCanal(canales[indiceSiguiente])
    }

    fun abrirAlAlamSports() {
        reanudarTrasDeportes = reproductor?.playWhenReady == true
        reproductor?.playWhenReady = false
        mostrarAlAlamSports = true
    }

    fun cerrarAlAlamSports() {
        mostrarAlAlamSports = false
        if (reanudarTrasDeportes) reproductor?.playWhenReady = true
        reanudarTrasDeportes = false
    }

    if (mostrarConfiguracion) {
        BackHandler {
            mostrarConfiguracion = false
        }
        PantallaConfiguracion(
            idiomaActual = idiomaActual(),
            fuentes = fuentes,
            fuenteSeleccionada = fuenteSeleccionada,
            fechasActualizacion = fechasActualizacion,
            fuentesActualizando = fuentesActualizando,
            erroresActualizacion = erroresActualizacion,
            onIdiomaSeleccionado = { idioma ->
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(idioma))
            },
            onFuenteSeleccionada = { fuente ->
                if (fuenteSeleccionada.id != fuente.id) {
                    fuenteSeleccionada = fuente
                    filtroBusqueda = ""
                    paisSeleccionado = "ALL"
                    canalActual = null
                    fuentesAlternativas = emptyList()
                    fuentesIntentadas = emptySet()
                    buscandoAlternativa = false
                    pantallaCompleta = false
                }
            },
            onActualizarFuente = ::actualizarFuenteManualmente,
            onVolver = {
                mostrarConfiguracion = false
            }
        )
    } else if (mostrarAlAlamSports) {
        PantallaAlAlamSports(onVolver = ::cerrarAlAlamSports)
    } else if (canalActual != null && pantallaCompleta) {
        BackHandler { pantallaCompleta = false }
        VentanaReproductor(
            canal = canalActual!!,
            canales = canales,
            paisSeleccionado = paisSeleccionado,
            onPaisSeleccionado = { paisSeleccionado = it },
            player = reproductor,
            fullScreen = true,
            isLoading = cargandoReproduccion,
            error = errorReproduccion,
            retryAllowed = reintentoPermitido,
            buscandoAlternativa = buscandoAlternativa,
            epg = programacionEpg,
            epgLoading = cargandoEpg,
            onExitFullScreen = { pantallaCompleta = false },
            onOpenFullScreen = { pantallaCompleta = true },
            onRetry = ::reintentarReproduccion,
            onPreviousChannel = { cambiarCanal(-1) },
            onNextChannel = { cambiarCanal(1) },
            onSeleccionarCanal = ::seleccionarCanal
        )
    } else {
        PantallaMovil(
            fuenteSeleccionada = fuenteSeleccionada,
            canales = canales,
            cargando = cargando,
            errorMensaje = errorMensaje,
            canalActual = canalActual,
            player = reproductor,
            cargandoReproduccion = cargandoReproduccion,
            errorReproduccion = errorReproduccion,
            reintentoPermitido = reintentoPermitido,
            buscandoAlternativa = buscandoAlternativa,
            programacionEpg = programacionEpg,
            cargandoEpg = cargandoEpg,
            filtroBusqueda = filtroBusqueda,
            paisSeleccionado = paisSeleccionado,
            favoritos = favoritos,
            onAlternarFavorito = ::alternarFavorito,
            onBuscar = { filtroBusqueda = it },
            onPaisSeleccionado = { paisSeleccionado = it },
            onCanalSeleccionado = ::seleccionarCanal,
            onAbrirPantallaCompleta = { pantallaCompleta = true },
            onReintentarReproduccion = ::reintentarReproduccion,
            onCanalAnterior = { cambiarCanal(-1) },
            onCanalSiguiente = { cambiarCanal(1) },
            onMostrarConfiguracion = { mostrarConfiguracion = true },
            onAbrirAlAlamSports = ::abrirAlAlamSports,
            onReintentarCarga = { intentoCarga++ }
        )
    }
}

@Composable
private fun PantallaConfiguracion(
    idiomaActual: String,
    fuentes: List<FuenteLista>,
    fuenteSeleccionada: FuenteLista,
    fechasActualizacion: Map<String, Long>,
    fuentesActualizando: Set<String>,
    erroresActualizacion: Map<String, String>,
    onIdiomaSeleccionado: (String) -> Unit,
    onFuenteSeleccionada: (FuenteLista) -> Unit,
    onActualizarFuente: (FuenteLista) -> Unit,
    onVolver: () -> Unit
) {
    val context = LocalContext.current
    val anchoPantalla = LocalConfiguration.current.screenWidthDp
    val idiomas = remember {
        listOf(
            "ar" to R.string.language_arabic,
            "en" to R.string.language_english,
            "es" to R.string.language_spanish,
            "pt" to R.string.language_portuguese
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
            .padding(
                horizontal = if (anchoPantalla < 600) 16.dp else 48.dp,
                vertical = if (anchoPantalla < 600) 16.dp else 28.dp
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = stringResource(R.string.settings_title),
                    color = BlancoPuro,
                    style = if (anchoPantalla < 600) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.headlineLarge
                    },
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.app_name),
                    color = GrisTexto,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Button(
                onClick = onVolver,
                modifier = Modifier.semantics {
                    contentDescription = context.getString(R.string.back_to_channels)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlancoSuave,
                    contentColor = BlancoPuro,
                )
            ) {
                Text(
                    if (anchoPantalla < 600) "‹"
                    else stringResource(R.string.back_to_channels)
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
                    .heightIn(
                        max = (LocalConfiguration.current.screenHeightDp - 140)
                            .coerceAtLeast(320)
                            .dp
                    )
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(20.dp))
                    .background(BlancoSuave)
                    .border(1.dp, BordeSutil, RoundedCornerShape(20.dp))
                    .padding(if (anchoPantalla < 600) 16.dp else 28.dp)
            ) {
                Text(
                    text = stringResource(R.string.language_label),
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    idiomas.chunked(2).forEach { fila ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            fila.forEach { (tag, nombre) ->
                                Button(
                                    onClick = { onIdiomaSeleccionado(tag) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (idiomaActual == tag) RojoPrincipal else FondoPrincipal,
                                        contentColor = BlancoPuro,
                                    )
                                ) {
                                    Text(stringResource(nombre))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.sources_label),
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    fuentes.forEach { fuente ->
                        Button(
                            onClick = { onFuenteSeleccionada(fuente) },
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (fuenteSeleccionada.id == fuente.id) RojoPrincipal else FondoPrincipal,
                                contentColor = BlancoPuro,
                            )
                        ) {
                            Text(
                                text = fuente.nombre,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.playlist_updates_title),
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                fuentes.forEach { fuente ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fuente.nombre,
                                color = BlancoPuro,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val timestamp = fechasActualizacion[fuente.id] ?: 0L
                            val ultimaActualizacion = if (timestamp > 0L) {
                                SimpleDateFormat(
                                    "dd/MM/yyyy HH:mm",
                                    Locale.getDefault()
                                ).format(Date(timestamp))
                            } else {
                                stringResource(R.string.never_updated)
                            }
                            Text(
                                text = stringResource(
                                    R.string.last_updated,
                                    ultimaActualizacion
                                ),
                                color = GrisTexto,
                                style = MaterialTheme.typography.bodySmall
                            )
                            erroresActualizacion[fuente.id]?.let { error ->
                                Text(
                                    text = error,
                                    color = RojoPrincipal,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Button(
                            onClick = { onActualizarFuente(fuente) },
                            enabled = fuente.id !in fuentesActualizando,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FondoPrincipal,
                                contentColor = BlancoPuro,
                                disabledContainerColor = FondoPrincipal,
                                disabledContentColor = GrisTexto
                            )
                        ) {
                            Text(
                                if (fuente.id in fuentesActualizando) {
                                    stringResource(R.string.updating)
                                } else {
                                    stringResource(R.string.update_now)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PantallaAlAlamSports(onVolver: () -> Unit) {
    val context = LocalContext.current
    val compacto = LocalConfiguration.current.screenWidthDp < 600
    var resultado by remember { mutableStateOf<ResultadoEventosDeportivos?>(null) }
    var cargando by remember { mutableStateOf(false) }
    var errorCarga by remember { mutableStateOf(false) }
    var solicitud by remember { mutableIntStateOf(0) }

    BackHandler(onBack = onVolver)
    LaunchedEffect(solicitud) {
        cargando = true
        try {
            val nuevoResultado = cargarEventosDeportivos()
            if (nuevoResultado.eventos.isNotEmpty() || resultado == null) {
                resultado = nuevoResultado
            }
            errorCarga = nuevoResultado.eventos.isEmpty() &&
                nuevoResultado.fuentesFallidas == nuevoResultado.fuentesConsultadas
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e("AlAlamTV", "Could not load sports scoreboards", error)
            errorCarga = true
        } finally {
            cargando = false
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SPORTS_SCORE_REFRESH_INTERVAL_MS)
            solicitud++
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compacto) 64.dp else 76.dp)
                .background(Color(0xFF101A2D))
                .padding(horizontal = if (compacto) 12.dp else 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onVolver,
                modifier = Modifier.semantics {
                    contentDescription = context.getString(R.string.back_to_channels)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlancoSuave,
                    contentColor = BlancoPuro,
                )
            ) {
                Text(
                    if (compacto) "‹"
                    else "‹  ${stringResource(R.string.back_to_channels)}"
                )
            }
            Spacer(Modifier.width(if (compacto) 10.dp else 20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sports_title),
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.sports_source),
                    color = GrisTexto,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = { solicitud++ },
                enabled = !cargando,
                modifier = Modifier.semantics {
                    contentDescription = context.getString(R.string.retry)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlancoSuave,
                    contentColor = BlancoPuro,
                    disabledContainerColor = BlancoSuave,
                    disabledContentColor = GrisTexto
                )
            ) {
                Text("⟳  ${stringResource(R.string.retry)}")
            }
        }

        when {
            cargando && resultado == null -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = RojoPrincipal)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.sports_loading),
                        color = BlancoPuro,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            errorCarga && resultado?.eventos.orEmpty().isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.sports_error),
                        color = BlancoPuro,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { solicitud++ }) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            else -> {
                val grupos = resultado?.eventos.orEmpty().groupBy(EventoDeportivo::liga)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = if (compacto) 12.dp else 24.dp,
                        vertical = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (cargando) {
                        item {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = RojoPrincipal
                            )
                        }
                    }
                    if (resultado != null &&
                        (errorCarga || resultado?.fuentesFallidas?.let { it > 0 } == true)
                    ) {
                        item {
                            Text(
                                text = if (errorCarga) {
                                    stringResource(R.string.sports_error)
                                } else {
                                    stringResource(R.string.sports_partial)
                                },
                                color = GrisTexto,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (grupos.isEmpty()) {
                        item {
                            Text(
                                text = if (errorCarga) {
                                    stringResource(R.string.sports_error)
                                } else {
                                    stringResource(R.string.sports_empty)
                                },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                color = GrisTexto,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    grupos.forEach { (liga, eventos) ->
                        item(key = liga) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = liga,
                                    color = BlancoPuro,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                eventos.forEach { evento ->
                                    TarjetaMarcadorDeportivo(evento)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaMarcadorDeportivo(evento: EventoDeportivo) {
    val estado = when (evento.estado) {
        "in" -> evento.detalleEstado.takeIf(String::isNotBlank)?.let {
            "${stringResource(R.string.sports_live)} · $it"
        } ?: stringResource(R.string.sports_live)
        "post" -> stringResource(R.string.sports_final)
        "pre" -> stringResource(R.string.sports_scheduled)
        else -> evento.detalleEstado.ifBlank { stringResource(R.string.sports_scheduled) }
    }
    val hora = remember(evento.inicio) {
        evento.inicio?.let {
            SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault()).format(Date(it))
        }.orEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BlancoSuave)
            .border(1.dp, BordeSutil, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = evento.sede.ifBlank { evento.deporte.replaceFirstChar { it.uppercase() } },
                color = GrisTexto,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (evento.estado == "pre" && hora.isNotBlank()) hora else estado,
                color = if (evento.estado == "in") RojoPrincipal else GrisTexto,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
        HorizontalDivider(color = BordeSutil)
        EquipoMarcadorDeportivo(evento.visitante)
        EquipoMarcadorDeportivo(evento.local)
        if (evento.metricas.isNotEmpty()) {
            HorizontalDivider(color = BordeSutil)
            evento.metricas.forEach { metrica ->
                Text(
                    text = "${metrica.visitante}  •  ${metrica.clave}  •  ${metrica.local}",
                    color = GrisTexto,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        } else if (evento.estado != "pre" && evento.detalleEstado.isNotBlank()) {
            Text(
                text = evento.detalleEstado,
                color = GrisTexto,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EquipoMarcadorDeportivo(equipo: EquipoDeportivo) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (equipo.logo.isNotBlank()) {
            AsyncImage(
                model = equipo.logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .padding(3.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(RojoSuaveFondo),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = equipo.sigla.takeIf(String::isNotBlank)
                        ?: equipo.nombre.take(1).uppercase(Locale.getDefault()),
                    color = BlancoPuro,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = equipo.nombre,
                color = BlancoPuro,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (equipo.recorde.isNotBlank() && equipo.marcador == "-") {
                Text(
                    text = equipo.recorde,
                    color = GrisTexto,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        Text(
            text = equipo.marcador,
            color = BlancoPuro,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PantallaCarga(fuente: FuenteLista) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = RojoPrincipal,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.loading_source, fuente.nombre),
                color = BlancoPuro,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun idiomaActual(): String {
    val etiquetas = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val idioma = etiquetas.substringBefore(',').substringBefore('-')
    return idioma.ifBlank { Locale.getDefault().language }
}

// ==========================================
// 4. PANTALLA DE CANALES Y REPRODUCTOR
// ==========================================
@Composable
private fun PantallaTelevision(
    fuenteSeleccionada: FuenteLista,
    canales: List<Canal>,
    cargando: Boolean,
    errorMensaje: String?,
    intentoCarga: Int,
    filtroBusqueda: String,
    paisSeleccionado: String,
    canalActual: Canal?,
    player: VlcPlayback?,
    cargandoReproduccion: Boolean,
    errorReproduccion: String?,
    reintentoPermitido: Boolean,
    buscandoAlternativa: Boolean,
    programacionEpg: ProgramacionEpg,
    cargandoEpg: Boolean,
    favoritos: Set<String>,
    onAlternarFavorito: (Canal) -> Unit,
    onBuscar: (String) -> Unit,
    onPaisSeleccionado: (String) -> Unit,
    onCanalSeleccionado: (Canal) -> Unit,
    onAbrirPantallaCompleta: () -> Unit,
    onReintentarReproduccion: () -> Unit,
    onCanalAnterior: () -> Unit,
    onCanalSiguiente: () -> Unit,
    onSeleccionarCanalEnReproductor: (Canal) -> Unit,
    onMostrarConfiguracion: () -> Unit,
    onAbrirAlAlamSports: () -> Unit,
    onReintentarCarga: () -> Unit
) {
    val context = LocalContext.current
    val anchoPantalla = LocalConfiguration.current.screenWidthDp
    val anchoTarjeta = (anchoPantalla * 0.31f - 30f).coerceIn(220f, 520f).dp
    var soloFavoritos by rememberSaveable { mutableStateOf(false) }
    var guia by remember(canales, filtroBusqueda, paisSeleccionado) {
        mutableStateOf(CanalesAgrupados())
    }
    var filtrando by remember(canales) { mutableStateOf(false) }
    val indicesCanales = remember(guia.grupos) {
        guia.grupos.flatMap { it.second }
    }

    val reconocimientoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == android.app.Activity.RESULT_OK) {
            resultado.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.let(onBuscar)
        }
    }

    LaunchedEffect(canales, filtroBusqueda, paisSeleccionado, favoritos, soloFavoritos) {
        val consulta = filtroBusqueda.trim()
        filtrando = true
        if (consulta.isNotEmpty()) delay(120)
        guia = withContext(Dispatchers.Default) {
            val indices = canales.indices.filter { index ->
                val canal = canales[index]
                (paisSeleccionado == "ALL" || canal.pais == paisSeleccionado) &&
                    (!soloFavoritos || canal.url in favoritos) &&
                    (consulta.isEmpty() ||
                        canal.nombre.contains(consulta, ignoreCase = true) ||
                        canal.grupo.contains(consulta, ignoreCase = true))
            }
            val grupos = indices
                .groupBy { index -> canales[index].grupo.ifBlank { "Internacional" } }
                .toSortedMap()
                .map { (nombre, indicesGrupo) -> nombre to indicesGrupo }
            val paises = canales.map { it.pais }
                .filter(String::isNotBlank)
                .distinct()
                .sortedBy { nombrePais(it) }
            CanalesAgrupados(indices.size, grupos, paises)
        }
        filtrando = false
    }

    val iniciarBusquedaPorVoz: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                context.getString(R.string.voice_search_prompt)
            )
        }
        try {
            reconocimientoLauncher.launch(intent)
        } catch (error: ActivityNotFoundException) {
            Log.w("AlAlamTV", "Voice search is not available on this device", error)
            android.widget.Toast.makeText(
                context,
                R.string.voice_search_unavailable,
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .background(Color(0xFF101A2D))
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.width(220.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.al_alam_logo),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(52.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.channels_heading).uppercase(Locale.getDefault()),
                    color = BlancoPuro,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.width(520.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedTextField(
                    value = filtroBusqueda,
                    onValueChange = onBuscar,
                    placeholder = {
                        Text(stringResource(R.string.search_hint), color = GrisTexto)
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = BlancoPuro,
                        unfocusedTextColor = BlancoPuro,
                        focusedBorderColor = RojoPrincipal,
                        unfocusedBorderColor = BordeSutil,
                        focusedContainerColor = BlancoSuave,
                        unfocusedContainerColor = BlancoSuave,
                        cursorColor = RojoPrincipal
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onAbrirAlAlamSports,
                    modifier = Modifier
                        .width(112.dp)
                        .height(48.dp)
                        .semantics {
                            contentDescription = context.getString(R.string.sports_title)
                        },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlancoSuave,
                        contentColor = BlancoPuro,
                    )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⚽")
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.sports_button),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = iniciarBusquedaPorVoz,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            contentDescription = context.getString(R.string.voice_search)
                        },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlancoSuave,
                        contentColor = BlancoPuro,
                    )
                ) {
                    Text("🎙")
                }
                Spacer(Modifier.width(12.dp))
                HoraActual()
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = onMostrarConfiguracion,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            contentDescription = context.getString(R.string.settings)
                        },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlancoSuave,
                        contentColor = BlancoPuro,
                    )
                ) {
                    Text("⚙")
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(RojoPrincipal)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.35f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF101A2D))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.countries_label),
                        color = BlancoPuro,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = guia.paises.size.toString(),
                        color = GrisTexto,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height(1.dp)
                        .background(BordeSutil)
                )
                Button(
                    onClick = { onPaisSeleccionado("ALL") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (paisSeleccionado == "ALL") RojoPrincipal else Color.Transparent,
                        contentColor = BlancoPuro,
                    )
                ) {
                    Text(
                        text = stringResource(R.string.all_countries),
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = { soloFavoritos = !soloFavoritos },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (soloFavoritos) Color(0xFF24457A) else Color.Transparent,
                        contentColor = BlancoPuro,
                    )
                ) {
                    Text(
                        text = "★ ${stringResource(R.string.favorites)} (${favoritos.size})",
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(guia.paises, key = { it }) { codigoPais ->
                        Button(
                            onClick = { onPaisSeleccionado(codigoPais) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (paisSeleccionado == codigoPais) Color(0xFF24457A) else Color.Transparent,
                                contentColor = BlancoPuro,
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(24.dp)
                                        .background(if (paisSeleccionado == codigoPais) RojoPrincipal else Color.Transparent)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = nombrePais(codigoPais),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(0.34f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF152641))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.channels_heading),
                        color = BlancoPuro,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = guia.total.toString(),
                        color = GrisTexto,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height(1.dp)
                        .background(BordeSutil)
                )
                when {
                    cargando -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        PantallaCarga(fuenteSeleccionada)
                    }
                    errorMensaje != null -> Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = errorMensaje,
                            color = BlancoPuro,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onReintentarCarga,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RojoPrincipal,
                                contentColor = BlancoPuro,
                            )
                        ) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                    filtrando -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = RojoPrincipal)
                    }
                    guia.grupos.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (soloFavoritos) {
                                stringResource(R.string.favorite_channels_empty)
                            } else {
                                stringResource(R.string.no_search_results, filtroBusqueda)
                            },
                            color = GrisTexto,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(
                            items = indicesCanales,
                            key = { _, channelIndex -> "channel:$channelIndex" }
                        ) { _, channelIndex ->
                            val canal = canales[channelIndex]
                            TarjetaCanal(
                                canal = canal,
                                numero = channelIndex + 1,
                                selected = canal.url == canalActual?.url,
                                favorito = canal.url in favoritos,
                                ancho = anchoTarjeta,
                                onClick = { onCanalSeleccionado(canal) },
                                onAlternarFavorito = { onAlternarFavorito(canal) }
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(0.43f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF101A2D))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canalActual != null) {
                    VentanaReproductor(
                        canal = canalActual,
                        canales = canales,
                        paisSeleccionado = paisSeleccionado,
                        onPaisSeleccionado = onPaisSeleccionado,
                        player = player,
                        fullScreen = false,
                        isLoading = cargandoReproduccion,
                        error = errorReproduccion,
                        retryAllowed = reintentoPermitido,
                        buscandoAlternativa = buscandoAlternativa,
                        epg = programacionEpg,
                        epgLoading = cargandoEpg,
                        onExitFullScreen = {},
                        onOpenFullScreen = onAbrirPantallaCompleta,
                        onRetry = onReintentarReproduccion,
                        onPreviousChannel = onCanalAnterior,
                        onNextChannel = onCanalSiguiente,
                        onSeleccionarCanal = onSeleccionarCanalEnReproductor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.15f)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.15f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.al_alam_logo),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(112.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.live_tv_subtitle),
                            color = GrisTexto,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                PanelEpg(
                    epg = programacionEpg,
                    loading = cargandoEpg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.85f)
                )
            }
        }
    }
}

@Composable
private fun TarjetaCanal(
    canal: Canal,
    numero: Int,
    selected: Boolean,
    favorito: Boolean,
    ancho: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onAlternarFavorito: () -> Unit
) {
    var enfocada by remember(canal.url) { mutableStateOf(false) }
    val escala by animateFloatAsState(
        targetValue = if (enfocada) 1.035f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "channelCardScale"
    )
    val colorSeleccion by animateColorAsState(
        targetValue = if (selected) Color(0xFF24457A) else Color(0xFF17243A),
        animationSpec = tween(durationMillis = 180),
        label = "channelCardColor"
    )
    Card(
        onClick = onClick,
        modifier = Modifier
            .width(ancho)
            .height(66.dp)
            .onFocusChanged { enfocada = it.isFocused }
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            },
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorSeleccion,
            contentColor = BlancoPuro
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) RojoPrincipal else BordeSutil
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFF1F3F5)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = remember(canal.nombre) {
                        canal.nombre.split(Regex("\\s+"))
                            .take(2)
                            .mapNotNull(String::firstOrNull)
                            .joinToString("")
                            .uppercase(Locale.getDefault())
                            .ifBlank { numero.toString() }
                    },
                    color = Color(0xFF35465C),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (canal.logo.isNotBlank()) {
                    val context = LocalContext.current
                    val logoRequest = remember(canal.logo) {
                        ImageRequest.Builder(context)
                            .data(canal.logo)
                            .size(96, 96)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = logoRequest,
                        contentDescription = canal.nombre,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = numero.toString().padStart(2, '0'),
                color = if (selected) BlancoPuro else GrisTexto,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = canal.nombre,
                    color = BlancoPuro,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = canal.grupo.ifBlank { stringResource(R.string.channels_heading) },
                    color = GrisTexto,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            val context = LocalContext.current
            Button(
                onClick = onAlternarFavorito,
                modifier = Modifier
                    .size(40.dp)
                    .semantics {
                        contentDescription = context.getString(
                            if (favorito) R.string.remove_favorite else R.string.add_favorite
                        )
                    },
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = if (favorito) Color(0xFFFFC857) else GrisTexto,
                )
            ) {
                Text(
                    text = if (favorito) "★" else "☆",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun HoraActual() {
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val formato = remember { SimpleDateFormat("HH:mm  |  d MMM", Locale.getDefault()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            ahora = System.currentTimeMillis()
        }
    }
    Text(
        text = formato.format(Date(ahora)),
        color = GrisTexto,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1
    )
}
@Composable
private fun VentanaReproductor(
    canal: Canal,
    canales: List<Canal>,
    paisSeleccionado: String,
    onPaisSeleccionado: (String) -> Unit,
    player: VlcPlayback?,
    fullScreen: Boolean,
    isLoading: Boolean,
    error: String?,
    retryAllowed: Boolean,
    buscandoAlternativa: Boolean,
    epg: ProgramacionEpg,
    epgLoading: Boolean,
    onExitFullScreen: () -> Unit,
    onOpenFullScreen: () -> Unit,
    onRetry: () -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onSeleccionarCanal: (Canal) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var mostrarInfo by remember(canal.url, fullScreen) { mutableStateOf(true) }
    var panelListaCanales by remember(fullScreen) { mutableIntStateOf(0) }
    var modoAjusteVideo by rememberSaveable { mutableIntStateOf(2) }
    val primerCanalRequester = remember { FocusRequester() }
    val primerPaisRequester = remember { FocusRequester() }
    val playerViewActual = remember { mutableStateOf<VLCVideoLayout?>(null) }
    val paises = remember(canales) {
        canales.map { it.pais }
            .filter(String::isNotBlank)
            .distinct()
            .sortedBy(::nombrePais)
    }
    val canalesDelPais = remember(canales, paisSeleccionado) {
        canales.filter { paisSeleccionado == "ALL" || it.pais == paisSeleccionado }
    }
    val ajustesVideo = listOf(
        0 to R.string.video_fit,
        1 to R.string.video_fill,
        2 to R.string.video_zoom
    )
    val escalaVideo = when (modoAjusteVideo) {
        0 -> VlcMediaPlayer.ScaleType.SURFACE_BEST_FIT
        1 -> VlcMediaPlayer.ScaleType.SURFACE_FILL
        else -> VlcMediaPlayer.ScaleType.SURFACE_FIT_SCREEN
    }
    val nombreAjusteVideo = stringResource(
        ajustesVideo.first { it.first == modoAjusteVideo }.second
    )

    BackHandler(enabled = fullScreen && panelListaCanales != 0) {
        panelListaCanales = 0
    }

    LaunchedEffect(panelListaCanales, fullScreen, canalesDelPais) {
        when (panelListaCanales) {
            1 -> if (canalesDelPais.isNotEmpty()) primerCanalRequester.requestFocus()
            2 -> primerPaisRequester.requestFocus()
            else -> if (fullScreen) {
            playerViewActual.value?.requestFocus()
            }
        }
    }

    LaunchedEffect(canal.url, fullScreen) {
        mostrarInfo = true
        if (fullScreen) {
            delay(3_000)
            mostrarInfo = false
        }
    }

    Box(
        modifier = modifier
            .pointerInput(fullScreen, panelListaCanales, canales.isNotEmpty()) {
                if (fullScreen && panelListaCanales == 0) {
                    var desplazamiento = 0f
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, cambio -> desplazamiento += cambio },
                        onDragEnd = {
                            if (desplazamiento > 72 && canales.isNotEmpty()) {
                                panelListaCanales = 1
                            }
                            desplazamiento = 0f
                        },
                        onDragCancel = { desplazamiento = 0f }
                    )
                }
            }
            .clip(RoundedCornerShape(if (fullScreen) 0.dp else 16.dp))
            .background(Color.Black)
            .then(
                if (fullScreen) Modifier
                else Modifier.border(1.dp, BordeSutil, RoundedCornerShape(16.dp))
            )
    ) {
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).apply {
                    isFocusable = fullScreen
                    isFocusableInTouchMode = fullScreen
                    playerViewActual.value = this
                    setOnKeyListener { _, keyCode, event ->
                        if (!fullScreen || event.action != NativeKeyEvent.ACTION_DOWN) {
                            false
                        } else {
                            when (keyCode) {
                                NativeKeyEvent.KEYCODE_CHANNEL_UP,
                                NativeKeyEvent.KEYCODE_DPAD_UP -> {
                                    onNextChannel()
                                    true
                                }
                                NativeKeyEvent.KEYCODE_CHANNEL_DOWN,
                                NativeKeyEvent.KEYCODE_DPAD_DOWN -> {
                                    onPreviousChannel()
                                    true
                                }
                                NativeKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    if (canales.isNotEmpty()) panelListaCanales = 1
                                    true
                                }
                                else -> false
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                view.isFocusable = fullScreen
                view.isFocusableInTouchMode = fullScreen
                player?.attachViews(view)
                player?.setVideoScale(escalaVideo)
                playerViewActual.value = view
                view.setOnKeyListener { _, keyCode, event ->
                    if (!fullScreen || event.action != NativeKeyEvent.ACTION_DOWN) {
                        false
                    } else {
                        when (keyCode) {
                            NativeKeyEvent.KEYCODE_CHANNEL_UP,
                            NativeKeyEvent.KEYCODE_DPAD_UP -> {
                                onNextChannel()
                                true
                            }
                            NativeKeyEvent.KEYCODE_CHANNEL_DOWN,
                            NativeKeyEvent.KEYCODE_DPAD_DOWN -> {
                                onPreviousChannel()
                                true
                            }
                            NativeKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (canales.isNotEmpty()) panelListaCanales = 1
                                true
                            }
                            else -> false
                        }
                    }
                }
            }
        )

        if (isLoading && error == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = RojoPrincipal)
                if (buscandoAlternativa) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.player_trying_alternative),
                        color = BlancoPuro,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        if (error != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(FondoPrincipal.copy(alpha = 0.94f))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = error,
                    color = BlancoPuro,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                if (retryAllowed) {
                    Button(onClick = onRetry) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = fullScreen && mostrarInfo,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FondoPrincipal.copy(alpha = 0.86f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "●",
                            color = RojoPrincipal,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = canal.nombre,
                            color = BlancoPuro,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = epg.actual?.titulo
                            ?: canal.grupo.ifBlank {
                                stringResource(R.string.mobile_live_badge)
                            },
                        color = GrisTexto,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onExitFullScreen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RojoPrincipal,
                        contentColor = BlancoPuro,
                    )
                ) {
                    Text(stringResource(R.string.back_to_channels))
                }
            }
        }

        if (!fullScreen) {
            IconButton(
                onClick = onOpenFullScreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(FondoPrincipal.copy(alpha = 0.78f))
                    .semantics {
                        contentDescription = context.getString(R.string.player_fullscreen)
                    }
            ) {
                Text(
                    text = "⛶",
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        AnimatedVisibility(
            visible = fullScreen && mostrarInfo,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.78f)
                .padding(bottom = 86.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(FondoPrincipal.copy(alpha = 0.94f))
                    .border(1.dp, BordeSutil, RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    if (canal.logo.isNotBlank()) {
                        AsyncImage(
                            model = canal.logo,
                            contentDescription = canal.nombre,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                        )
                    } else {
                        Text(
                            text = canal.nombre.take(2).uppercase(Locale.getDefault()),
                            color = FondoPrincipal,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = canal.nombre,
                        color = BlancoPuro,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = canal.grupo,
                        color = GrisTexto,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (epgLoading) {
                    CircularProgressIndicator(
                        color = RojoPrincipal,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    epg.actual?.let { programa ->
                        Spacer(Modifier.width(20.dp))
                        Column(
                            modifier = Modifier.widthIn(max = 300.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = stringResource(R.string.epg_now),
                                color = RojoPrincipal,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = programa.titulo,
                                color = BlancoPuro,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.epg_time,
                                    programa.inicio,
                                    programa.fin
                                ),
                                color = GrisTexto,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                    }
        }

        if (fullScreen) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(FondoPrincipal.copy(alpha = 0.9f))
                    .border(1.dp, BordeSutil, RoundedCornerShape(18.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onExitFullScreen,
                    modifier = Modifier
                        .size(52.dp)
                        .semantics {
                            contentDescription = context.getString(R.string.fullscreen_home)
                        },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RojoPrincipal,
                        contentColor = BlancoPuro
                    )
                ) {
                    Text("⌂", style = MaterialTheme.typography.titleLarge)
                }
                Button(
                    onClick = onPreviousChannel,
                    modifier = Modifier
                        .size(52.dp)
                        .semantics {
                            contentDescription = context.getString(R.string.previous_channel)
                        },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlancoSuave,
                        contentColor = BlancoPuro
                    )
                ) {
                    Text("‹", style = MaterialTheme.typography.titleLarge)
                }
                Button(
                    onClick = {
                        panelListaCanales = if (panelListaCanales == 0) 1 else 0
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .semantics {
                            contentDescription = context.getString(R.string.open_channel_list)
                        },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RojoPrincipal,
                        contentColor = BlancoPuro
                    )
                ) {
                    Text("☰", style = MaterialTheme.typography.titleLarge)
                }
                Button(
                    onClick = {
                        val indice = ajustesVideo.indexOfFirst { it.first == modoAjusteVideo }
                        modoAjusteVideo = ajustesVideo[(indice + 1) % ajustesVideo.size].first
                    },
                    modifier = Modifier
                        .height(52.dp)
                        .widthIn(min = 60.dp)
                        .semantics {
                            contentDescription = context.getString(
                                R.string.video_resize_mode,
                                nombreAjusteVideo
                            )
                        },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlancoSuave,
                        contentColor = BlancoPuro
                    )
                ) {
                    Text(
                        text = nombreAjusteVideo,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = onNextChannel,
                    modifier = Modifier
                        .size(52.dp)
                        .semantics {
                            contentDescription = context.getString(R.string.next_channel)
                        },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlancoSuave,
                        contentColor = BlancoPuro
                    )
                ) {
                    Text("›", style = MaterialTheme.typography.titleLarge)
                }
            }
        }

        AnimatedVisibility(
            visible = fullScreen && panelListaCanales == 1 && canales.isNotEmpty(),
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
            modifier = Modifier
                .align(AbsoluteAlignment.CenterLeft)
                .fillMaxWidth(0.9f)
                .widthIn(max = 360.dp)
                .fillMaxHeight()
                .padding(start = 16.dp, top = 24.dp, bottom = 24.dp)
                .pointerInput(panelListaCanales) {
                    var desplazamiento = 0f
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, cambio -> desplazamiento += cambio },
                        onDragEnd = {
                            when {
                                desplazamiento < -72 -> panelListaCanales = 2
                                desplazamiento > 72 -> panelListaCanales = 0
                            }
                            desplazamiento = 0f
                        },
                        onDragCancel = { desplazamiento = 0f }
                    )
                }
                .onPreviewKeyEvent { evento ->
                    if (evento.type != KeyEventType.KeyDown) {
                        false
                    } else when (evento.key) {
                        Key.DirectionLeft -> {
                            panelListaCanales = 2
                            true
                        }
                        Key.DirectionRight -> {
                            panelListaCanales = 0
                            true
                        }
                        else -> false
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(FondoPrincipal.copy(alpha = 0.96f))
                    .border(1.dp, BordeSutil, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.channels_heading)}  ←",
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    itemsIndexed(
                        items = canalesDelPais,
                        key = { index, item -> "$index-${item.url}" }
                    ) { index, item ->
                        Button(
                            onClick = {
                                onSeleccionarCanal(item)
                                panelListaCanales = 0
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (index == 0) {
                                        Modifier.focusRequester(primerCanalRequester)
                                    } else {
                                        Modifier
                                    }
                                ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (
                                    item.url == canal.url && item.nombre == canal.nombre
                                ) RojoPrincipal else BlancoSuave,
                                contentColor = BlancoPuro,
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.logo.isNotBlank()) {
                                    AsyncImage(
                                        model = item.logo,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.White)
                                            .padding(4.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.nombre,
                                        color = BlancoPuro,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.grupo.isNotBlank()) {
                                        Text(
                                            text = item.grupo,
                                            color = GrisTexto,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                            }
                        }
                    }
        }
    }
}

        AnimatedVisibility(
            visible = fullScreen && panelListaCanales == 2,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier
                .align(AbsoluteAlignment.CenterLeft)
                .fillMaxWidth(0.9f)
                .widthIn(max = 360.dp)
                .fillMaxHeight()
                .padding(start = 16.dp, top = 24.dp, bottom = 24.dp)
                .pointerInput(panelListaCanales) {
                    var desplazamiento = 0f
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, cambio -> desplazamiento += cambio },
                        onDragEnd = {
                            if (desplazamiento > 72) panelListaCanales = 1
                            desplazamiento = 0f
                        },
                        onDragCancel = { desplazamiento = 0f }
                    )
                }
                .onPreviewKeyEvent { evento ->
                    if (evento.type == KeyEventType.KeyDown &&
                        evento.key == Key.DirectionRight
                    ) {
                        panelListaCanales = 1
                        true
                    } else {
                        false
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(FondoPrincipal.copy(alpha = 0.96f))
                    .border(1.dp, BordeSutil, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.countries_label)}  →",
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    val opcionesPais = listOf("ALL") + paises
                    itemsIndexed(opcionesPais) { index, codigo ->
                        val seleccionado = codigo == paisSeleccionado
                        val cantidad = if (codigo == "ALL") {
                            canales.size
                        } else {
                            canales.count { it.pais == codigo }
                        }
                        Button(
                            onClick = {
                                onPaisSeleccionado(codigo)
                                panelListaCanales = 1
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (index == 0) {
                                        Modifier.focusRequester(primerPaisRequester)
                                    } else {
                                        Modifier
                                    }
                                ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (seleccionado) RojoPrincipal else BlancoSuave,
                                contentColor = BlancoPuro
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (codigo == "ALL") {
                                        stringResource(R.string.all_countries)
                                    } else {
                                        nombrePais(codigo)
                                    },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = cantidad.toString(),
                                    color = GrisTexto,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelEpg(
    epg: ProgramacionEpg,
    loading: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(BlancoSuave)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.epg_title),
            color = BlancoPuro,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        when {
            loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = RojoPrincipal, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.epg_loading),
                    color = GrisTexto,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            epg.actual == null && epg.siguiente == null -> Text(
                text = stringResource(R.string.epg_empty),
                color = GrisTexto,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            else -> {
                epg.actual?.let {
                    ProgramaFila(stringResource(R.string.epg_now), it)
                }
                epg.siguiente?.let {
                    ProgramaFila(stringResource(R.string.epg_next), it)
                }
            }
        }
    }
}

@Composable
private fun ProgramaFila(etiqueta: String, programa: ProgramaEpg) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            color = RojoPrincipal,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(90.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = programa.titulo,
                color = BlancoPuro,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.epg_time, programa.inicio, programa.fin),
                color = GrisTexto,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private suspend fun cargarProgramacionEpg(
    context: android.content.Context,
    canal: Canal,
    urls: List<String>
): ProgramacionEpg = withContext(Dispatchers.IO) {
    val idsObjetivo = listOf(canal.epgId).filter(String::isNotBlank).toSet()
    val nombresObjetivo = listOf(canal.epgName, canal.nombre)
        .map(::normalizarIdentificadorEpg)
        .filter(String::isNotBlank)
        .toSet()

    for (url in urls) {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val cache = File(context.cacheDir, "epg_$hash.xml")
        val temporal = File(context.cacheDir, "epg_$hash.tmp")

        try {
            if (!cache.exists() || System.currentTimeMillis() - cache.lastModified() > EPG_CACHE_DURATION_MS) {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 45000
                connection.setRequestProperty("User-Agent", "AlAlamTV/1.0")
                try {
                    val responseCode = connection.responseCode
                    if (responseCode !in 200..299) {
                        throw IOException("EPG request failed with HTTP $responseCode")
                    }
                    connection.inputStream.use { input ->
                        FileOutputStream(temporal).use { output -> input.copyTo(output) }
                    }
                } finally {
                    connection.disconnect()
                }
                if (!temporal.renameTo(cache)) {
                    temporal.copyTo(cache, overwrite = true)
                    if (!temporal.delete()) {
                        Log.w("AlAlamTV", "Could not remove temporary EPG cache file: ${temporal.name}")
                    }
                }
            }

            val resultado = BufferedInputStream(FileInputStream(cache)).use { input ->
                input.mark(2)
                val first = input.read()
                val second = input.read()
                input.reset()
                val xmlStream = if (first == 0x1f && second == 0x8b) {
                    GZIPInputStream(input)
                } else {
                    input
                }
                xmlStream.use { parsearXmltv(it, idsObjetivo, nombresObjetivo) }
            }
            if (resultado.actual != null || resultado.siguiente != null) {
                return@withContext resultado
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w("AlAlamTV", "EPG source unavailable: $url", e)
        } catch (e: XmlPullParserException) {
            Log.w("AlAlamTV", "Invalid XMLTV response from $url", e)
        } catch (e: IllegalArgumentException) {
            Log.w("AlAlamTV", "Could not parse XMLTV response from $url", e)
        } finally {
            if (temporal.exists() && !temporal.delete()) {
                Log.w("AlAlamTV", "Could not remove temporary EPG file: ${temporal.name}")
            }
        }
    }

    ProgramacionEpg()
}

private const val EPG_CACHE_DURATION_MS = 12L * 60L * 60L * 1000L

private fun parsearXmltv(
    input: java.io.InputStream,
    idsObjetivo: Set<String>,
    nombresObjetivo: Set<String>
): ProgramacionEpg {
    val parser = Xml.newPullParser()
    parser.setInput(input, Charsets.UTF_8.name())

    var enPrograma = false
    var programaCoincide = false
    var inicio = 0L
    var fin = 0L
    var titulo = ""
    var programaActual: ProgramaEpg? = null
    var programaSiguiente: ProgramaEpg? = null
    var inicioActual = Long.MIN_VALUE
    var inicioSiguiente = Long.MAX_VALUE
    val ahora = System.currentTimeMillis()

    var evento = parser.eventType
    while (evento != XmlPullParser.END_DOCUMENT) {
        when (evento) {
            XmlPullParser.START_TAG -> when (parser.name) {
                "programme" -> {
                    enPrograma = true
                    val canalId = parser.getAttributeValue(null, "channel").orEmpty()
                    programaCoincide = canalId in idsObjetivo ||
                        normalizarIdentificadorEpg(canalId) in nombresObjetivo
                    inicio = parsearFechaXmltv(parser.getAttributeValue(null, "start"))
                        ?: Long.MIN_VALUE
                    fin = parsearFechaXmltv(parser.getAttributeValue(null, "stop"))
                        ?: Long.MIN_VALUE
                    titulo = ""
                }
                "title" -> if (enPrograma && programaCoincide && titulo.isBlank()) {
                    titulo = parser.nextText().trim()
                }
            }
            XmlPullParser.END_TAG -> if (parser.name == "programme") {
                if (enPrograma && programaCoincide && titulo.isNotBlank() && inicio != Long.MIN_VALUE &&
                    fin != Long.MIN_VALUE && fin > inicio
                ) {
                    val programa = ProgramaEpg(
                        titulo = titulo,
                        inicio = formatearHoraEpg(inicio),
                        fin = formatearHoraEpg(fin)
                    )
                    if (inicio <= ahora && ahora < fin && inicio > inicioActual) {
                        programaActual = programa
                        inicioActual = inicio
                    } else if (inicio > ahora && inicio < inicioSiguiente) {
                        programaSiguiente = programa
                        inicioSiguiente = inicio
                    }
                }
                enPrograma = false
                programaCoincide = false
            }
        }
        evento = parser.next()
    }
    return ProgramacionEpg(programaActual, programaSiguiente)
}

private fun parsearFechaXmltv(valor: String?): Long? {
    if (valor.isNullOrBlank()) return null
    val texto = valor.trim()
    for (pattern in listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmm Z", "yyyyMMddHHmmss", "yyyyMMddHHmm")) {
        val formato = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
        val posicion = ParsePosition(0)
        val fecha = formato.parse(texto, posicion)
        if (fecha != null && posicion.index == texto.length) return fecha.time
    }
    return null
}

private fun formatearHoraEpg(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

private fun normalizarIdentificadorEpg(valor: String): String =
    valor.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)

// ==========================================
// 6. LECTURA DE LISTA M3U EN CACHÉ
// ==========================================
private suspend fun parsearM3uCacheada(
    cache: ListaCacheada,
    fuente: FuenteLista
): ListaM3u = withContext(Dispatchers.IO) {
    val canales = mutableListOf<Canal>()
    val epgUrls = linkedSetOf<String>()

    var nombreActual = ""
    var grupoActual = "Internacional"
    var paisActual = ""
    var logoActual = ""
    var epgIdActual = ""
    var epgNameActual = ""
    var userAgentActual = ""
    var refererActual = ""
    var headersActual = linkedMapOf<String, String>()

    val playlistBaseUrl = cache.baseUrl

        cache.archivo.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { lineaRaw ->
                val linea = lineaRaw.trim()
                if (linea.startsWith("#EXTM3U", ignoreCase = true)) {
                    listOf("x-tvg-url", "url-tvg").forEach { atributo ->
                        extraerAtributoM3u(linea, atributo)
                            ?.split(',')
                            ?.map(String::trim)
                            ?.filter(String::isNotBlank)
                            ?.let(epgUrls::addAll)
                    }
                } else if (linea.startsWith("#EXTINF:", ignoreCase = true)) {
                    grupoActual = extraerAtributoM3u(linea, "group-title")
                        ?.takeIf { it.isNotBlank() } ?: "Internacional"
                    paisActual = codigoPais(
                        extraerAtributoM3u(linea, "tvg-country").orEmpty()
                    ) ?: codigoPais(grupoActual)
                    ?: paisPredeterminadoDeLista(fuente.url)

                    logoActual = extraerAtributoM3u(linea, "tvg-logo")
                        ?.takeIf(String::isNotBlank)
                        ?.let { resolverUrlLogo(playlistBaseUrl, it) }
                        .orEmpty()
                    epgIdActual = extraerAtributoM3u(linea, "tvg-id").orEmpty()
                    epgNameActual = extraerAtributoM3u(linea, "tvg-name").orEmpty()
                    userAgentActual = extraerAtributoM3u(linea, "http-user-agent").orEmpty()
                    refererActual = extraerAtributoM3u(linea, "http-referrer")
                        ?: extraerAtributoM3u(linea, "http-referer").orEmpty()
                    headersActual = linkedMapOf()
                    extraerAtributoM3u(linea, "http-origin")?.let {
                        headersActual["Origin"] = it
                    }
                    extraerAtributoM3u(linea, "http-cookie")?.let {
                        headersActual["Cookie"] = it
                    }

                    val indiceComa = linea.lastIndexOf(',')
                    nombreActual = if (indiceComa != -1 && indiceComa < linea.length - 1) {
                        linea.substring(indiceComa + 1).trim()
                    } else {
                        epgNameActual.ifBlank { "Canal sin nombre" }
                    }
                } else if (linea.startsWith("#EXTVLCOPT:", ignoreCase = true)) {
                    val opcion = linea.substringAfter(':')
                    val separador = opcion.indexOf('=')
                    if (separador > 0) {
                        val clave = opcion.substring(0, separador).trim().lowercase(Locale.ROOT)
                        val valor = opcion.substring(separador + 1).trim()
                        when (clave) {
                            "http-user-agent" -> userAgentActual = valor
                            "http-referrer", "http-referer" -> refererActual = valor
                            "http-origin" -> headersActual["Origin"] = valor
                            "http-cookie" -> headersActual["Cookie"] = valor
                            "http-header" -> {
                                val headerSeparator = valor.indexOf(':')
                                if (headerSeparator > 0) {
                                    val headerName = valor.substring(0, headerSeparator).trim()
                                    val headerValue = valor.substring(headerSeparator + 1).trim()
                                    when (headerName.lowercase(Locale.ROOT)) {
                                        "user-agent" -> userAgentActual = headerValue
                                        "referer", "referrer" -> refererActual = headerValue
                                        else -> if (headerName.isNotBlank()) {
                                            headersActual[headerName] = headerValue
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (linea.isNotBlank() && !linea.startsWith("#")) {
                    if (nombreActual.isNotEmpty()) {
                        val urlCanal = resolverUrlStream(playlistBaseUrl, linea)
                        if (urlCanal != null) {
                            val inlineHeaders = linea.substringAfter('|', "")
                                .split('&')
                                .mapNotNull { item ->
                                    val equalsAt = item.indexOf('=')
                                    if (equalsAt <= 0) return@mapNotNull null
                                    val key = item.substring(0, equalsAt).lowercase(Locale.ROOT)
                                    val value = decodificarValorHeader(item.substring(equalsAt + 1))
                                    key to value
                                }
                                .toMap()
                            userAgentActual = inlineHeaders["user-agent"]
                                ?: inlineHeaders["http-user-agent"]
                                ?: userAgentActual
                            refererActual = inlineHeaders["referer"]
                                ?: inlineHeaders["http-referrer"]
                                ?: inlineHeaders["http-referer"]
                                ?: refererActual
                            inlineHeaders.forEach { (key, value) ->
                                if (key !in setOf(
                                        "user-agent",
                                        "http-user-agent",
                                        "referer",
                                        "http-referrer",
                                        "http-referer"
                                    )
                                ) {
                                    val headerName = key.removePrefix("http-")
                                        .split('-')
                                        .joinToString("-") { part ->
                                            part.replaceFirstChar { it.uppercase(Locale.ROOT) }
                                        }
                                    headersActual[headerName] = value
                                }
                            }
                            canales.add(
                                Canal(
                                    nombre = nombreActual,
                                    grupo = grupoActual,
                                    logo = logoActual,
                                    url = urlCanal,
                                    pais = paisActual,
                                    epgId = epgIdActual,
                                    epgName = epgNameActual,
                                    userAgent = userAgentActual,
                                    referer = refererActual,
                                    requestHeaders = headersActual.toMap()
                                )
                            )
                        }
                        nombreActual = ""
                        paisActual = ""
                        logoActual = ""
                        epgIdActual = ""
                        epgNameActual = ""
                        userAgentActual = ""
                        refererActual = ""
                        headersActual = linkedMapOf()
                    }
                }
            }
        }
    ListaM3u(canales, epgUrls.toList())
}

private fun resolverUrlStream(baseUrl: String, rawLine: String): String? {
    val streamAddress = rawLine.substringBefore('|').trim().replace(" ", "%20")
    return try {
        val reference = URI(streamAddress)
        val resolved = if (reference.isAbsolute) reference else URI(baseUrl).resolve(reference)
        if (resolved.scheme?.lowercase(Locale.ROOT) in setOf(
                "http",
                "https",
                "rtsp",
                "rtmp",
                "udp"
            )
        ) {
            resolved.normalize().toString()
        } else {
            null
        }
    } catch (e: URISyntaxException) {
        Log.w("AlAlamTV", "Skipped invalid stream URI in playlist", e)
        null
    }
}

private fun resolverUrlLogo(baseUrl: String, rawLogo: String): String {
    val logoAddress = rawLogo.trim().replace(" ", "%20")
    return try {
        val reference = URI(logoAddress)
        val resolved = if (reference.isAbsolute) reference else URI(baseUrl).resolve(reference)
        if (resolved.scheme?.lowercase(Locale.ROOT) in setOf("http", "https")) {
            resolved.normalize().toString()
        } else {
            logoAddress
        }
    } catch (e: URISyntaxException) {
        Log.w("AlAlamTV", "Could not resolve channel logo URL", e)
        logoAddress
    }
}

private val M3U_ATTRIBUTE_PATTERNS = listOf(
    "group-title",
    "tvg-logo",
    "tvg-country",
    "tvg-id",
    "tvg-name",
    "http-user-agent",
    "http-referrer",
    "http-referer",
    "http-origin",
    "http-cookie",
    "x-tvg-url",
    "url-tvg"
).associateWith { atributo ->
    Regex("""(?:^|\s)${Regex.escape(atributo)}\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
}

private fun decodificarValorHeader(valor: String): String =
    try {
        URLDecoder.decode(valor, Charsets.UTF_8.name())
    } catch (e: IllegalArgumentException) {
        Log.w("AlAlamTV", "Could not decode inline stream header")
        valor
    }

private fun extraerAtributoM3u(linea: String, atributo: String): String? {
    val pattern = M3U_ATTRIBUTE_PATTERNS[atributo]
        ?: Regex("""(?:^|\s)${Regex.escape(atributo)}\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
    return pattern.find(linea)?.groupValues?.getOrNull(1)
}

@Composable
private fun PantallaMovil(
    fuenteSeleccionada: FuenteLista,
    canales: List<Canal>,
    cargando: Boolean,
    errorMensaje: String?,
    canalActual: Canal?,
    player: VlcPlayback?,
    cargandoReproduccion: Boolean,
    errorReproduccion: String?,
    reintentoPermitido: Boolean,
    buscandoAlternativa: Boolean,
    programacionEpg: ProgramacionEpg,
    cargandoEpg: Boolean,
    filtroBusqueda: String,
    paisSeleccionado: String,
    favoritos: Set<String>,
    onAlternarFavorito: (Canal) -> Unit,
    onBuscar: (String) -> Unit,
    onPaisSeleccionado: (String) -> Unit,
    onCanalSeleccionado: (Canal) -> Unit,
    onAbrirPantallaCompleta: () -> Unit,
    onReintentarReproduccion: () -> Unit,
    onCanalAnterior: () -> Unit,
    onCanalSiguiente: () -> Unit,
    onMostrarConfiguracion: () -> Unit,
    onAbrirAlAlamSports: () -> Unit,
    onReintentarCarga: () -> Unit
) {
    var seccion by rememberSaveable { mutableIntStateOf(0) }
    var grupoSeleccionado by rememberSaveable { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val reconocimientoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == android.app.Activity.RESULT_OK) {
            resultado.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.let(onBuscar)
        }
    }
    val iniciarBusquedaPorVoz: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                context.getString(R.string.voice_search_prompt)
            )
        }
        try {
            reconocimientoLauncher.launch(intent)
        } catch (error: ActivityNotFoundException) {
            Log.w("AlAlamTV", "Voice search is not available on this device", error)
            android.widget.Toast.makeText(
                context,
                R.string.voice_search_unavailable,
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }
    val grupos = remember(canales, paisSeleccionado, favoritos, seccion) {
        canales.asSequence()
            .filter { paisSeleccionado == "ALL" || it.pais == paisSeleccionado }
            .filter { seccion != 1 || it.url in favoritos }
            .map { it.grupo.ifBlank { "Internacional" } }
            .distinct()
            .sortedBy { it.lowercase(Locale.getDefault()) }
            .toList()
    }
    var canalesVisibles by remember { mutableStateOf<List<Canal>>(emptyList()) }
    var filtrando by remember { mutableStateOf(false) }

    LaunchedEffect(grupos, grupoSeleccionado) {
        val grupoActual = grupoSeleccionado
        if (grupoActual != null && grupoActual !in grupos) {
            grupoSeleccionado = null
        }
    }

    LaunchedEffect(
        canales,
        filtroBusqueda,
        paisSeleccionado,
        favoritos,
        seccion,
        grupoSeleccionado
    ) {
        filtrando = true
        val consulta = filtroBusqueda.trim()
        if (consulta.isNotEmpty()) delay(120)
        canalesVisibles = withContext(Dispatchers.Default) {
            canales.filter { canal ->
                val grupo = canal.grupo.ifBlank { "Internacional" }
                (seccion != 1 || canal.url in favoritos) &&
                    (paisSeleccionado == "ALL" || canal.pais == paisSeleccionado) &&
                    (grupoSeleccionado == null || grupo == grupoSeleccionado) &&
                    (consulta.isEmpty() ||
                        canal.nombre.contains(consulta, ignoreCase = true) ||
                        grupo.contains(consulta, ignoreCase = true))
            }
        }
        filtrando = false
    }

    BackHandler(enabled = seccion != 0) { seccion = 0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0D1521), FondoPrincipal, FondoPrincipal)
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF192231), Color(0xFF111722))
                    )
                )
                .border(1.dp, BordeSutil, RoundedCornerShape(22.dp))
                .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.al_alam_logo),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = BlancoPuro,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.mobile_live_badge),
                    color = RojoPrincipal,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    seccion = 0
                    onAbrirAlAlamSports()
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BlancoSuave)
                    .border(1.dp, BordeSutil, RoundedCornerShape(14.dp))
                    .semantics {
                        contentDescription = context.getString(R.string.sports_button)
                    }
            ) {
                Text("⚽", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    seccion = 0
                    onMostrarConfiguracion()
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BlancoSuave)
                    .border(1.dp, BordeSutil, RoundedCornerShape(14.dp))
                    .semantics {
                        contentDescription = context.getString(R.string.settings)
                    }
            ) {
                Text("⚙", style = MaterialTheme.typography.titleLarge)
            }
        }

        OutlinedTextField(
            value = filtroBusqueda,
            onValueChange = onBuscar,
            placeholder = { Text(stringResource(R.string.search_hint), color = GrisTexto) },
            leadingIcon = {
                Text(
                    text = "🔍",
                    color = GrisTexto,
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        iniciarBusquedaPorVoz()
                    },
                    modifier = Modifier.semantics {
                        contentDescription = context.getString(R.string.voice_search)
                    }
                ) {
                    Text("🎙", style = MaterialTheme.typography.titleMedium)
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = BlancoPuro,
                unfocusedTextColor = BlancoPuro,
                focusedBorderColor = RojoPrincipal,
                unfocusedBorderColor = BordeSutil,
                focusedContainerColor = BlancoSuave,
                unfocusedContainerColor = BlancoSuave,
                cursorColor = RojoPrincipal
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(min = 56.dp)
        )

        Spacer(Modifier.height(10.dp))
        if (canalActual == null) {
            PantallaReproductorVacia(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            )
        } else {
            VentanaReproductor(
                canal = canalActual,
                canales = canales,
                paisSeleccionado = paisSeleccionado,
                onPaisSeleccionado = onPaisSeleccionado,
                player = player,
                fullScreen = false,
                isLoading = cargandoReproduccion,
                error = errorReproduccion,
                retryAllowed = reintentoPermitido,
                buscandoAlternativa = buscandoAlternativa,
                epg = programacionEpg,
                epgLoading = cargandoEpg,
                onExitFullScreen = {},
                onOpenFullScreen = onAbrirPantallaCompleta,
                onRetry = onReintentarReproduccion,
                onPreviousChannel = onCanalAnterior,
                onNextChannel = onCanalSiguiente,
                onSeleccionarCanal = onCanalSeleccionado,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            )
        }

        canalActual?.let { canal ->
            PanelCanalActualMovil(
                canal = canal,
                programaActual = programacionEpg.actual?.titulo,
                cargandoGuia = cargandoEpg
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF101722))
                .border(1.dp, BordeSutil, RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                R.string.categories_label to 0,
                R.string.favorites to 1
            ).forEach { (label, index) ->
                val selected = seccion == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) RojoPrincipal else Color.Transparent)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            seccion = index
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (index == 1) {
                            "${stringResource(label)} (${favoritos.size})"
                        } else {
                            stringResource(label)
                        },
                        color = if (selected) BlancoPuro else GrisTexto,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        if (grupos.isNotEmpty()) Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.category_filter_title),
                color = GrisTexto,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (grupos.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "category:all") {
                    ChipFiltroMovil(
                        texto = stringResource(R.string.all_categories),
                        seleccionado = grupoSeleccionado == null,
                        onClick = { grupoSeleccionado = null }
                    )
                }
                items(grupos, key = { "group:$it" }) { grupo ->
                    ChipFiltroMovil(
                        texto = grupo,
                        seleccionado = grupoSeleccionado == grupo,
                        onClick = { grupoSeleccionado = grupo }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(
                    if (seccion == 1) R.string.favorites else R.string.channels_heading
                ),
                color = BlancoPuro,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.mobile_channels_count, canalesVisibles.size),
                color = GrisTexto,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BlancoSuave)
                    .border(1.dp, BordeSutil, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        when {
            cargando && canales.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                PantallaCarga(fuenteSeleccionada)
            }
            errorMensaje != null && canales.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = errorMensaje,
                    color = BlancoPuro,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onReintentarCarga,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RojoPrincipal,
                        contentColor = BlancoPuro,
                    )
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
            filtrando && canalesVisibles.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = RojoPrincipal)
            }
            canalesVisibles.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (seccion == 1) {
                        stringResource(R.string.favorite_channels_empty)
                    } else {
                        stringResource(R.string.no_search_results, filtroBusqueda)
                    },
                    color = GrisTexto,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = canalesVisibles,
                    key = { index, canal -> "$index:${canal.url}" }
                ) { index, canal ->
                    TarjetaCanalMovil(
                        canal = canal,
                        numero = index + 1,
                        favorito = canal.url in favoritos,
                        seleccionado = canal.url == canalActual?.url,
                        onClick = { onCanalSeleccionado(canal) },
                        onAlternarFavorito = { onAlternarFavorito(canal) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelCanalActualMovil(
    canal: Canal,
    programaActual: String?,
    cargandoGuia: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF182333), Color(0xFF111722))
                )
            )
            .border(1.dp, BordeSutil, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = canal.nombre.take(2).uppercase(Locale.getDefault()),
                color = FondoPrincipal,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            if (canal.logo.isNotBlank()) {
                AsyncImage(
                    model = canal.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = canal.nombre,
                color = BlancoPuro,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = programaActual ?: canal.grupo.ifBlank {
                    stringResource(R.string.mobile_live_subtitle)
                },
                color = GrisTexto,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (cargandoGuia) {
            CircularProgressIndicator(
                color = RojoPrincipal,
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = stringResource(R.string.mobile_live_badge),
                color = RojoPrincipal,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(RojoSuaveFondo)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ChipFiltroMovil(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Text(
        text = texto,
        color = if (seleccionado) BlancoPuro else GrisTexto,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (seleccionado) RojoPrincipal else BlancoSuave)
            .border(
                1.dp,
                if (seleccionado) RojoPrincipal else BordeSutil,
                RoundedCornerShape(50)
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1
    )
}

@Composable
private fun PantallaReproductorVacia(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF3B111A),
                        Color(0xFF17131B),
                        Color.Black
                    )
                )
            )
            .border(1.dp, BordeRojoClaro, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.al_alam_logo),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(74.dp)
                .clip(RoundedCornerShape(18.dp))
        )
        Text(
            text = "● ${stringResource(R.string.mobile_live_badge)}",
            color = BlancoPuro,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(50))
                .background(RojoPrincipal)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
        Text(
            text = stringResource(R.string.select_channel),
            color = BlancoPuro,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(FondoPrincipal.copy(alpha = 0.86f))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun TarjetaCanalMovil(
    canal: Canal,
    numero: Int,
    favorito: Boolean,
    seleccionado: Boolean,
    onClick: () -> Unit,
    onAlternarFavorito: () -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(
                Brush.horizontalGradient(
                    colors = if (seleccionado) {
                        listOf(Color(0xFF35131D), Color(0xFF1A1119))
                    } else {
                        listOf(Color(0xFF151C27), Color(0xFF10151E))
                    }
                )
            )
            .border(
                width = 1.dp,
                color = if (seleccionado) BordeRojoClaro else BordeSutil,
                shape = forma
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF1F3F5)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = canal.nombre.split(Regex("\\s+"))
                    .take(2)
                    .mapNotNull(String::firstOrNull)
                    .joinToString("")
                    .uppercase(Locale.getDefault())
                    .ifBlank { numero.toString() },
                color = Color(0xFF35465C),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (canal.logo.isNotBlank()) {
                AsyncImage(
                    model = canal.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                )
            }
        }
        Text(
            text = numero.toString().padStart(3, '0'),
            color = if (seleccionado) RojoPrincipal else GrisTexto,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = canal.nombre,
                color = BlancoPuro,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (canal.grupo.isNotBlank()) {
                Text(
                    text = canal.grupo,
                    color = GrisTexto,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onAlternarFavorito()
            },
            modifier = Modifier
                .size(40.dp)
                .semantics {
                    contentDescription = context.getString(
                        if (favorito) R.string.remove_favorite else R.string.add_favorite
                    )
                }
        ) {
            Text(
                text = if (favorito) "★" else "☆",
                color = if (favorito) Color(0xFFFFC857) else GrisTexto,
                style = MaterialTheme.typography.titleMedium
            )
        }
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            modifier = Modifier
                .size(40.dp)
                .semantics {
                    contentDescription = context.getString(R.string.play_channel)
                }
        ) {
            Text(
                text = "➜",
                color = if (seleccionado) BlancoPuro else RojoPrincipal,
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}
