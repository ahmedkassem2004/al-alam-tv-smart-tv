package com.alalam.tv

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import java.net.InetAddress
import java.net.UnknownHostException

internal class VlcPlayback(
    context: Context,
    canal: Canal,
    forceSoftwareDecoding: Boolean = false,
    private val onLoadingChanged: (Boolean) -> Unit,
    private val onPlaybackError: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val libVlc = LibVLC(context.applicationContext, listOf("--network-caching=1500"))
    private val mediaPlayer = MediaPlayer(libVlc)
    private var videoLayout: VLCVideoLayout? = null
    @Volatile
    private var released = false

    var playWhenReady = false
        set(value) {
            field = value
            if (released) return
            if (value) {
                if (videoLayout != null) mediaPlayer.play()
            } else {
                mediaPlayer.pause()
            }
        }

    val hasMedia: Boolean
        get() = !released && mediaPlayer.hasMedia()

    init {
        mediaPlayer.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Opening,
                MediaPlayer.Event.Buffering -> postToMain { onLoadingChanged(true) }
                MediaPlayer.Event.Playing -> postToMain { onLoadingChanged(false) }
                MediaPlayer.Event.EncounteredError -> postToMain(onPlaybackError)
            }
        }

        val media = Media(libVlc, Uri.parse(canal.url))
        try {
            if (forceSoftwareDecoding) {
                media.addOption(":avcodec-hw=none")
            } else {
                media.setHWDecoderEnabled(true, false)
            }
            media.addOption(":network-caching=1500")
            media.addOption(
                ":http-user-agent=${canal.userAgent.ifBlank { PLAYER_DEFAULT_USER_AGENT }}"
            )
            if (canal.referer.isNotBlank()) {
                media.addOption(":http-referrer=${canal.referer}")
            }
            canal.requestHeaders.forEach { (name, value) ->
                if (name.isNotBlank() &&
                    '\r' !in name && '\n' !in name &&
                    '\r' !in value && '\n' !in value
                ) {
                    media.addOption(":http-header=$name: $value")
                } else {
                    Log.w("AlAlamTV", "Ignoring an invalid header for ${canal.nombre}")
                }
            }
            mediaPlayer.media = media
        } catch (error: Exception) {
            mediaPlayer.setEventListener(null)
            mediaPlayer.release()
            libVlc.release()
            throw error
        } finally {
            media.release()
        }
    }

    fun attachViews(layout: VLCVideoLayout) {
        if (released || videoLayout === layout) return
        if (videoLayout != null) mediaPlayer.detachViews()
        mediaPlayer.attachViews(layout, null, false, false)
        videoLayout = layout
        if (playWhenReady) mediaPlayer.play()
    }

    fun detachViews(layout: VLCVideoLayout) {
        if (videoLayout === layout) {
            mediaPlayer.detachViews()
            videoLayout = null
        }
    }

    fun setVideoScale(scale: MediaPlayer.ScaleType) {
        if (!released) mediaPlayer.setVideoScale(scale)
    }

    fun stop() {
        if (!released) mediaPlayer.stop()
    }

    fun release() {
        if (released) return
        released = true
        mediaPlayer.setEventListener(null)
        mediaPlayer.stop()
        if (videoLayout != null) {
            mediaPlayer.detachViews()
            videoLayout = null
        }
        mediaPlayer.release()
        libVlc.release()
    }

    private fun postToMain(action: () -> Unit) {
        mainHandler.post {
            if (!released) action()
        }
    }
}

internal fun esUdpMulticast(uri: Uri): Boolean {
    if (uri.scheme?.lowercase() != "udp") return false
    val host = uri.host ?: return false
    val octetosIpv4 = host.split('.').map { it.toIntOrNull() }
    if (octetosIpv4.size == 4) {
        val primerOcteto = octetosIpv4[0] ?: return false
        return primerOcteto in 224..239 &&
            octetosIpv4.all { it != null && it in 0..255 }
    }
    if (':' !in host) return false
    return try {
        InetAddress.getByName(host).isMulticastAddress
    } catch (error: UnknownHostException) {
        false
    }
}
