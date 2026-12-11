package id.ac.ub.stealthproxy

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import id.ac.ub.stealthproxy.databinding.ActivityMainBinding
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var tunnelManager: TunnelManager

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var proxyConfigured = false
    private var initialPageLoaded = false

    private val openConfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            tunnelManager.saveConfigFromUri(uri)
                .onSuccess {
                    showBrowserMode()
                    startTunnelAndLoad()
                }
                .onFailure { err ->
                    Toast.makeText(
                        this@MainActivity,
                        err.message ?: getString(R.string.err_invalid_conf),
                        Toast.LENGTH_LONG
                    ).show()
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
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tunnelManager = TunnelManager(this)
        setupWebView()
        setupListeners()
        setupBackNavigation()

        if (tunnelManager.hasConfig()) {
            showBrowserMode()
            startTunnelAndLoad()
        } else {
            showWelcomeMode()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(binding.webView, true)

        binding.webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            userAgentString = userAgentString.replace("; wv", "")
        }

        binding.webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean = false

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank()) {
                    binding.etUrl.setText(url)
                }
                binding.progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                binding.progressBar.visibility = View.GONE
            }
        }

        binding.webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                binding.progressBar.progress = newProgress
                binding.progressBar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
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
        }

        binding.webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            runCatching {
                val request = DownloadManager.Request(Uri.parse(url))
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrEmpty()) {
                    request.addRequestHeader("Cookie", cookies)
                }
                request.addRequestHeader("User-Agent", userAgent)
                val filename = URLUtil.guessFileName(url, contentDisposition, mimeType)
                request.setTitle(filename)
                request.setDescription(getString(R.string.download_in_progress))
                request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
                val dm = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(request)
                Toast.makeText(this, getString(R.string.downloading_file, filename), Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(this, getString(R.string.err_download_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupListeners() {
        binding.btnImportConf.setOnClickListener {
            openConfLauncher.launch(arrayOf("*/*"))
        }
        binding.btnChangeConf.setOnClickListener {
            openConfLauncher.launch(arrayOf("*/*"))
        }
        binding.btnRefresh.setOnClickListener {
            binding.webView.reload()
        }
        binding.etUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                navigateTo(binding.etUrl.text?.toString().orEmpty())
                true
            } else {
                false
            }
        }
        binding.chipBrone.setOnClickListener { navigateTo(URL_BRONE) }
        binding.chipSiam.setOnClickListener { navigateTo(URL_SIAM) }
        binding.chipGapura.setOnClickListener { navigateTo(URL_GAPURA) }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.browserContainer.visibility == View.VISIBLE && binding.webView.canGoBack()) {
                    binding.webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun showWelcomeMode() {
        binding.welcomeContainer.visibility = View.VISIBLE
        binding.browserContainer.visibility = View.GONE
    }

    private fun showBrowserMode() {
        binding.welcomeContainer.visibility = View.GONE
        binding.browserContainer.visibility = View.VISIBLE
    }

    private fun startTunnelAndLoad() {
        configureWebViewProxy {
            lifecycleScope.launch {
                tunnelManager.start(TunnelManager.DEFAULT_LISTEN_ADDR) { state, message ->
                    updateTunnelStatusUI(state, message)
                    if (state == TunnelManager.State.CONNECTED && !initialPageLoaded) {
                        initialPageLoaded = true
                        navigateTo(URL_BRONE)
                    }
                }
            }
        }
    }

    private fun configureWebViewProxy(onDone: () -> Unit) {
        if (proxyConfigured) {
            onDone()
            return
        }
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            Toast.makeText(this, getString(R.string.err_proxy_override_unsupported), Toast.LENGTH_LONG).show()
            onDone()
            return
        }

        val proxyConfig = ProxyConfig.Builder()
            .addProxyRule("http://${TunnelManager.DEFAULT_LISTEN_ADDR}")
            .addBypassRule("<local>")
            .build()

        val mainExecutor: Executor = ContextCompat.getMainExecutor(this)
        ProxyController.getInstance().setProxyOverride(proxyConfig, mainExecutor) {
            proxyConfigured = true
            onDone()
        }
    }

    private fun updateTunnelStatusUI(state: TunnelManager.State, message: String?) {
        val colorRes = when (state) {
            TunnelManager.State.CONNECTED -> R.color.status_connected
            TunnelManager.State.CONNECTING -> R.color.status_connecting
            TunnelManager.State.ERROR, TunnelManager.State.DISCONNECTED -> R.color.status_error
        }
        binding.statusDot.background.setTint(ContextCompat.getColor(this, colorRes))

        if (state == TunnelManager.State.ERROR && !message.isNullOrBlank()) {
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    private fun navigateTo(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        binding.etUrl.setText(normalized)
        binding.webView.loadUrl(normalized)
    }

    override fun onDestroy() {
        tunnelManager.stop()
        if (proxyConfigured && WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            runCatching {
                ProxyController.getInstance().clearProxyOverride(
                    ContextCompat.getMainExecutor(this)
                ) {}
            }
        }
        super.onDestroy()
    }

    companion object {
        private const val URL_BRONE = "https://brone.ub.ac.id"
        private const val URL_SIAM = "https://siam.ub.ac.id"
        private const val URL_GAPURA = "https://gapura.ub.ac.id"
    }
}
