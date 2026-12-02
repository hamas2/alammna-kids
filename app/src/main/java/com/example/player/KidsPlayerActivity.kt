package com.example.player

import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.AlammnaApp
import com.example.R
import com.example.data.model.EpisodeItem
import com.example.data.network.NetworkClient
import com.example.data.repository.CartoonRepository
import com.example.download.DownloadHelper
import com.example.ui.theme.AlammnaKidsTheme
import com.example.ui.theme.BgDark
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class KidsPlayerActivity : ComponentActivity() {

    private lateinit var playerView: PlayerView
    private lateinit var loadingOverlay: View
    private lateinit var tvLoadingStatus: TextView
    private lateinit var errorOverlay: View
    private lateinit var tvErrorMessage: TextView
    private lateinit var kidLockOverlay: View
    private lateinit var episodesDrawerCompose: ComposeView

    // Custom controller views
    private lateinit var tvTitle: TextView
    private lateinit var tvSubtitle: TextView
    private lateinit var btnPlayPause: ImageButton
    private lateinit var btnPrevEpisode: View
    private lateinit var btnNextEpisode: View
    private lateinit var btnEpisodesDrawer: View
    private lateinit var tvResizeLabel: TextView
    private lateinit var tvSpeedLabel: TextView

    private var exoPlayer: ExoPlayer? = null
    private var playbackJob: Job? = null
    private var progressSaveJob: Job? = null

    private var mainTitle: String = ""
    private var currentEpisodeUrl: String = ""
    private var currentEpisodeTitle: String = ""
    private var posterUrl: String = ""
    private var seriesUrl: String? = null
    private var contentType: String = "EPISODE"
    private var directMp4Url: String? = null

    private val episodesState = mutableStateOf<List<EpisodeItem>>(emptyList())
    private val currentIndexState = mutableIntStateOf(0)
    private val isDrawerOpenState = mutableStateOf(false)

    private var isKidLocked = false
    private var lastUnlockTapMs = 0L

    private val resizeModes = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "ملاءمة",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "ملء الشاشة",
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "تكبير",
    )
    private var resizeIndex = 0

    private val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    private var speedIndex = 1

    private val app by lazy { application as AlammnaApp }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveFullscreen()
        setContentView(R.layout.activity_kids_player)

        val payload = PlayerLaunchHolder.consumePayload()
        if (payload != null) {
            mainTitle = payload.title
            currentEpisodeUrl = payload.contentUrl
            currentEpisodeTitle = payload.episodeTitle
            posterUrl = payload.posterUrl
            seriesUrl = payload.seriesUrl
            contentType = payload.contentType
            directMp4Url = payload.directMp4Url
            episodesState.value = payload.episodes
            currentIndexState.intValue = payload.startIndex.coerceIn(0, (payload.episodes.size - 1).coerceAtLeast(0))
        } else {
            mainTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
            currentEpisodeUrl = intent.getStringExtra(EXTRA_CONTENT_URL).orEmpty()
            currentEpisodeTitle = intent.getStringExtra(EXTRA_EPISODE_TITLE).orEmpty()
            posterUrl = intent.getStringExtra(EXTRA_POSTER_URL).orEmpty()
            seriesUrl = intent.getStringExtra(EXTRA_SERIES_URL)
            contentType = intent.getStringExtra(EXTRA_CONTENT_TYPE) ?: "EPISODE"
            directMp4Url = intent.getStringExtra(EXTRA_DIRECT_MP4)
            currentIndexState.intValue = intent.getIntExtra(EXTRA_START_INDEX, 0)
        }

        bindViews()
        setupBackNavigation()
        setupDrawerCompose()

        // If started directly from a Home "New Episode", fetch parent series episodes in background
        if (episodesState.value.isEmpty() && contentType == "EPISODE" && currentEpisodeUrl.isNotBlank()) {
            lifecycleScope.launch {
                val (series, resolvedList) = CartoonRepository.resolveEpisodesForEpisodeUrl(currentEpisodeUrl)
                if (resolvedList.isNotEmpty()) {
                    episodesState.value = resolvedList
                    val idx = resolvedList.indexOfFirst {
                        it.url.equals(currentEpisodeUrl, ignoreCase = true)
                    }.takeIf { it >= 0 } ?: 0
                    currentIndexState.intValue = idx
                    if (series != null) {
                        seriesUrl = series.url
                        if (mainTitle.isBlank()) mainTitle = series.title
                        if (posterUrl.isBlank()) posterUrl = series.posterUrl
                        tvTitle.text = mainTitle
                    }
                    updateEpisodeNavButtons()
                    prefetchNextEpisode()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        initPlayer()
        loadCurrentMedia()
    }

    override fun onPause() {
        saveCurrentWatchProgress()
        super.onPause()
    }

    override fun onStop() {
        saveCurrentWatchProgress()
        releasePlayer()
        super.onStop()
    }

    override fun onDestroy() {
        releasePlayer()
        super.onDestroy()
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun bindViews() {
        playerView = findViewById(R.id.player_view)
        loadingOverlay = findViewById(R.id.loading_overlay)
        tvLoadingStatus = findViewById(R.id.tv_loading_status)
        errorOverlay = findViewById(R.id.error_overlay)
        tvErrorMessage = findViewById(R.id.tv_error_message)
        kidLockOverlay = findViewById(R.id.kid_lock_overlay)
        episodesDrawerCompose = findViewById(R.id.episodes_drawer_compose)

        tvTitle = playerView.findViewById(R.id.tv_player_title)
        tvSubtitle = playerView.findViewById(R.id.tv_player_subtitle)
        btnPlayPause = playerView.findViewById(R.id.btn_play_pause)
        btnPrevEpisode = playerView.findViewById(R.id.btn_prev_episode)
        btnNextEpisode = playerView.findViewById(R.id.btn_next_episode)
        btnEpisodesDrawer = playerView.findViewById(R.id.btn_episodes_drawer)
        tvResizeLabel = playerView.findViewById(R.id.tv_resize_label)
        tvSpeedLabel = playerView.findViewById(R.id.tv_speed_label)

        tvTitle.text = mainTitle.ifBlank { getString(R.string.app_name) }
        tvSubtitle.text = currentEpisodeTitle

        playerView.findViewById<View>(R.id.btn_back).setOnClickListener {
            if (!isKidLocked) finish()
        }

        playerView.findViewById<View>(R.id.btn_kid_lock).setOnClickListener {
            toggleKidLock(true)
        }

        findViewById<View>(R.id.btn_unlock_kid_lock).setOnClickListener {
            val now = System.currentTimeMillis()
            if (now - lastUnlockTapMs <= 1500L) {
                toggleKidLock(false)
            } else {
                lastUnlockTapMs = now
                Toast.makeText(this, getString(R.string.unlock_screen), Toast.LENGTH_SHORT).show()
            }
        }

        kidLockOverlay.setOnClickListener {
            Toast.makeText(this, getString(R.string.unlock_screen), Toast.LENGTH_SHORT).show()
        }

        playerView.findViewById<View>(R.id.btn_rew_10).setOnClickListener {
            exoPlayer?.let { p ->
                p.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L))
            }
        }

        playerView.findViewById<View>(R.id.btn_ffwd_10).setOnClickListener {
            exoPlayer?.let { p ->
                val dur = p.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                p.seekTo((p.currentPosition + 10_000L).coerceAtMost(dur))
            }
        }

        btnPlayPause.setOnClickListener {
            exoPlayer?.let { p ->
                if (p.isPlaying) {
                    p.pause()
                } else {
                    if (p.playbackState == Player.STATE_ENDED) {
                        p.seekTo(0)
                    }
                    p.play()
                }
            }
        }

        btnPrevEpisode.setOnClickListener { playEpisodeAt(currentIndexState.intValue - 1) }
        btnNextEpisode.setOnClickListener { playEpisodeAt(currentIndexState.intValue + 1) }

        btnEpisodesDrawer.setOnClickListener {
            isDrawerOpenState.value = true
            episodesDrawerCompose.visibility = View.VISIBLE
            playerView.hideController()
        }

        playerView.findViewById<View>(R.id.btn_resize_mode).setOnClickListener {
            resizeIndex = (resizeIndex + 1) % resizeModes.size
            val (mode, label) = resizeModes[resizeIndex]
            playerView.resizeMode = mode
            tvResizeLabel.text = label
        }

        playerView.findViewById<View>(R.id.btn_speed).setOnClickListener {
            speedIndex = (speedIndex + 1) % speedOptions.size
            val speed = speedOptions[speedIndex]
            exoPlayer?.playbackParameters = PlaybackParameters(speed)
            tvSpeedLabel.text = if (speed == 1.0f) "1x" else "${speed}x"
        }

        findViewById<Button>(R.id.btn_player_retry).setOnClickListener {
            errorOverlay.visibility = View.GONE
            loadCurrentMedia()
        }

        updateEpisodeNavButtons()
        playerView.requestFocus()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        isKidLocked -> {
                            Toast.makeText(
                                this@KidsPlayerActivity,
                                getString(R.string.unlock_screen),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }

                        isDrawerOpenState.value -> {
                            isDrawerOpenState.value = false
                            episodesDrawerCompose.visibility = View.GONE
                        }

                        else -> {
                            isEnabled = false
                            onBackPressedDispatcher.onBackPressed()
                        }
                    }
                }
            },
        )
    }

    private fun setupDrawerCompose() {
        episodesDrawerCompose.setContent {
            AlammnaKidsTheme {
                val isOpen by isDrawerOpenState
                val episodes by episodesState
                val currentIdx by currentIndexState
                if (isOpen) {
                    EpisodesDrawerOverlay(
                        seriesTitle = mainTitle,
                        episodes = episodes,
                        currentIndex = currentIdx,
                        onSelectEpisode = { index ->
                            isDrawerOpenState.value = false
                            episodesDrawerCompose.visibility = View.GONE
                            playEpisodeAt(index)
                        },
                        onClose = {
                            isDrawerOpenState.value = false
                            episodesDrawerCompose.visibility = View.GONE
                        },
                    )
                }
            }
        }
    }

    private fun initPlayer() {
        if (exoPlayer != null) return

        val okHttpDataSourceFactory = OkHttpDataSource.Factory(NetworkClient.newMediaStreamClient())
            .setUserAgent(NetworkClient.USER_AGENT_HEADER)
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to NetworkClient.REFERER_HEADER,
                    "User-Agent" to NetworkClient.USER_AGENT_HEADER,
                )
            )

        val defaultDataSourceFactory = DefaultDataSource.Factory(this, okHttpDataSourceFactory)

        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(app.mediaCache)
            .setUpstreamDataSourceFactory(defaultDataSourceFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                10_000, // minBufferMs
                45_000, // maxBufferMs
                1_200,  // bufferForPlaybackMs (<1s quick start!)
                2_500,  // bufferForPlaybackAfterRebufferMs
            )
            .build()

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheDataSourceFactory))
            .setLoadControl(loadControl)
            .build()

        player.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    btnPlayPause.setImageResource(
                        if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play
                    )
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING -> {
                            loadingOverlay.visibility = View.VISIBLE
                            tvLoadingStatus.text = "جاري التحميل..."
                        }

                        Player.STATE_READY -> {
                            loadingOverlay.visibility = View.GONE
                            errorOverlay.visibility = View.GONE
                            prefetchNextEpisode()
                        }

                        Player.STATE_ENDED -> {
                            saveCurrentWatchProgress()
                            val list = episodesState.value
                            if (currentIndexState.intValue + 1 < list.size) {
                                playEpisodeAt(currentIndexState.intValue + 1)
                            }
                        }

                        Player.STATE_IDLE -> Unit
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    loadingOverlay.visibility = View.GONE
                    errorOverlay.visibility = View.VISIBLE
                    tvErrorMessage.text = "تعذر تشغيل الفيديو، اضغط للمحاولة مجدداً"
                }
            }
        )

        exoPlayer = player
        playerView.player = player
        startProgressSaverLoop()
    }

    private fun loadCurrentMedia() {
        playbackJob?.cancel()
        playbackJob = lifecycleScope.launch {
            errorOverlay.visibility = View.GONE
            loadingOverlay.visibility = View.VISIBLE
            tvLoadingStatus.text = "جاري تجهيز الفيديو..."

            tvTitle.text = mainTitle.ifBlank { getString(R.string.app_name) }
            tvSubtitle.text = currentEpisodeTitle
            updateEpisodeNavButtons()

            // 1. Check offline file first so playback works even without internet
            val offlineFile = DownloadHelper.getPlayableOfflineFile(this@KidsPlayerActivity, currentEpisodeUrl)
            val streamUri: Uri? = if (offlineFile != null) {
                Uri.fromFile(offlineFile)
            } else {
                val mp4 = directMp4Url?.takeIf { it.isNotBlank() }
                    ?: CartoonRepository.resolveVideoUrl(currentEpisodeUrl)
                mp4?.let { Uri.parse(it) }
            }

            if (streamUri == null) {
                loadingOverlay.visibility = View.GONE
                errorOverlay.visibility = View.VISIBLE
                tvErrorMessage.text = getString(R.string.network_error)
                return@launch
            }

            val player = exoPlayer ?: return@launch
            val savedPos = app.watchResumeManager.getSavedPositionSync(currentEpisodeUrl)

            val mediaItem = MediaItem.fromUri(streamUri)
            player.setMediaItem(mediaItem)
            if (savedPos > 3_000L) {
                player.seekTo(savedPos)
            }
            player.playbackParameters = PlaybackParameters(speedOptions[speedIndex])
            player.prepare()
            player.playWhenReady = true

            prefetchNextEpisode()
        }
    }

    private fun playEpisodeAt(index: Int) {
        val list = episodesState.value
        if (index !in list.indices) return
        saveCurrentWatchProgress()
        currentIndexState.intValue = index
        val ep = list[index]
        currentEpisodeUrl = ep.url
        currentEpisodeTitle = ep.title
        directMp4Url = null
        loadCurrentMedia()
    }

    private fun prefetchNextEpisode() {
        val list = episodesState.value
        val nextIdx = currentIndexState.intValue + 1
        if (nextIdx in list.indices) {
            CartoonRepository.prefetchVideoUrl(list[nextIdx].url)
        }
    }

    private fun updateEpisodeNavButtons() {
        val list = episodesState.value
        val idx = currentIndexState.intValue
        btnPrevEpisode.visibility = if (idx > 0) View.VISIBLE else View.GONE
        btnNextEpisode.visibility = if (idx + 1 < list.size) View.VISIBLE else View.GONE
        btnEpisodesDrawer.visibility = if (list.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun toggleKidLock(lock: Boolean) {
        isKidLocked = lock
        if (lock) {
            playerView.hideController()
            playerView.useController = false
            kidLockOverlay.visibility = View.VISIBLE
            Toast.makeText(this, getString(R.string.kid_lock_on), Toast.LENGTH_SHORT).show()
        } else {
            kidLockOverlay.visibility = View.GONE
            playerView.useController = true
            playerView.showController()
            Toast.makeText(this, getString(R.string.kid_lock_off), Toast.LENGTH_SHORT).show()
        }
    }

    private fun startProgressSaverLoop() {
        progressSaveJob?.cancel()
        progressSaveJob = lifecycleScope.launch {
            while (isActive) {
                delay(5_000L)
                saveCurrentWatchProgress()
            }
        }
    }

    private fun saveCurrentWatchProgress() {
        val player = exoPlayer ?: return
        if (currentEpisodeUrl.isBlank()) return
        val position = player.currentPosition
        val duration = player.duration.takeIf { it > 0L } ?: 0L
        if (position >= 2_000L) {
            app.watchResumeManager.saveProgress(
                episodeUrl = currentEpisodeUrl,
                seriesUrl = seriesUrl,
                title = mainTitle.ifBlank { currentEpisodeTitle },
                episodeTitle = currentEpisodeTitle,
                posterUrl = posterUrl,
                type = contentType,
                positionMs = position,
                durationMs = duration,
            )
        }
    }

    private fun releasePlayer() {
        playbackJob?.cancel()
        progressSaveJob?.cancel()
        playerView.player = null
        exoPlayer?.release()
        exoPlayer = null
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isKidLocked || isDrawerOpenState.value) {
            return super.dispatchKeyEvent(event)
        }
        return playerView.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CONTENT_URL = "extra_content_url"
        const val EXTRA_EPISODE_TITLE = "extra_episode_title"
        const val EXTRA_POSTER_URL = "extra_poster_url"
        const val EXTRA_SERIES_URL = "extra_series_url"
        const val EXTRA_CONTENT_TYPE = "extra_content_type"
        const val EXTRA_DIRECT_MP4 = "extra_direct_mp4"
        const val EXTRA_START_INDEX = "extra_start_index"
    }
}

