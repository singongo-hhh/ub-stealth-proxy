package id.ac.ub.stealthproxy.ui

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
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import id.ac.ub.stealthproxy.R
import id.ac.ub.stealthproxy.TunnelManager
import id.ac.ub.stealthproxy.TunnelState
import id.ac.ub.stealthproxy.ui.theme.LocalStatusColors

private data class PortalChip(
    val label: String,
    val url: String,
    val host: String,
    val icon: ImageVector
)

private data class WebViewErrorInfo(
    val errorCode: Int,
    val description: String,
    val failingUrl: String
)

private val UB_PORTALS = listOf(
    PortalChip("Brone", "https://brone.ub.ac.id", "brone.ub.ac.id", Icons.Filled.School),
    PortalChip("SIAM", "https://siam.ub.ac.id", "siam.ub.ac.id", Icons.Filled.Badge),
    PortalChip("Gapura", "https://gapura.ub.ac.id", "gapura.ub.ac.id", Icons.Filled.Dashboard),
    PortalChip(
        "Jurnal UB",
        "https://e-resources.perpus.ub.ac.id",
        "e-resources.perpus.ub.ac.id",
        Icons.Filled.MenuBook
    )
)

const val URL_BRONE = "https://brone.ub.ac.id"
const val URL_VPN_PORTAL = "https://vpn.ub.ac.id"

private fun isDirectPortalUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val host = runCatching { Uri.parse(url).host }.getOrNull()?.lowercase().orEmpty()
    return host == "vpn.ub.ac.id" || host.endsWith(".vpn.ub.ac.id")
}

private fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return URL_BRONE
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

