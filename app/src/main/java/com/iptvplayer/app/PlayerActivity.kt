package com.iptvplayer.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.iptvplayer.app.data.USER_AGENT

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_URLS = "urls"
        private const val EXTRA_LIVE = "live"
        private const val STATE_INDEX = "idx"
        private const val STATE_POSITION = "pos"

        fun start(context: Context, title: String, urls: List<String>, live: Boolean) {
            val intent = Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putStringArrayListExtra(EXTRA_URLS, ArrayList(urls))
                .putExtra(EXTRA_LIVE, live)
            context.startActivity(intent)
        }
    }

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var titleView: TextView
    private lateinit var statusView: TextView

    private var urls: List<String> = emptyList()
    private var urlIndex = 0
    private var position = 0L
    private var live = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        urls = intent.getStringArrayListExtra(EXTRA_URLS).orEmpty()
        live = intent.getBooleanExtra(EXTRA_LIVE, false)
        if (savedInstanceState != null) {
            urlIndex = savedInstanceState.getInt(STATE_INDEX, 0)
            position = savedInstanceState.getLong(STATE_POSITION, 0L)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        playerView = PlayerView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
        }
        titleView = TextView(this).apply {
            text = intent.getStringExtra(EXTRA_TITLE).orEmpty()
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(48, 32, 48, 16)
            setShadowLayer(6f, 0f, 0f, Color.BLACK)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP,
            )
        }
        statusView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
            visibility = TextView.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
        }
        root.addView(playerView)
        root.addView(titleView)
        root.addView(statusView)
        setContentView(root)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, root).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // O título some depois de alguns segundos para não atrapalhar o vídeo.
        titleView.postDelayed({ titleView.visibility = TextView.GONE }, 5000)
    }

    override fun onStart() {
        super.onStart()
        if (player == null) startPlayback()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        player?.let { position = it.currentPosition }
        outState.putInt(STATE_INDEX, urlIndex)
        outState.putLong(STATE_POSITION, position)
    }

    private fun releasePlayer() {
        player?.let {
            position = it.currentPosition
            it.release()
        }
        player = null
        playerView.player = null
    }

    private fun startPlayback() {
        if (urls.isEmpty()) {
            showStatus("Nenhum link de reprodução disponível.")
            return
        }
        if (urlIndex !in urls.indices) urlIndex = 0
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
        val p = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(http))
            .build()
        p.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                handleError(p, error)
            }
        })
        player = p
        playerView.player = p
        loadCurrent(p)
    }

    private fun loadCurrent(p: ExoPlayer) {
        hideStatus()
        val start = if (live || position <= 0L) C.TIME_UNSET else position
        p.setMediaItem(MediaItem.fromUri(urls[urlIndex]), start)
        p.prepare()
        p.playWhenReady = true
    }

    private fun handleError(p: ExoPlayer, error: PlaybackException) {
        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            p.seekToDefaultPosition()
            p.prepare()
            return
        }
        // Tenta o próximo link candidato (outro formato ou URL sem extensão).
        if (urlIndex + 1 < urls.size) {
            if (!live) position = p.currentPosition
            urlIndex++
            loadCurrent(p)
            return
        }
        val cause = error.cause
        val message = if (cause is HttpDataSource.InvalidResponseCodeException) {
            when (cause.responseCode) {
                401, 403 -> "Acesso negado pelo servidor (conta expirada, bloqueada ou limite de conexões atingido)."
                404 -> "Conteúdo não encontrado no servidor."
                else -> "O servidor respondeu com erro ${cause.responseCode}."
            }
        } else if (error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        ) {
            "Falha de conexão. Verifique sua internet."
        } else {
            "Não foi possível reproduzir este conteúdo."
        }
        showStatus(message)
    }

    private fun showStatus(message: String) {
        statusView.text = message
        statusView.visibility = TextView.VISIBLE
    }

    private fun hideStatus() {
        statusView.visibility = TextView.GONE
    }
}
