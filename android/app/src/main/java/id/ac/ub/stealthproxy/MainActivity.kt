package id.ac.ub.stealthproxy

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import id.ac.ub.stealthproxy.data.AppPreferences
import id.ac.ub.stealthproxy.data.ConfigRepository
import id.ac.ub.stealthproxy.data.ConfigStatus
import id.ac.ub.stealthproxy.ui.browser.BRONE_HOME_URL
import id.ac.ub.stealthproxy.ui.browser.BroneBrowserScreen
import id.ac.ub.stealthproxy.ui.browser.VPN_PORTAL_URL
import id.ac.ub.stealthproxy.ui.config.ConfigBottomSheet
import id.ac.ub.stealthproxy.ui.config.PostSaveAutoOpenDialog
import id.ac.ub.stealthproxy.ui.dashboard.DashboardScreen
import id.ac.ub.stealthproxy.ui.notice.NoticeScreen
import id.ac.ub.stealthproxy.ui.theme.UBStealthProxyTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private sealed interface Route {
    data object Notice : Route
    data object Dashboard : Route
    data class Browser(val initialUrl: String) : Route
}

class MainActivity : ComponentActivity() {

    private lateinit var prefs: AppPreferences
    private lateinit var configRepo: ConfigRepository
    private lateinit var tunnelManager: TunnelManager

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

    private var currentRoute by mutableStateOf<Route>(Route.Dashboard)
    private lateinit var configStatusState: androidx.compose.runtime.MutableState<ConfigStatus>
    private var autoOpenBroneState by mutableStateOf(false)
    private var showTutorialPromptState by mutableStateOf(false)
    private var showConfigSheet by mutableStateOf(false)
    private var showPostSaveDialog by mutableStateOf(false)
    private var browserSessionId by mutableIntStateOf(0)

