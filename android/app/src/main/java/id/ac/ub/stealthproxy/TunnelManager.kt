package id.ac.ub.stealthproxy

import android.content.Context
import android.net.Uri
import id.ac.ub.stealthproxy.data.ConfigRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetAddress

sealed interface TunnelState {
    data object Idle : TunnelState
    data object Connecting : TunnelState
    data object Connected : TunnelState
    data class Error(val message: String) : TunnelState
}

class TunnelManager(private val context: Context) {

    private val activeConfFile = File(context.filesDir, ConfigRepository.CONFIG_FILE_NAME)
    private val legacyConfFile = File(context.filesDir, LEGACY_CONFIG_FILE_NAME)
    private val runtimeConfFile = File(context.filesDir, "runtime.conf")
    private val mutex = Mutex()

    private val _state = MutableStateFlow<TunnelState>(TunnelState.Idle)
    val state: StateFlow<TunnelState> = _state.asStateFlow()

    @Volatile
    private var lastListenAddr: String = DEFAULT_LISTEN_ADDR

    init {
        migrateLegacyConfigIfNeeded()
    }

    private fun migrateLegacyConfigIfNeeded() {
        if ((!activeConfFile.exists() || activeConfFile.length() == 0L) &&
            legacyConfFile.exists() && legacyConfFile.length() > 0L
        ) {
            runCatching {
                legacyConfFile.copyTo(activeConfFile, overwrite = true)
            }
        }
    }

    private fun resolveConfigFile(): File {
        migrateLegacyConfigIfNeeded()
        return if (activeConfFile.exists() && activeConfFile.length() > 0L) {
            activeConfFile
        } else {
            legacyConfFile
        }
    }

    fun hasConfig(): Boolean {
        val conf = resolveConfigFile()
        return conf.exists() && conf.length() > 0L
    }

    suspend fun saveConfigFromUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Tidak dapat membaca file yang dipilih")

            val lower = content.lowercase()
            require(lower.contains("[interface]") && lower.contains("[peer]")) {
                "File bukan konfigurasi WireGuard (.conf) yang valid"
            }

            activeConfFile.writeText(content, Charsets.UTF_8)
        }
    }

    suspend fun start(listenAddr: String = DEFAULT_LISTEN_ADDR) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                startLocked(listenAddr)
            }
        }
    }

    suspend fun stop() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                stopLocked()
            }
        }
    }

    suspend fun reconnect() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val targetAddr = lastListenAddr
                stopLocked()
                startLocked(targetAddr)
            }
        }
    }

    private suspend fun startLocked(listenAddr: String) {
        val effectiveAddr = listenAddr.ifBlank { DEFAULT_LISTEN_ADDR }
        lastListenAddr = effectiveAddr

        val nativeErr = loadError
        if (nativeErr != null) {
            _state.value = TunnelState.Error(nativeErr)
            return
        }

        if (!hasConfig()) {
            _state.value = TunnelState.Error("File konfigurasi WireGuard belum dipilih")
            return
        }

        _state.value = TunnelState.Connecting

        try {
            runCatching { nativeStopTunnel() }
            val runtimeFile = prepareRuntimeConfig()
            val errMsg = nativeStartTunnel(runtimeFile.absolutePath, effectiveAddr)
            if (errMsg.isNotEmpty()) {
                _state.value = TunnelState.Error(errMsg)
            } else {
                _state.value = TunnelState.Connected
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            _state.value = TunnelState.Error(e.message ?: "Gagal menjalankan tunnel WireGuard")
        }
    }

    private fun stopLocked() {
        if (loadError == null) {
            runCatching { nativeStopTunnel() }
        }
        _state.value = TunnelState.Idle
    }

    private suspend fun prepareRuntimeConfig(): File = withContext(Dispatchers.IO) {
        val raw = resolveConfigFile().readText(Charsets.UTF_8)
        val endpointRegex = Regex("""(?i)^(\s*Endpoint\s*=\s*)(.+?)\s*$""")

        val resolved = raw.lines().joinToString("\n") { line ->
            val match = endpointRegex.matchEntire(line) ?: return@joinToString line
            val prefix = match.groupValues[1]
            val endpoint = match.groupValues[2].trim()
            val resolvedEndpoint = resolveEndpointHost(endpoint)
            "$prefix$resolvedEndpoint"
        }

        runtimeConfFile.writeText(resolved, Charsets.UTF_8)
        runtimeConfFile
    }

    private fun resolveEndpointHost(endpoint: String): String {
        val (host, port) = splitHostPort(endpoint) ?: return endpoint
        val resolvedIp = runCatching {
            InetAddress.getByName(host).hostAddress
        }.getOrNull() ?: return endpoint

        return if (resolvedIp.contains(":")) {
            "[$resolvedIp]:$port"
        } else {
            "$resolvedIp:$port"
        }
    }

    private fun splitHostPort(endpoint: String): Pair<String, String>? {
        if (endpoint.startsWith("[")) {
            val closeIdx = endpoint.indexOf(']')
            if (closeIdx <= 1 || closeIdx + 2 >= endpoint.length || endpoint[closeIdx + 1] != ':') {
                return null
            }
            return endpoint.substring(1, closeIdx) to endpoint.substring(closeIdx + 2)
        }
        val colonIdx = endpoint.lastIndexOf(':')
        if (colonIdx <= 0 || colonIdx == endpoint.length - 1) {
            return null
        }
        return endpoint.substring(0, colonIdx) to endpoint.substring(colonIdx + 1)
    }

    private external fun nativeStartTunnel(confPath: String, listenAddr: String): String
    private external fun nativeStopTunnel()

    external fun startTunnel(confPath: String, tunFd: Int, vpnService: Any?): String
    external fun stopTunnel()
    external fun getStatus(): String
    external fun isRunning(): Boolean

    companion object {
        const val DEFAULT_LISTEN_ADDR = "127.0.0.1:18081"
        private const val LEGACY_CONFIG_FILE_NAME = "active.conf"

        private var loadError: String? = null

        init {
            try {
                System.loadLibrary("ubstealth")
            } catch (e: UnsatisfiedLinkError) {
                loadError = e.message ?: "Gagal memuat native library libubstealth.so"
            }
        }
    }
}