@Composable
private fun EpisodesDrawerOverlay(
    seriesTitle: String,
    episodes: List<EpisodeItem>,
    currentIndex: Int,
    onSelectEpisode: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) {
        if (currentIndex in episodes.indices) {
            listState.scrollToItem((currentIndex - 2).coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable { onClose() },
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(340.dp)
                .clickable(enabled = false) {},
            color = SurfaceDark,
            shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp),
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "حلقات المسلسل",
                            style = MaterialTheme.typography.titleLarge,
                            color = SkyBlue,
                        )
                        if (seriesTitle.isNotBlank()) {
                            Text(
                                text = seriesTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = TextPrimary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    itemsIndexed(episodes) { idx, episode ->
                        val isSelected = idx == currentIndex
                        var isFocused by remember { mutableStateOf(false) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        isSelected -> Color(0x3338BDF8)
                                        isFocused -> SurfaceElevated
                                        else -> BgDark
                                    }
                                )
                                .border(
                                    width = if (isFocused || isSelected) 1.5.dp else 1.dp,
                                    color = when {
                                        isFocused -> WarmAmber
                                        isSelected -> SkyBlue
                                        else -> SurfaceBorder
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .focusable()
                                .clickable { onSelectEpisode(idx) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = if (isSelected) WarmAmber else SkyBlue,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = episode.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) SkyBlue else TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
