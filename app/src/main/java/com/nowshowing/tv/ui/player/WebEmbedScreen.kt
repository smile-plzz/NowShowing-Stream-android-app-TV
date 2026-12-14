package com.nowshowing.tv.ui.player

import com.nowshowing.tv.ui.common.NsActionButton
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Message
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.webkit.*
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nowshowing.tv.BuildConfig
import com.nowshowing.tv.domain.source.SourceRegistry
import com.nowshowing.tv.privacy.*
import com.nowshowing.tv.ui.theme.*
import java.io.ByteArrayInputStream

/** HTML providers stay in WebView; direct HLS/DASH/MP4 remain in Media3. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun WebEmbedScreen(state: PlayerUiState, viewModel: PlayerViewModel, onBack: () -> Unit) {
    val menuFocus = remember { FocusRequester() }
    val nextFocus = remember { FocusRequester() }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var ready by remember { mutableStateOf(false) }
    var menu by remember(state.webEmbedUrl) { mutableStateOf(false) }
    var section by remember(state.webEmbedUrl) { mutableStateOf("controls") }
    val helpPrefs = remember { context.getSharedPreferences("tv_remote_help", Context.MODE_PRIVATE) }
    var seenHelp by remember { mutableStateOf(helpPrefs.getBoolean("seen", false)) }
    var showHint by remember(state.webEmbedUrl) { mutableStateOf(!seenHelp) }
    LaunchedEffect(state.webEmbedUrl, seenHelp) {
        showHint = !seenHelp
        if (!seenHelp) { kotlinx.coroutines.delay(4_000); showHint = false }
    }
    var failure by remember(state.webEmbedUrl) { mutableStateOf<String?>(null) }
    var loading by remember(state.webEmbedUrl) { mutableStateOf(true) }
    var rendererGone by remember(state.webEmbedUrl) { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var host by remember { mutableStateOf<EmbedHost?>(null) }
    val currentOnBack by rememberUpdatedState(onBack)
    val prefs = remember { ProtectionPreferences(context) }
    val stats = remember { BlockingStatistics(context) }
    var switchingIndicator by remember { mutableStateOf<String?>(null) }
    val nextSource = remember(state.currentSource) { SourceRegistry.getNextSource(state.currentSource) }
    val advanceSource: () -> Unit = {
        switchingIndicator = "Switching to ${nextSource.name}…"
        viewModel.playNextSource()
    }

    LaunchedEffect(Unit) {
        FilterListManager.initialize(context)
        ready = true
    }
    // Page completion does not prove a nested provider video has started.
    LaunchedEffect(state.webEmbedUrl, attempt, ready) {
        if (ready && state.webEmbedUrl != null) {
            kotlinx.coroutines.delay(25_000)
            if (loading) {
                loading = false
                menu = true
            }
        }
    }
    DisposableEffect(lifecycle, host) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> host?.pausePlayer()
                Lifecycle.Event.ON_RESUME -> host?.resumePlayer()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(menu, section, host, state.webEmbedUrl) {
        withFrameNanos { }
        if (menu) {
            if (section == "controls" && state.type == "series") runCatching { nextFocus.requestFocus() } else runCatching { menuFocus.requestFocus() }
        } else host?.focusPlayer()
    }
    BackHandler {
        if (host?.exitFullscreen() == true) {
            host?.focusPlayer()
        } else if (!menu) {
            menu = true
        } else if (section != "controls") {
            section = "controls"
        } else {
            currentOnBack()
        }
    }

    Box(Modifier.fillMaxSize().background(BgDark)) {
        if (ready && state.webEmbedUrl != null && !rendererGone) {
            key(state.webEmbedUrl, attempt) {
                AndroidView(
                    factory = { ctx ->
                        EmbedHost(
                            context = ctx,
                            openMenu = {
                                section = "controls"
                                menu = true
                            },
                            onNextSource = advanceSource
                        ).apply {
                            host = this
                            val rootUrl = state.webEmbedUrl
                            val sourceName = state.currentSource.name
                            web.settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                allowFileAccess = false
                                allowContentAccess = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                setSupportMultipleWindows(true)
                                javaScriptCanOpenWindowsAutomatically = false
                            }
                            web.setDownloadListener { _, _, _, _, _ -> /* No external downloads. */ }
                            web.webChromeClient = object : WebChromeClient() {
                                override fun onCreateWindow(v: WebView?, dialog: Boolean, gesture: Boolean, msg: Message?): Boolean {
                                    stats.recordRedirectBlocked()
                                    return false
                                }
                                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                                    showFullscreen(view, callback)
                                }
                                override fun onHideCustomView() { exitFullscreen() }
                                override fun onPermissionRequest(request: PermissionRequest) { request.deny() }
                            }
                            if (BuildConfig.DEBUG) {
                                WebView.setWebContentsDebuggingEnabled(true)
                            }
                            val cleanupScript: String? = runCatching {
                                ctx.assets.open("ad_overlay_cleanup.js")
                                    .bufferedReader().readText()
                            }.getOrNull()
                            web.webViewClient = object : WebViewClient() {
                                private fun blocked() = WebResourceResponse(
                                    "text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0))
                                )

                                override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest): WebResourceResponse? {
                                    val url = request.url.toString()
                                    if (request.url.scheme != "https") return blocked()
                                    if (!prefs.isSourceExempt(sourceName)) {
                                        val decision = FilterListManager.engine.evaluate(
                                            url, rootUrl, prefs.isDomainValidationEnabled, prefs.isTrackerBlockingEnabled
                                        )
                                        if (decision.isBlocked) {
                                            if (decision.type == BlockType.TRACKER) stats.recordTrackerBlocked()
                                            else stats.recordThreatBlocked()
                                            return blocked()
                                        }
                                    }
                                    return null
                                }

                                override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                                    val url = request.url.toString()
                                    val safe = WebEmbedPolicy.allowNavigation(rootUrl, url, request.isForMainFrame, prefs.isRedirectIsolationEnabled)
                                    if (!safe) stats.recordRedirectBlocked()
                                    return !safe
                                }

                                override fun onPageFinished(v: WebView, url: String) {
                                    loading = false
                                    // Inject the QR-overlay cleanup script on every page load.
                                    // The script is idempotent (window.__nsAdCleanup guard) so
                                    // repeated calls from SPA navigations are safe.
                                    cleanupScript?.let { js ->
                                        v.evaluateJavascript(js, null)
                                    }
                                }

                                override fun onReceivedError(v: WebView, request: WebResourceRequest, error: WebResourceError) {
                                    if (request.isForMainFrame) {
                                        failure = "The provider could not load. Retry or choose another source."
                                        loading = false
                                        menu = true
                                    }
                                }

                                override fun onReceivedHttpError(v: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                    if (request.isForMainFrame) {
                                        failure = "Provider returned HTTP ${response.statusCode}. Choose another source or retry."
                                        loading = false
                                        menu = true
                                    }
                                }
                                override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean {
                                    // The dead WebView cannot be reused. Dispose once, then wait for explicit Retry.
                                    release(rendererTerminated = true)
                                    if (host === this@apply) host = null
                                    rendererGone = true
                                    loading = false
                                    failure = "The video renderer stopped. Retry this source or choose another source."
                                    menu = true
                                    com.nowshowing.tv.diagnostics.CrashDiagnostics.record(ctx,
                                        if (detail.didCrash()) "WebView renderer crashed" else "WebView renderer reclaimed by system")
                                    return true
                                }
                                // Default SSL handling cancels certificate errors; never bypass it.
                            }
                            web.loadUrl(rootUrl)
                            post { if (!menu) focusPlayer() }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { released ->
                        released.release()
                        if (host === released) host = null
                    }
                )
            }
        }

        if (!menu && showHint) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Text(
                    text = "Arrows move pointer · OK clicks · Back opens controls",
                    color = NsTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(NsShape.cardRadius))
                        .background(NsSurface2.copy(alpha = 0.88f))
                        .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.cardRadius))
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }
        if (loading && !menu) {
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(NsShape.smallControlRadius))
                    .background(NsSurface2.copy(alpha = 0.90f))
                    .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.smallControlRadius))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), color = NsAccent, strokeWidth = 2.dp)
                Text("Opening ${state.currentSource.name}…", color = NsTextPrimary, fontSize = 16.sp)
            }
        }
        switchingIndicator?.let { indicatorText ->
            LaunchedEffect(indicatorText) {
                kotlinx.coroutines.delay(2500)
                switchingIndicator = null
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = 32.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    modifier = Modifier
                        .background(SurfaceDark.copy(alpha = 0.95f), shape = RoundedCornerShape(24.dp))
                        .border(1.dp, AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = AccentCyan, strokeWidth = 2.5.dp)
                    Text(indicatorText, color = TextPrimary, fontSize = 16.sp)
                }
            }
        }
        if (menu) {
            Column(
                Modifier.fillMaxHeight().width(480.dp).background(SurfaceDark.copy(alpha = 0.98f)).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(state.title, color = TextPrimary, fontSize = 24.sp, maxLines = 2)
                if (state.type == "series") {
                    Text("Season ${state.season} · Episode ${state.episode}", color = TextSecondary, fontSize = 16.sp)
                    if (state.episodeTitle.isNotBlank()) Text(state.episodeTitle, color = TextPrimary, fontSize = 16.sp)
                }
                Text(state.currentSource.name, color = AccentCyan, fontSize = 16.sp)
                if (loading) Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_opening_provider_page), color = TextMuted, fontSize = 16.sp)
                NsActionButton(
                    "Return to video", null, true,
                    Modifier.focusRequester(menuFocus)
                ) {
                    menu = false
                    host?.focusPlayer()
                }
                if (section == "controls" && state.type == "series") {
                    NsActionButton(if (state.advancingEpisode) "Loading next episode…" else "Next episode", null, true,
                        Modifier.focusRequester(nextFocus)) { viewModel.playNextEpisode() }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (section == "controls") {
                        if (failure != null || state.errorMessage != null) {
                            item { Text(failure ?: state.errorMessage.orEmpty(), color = AccentGold, fontSize = 16.sp) }
                        }
                        if (state.showSeriesComplete) {
                            item { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_you_reached_the_last_known), color = TextSecondary, fontSize = 16.sp) }
                        }
                        if (!seenHelp) {
                            item {
                                Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_arrows_move_the_pointer_ok),
                                    color = TextSecondary, fontSize = 16.sp)
                                NsActionButton("Got it", null) {
                                    seenHelp = true
                                    helpPrefs.edit().putBoolean("seen", true).apply()
                                }
                            }
                        }
                        item {
                            NsActionButton("Next source (${nextSource.name})", null) {
                                advanceSource()
                                menu = false
                                host?.focusPlayer()
                            }
                        }
                        item { NsActionButton("Change source", null) { section = "sources" } }
                        if (state.type == "series") {
                            state.episodeMessage?.let { message -> item { Text(message, color = AccentGold, fontSize = 16.sp) } }
                            item { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_automatic_advancement_is_unavailable_for), color = TextMuted, fontSize = 16.sp) }
                            item { NsActionButton("Episodes", null) { section = "episodes" } }
                        }
                        item { NsActionButton("Retry this source", null) {
                            failure = null
                            rendererGone = false
                            loading = true
                            attempt++
                        } }
                        item { NsActionButton("Remote help", null) { section = "help" } }
                        item { NsActionButton("Back to title", null, onClick = onBack) }
                    } else {
                        item { NsActionButton("Back to controls", null) { section = "controls" } }
                        when (section) {
                            "sources" -> {
                                item { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_choose_a_source), color = TextPrimary, fontSize = 20.sp) }
                                item { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_a_checkmark_shows_your_chosen), color = TextSecondary, fontSize = 16.sp) }
                                items(SourceRegistry.UNSUPPORTED_WEB_SOURCES, key = { it.id }) { source ->
                                    NsActionButton(
                                        (if (source.id == state.currentSource.id) "✓ " else "") + source.name,
                                        null, isAccent = source.id == state.currentSource.id
                                    ) { viewModel.selectSource(source) }
                                }
                            }
                            "episodes" -> {
                                item {
                                    Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_choose_a_season), color = TextPrimary, fontSize = 18.sp)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.totalSeasons) { index ->
                                            val season = index + 1
                                            NsActionButton("Season $season", null,
                                                isAccent = state.episodeListSeason == season) { viewModel.loadEpisodes(season) }
                                        }
                                    }
                                }
                                if (state.episodesLoading) {
                                    item { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_loading_episodes), color = TextSecondary, fontSize = 16.sp) }
                                } else if (state.episodeList.isEmpty()) {
                                    item {
                                        Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_episode_details_are_unavailable_you),
                                            color = TextSecondary, fontSize = 16.sp)
                                        NsActionButton("Retry episode list", null) { viewModel.loadEpisodes(state.episodeListSeason) }
                                    }
                                }
                                items(state.episodeList, key = { it.imdbID }) { episode ->
                                    val number = episode.episode.toIntOrNull() ?: 1
                                    val current = state.season == state.episodeListSeason && state.episode == number
                                    NsActionButton(
                                        (if (current) "✓ " else "") + "Episode $number · ${episode.title}",
                                        null, isAccent = current
                                    ) { viewModel.playEpisode(state.episodeListSeason, number) }
                                }
                                item { NsActionButton("Next episode", null) { viewModel.playNextEpisode() } }
                            }
                            "help" -> {
                                item { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.player_using_your_remote), color = TextPrimary, fontSize = 20.sp) }
                                item { Text(
                                    "Arrows: move the pointer.\nOK: click the provider’s buttons.\nHold an arrow: move faster.\nPlay/Pause: toggle playback.\nFF/RW: seek ±10 seconds.\nBack: leave fullscreen first, open controls next, then return to the title.\nMenu: open app controls.\n\nPlayback, seeking, and subtitles inside the video are controlled by the provider. If a page stays blank, use Next source, Retry this source, or Change source.",
                                    color = TextSecondary, fontSize = 16.sp
                                ) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Touch events reach cross-origin iframe controls without a JavaScript-to-native bridge. */
@SuppressLint("ViewConstructor")
internal class EmbedHost(
    context: Context,
    private val openMenu: () -> Unit = {},
    private val onNextSource: (() -> Unit)? = null
) : FrameLayout(context) {
    private var fullscreen: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    val web = PointerWebView(context)
    init {
        addView(web, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        web.onPointerChanged = { invalidate() }
        isFocusable = true
        isFocusableInTouchMode = true
    }
    private var released = false
    fun release(rendererTerminated: Boolean = false) {
        if (released) return
        released = true
        // Renderer callbacks must not be invoked after termination.
        fullscreen?.let { removeView(it) }
        fullscreen = null
        val callback = fullscreenCallback
        fullscreenCallback = null
        if (!rendererTerminated) callback?.onCustomViewHidden()
        web.onPointerChanged = {}
        if (!rendererTerminated) { web.onPause(); web.stopLoading() }
        removeAllViews()
        web.destroy()
    }
    fun pausePlayer() { if (!released) web.onPause() }
    fun resumePlayer() { if (!released) web.onResume() }
    fun focusPlayer() { if (!released) { requestFocus(); web.showPointer() } }
    fun showFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (fullscreen != null) { callback.onCustomViewHidden(); return }
        fullscreen = view
        fullscreenCallback = callback
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        focusPlayer()
    }
    fun exitFullscreen(): Boolean {
        val view = fullscreen ?: return false
        removeView(view)
        fullscreen = null
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        return true
    }
    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (fullscreen != null) web.drawPointer(canvas, false)
    }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (released) return false
        if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_MENU) {
            if (event.action == KeyEvent.ACTION_UP) {
                if (event.keyCode == KeyEvent.KEYCODE_MENU || !exitFullscreen()) openMenu()
                else focusPlayer()
            }
            return true
        }
        if (event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)) {
            if (event.action == KeyEvent.ACTION_DOWN &&
                (event.repeatCount == 0 || event.keyCode !in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER))) {
                web.pointerKey(event.keyCode, event.repeatCount, fullscreen ?: web)
            }
            return true
        }
        if (event.keyCode in listOf(
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_MEDIA_PLAY,
                KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
                KeyEvent.KEYCODE_MEDIA_REWIND
            )) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                handleMediaKey(event.keyCode)
            }
            return true
        }
        if (event.keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                onNextSource?.invoke()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    fun handleMediaKey(keyCode: Int): Boolean {
        if (released) return false
        val js = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> JS_MEDIA_PLAY_PAUSE
            KeyEvent.KEYCODE_MEDIA_PLAY -> JS_MEDIA_PLAY
            KeyEvent.KEYCODE_MEDIA_PAUSE -> JS_MEDIA_PAUSE
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> JS_MEDIA_FORWARD_10S
            KeyEvent.KEYCODE_MEDIA_REWIND -> JS_MEDIA_REWIND_10S
            else -> return false
        }
        web.evaluateJavascript(js, null)
        return true
    }

    companion object {
        internal fun mediaKeyJs(action: String): String = """
            (function() {
                try {
                    function findVideo() {
                        var v = document.querySelector('video');
                        if (v) return v;
                        var frames = document.querySelectorAll('iframe');
                        for (var i = 0; i < frames.length; i++) {
                            try {
                                var doc = frames[i].contentDocument || frames[i].contentWindow.document;
                                if (doc) {
                                    var fv = doc.querySelector('video');
                                    if (fv) return fv;
                                }
                            } catch (e) {}
                        }
                        return null;
                    }
                    var video = findVideo();
                    if (!video) return;
                    $action
                } catch (e) {}
            })();
        """.trimIndent()

        internal val JS_MEDIA_PLAY_PAUSE = mediaKeyJs(
            "if (video.paused) { var p = video.play(); if (p && typeof p.catch === 'function') p.catch(function(){}); } else { video.pause(); }"
        )
        internal val JS_MEDIA_PLAY = mediaKeyJs(
            "if (video.paused) { var p = video.play(); if (p && typeof p.catch === 'function') p.catch(function(){}); }"
        )
        internal val JS_MEDIA_PAUSE = mediaKeyJs(
            "if (!video.paused) { video.pause(); }"
        )
        internal val JS_MEDIA_FORWARD_10S = mediaKeyJs(
            "if (typeof video.currentTime === 'number') { video.currentTime = Math.min(video.duration || Infinity, video.currentTime + 10); }"
        )
        internal val JS_MEDIA_REWIND_10S = mediaKeyJs(
            "if (typeof video.currentTime === 'number') { video.currentTime = Math.max(0, video.currentTime - 10); }"
        )
    }
}

