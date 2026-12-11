package id.ac.ub.stealthproxy.ui.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import id.ac.ub.stealthproxy.R
import id.ac.ub.stealthproxy.TunnelManager
import id.ac.ub.stealthproxy.TunnelState
import id.ac.ub.stealthproxy.ui.theme.CardBorder
import id.ac.ub.stealthproxy.ui.theme.CardWhite
import id.ac.ub.stealthproxy.ui.theme.CharcoalDark
import id.ac.ub.stealthproxy.ui.theme.PlusJakartaSans
import id.ac.ub.stealthproxy.ui.theme.SoftOrangeTint
import id.ac.ub.stealthproxy.ui.theme.VibrantOrange
import id.ac.ub.stealthproxy.ui.theme.WarmInk
import id.ac.ub.stealthproxy.ui.theme.WarmMuted
import id.ac.ub.stealthproxy.ui.theme.warmPeachBackground

const val BRONE_HOME_URL = "https://brone.ub.ac.id"
const val VPN_PORTAL_URL = "https://vpn.ub.ac.id"

private val BroneAccentOrange = Color(0xFFEE8B2E)

private data class WebErrorState(
    val url: String,
    val errorCode: Int,
    val description: String
)

private class BrowserTab(
    val id: Long,
    initialUrl: String,
    val webView: WebView
) {
    var title by mutableStateOf(extractDisplayHost(initialUrl))
    var url by mutableStateOf(initialUrl)
    var loadProgress by mutableIntStateOf(0)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var pageError by mutableStateOf<WebErrorState?>(null)
    var hasLoadedInitialUrl by mutableStateOf(false)
}

fun isDirectPortalUrl(url: String): Boolean {
    val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull()
    return host == "vpn.ub.ac.id"
}

fun isAllowedUbUrl(url: String): Boolean {
    val lower = url.trim().lowercase()
    if (lower == "about:blank" || lower.startsWith("blob:") || lower.startsWith("data:")) {
        return true
    }
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val scheme = parsed.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https") {
        return false
    }
    val host = parsed.host?.lowercase() ?: return false
    return host == "ub.ac.id" || host.endsWith(".ub.ac.id")
}

private fun extractDisplayHost(url: String): String {
    val host = runCatching { Uri.parse(url).host }.getOrNull()
    return host?.takeIf { it.isNotBlank() } ?: url
}

private fun normalizeInputUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return BRONE_HOME_URL
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