private fun extractHost(url: String): String {
    return runCatching { Uri.parse(url).host }.getOrNull()?.lowercase().orEmpty()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    tunnelState: TunnelState,
    hasConfig: Boolean,
    initialUrl: String,
    onPickConfig: () -> Unit,
    onReconnect: () -> Unit,
    onOpenTutorial: () -> Unit,
    onShowFileChooser: (ValueCallback<Array<Uri>>?, WebChromeClient.FileChooserParams?) -> Boolean,
    onBackToSetup: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val statusColors = LocalStatusColors.current

    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var omniboxText by remember(initialUrl) { mutableStateOf(initialUrl) }
    var isOmniboxFocused by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var directBypassMode by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }
    var webError by remember { mutableStateOf<WebViewErrorInfo?>(null) }

    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var appliedProxyEnabled by remember { mutableStateOf<Boolean?>(null) }
    var initialLoadDispatched by remember { mutableStateOf(false) }
    var unsupportedToastShown by remember { mutableStateOf(false) }

    val latestTunnelState by rememberUpdatedState(tunnelState)
    val latestHasConfig by rememberUpdatedState(hasConfig)
    val latestDirectBypass by rememberUpdatedState(directBypassMode)
    val latestShowFileChooser by rememberUpdatedState(onShowFileChooser)

    fun computeShouldUseProxy(targetUrl: String): Boolean {
        return latestHasConfig &&
            latestTunnelState is TunnelState.Connected &&
            !latestDirectBypass &&
            !isDirectPortalUrl(targetUrl)
    }

    fun applyProxyAndExecute(
        targetUrl: String,
        action: () -> Unit
    ) {
        val shouldUseProxy = computeShouldUseProxy(targetUrl)
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            if (shouldUseProxy && !unsupportedToastShown) {
                unsupportedToastShown = true
                Toast.makeText(
                    context,
                    context.getString(R.string.err_proxy_override_unsupported),
                    Toast.LENGTH_LONG
                ).show()
            }
            action()
            return
        }

        if (appliedProxyEnabled == shouldUseProxy) {
            action()
            return
        }

        val executor = ContextCompat.getMainExecutor(context)
        val controller = ProxyController.getInstance()
        if (shouldUseProxy) {
            val proxyConfig = ProxyConfig.Builder()
                .addProxyRule("http://${TunnelManager.DEFAULT_LISTEN_ADDR}")
                .addBypassRule("<local>")
                .build()
            controller.setProxyOverride(proxyConfig, executor) {
                appliedProxyEnabled = true
                action()
            }
        } else {
            controller.clearProxyOverride(executor) {
                appliedProxyEnabled = false
                action()
            }
        }
    }

    fun navigateTo(rawUrl: String, forceReload: Boolean = false) {
        val target = normalizeUrl(rawUrl)
        currentUrl = target
        if (!isOmniboxFocused) {
            omniboxText = target
        }
        webError = null
        focusManager.clearFocus()

        val webView = webViewInstance ?: return
        initialLoadDispatched = true
        applyProxyAndExecute(target) {
            if (forceReload) {
                webView.reload()
            } else {
                webView.loadUrl(target)
            }
        }
    }

    // Handle initial load and proxy mode updates when tunnel state or direct bypass changes
    LaunchedEffect(webViewInstance, tunnelState, directBypassMode, hasConfig) {
        val webView = webViewInstance ?: return@LaunchedEffect
        if (!initialLoadDispatched) {
            val isDirect = !hasConfig || directBypassMode || isDirectPortalUrl(currentUrl)
            if (isDirect || tunnelState is TunnelState.Connected) {
                initialLoadDispatched = true
                webError = null
                applyProxyAndExecute(currentUrl) {
                    webView.loadUrl(currentUrl)
                }
            }
        } else {
            val desiredProxy = computeShouldUseProxy(currentUrl)
            if (appliedProxyEnabled != desiredProxy) {
                webError = null
                applyProxyAndExecute(currentUrl) {
                    webView.loadUrl(currentUrl)
                }
            }
        }
    }

    // Back navigation: WebView history first, or return to ConfigSetupScreen when !hasConfig
    BackHandler(enabled = canGoBack || !hasConfig) {
        val webView = webViewInstance
        if (webView != null && webView.canGoBack()) {
            webError = null
            webView.goBack()
        } else if (!hasConfig) {
            onBackToSetup()
        }
    }

    // Cleanup WebView instance cleanly when leaving composition
    DisposableEffect(Unit) {
        onDispose {
            webViewInstance?.apply {
                stopLoading()
                destroy()
            }
            webViewInstance = null
        }
    }

    // Determine Status Pill appearance
    val isCurrentDirect = !hasConfig || directBypassMode || isDirectPortalUrl(currentUrl)
    val (statusLabel, statusColor, shouldPulse) = when {
        isCurrentDirect -> Triple("Direct", statusColors.direct, false)
        tunnelState is TunnelState.Connected -> Triple("Aktif", statusColors.active, true)
        tunnelState is TunnelState.Connecting -> Triple("Menghubungkan...", statusColors.connecting, true)
        else -> Triple("Terputus", statusColors.error, false)
    }

    val pulseTransition = rememberInfiniteTransition(label = "statusPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (shouldPulse) 0.3f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
    ) {
        // Compact Top App Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Animated Status Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showStatusDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .alpha(if (shouldPulse) pulseAlpha else 1f)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Pill Omnibox / Address Bar
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isHttps = currentUrl.startsWith("https://", ignoreCase = true)
                            Icon(
                                imageVector = if (isHttps) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = if (isHttps) "HTTPS" else "HTTP",
                                tint = if (isHttps) statusColors.active else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (omniboxText.isEmpty()) {
                                    Text(
                                        text = "https://brone.ub.ac.id",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = omniboxText,
                                    onValueChange = { omniboxText = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(
                                        imeAction = ImeAction.Go,
                                        keyboardType = KeyboardType.Uri
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = { navigateTo(omniboxText) }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { focusState ->
                                            isOmniboxFocused = focusState.isFocused
                                            if (!focusState.isFocused && omniboxText.isBlank()) {
                                                omniboxText = currentUrl
                                            }
                                        }
                                )
                            }

                            if (isOmniboxFocused && omniboxText.isNotEmpty()) {
                                IconButton(
                                    onClick = { omniboxText = "" },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Hapus URL",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    val reloadTarget = if (webError != null) {
                                        webError?.failingUrl ?: currentUrl
                                    } else {
                                        currentUrl
                                    }
                                    navigateTo(reloadTarget, forceReload = webError == null)
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Muat Ulang",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Overflow Menu
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Menu",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Ganti File .conf") },
                                leadingIcon = {
                                    Icon(Icons.Filled.UploadFile, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onPickConfig()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Panduan Penggunaan (Tutorial)") },
                                leadingIcon = {
                                    Icon(Icons.Filled.HelpOutline, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenTutorial()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (directBypassMode) {
                                            "Mode Direct / Bypass: Aktif"
                                        } else {
                                            "Mode Direct / Bypass Sementara"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (directBypassMode) {
                                            Icons.Filled.Check
                                        } else {
                                            Icons.Filled.SwapHoriz
                                        },
                                        contentDescription = null,
                                        tint = if (directBypassMode) {
                                            statusColors.direct
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    directBypassMode = !directBypassMode
                                }
                            )
                        }
                    }
                }

                // 2.dp Loading Progress Indicator directly below top bar
                if (isLoading && loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Transparent
                    )
                }

                // Quick Portal Chips
                val activeHost = extractHost(currentUrl)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(UB_PORTALS) { portal ->
                        val selected = activeHost == portal.host
                        FilterChip(
                            selected = selected,
                            onClick = { navigateTo(portal.url) },
                            label = {
                                Text(
                                    text = portal.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = portal.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
            }
        }

        // Direct mode banner when no .conf is configured yet (for downloading from vpn.ub.ac.id)
        AnimatedVisibility(visible = !hasConfig) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = statusColors.direct.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = statusColors.direct,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Mode Direct aktif untuk mengunduh .conf dari vpn.ub.ac.id",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = onPickConfig,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Import .conf",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        // Main Content Area: WebView + Custom Native Error View
        val activeError = webError ?: if (!initialLoadDispatched && !isCurrentDirect && tunnelState is TunnelState.Error) {
            WebViewErrorInfo(
                errorCode = -1,
                description = tunnelState.message,
                failingUrl = currentUrl
            )
        } else {
            null
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    createConfiguredWebView(
                        context = ctx,
                        onUrlChanged = { newUrl ->
                            currentUrl = newUrl
                            if (!isOmniboxFocused) {
                                omniboxText = newUrl
                            }
                        },
                        onPageStart = { startUrl ->
                            webError = null
                            isLoading = true
                            currentUrl = startUrl
                            if (!isOmniboxFocused) {
                                omniboxText = startUrl
                            }
                        },
                        onPageFinish = { view ->
                            isLoading = false
                            canGoBack = view?.canGoBack() == true
                        },
                        onProgress = { progress ->
                            loadProgress = progress
                            isLoading = progress < 100
                        },
                        onShouldOverride = { view, nextUrl ->
                            val isHttp = nextUrl.startsWith("http://", ignoreCase = true) ||
                                nextUrl.startsWith("https://", ignoreCase = true)
                            if (!isHttp) {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(nextUrl)))
                                }
                                return@createConfiguredWebView true
                            }

                            val nextShouldUseProxy = computeShouldUseProxy(nextUrl)
                            if (appliedProxyEnabled != nextShouldUseProxy && view != null) {
                                webError = null
                                applyProxyAndExecute(nextUrl) {
                                    view.loadUrl(nextUrl)
                                }
                                true
                            } else {
                                false
                            }
                        },
                        onMainFrameError = { errInfo ->
                            isLoading = false
                            webError = errInfo
                        },
                        onShowFileChooser = { callback, params ->
                            latestShowFileChooser(callback, params)
                        }
                    ).also { created ->
                        webViewInstance = created
                    }
                },
                update = { view ->
                    val targetVisibility = if (activeError != null) View.GONE else View.VISIBLE
                    if (view.visibility != targetVisibility) {
                        view.visibility = targetVisibility
                    }
                    canGoBack = view.canGoBack()
                }
            )

            // Custom Material 3 Error View when WebView fails on main frame or tunnel fails on startup
            if (activeError != null) {
                WebViewErrorOverlay(
                    error = activeError,
                    tunnelState = tunnelState,
                    onRetry = {
                        if (webError != null) {
                            webError = null
                            val target = activeError.failingUrl.ifBlank { currentUrl }
                            navigateTo(target)
                        } else {
                            onReconnect()
                        }
                    },
                    onCheckOrChangeConf = {
                        showStatusDialog = true
                    }
                )
            }
        }
    }

    // Tunnel Status / Error Dialog
    if (showStatusDialog) {
        val dialogTitle = when {
            !hasConfig -> "Konfigurasi Belum Dipasang"
            directBypassMode -> "Mode Direct / Bypass Aktif"
            tunnelState is TunnelState.Connected -> "Tunnel WireGuard Aktif"
            tunnelState is TunnelState.Connecting -> "Menghubungkan ke UB..."
            tunnelState is TunnelState.Error -> "Koneksi Tunnel Terputus"
            else -> "Status Tunnel"
        }

        val dialogDetail = when {
            !hasConfig -> "Saat ini browser berjalan dalam Mode Direct agar kamu bisa mengunduh .conf dari vpn.ub.ac.id."
            directBypassMode -> "Mode Direct sementara sedang aktif. Trafik tidak dilewatkan melalui proxy WireGuard UB."
            tunnelState is TunnelState.Connected -> "Proxy HTTP lokal (${TunnelManager.DEFAULT_LISTEN_ADDR}) aktif. Trafik portal UB dialirkan lewat jaringan kampus tanpa ikon VPN."
            tunnelState is TunnelState.Connecting -> "Sedang menyiapkan daemon userspace WireGuard dan menunggu koneksi siap..."
            tunnelState is TunnelState.Error -> tunnelState.message
            else -> "Tunnel dalam kondisi idle/terputus."
        }

        AlertDialog(
            onDismissRequest = { showStatusDialog = false },
            title = {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = dialogDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (tunnelState is TunnelState.Error && !directBypassMode) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            },
            confirmButton = {
                if (hasConfig) {
                    Button(
                        onClick = {
                            showStatusDialog = false
                            directBypassMode = false
                            webError = null
                            onReconnect()
                        }
                    ) {
                        Text("Reconnect")
                    }
                } else {
                    Button(
                        onClick = {
                            showStatusDialog = false
                            onPickConfig()
                        }
                    ) {
                        Text("Import .conf")
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (hasConfig) {
                        TextButton(
                            onClick = {
                                showStatusDialog = false
                                onPickConfig()
                            }
                        ) {
                            Text("Ganti .conf")
                        }
                    }
                    TextButton(onClick = { showStatusDialog = false }) {
                        Text("Tutup")
                    }
                }
            }
        )
    }
}