    private val openConfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            configRepo.saveFromUri(uri)
                .onSuccess {
                    configStatusState.value = configRepo.getStatus()
                    showConfigSheet = false
                    showPostSaveDialog = true
                }
                .onFailure { err ->
                    val message = err.message ?: getString(R.string.err_invalid_conf)
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                }
        }
    }

    private val webFileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = fileUploadCallback ?: return@registerForActivityResult
        fileUploadCallback = null

        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        if (uris != null) {
            callback.onReceiveValue(uris)
        } else {
            val single = result.data?.data
            callback.onReceiveValue(if (single != null) arrayOf(single) else null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        prefs = AppPreferences(applicationContext)
        configRepo = ConfigRepository(applicationContext, prefs)
        tunnelManager = TunnelManager(applicationContext)

        configStatusState = mutableStateOf(configRepo.getStatus())
        autoOpenBroneState = prefs.autoOpenBrone
        showTutorialPromptState = !prefs.tutorialPromptShown

        currentRoute = when {
            !prefs.hideNotice -> Route.Notice
            prefs.autoOpenBrone && configRepo.hasConfig() -> {
                lifecycleScope.launch { tunnelManager.start() }
                Route.Browser(BRONE_HOME_URL)
            }
            else -> Route.Dashboard
        }

        setContent {
            UBStealthProxyTheme {
                val tunnelState by tunnelManager.state.collectAsState()

                AnimatedContent(
                    targetState = currentRoute,
                    contentKey = { route ->
                        when (route) {
                            Route.Notice -> "notice"
                            Route.Dashboard -> "dashboard"
                            is Route.Browser -> "browser"
                        }
                    },
                    transitionSpec = {
                        if (initialState is Route.Notice && targetState is Route.Dashboard) {
                            (fadeIn(animationSpec = tween(260)) +
                                slideInVertically(animationSpec = tween(260)) { it / 18 }) togetherWith
                                fadeOut(animationSpec = tween(180))
                        } else {
                            fadeIn(animationSpec = tween(220)) togetherWith
                                fadeOut(animationSpec = tween(160))
                        }
                    },
                    label = "routeTransition"
                ) { route ->
                    when (route) {
                        Route.Notice -> {
                            NoticeScreen(
                                initialHideNotice = prefs.hideNotice,
                                onContinue = { hideNotice ->
                                    prefs.hideNotice = hideNotice
                                    currentRoute = if (prefs.autoOpenBrone && configRepo.hasConfig()) {
                                        lifecycleScope.launch { tunnelManager.start() }
                                        Route.Browser(BRONE_HOME_URL)
                                    } else {
                                        Route.Dashboard
                                    }
                                }
                            )
                        }

                        Route.Dashboard -> {
                            DashboardScreen(
                                configStatus = configStatusState.value,
                                autoOpenBrone = autoOpenBroneState,
                                showFreshInstallTutorialPrompt = showTutorialPromptState,
                                onDismissTutorialPrompt = {
                                    prefs.tutorialPromptShown = true
                                    showTutorialPromptState = false
                                },
                                onAcceptTutorialPrompt = {
                                    prefs.tutorialPromptShown = true
                                    showTutorialPromptState = false
                                },
                                onAutoOpenBroneChange = { enabled ->
                                    prefs.autoOpenBrone = enabled
                                    autoOpenBroneState = enabled
                                },
                                onOpenConfigSheet = {
                                    showConfigSheet = true
                                },
                                onOpenBrone = {
                                    openBroneBrowser()
                                },
                                onOpenVpnPortal = {
                                    openVpnPortalDirect()
                                }
                            )
                        }

                        is Route.Browser -> {
                            key(browserSessionId, route.initialUrl) {
                                BroneBrowserScreen(
                                    initialUrl = route.initialUrl,
                                    tunnelState = tunnelState,
                                    onBackToDashboard = {
                                        currentRoute = Route.Dashboard
                                    },
                                    onOpenConfigSheet = {
                                        showConfigSheet = true
                                    },
                                    onReconnectTunnel = {
                                        lifecycleScope.launch {
                                            tunnelManager.reconnect()
                                        }
                                    },
                                    onShowFileChooser = { callback, params ->
                                        launchWebFileChooser(callback, params)
                                    }
                                )
                            }
                        }
                    }
                }

                if (showConfigSheet) {
                    ConfigBottomSheet(
                        onDismiss = { showConfigSheet = false },
                        isValidConfigText = { raw -> configRepo.isValidWireGuardText(raw) },
                        onSaveText = { raw -> configRepo.saveFromText(raw) },
                        onImportFileClick = {
                            openConfLauncher.launch(arrayOf("*/*"))
                        },
                        onOpenVpnPortalDirect = {
                            showConfigSheet = false
                            openVpnPortalDirect()
                        },
                        onConfigSavedSuccess = {
                            configStatusState.value = configRepo.getStatus()
                            showConfigSheet = false
                            showPostSaveDialog = true
                        }
                    )
                }

                if (showPostSaveDialog) {
                    PostSaveAutoOpenDialog(
                        onChooseAutoOpen = {
                            prefs.autoOpenBrone = true
                            autoOpenBroneState = true
                            showPostSaveDialog = false
                            startOrReconnectAndOpenBrone()
                        },
                        onChooseStayDashboard = {
                            prefs.autoOpenBrone = false
                            autoOpenBroneState = false
                            showPostSaveDialog = false
                            startOrReconnectAndOpenBrone()
                        }
                    )
                }
            }
        }
    }

    private fun openBroneBrowser() {
        if (!configRepo.hasConfig()) {
            showConfigSheet = true
            return
        }
        if (tunnelManager.state.value is TunnelState.Idle ||
            tunnelManager.state.value is TunnelState.Error
        ) {
            lifecycleScope.launch {
                tunnelManager.start()
            }
        }
        browserSessionId++
        currentRoute = Route.Browser(BRONE_HOME_URL)
    }

    private fun startOrReconnectAndOpenBrone() {
        lifecycleScope.launch {
            if (tunnelManager.state.value is TunnelState.Idle) {
                tunnelManager.start()
            } else {
                tunnelManager.reconnect()
            }
        }
        browserSessionId++
        currentRoute = Route.Browser(BRONE_HOME_URL)
    }

    private fun openVpnPortalDirect() {
        browserSessionId++
        currentRoute = Route.Browser(VPN_PORTAL_URL)
    }

    private fun launchWebFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: WebChromeClient.FileChooserParams?
    ): Boolean {
        fileUploadCallback?.onReceiveValue(null)
        fileUploadCallback = filePathCallback
        val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        return try {
            webFileChooserLauncher.launch(intent)
            true
        } catch (_: Exception) {
            fileUploadCallback = null
            false
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                tunnelManager.stop()
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                runCatching {
                    ProxyController.getInstance().clearProxyOverride(
                        ContextCompat.getMainExecutor(this)
                    ) {}
                }
            }
        }
        super.onDestroy()
    }
}