@SuppressLint("ViewConstructor")
internal class PointerWebView(context: Context) : WebView(context) {
    private val playbackPrefs = com.nowshowing.tv.playback.PlaybackPreferences(context)
    private val ringOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * resources.displayMetrics.density
        color = android.graphics.Color.argb(160, 0, 0, 0)
    }
    private val ringInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * resources.displayMetrics.density
        color = android.graphics.Color.argb(230, 245, 245, 247)
    }
    private val centerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.argb(180, 10, 132, 255)
    }
    private var px = 0f
    private var py = 0f
    private var pointerVisible = false
    var onPointerChanged: () -> Unit = {}
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        px = w / 2f; py = h / 2f
    }
    fun pointerKey(code: Int, repeatCount: Int = 0, target: View = this) {
        val speedMult = playbackPrefs.pointerSpeedMultiplier
        val step = PointerMotion.stepDp(repeatCount, speedMult) * resources.displayMetrics.density
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> px -= step
            KeyEvent.KEYCODE_DPAD_RIGHT -> px += step
            KeyEvent.KEYCODE_DPAD_UP -> py -= step
            KeyEvent.KEYCODE_DPAD_DOWN -> py += step
            else -> {
                val now = SystemClock.uptimeMillis()
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val event = MotionEvent.obtain(now, now, action, px, py, 0)
                    target.dispatchTouchEvent(event)
                    event.recycle()
                }
            }
        }
        px = px.coerceIn(0f, (width - 1).coerceAtLeast(0).toFloat())
        py = py.coerceIn(0f, (height - 1).coerceAtLeast(0).toFloat())
        showPointer()
    }
    fun showPointer() {
        pointerVisible = true
        invalidate()
        onPointerChanged()
        removeCallbacks(hidePointer)
        postDelayed(hidePointer, 3500)
    }
    private val hidePointer = Runnable { pointerVisible = false; invalidate(); onPointerChanged() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawPointer(canvas)
    }
    fun drawPointer(canvas: Canvas, includeScroll: Boolean = true) {
        if (pointerVisible) {
            val x = px + if (includeScroll) scrollX else 0
            val y = py + if (includeScroll) scrollY else 0
            val radius = 8f * resources.displayMetrics.density
            val dotRadius = 1.8f * resources.displayMetrics.density
            canvas.drawCircle(x, y, radius, ringOuter)
            canvas.drawCircle(x, y, radius, ringInner)
            canvas.drawCircle(x, y, dotRadius, centerDot)
        }
    }
    override fun onDetachedFromWindow() {
        removeCallbacks(hidePointer)
        super.onDetachedFromWindow()
    }
}