@Composable
private fun WebViewErrorOverlay(
    error: WebViewErrorInfo,
    tunnelState: TunnelState,
    onRetry: () -> Unit,
    onCheckOrChangeConf: () -> Unit
) {
    val causeSummary = remember(error, tunnelState) {
        when {
            tunnelState is TunnelState.Error ->
                "Tunnel WireGuard bermasalah: ${tunnelState.message}"
            error.description.contains("ERR_PROXY_CONNECTION_FAILED", ignoreCase = true) ->
                "Koneksi proxy lokal belum siap atau terputus. Coba hubungkan ulang atau periksa file .conf."
            error.description.contains("ERR_NAME_NOT_RESOLVED", ignoreCase = true) ->
                "Alamat domain tidak ditemukan. Pastikan koneksi internet aktif dan file .conf masih berlaku."
            error.description.contains("ERR_CONNECTION_TIMED_OUT", ignoreCase = true) ||
                error.description.contains("ERR_TIMED_OUT", ignoreCase = true) ->
                "Waktu koneksi habis saat menghubungi server UB."
            error.description.isNotBlank() ->
                "Detail: ${error.description} (kode ${error.errorCode})"
            else ->
                "Tidak dapat memuat halaman (kode ${error.errorCode})."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Halaman Gagal Dimuat",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = causeSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (error.failingUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error.failingUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Coba Lagi")
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onCheckOrChangeConf,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cek / Ganti .conf")
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    onUrlChanged: (String) -> Unit,
    onPageStart: (String) -> Unit,
    onPageFinish: (WebView?) -> Unit,
    onProgress: (Int) -> Unit,
    onShouldOverride: (WebView?, String) -> Boolean,
    onMainFrameError: (WebViewErrorInfo) -> Unit,
    onShowFileChooser: (ValueCallback<Array<Uri>>?, WebChromeClient.FileChooserParams?) -> Boolean
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            userAgentString = userAgentString.replace("; wv", "")
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (request.isForMainFrame) {
                    return onShouldOverride(view, url)
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank()) {
                    onPageStart(url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (!url.isNullOrBlank()) {
                    onUrlChanged(url)
                }
                onPageFinish(view)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    onMainFrameError(
                        WebViewErrorInfo(
                            errorCode = error?.errorCode ?: -1,
                            description = error?.description?.toString().orEmpty(),
                            failingUrl = request.url?.toString().orEmpty()
                        )
                    )
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgress(newProgress)
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                return onShowFileChooser(filePathCallback, fileChooserParams)
            }
        }

        setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            runCatching {
                val request = DownloadManager.Request(Uri.parse(url))
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrEmpty()) {
                    request.addRequestHeader("Cookie", cookies)
                }
                request.addRequestHeader("User-Agent", userAgent)
                val filename = URLUtil.guessFileName(url, contentDisposition, mimeType)
                request.setTitle(filename)
                request.setDescription(context.getString(R.string.download_in_progress))
                request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                request.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    filename
                )
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(request)
                Toast.makeText(
                    context,
                    context.getString(R.string.downloading_file, filename),
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                Toast.makeText(
                    context,
                    context.getString(R.string.err_download_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