private fun formatWebErrorMessage(error: WebErrorState, tunnelState: TunnelState): String {
    if (tunnelState is TunnelState.Error && !isDirectPortalUrl(error.url)) {
        return "Tunnel WireGuard bermasalah: ${tunnelState.message}"
    }
    return when (error.errorCode) {
        WebViewClient.ERROR_HOST_LOOKUP ->
            "Alamat ${extractDisplayHost(error.url)} tidak dapat ditemukan. Periksa koneksi internet atau config WireGuard."
        WebViewClient.ERROR_CONNECT,
        WebViewClient.ERROR_TIMEOUT ->
            "Koneksi ke ${extractDisplayHost(error.url)} terputus atau melewati batas waktu. Pastikan tunnel aktif."
        WebViewClient.ERROR_PROXY_AUTHENTICATION,
        WebViewClient.ERROR_BAD_URL ->
            "Permintaan tidak dapat diteruskan ke server tujuan."
        else -> {
            val desc = error.description.takeIf { it.isNotBlank() }
            if (desc != null) "Gagal memuat halaman ($desc)." else "Terjadi gangguan saat memuat halaman."
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BroneBrowserScreen(
    initialUrl: String,
    tunnelState: TunnelState,
    onBackToDashboard: () -> Unit,
    onOpenConfigSheet: () -> Unit,
    onReconnectTunnel: () -> Unit,
    onShowFileChooser: (ValueCallback<Array<Uri>>?, WebChromeClient.FileChooserParams?) -> Boolean
) {
    val context = LocalContext.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val proxySupported = remember { WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE) }

    var isEditingUrl by remember { mutableStateOf(false) }
    var isControlCollapsed by remember { mutableStateOf(false) }
    var isDockedRight by remember { mutableStateOf(true) }
    var isTopBarVisible by remember { mutableStateOf(true) }
    var hasShownDragHint by remember { mutableStateOf(false) }
    var isDraggingPill by remember { mutableStateOf(false) }
    var containerWidthPx by remember { mutableIntStateOf(0) }
    var collapsedPillWidthPx by remember { mutableIntStateOf(0) }
    var blockedExternalUrl by remember { mutableStateOf<String?>(null) }
    var showTabsSheet by remember { mutableStateOf(false) }

    var nextTabId by remember { mutableLongStateOf(1L) }
    val tabs = remember { mutableStateListOf<BrowserTab>() }
    var activeTabId by remember { mutableLongStateOf(0L) }
    var urlDraft by remember(initialUrl) { mutableStateOf(initialUrl) }
    var appliedProxyState by remember { mutableStateOf<Boolean?>(null) }

    val pillOffsetX = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val latestTunnelState by rememberUpdatedState(tunnelState)
    val latestOnShowFileChooser by rememberUpdatedState(onShowFileChooser)
    val latestActiveTabId by rememberUpdatedState(activeTabId)
    val latestIsEditingUrl by rememberUpdatedState(isEditingUrl)
    val focusRequester = remember { FocusRequester() }

    fun syncProxyController(useProxy: Boolean, onReady: () -> Unit) {
        if (!proxySupported) {
            appliedProxyState = false
            onReady()
            return
        }
        if (appliedProxyState == useProxy) {
            onReady()
            return
        }
        val controller = ProxyController.getInstance()
        if (useProxy) {
            val proxyConfig = ProxyConfig.Builder()
                .addProxyRule("http://${TunnelManager.DEFAULT_LISTEN_ADDR}")
                .addBypassRule("<local>")
                .build()
            runCatching {
                controller.setProxyOverride(proxyConfig, mainExecutor) {
                    appliedProxyState = true
                    onReady()
                }
            }.onFailure {
                onReady()
            }
        } else {
            runCatching {
                controller.clearProxyOverride(mainExecutor) {
                    appliedProxyState = false
                    onReady()
                }
            }.onFailure {
                onReady()
            }
        }
    }

    fun createBrowserTab(startUrl: String): BrowserTab {
        val tabId = nextTabId++
        lateinit var tabRef: BrowserTab
        val webView = WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = userAgentString.orEmpty()
                    .replace("; wv)", ")")
                    .replace("; wv", "")
            }

            val webViewInstance = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webViewInstance, true)
            }

            setDownloadListener { url, _, contentDisposition, mimeType, _ ->
                handleDownload(context, url, contentDisposition, mimeType)
            }

            setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                if (tabId != latestActiveTabId) return@setOnScrollChangeListener
                if (scrollY <= 16) {
                    isTopBarVisible = true
                } else if (scrollY - oldScrollY > 12 && !latestIsEditingUrl) {
                    isTopBarVisible = false
                } else if (oldScrollY - scrollY > 12) {
                    isTopBarVisible = true
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    tabRef.loadProgress = newProgress
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    val cleaned = title?.trim()
                    if (!cleaned.isNullOrBlank()) {
                        tabRef.title = cleaned
                    }
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    return latestOnShowFileChooser(filePathCallback, fileChooserParams)
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    if (request == null || !request.isForMainFrame) return false
                    val targetUrl = request.url?.toString().orEmpty()
                    if (targetUrl.isBlank()) return false

                    if (!targetUrl.startsWith("http://", ignoreCase = true) &&
                        !targetUrl.startsWith("https://", ignoreCase = true)
                    ) {
                        if (isAllowedUbUrl(targetUrl)) {
                            return false
                        }
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                        }
                        return true
                    }

                    if (!isAllowedUbUrl(targetUrl)) {
                        blockedExternalUrl = targetUrl
                        return true
                    }

                    val targetShouldUseProxy =
                        latestTunnelState is TunnelState.Connected && !isDirectPortalUrl(targetUrl)

                    if (targetShouldUseProxy != appliedProxyState) {
                        tabRef.url = targetUrl
                        if (tabId == latestActiveTabId && !latestIsEditingUrl) {
                            urlDraft = targetUrl
                        }
                        tabRef.pageError = null
                        syncProxyController(targetShouldUseProxy) {
                            view?.loadUrl(targetUrl)
                        }
                        return true
                    }

                    return false
                }

                override fun onPageStarted(
                    view: WebView?,
                    url: String?,
                    favicon: Bitmap?
                ) {
                    if (tabId == latestActiveTabId) {
                        isTopBarVisible = true
                    }
                    if (!url.isNullOrBlank() && url != "about:blank") {
                        tabRef.url = url
                        if (tabId == latestActiveTabId && !latestIsEditingUrl) {
                            urlDraft = url
                        }
                        tabRef.pageError = null
                    }
                    tabRef.canGoBack = view?.canGoBack() ?: false
                    tabRef.canGoForward = view?.canGoForward() ?: false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    tabRef.loadProgress = 100
                    if (!url.isNullOrBlank() && url != "about:blank") {
                        tabRef.url = url
                        if (tabId == latestActiveTabId && !latestIsEditingUrl) {
                            urlDraft = url
                        }
                    }
                    val pageTitle = view?.title?.trim()
                    if (!pageTitle.isNullOrBlank()) {
                        tabRef.title = pageTitle
                    } else if (!url.isNullOrBlank()) {
                        tabRef.title = extractDisplayHost(url)
                    }
                    tabRef.canGoBack = view?.canGoBack() ?: false
                    tabRef.canGoForward = view?.canGoForward() ?: false
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        view?.stopLoading()
                        view?.visibility = View.GONE
                        tabRef.pageError = WebErrorState(
                            url = request.url?.toString() ?: tabRef.url,
                            errorCode = error?.errorCode ?: -1,
                            description = error?.description?.toString().orEmpty()
                        )
                    }
                }
            }
        }
        tabRef = BrowserTab(id = tabId, initialUrl = startUrl, webView = webView)
        tabs.add(tabRef)
        return tabRef
    }

    remember(initialUrl) {
        if (tabs.isEmpty()) {
            val first = createBrowserTab(initialUrl)
            activeTabId = first.id
            urlDraft = first.url
        }
        true
    }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val activeUrl = activeTab.url
    val loadProgress = activeTab.loadProgress
    val canGoBack = activeTab.canGoBack
    val canGoForward = activeTab.canGoForward
    val pageError = activeTab.pageError

    fun loadWithProxySync(targetUrl: String, tab: BrowserTab = activeTab) {
        val normalized = normalizeInputUrl(targetUrl)
        if (!isAllowedUbUrl(normalized)) {
            blockedExternalUrl = normalized
            return
        }
        tab.url = normalized
        if (tab.id == activeTabId) {
            urlDraft = normalized
        }
        tab.pageError = null
        val targetUseProxy = latestTunnelState is TunnelState.Connected && !isDirectPortalUrl(normalized)
        syncProxyController(targetUseProxy) {
            tab.hasLoadedInitialUrl = true
            tab.webView.loadUrl(normalized)
        }
    }

    fun selectTab(tabId: Long) {
        val target = tabs.firstOrNull { it.id == tabId } ?: return
        activeTabId = target.id
        urlDraft = target.url
        isEditingUrl = false
        isTopBarVisible = true
        showTabsSheet = false
    }

    fun openNewTab() {
        val created = createBrowserTab(BRONE_HOME_URL)
        activeTabId = created.id
        urlDraft = created.url
        isEditingUrl = false
        isTopBarVisible = true
        showTabsSheet = false
    }

    fun closeTab(tabId: Long) {
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx < 0) return
        val removed = tabs.removeAt(idx)
        removed.webView.apply {
            stopLoading()
            (parent as? ViewGroup)?.removeView(this)
            destroy()
        }
        if (tabs.isEmpty()) {
            val fresh = createBrowserTab(BRONE_HOME_URL)
            activeTabId = fresh.id
            urlDraft = fresh.url
            isTopBarVisible = true
        } else if (activeTabId == tabId) {
            val next = tabs[(idx - 1).coerceAtLeast(0)]
            activeTabId = next.id
            urlDraft = next.url
            isTopBarVisible = true
        }
    }

    LaunchedEffect(isControlCollapsed) {
        if (isControlCollapsed) {
            if (!hasShownDragHint) {
                hasShownDragHint = true
                delay(120)
                val nudgePx = with(density) { (if (isDockedRight) -28.dp else 28.dp).toPx() }
                pillOffsetX.animateTo(nudgePx, animationSpec = tween(durationMillis = 220))
                pillOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        } else {
            isDraggingPill = false
            pillOffsetX.snapTo(0f)
        }
    }

    val isDirectMode = isDirectPortalUrl(activeUrl)
    val shouldUseProxy = tunnelState is TunnelState.Connected && !isDirectMode

    LaunchedEffect(isEditingUrl) {
        if (isEditingUrl) {
            focusRequester.requestFocus()
        }
    }

    // Keep ProxyController synchronized whenever tunnelState or active tab changes.
    LaunchedEffect(shouldUseProxy, tunnelState, activeTab.id) {
        val waitingTunnelForBrone = !isDirectPortalUrl(activeTab.url) && tunnelState is TunnelState.Connecting

        if (waitingTunnelForBrone && !activeTab.hasLoadedInitialUrl) {
            return@LaunchedEffect
        }

        val previousProxyState = appliedProxyState
        syncProxyController(shouldUseProxy) {
            if (!activeTab.hasLoadedInitialUrl) {
                activeTab.hasLoadedInitialUrl = true
                activeTab.webView.loadUrl(activeTab.url)
            } else if (previousProxyState != shouldUseProxy && !isDirectPortalUrl(activeTab.url) && shouldUseProxy) {
                activeTab.pageError = null
                activeTab.webView.reload()
            }
        }
    }

    BackHandler {
        when {
            showTabsSheet -> showTabsSheet = false
            isEditingUrl -> isEditingUrl = false
            activeTab.webView.canGoBack() -> {
                activeTab.pageError = null
                activeTab.webView.goBack()
            }
            else -> onBackToDashboard()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tabs.forEach { tab ->
                tab.webView.apply {
                    stopLoading()
                    (parent as? ViewGroup)?.removeView(this)
                    destroy()
                }
            }
            tabs.clear()
        }
    }

    val statusDotColor = when {
        isDirectMode -> Color(0xFF0077B6)
        tunnelState is TunnelState.Connected -> Color(0xFF10B981)
        tunnelState is TunnelState.Connecting -> Color(0xFFF59E0B)
        else -> Color(0xFFE11D48)
    }
    val isConnectingDot = !isDirectMode && tunnelState is TunnelState.Connecting
    val animatedLoadProgress by animateFloatAsState(
        targetValue = loadProgress.coerceIn(0, 100) / 100f,
        animationSpec = tween(durationMillis = 150),
        label = "webLoadProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .warmPeachBackground()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Auto-Hide Floating Omnibox
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isTopBarVisible || isEditingUrl || pageError != null,
                    enter = slideInVertically(animationSpec = tween(220)) { -it } +
                        expandVertically(animationSpec = tween(220), expandFrom = Alignment.Top) +
                        fadeIn(animationSpec = tween(180)),
                    exit = slideOutVertically(animationSpec = tween(200)) { -it } +
                        shrinkVertically(animationSpec = tween(200), shrinkTowards = Alignment.Top) +
                        fadeOut(animationSpec = tween(160))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    color = CardWhite,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CardBorder),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TunnelStatusDot(
                            color = statusDotColor,
                            isPulsing = isConnectingDot
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        if (isEditingUrl) {
                            BasicTextField(
                                value = urlDraft,
                                onValueChange = { urlDraft = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = WarmInk,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(VibrantOrange),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        isEditingUrl = false
                                        loadWithProxySync(urlDraft)
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester)
                            )

                            if (urlDraft.isNotEmpty()) {
                                IconButton(
                                    onClick = { urlDraft = "" },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus URL",
                                        tint = WarmMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    isEditingUrl = false
                                    loadWithProxySync(urlDraft)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Buka URL",
                                    tint = VibrantOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        urlDraft = activeUrl
                                        isEditingUrl = true
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDirectMode) Icons.Rounded.Public else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (isDirectMode) Color(0xFF0077B6) else WarmMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = extractDisplayHost(activeUrl),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarmInk,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isDirectMode) {
                                    Surface(
                                        color = Color(0xFFE0F2FE),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "Direct",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF0369A1),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                isEditingUrl = false
                                activeTab.pageError = null
                                val current = activeTab.webView.url?.takeIf { it.isNotBlank() } ?: activeUrl
                                loadWithProxySync(current)
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Muat Ulang",
                                tint = WarmInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = loadProgress in 1..99,
                    enter = fadeIn(animationSpec = tween(150)),
                    exit = fadeOut(animationSpec = tween(220))
                ) {
                    LinearProgressIndicator(
                        progress = { animatedLoadProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp)
                            .padding(top = 4.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50)),
                        color = BroneAccentOrange,
                        trackColor = SoftOrangeTint
                    )
                }
                    }
                }
            }

            // WebView & Native Error / Connecting Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        val activeWv = activeTab.webView
                        if (container.childCount != 1 || container.getChildAt(0) !== activeWv) {
                            container.removeAllViews()
                            (activeWv.parent as? ViewGroup)?.removeView(activeWv)
                            container.addView(
                                activeWv,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                        activeWv.visibility = if (pageError != null) View.GONE else View.VISIBLE
                    }
                )

                val currentError = pageError
                if (currentError != null) {
                    NativeWebErrorView(
                        message = formatWebErrorMessage(currentError, tunnelState),
                        onRetry = {
                            activeTab.pageError = null
                            if (!isDirectPortalUrl(currentError.url) && tunnelState !is TunnelState.Connected) {
                                onReconnectTunnel()
                            } else {
                                loadWithProxySync(currentError.url)
                            }
                        },
                        onOpenConfigSheet = onOpenConfigSheet
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = currentError == null &&
                        !activeTab.hasLoadedInitialUrl &&
                        !isDirectMode &&
                        tunnelState is TunnelState.Connecting,
                    enter = fadeIn(animationSpec = tween(200)),
                    exit = fadeOut(animationSpec = tween(180))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .warmPeachBackground()
                            .padding(bottom = 84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = CardWhite,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, CardBorder),
                            shadowElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = VibrantOrange,
                                    modifier = Modifier.size(30.dp),
                                    strokeWidth = 3.dp
                                )
                                Text(
                                    text = "Menghubungkan jalur WireGuard UB...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarmInk,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Anchored-Edge Collapsible + Horizontally Draggable Floating Dark Control Bar
        val maxTravelPx = if (containerWidthPx > 0 && collapsedPillWidthPx > 0) {
            (containerWidthPx - collapsedPillWidthPx).coerceAtLeast(0).toFloat()
        } else {
            0f
        }
        val minDragX = if (isDockedRight) -maxTravelPx else 0f
        val maxDragX = if (isDockedRight) 0f else maxTravelPx

        val pillDragScaleState = animateFloatAsState(
            targetValue = if (isControlCollapsed && isDraggingPill) 1.04f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "pillDragScale"
        )

        val pillSpringSpec = spring<androidx.compose.ui.unit.IntSize>(
            dampingRatio = 0.84f,
            stiffness = 500f
        )
        val anchorHorizontal = if (isDockedRight) Alignment.End else Alignment.Start
        val anchorContentAlign = if (isDockedRight) Alignment.CenterEnd else Alignment.CenterStart

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .onSizeChanged { containerWidthPx = it.width }
        ) {
            Surface(
                modifier = Modifier
                    .align(if (isDockedRight) Alignment.BottomEnd else Alignment.BottomStart)
                    .then(
                        if (isControlCollapsed) {
                            Modifier
                                .offset { IntOffset(pillOffsetX.value.roundToInt(), 0) }
                                .graphicsLayer {
                                    scaleX = pillDragScaleState.value
                                    scaleY = pillDragScaleState.value
                                }
                                .pointerInput(isDockedRight, maxTravelPx) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { isDraggingPill = true },
                                        onHorizontalDrag = { _, dragAmount ->
                                            coroutineScope.launch {
                                                val next = (pillOffsetX.value + dragAmount)
                                                    .coerceIn(minDragX, maxDragX)
                                                pillOffsetX.snapTo(next)
                                            }
                                        },
                                        onDragEnd = {
                                            isDraggingPill = false
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            coroutineScope.launch {
                                                val shouldCrossToLeft =
                                                    isDockedRight && maxTravelPx > 0f && pillOffsetX.value < -maxTravelPx / 2f
                                                val shouldCrossToRight =
                                                    !isDockedRight && maxTravelPx > 0f && pillOffsetX.value > maxTravelPx / 2f
                                                when {
                                                    shouldCrossToLeft -> {
                                                        pillOffsetX.animateTo(
                                                            targetValue = -maxTravelPx,
                                                            animationSpec = spring(
                                                                dampingRatio = 0.84f,
                                                                stiffness = 500f
                                                            )
                                                        )
                                                        isDockedRight = false
                                                        pillOffsetX.snapTo(0f)
                                                    }
                                                    shouldCrossToRight -> {
                                                        pillOffsetX.animateTo(
                                                            targetValue = maxTravelPx,
                                                            animationSpec = spring(
                                                                dampingRatio = 0.84f,
                                                                stiffness = 500f
                                                            )
                                                        )
                                                        isDockedRight = true
                                                        pillOffsetX.snapTo(0f)
                                                    }
                                                    else -> {
                                                        pillOffsetX.animateTo(
                                                            targetValue = 0f,
                                                            animationSpec = spring(
                                                                dampingRatio = 0.84f,
                                                                stiffness = 500f
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            isDraggingPill = false
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            coroutineScope.launch {
                                                pillOffsetX.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.84f,
                                                        stiffness = 500f
                                                    )
                                                )
                                            }
                                        }
                                    )
                                }
                        } else {
                            Modifier
                        }
                    ),
                color = CharcoalDark,
                shape = RoundedCornerShape(50),
                shadowElevation = 8.dp
            ) {
                Box(contentAlignment = anchorContentAlign) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isControlCollapsed,
                        enter = expandHorizontally(
                            animationSpec = pillSpringSpec,
                            expandFrom = anchorHorizontal
                        ) + fadeIn(animationSpec = tween(durationMillis = 160, delayMillis = 50)),
                        exit = shrinkHorizontally(
                            animationSpec = pillSpringSpec,
                            shrinkTowards = anchorHorizontal
                        ) + fadeOut(animationSpec = tween(durationMillis = 110))
                    ) {
                        Row(
                            modifier = Modifier
                                .onSizeChanged { collapsedPillWidthPx = it.width }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = "Geser pill",
                                tint = Color(0xFF9CA3AF),
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(18.dp)
                            )

                            IconButton(
                                onClick = { isControlCollapsed = false },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDockedRight) {
                                        Icons.Rounded.ChevronLeft
                                    } else {
                                        Icons.Rounded.ChevronRight
                                    },
                                    contentDescription = "Perluas Menu",
                                    tint = BroneAccentOrange,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isControlCollapsed,
                        enter = expandHorizontally(
                            animationSpec = pillSpringSpec,
                            expandFrom = anchorHorizontal
                        ) + fadeIn(animationSpec = tween(durationMillis = 160, delayMillis = 50)),
                        exit = shrinkHorizontally(
                            animationSpec = pillSpringSpec,
                            shrinkTowards = anchorHorizontal
                        ) + fadeOut(animationSpec = tween(durationMillis = 110))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    activeTab.pageError = null
                                    activeTab.webView.goBack()
                                },
                                enabled = canGoBack,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali",
                                    tint = if (canGoBack) Color(0xFFFAF7F4) else Color(0xFFFAF7F4).copy(alpha = 0.32f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    activeTab.pageError = null
                                    activeTab.webView.goForward()
                                },
                                enabled = canGoForward,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Maju",
                                    tint = if (canGoForward) Color(0xFFFAF7F4) else Color(0xFFFAF7F4).copy(alpha = 0.32f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Tab Counter Button
                            IconButton(
                                onClick = { showTabsSheet = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .border(
                                            width = 1.8.dp,
                                            color = Color(0xFFFAF7F4),
                                            shape = RoundedCornerShape(5.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${tabs.size}",
                                        fontFamily = PlusJakartaSans,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        lineHeight = 11.sp,
                                        color = Color(0xFFFAF7F4)
                                    )
                                }
                            }

                            // Home / Dashboard Icon-Only Pill
                            Surface(
                                onClick = onBackToDashboard,
                                color = Color(0xFFEA580C),
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = "Dashboard",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Collapse Button
                            IconButton(
                                onClick = { isControlCollapsed = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDockedRight) {
                                        Icons.Rounded.ChevronRight
                                    } else {
                                        Icons.Rounded.ChevronLeft
                                    },
                                    contentDescription = "Ciutkan Bar",
                                    tint = Color(0xFFFAF7F4).copy(alpha = 0.78f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showTabsSheet) {
            BrowserTabsBottomSheet(
                tabs = tabs,
                activeTabId = activeTab.id,
                onDismiss = { showTabsSheet = false },
                onNewTab = { openNewTab() },
                onSelectTab = { selectTab(it) },
                onCloseTab = { closeTab(it) }
            )
        }

        val blockedUrl = blockedExternalUrl
        if (blockedUrl != null) {
            AlertDialog(
                onDismissRequest = { blockedExternalUrl = null },
                containerColor = CardWhite,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text(
                        text = "Akses Eksklusif UB",
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmInk,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Browser ini hanya mengizinkan akses ke domain *.ub.ac.id",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WarmInk
                        )
                        Text(
                            text = extractDisplayHost(blockedUrl),
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmMuted
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            blockedExternalUrl = null
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(blockedUrl)))
                            }
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VibrantOrange,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Buka di Browser HP")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { blockedExternalUrl = null }) {
                        Text("Tutup", color = WarmMuted)
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserTabsBottomSheet(
    tabs: List<BrowserTab>,
    activeTabId: Long,
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onSelectTab: (Long) -> Unit,
    onCloseTab: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        contentColor = WarmInk,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tab Aktif (${tabs.size})",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = WarmInk
                )

                Surface(
                    onClick = onNewTab,
                    shape = CircleShape,
                    color = Color(0xFFEA580C)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Tab Baru",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items = tabs, key = { it.id }) { tab ->
                    val isActive = tab.id == activeTabId
                    Surface(
                        onClick = { onSelectTab(tab.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isActive) Color(0xFFFFF7ED) else Color(0xFFFAF7F4),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isActive) Color(0xFFEA580C) else CardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) Color(0xFFFFEDD5) else Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = if (isActive) Color(0xFFEA580C) else WarmMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = tab.title.ifBlank { extractDisplayHost(tab.url) },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WarmInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = extractDisplayHost(tab.url),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { onCloseTab(tab.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Tutup Tab",
                                    tint = WarmMuted,
                                    modifier = Modifier.size(18.dp)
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
private fun TunnelStatusDot(
    color: Color,
    isPulsing: Boolean
) {
    val animatedColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(durationMillis = 250),
        label = "statusDotColor"
    )
    val pulseAlphaState = if (isPulsing) {
        rememberInfiniteTransition(label = "statusDotPulse").animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700),
                repeatMode = RepeatMode.Reverse
            ),
            label = "statusDotPulseAlpha"
        )
    } else {
        null
    }

    Box(
        modifier = Modifier
            .size(9.dp)
            .graphicsLayer {
                alpha = pulseAlphaState?.value ?: 1f
            }
            .clip(CircleShape)
            .background(animatedColor)
    )
}

@Composable
private fun NativeWebErrorView(
    message: String,
    onRetry: () -> Unit,
    onOpenConfigSheet: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .warmPeachBackground()
            .padding(horizontal = 24.dp)
            .padding(bottom = 84.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CardWhite,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CardBorder),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.brone_mask_head),
                    contentDescription = null,
                    modifier = Modifier.size(88.dp)
                )

                Text(
                    text = "Halaman Tidak Dapat Dimuat",
                    style = MaterialTheme.typography.titleLarge,
                    color = WarmInk,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VibrantOrange,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Coba Lagi",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenConfigSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardWhite,
                        contentColor = WarmInk
                    )
                ) {
                    Text(
                        text = "Ganti Config",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private fun handleDownload(
    context: Context,
    url: String,
    contentDisposition: String?,
    mimeType: String?
) {
    if (!url.startsWith("http://", ignoreCase = true) &&
        !url.startsWith("https://", ignoreCase = true)
    ) {
        Toast.makeText(context, context.getString(R.string.err_download_failed), Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            if (!mimeType.isNullOrBlank()) {
                setMimeType(mimeType)
            }
            CookieManager.getInstance().getCookie(url)?.let { cookie ->
                addRequestHeader("Cookie", cookie)
            }
            setTitle(fileName)
            setDescription(context.getString(R.string.download_in_progress))
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        }
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
        Toast.makeText(
            context,
            context.getString(R.string.downloading_file, fileName),
            Toast.LENGTH_SHORT
        ).show()
    }.onFailure {
        Toast.makeText(context, context.getString(R.string.err_download_failed), Toast.LENGTH_SHORT).show()
    }
}
