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
import id.ac.ub.stealthproxy.ui.BrowserScreen
import id.ac.ub.stealthproxy.ui.ConfigSetupScreen
import id.ac.ub.stealthproxy.ui.OnboardingScreen
import id.ac.ub.stealthproxy.ui.URL_BRONE
import id.ac.ub.stealthproxy.ui.URL_VPN_PORTAL
import id.ac.ub.stealthproxy.ui.theme.UBStealthProxyTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private enum class AppRoute {
    Onboarding,
    ConfigSetup,
    Browser
}

class MainActivity : ComponentActivity() {

    private lateinit var tunnelManager: TunnelManager

    private val prefs by lazy {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
    }

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

    private var currentRoute by mutableStateOf(AppRoute.Onboarding)
    private var hasConfigState by mutableStateOf(false)
    private var setupErrorMessage by mutableStateOf<String?>(null)
    private var browserInitialUrl by mutableStateOf(URL_BRONE)
    private var browserSessionId by mutableIntStateOf(0)

    private val openConfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            tunnelManager.saveConfigFromUri(uri)
                .onSuccess {
                    val hadConfigBefore = hasConfigState
                    hasConfigState = true
                    setupErrorMessage = null

                    if (currentRoute != AppRoute.Browser || !hadConfigBefore) {
                        browserInitialUrl = URL_BRONE
                        browserSessionId++
                        currentRoute = AppRoute.Browser
                    }

                    if (tunnelManager.state.value is TunnelState.Idle) {
                        tunnelManager.start()
                    } else {
                        tunnelManager.reconnect()
                    }
                }
                .onFailure { err ->
                    val message = err.message ?: getString(R.string.err_invalid_conf)
                    setupErrorMessage = message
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

        tunnelManager = TunnelManager(applicationContext)
        hasConfigState = tunnelManager.hasConfig()
        val onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

        currentRoute = when {
            !onboardingDone -> AppRoute.Onboarding
            !hasConfigState -> AppRoute.ConfigSetup
            else -> AppRoute.Browser
        }

        if (hasConfigState && currentRoute == AppRoute.Browser) {
            lifecycleScope.launch {
                tunnelManager.start()
            }
        }

        setContent {
            UBStealthProxyTheme {
                val tunnelState by tunnelManager.state.collectAsState()

                when (currentRoute) {
                    AppRoute.Onboarding -> {
                        OnboardingScreen(
                            onFinish = {
                                markOnboardingDone()
                                if (hasConfigState) {
                                    browserInitialUrl = URL_BRONE
                                    currentRoute = AppRoute.Browser
                                    if (tunnelState is TunnelState.Idle) {
                                        lifecycleScope.launch { tunnelManager.start() }
                                    }
                                } else {
                                    currentRoute = AppRoute.ConfigSetup
                                }
                            },
                            onOpenVpnPortal = {
                                markOnboardingDone()
                                openVpnPortalInDirectMode()
                            }
                        )
                    }

                    AppRoute.ConfigSetup -> {
                        ConfigSetupScreen(
                            errorMessage = setupErrorMessage,
                            onPickConfig = {
                                openConfLauncher.launch(arrayOf("*/*"))
                            },
                            onOpenVpnPortal = {
                                openVpnPortalInDirectMode()
                            },
                            onOpenTutorial = {
                                currentRoute = AppRoute.Onboarding
                            }
                        )
                    }

                    AppRoute.Browser -> {
                        key(browserSessionId) {
                            BrowserScreen(
                                tunnelState = tunnelState,
                                hasConfig = hasConfigState,
                                initialUrl = browserInitialUrl,
                                onPickConfig = {
                                    openConfLauncher.launch(arrayOf("*/*"))
                                },
                                onReconnect = {
                                    lifecycleScope.launch {
                                        tunnelManager.reconnect()
                                    }
                                },
                                onOpenTutorial = {
                                    currentRoute = AppRoute.Onboarding
                                },
                                onShowFileChooser = { callback, params ->
                                    launchWebFileChooser(callback, params)
                                },
                                onBackToSetup = {
                                    currentRoute = AppRoute.ConfigSetup
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun markOnboardingDone() {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
    }

    private fun openVpnPortalInDirectMode() {
        browserInitialUrl = URL_VPN_PORTAL
        browserSessionId++
        currentRoute = AppRoute.Browser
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

    companion object {
        private const val PREFS_NAME = "ub_stealth_prefs"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
    }
}
