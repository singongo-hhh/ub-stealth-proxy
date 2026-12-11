package id.ac.ub.stealthproxy

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress

class TunnelManager(private val context: Context) {

    enum class State {
        DISCONNECTED,
        CONNECTING,
        CONNECTED,
        ERROR
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeConfFile = File(context.filesDir, "active.conf")
    private val runtimeConfFile = File(context.filesDir, "runtime.conf")

    @Volatile
    private var process: Process? = null

    @Volatile
    private var stopping = false

    private var readerJob: Job? = null

    fun hasConfig(): Boolean = activeConfFile.exists() && activeConfFile.length() > 0L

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

    suspend fun start(
        listenAddr: String = DEFAULT_LISTEN_ADDR,
        onStateChanged: (State, String?) -> Unit
    ) {
        stop()
        stopping = false
        withContext(Dispatchers.Main) {
            onStateChanged(State.CONNECTING, null)
        }

        val prepResult = runCatching {
            prepareRuntimeConfig()
            val binary = File(context.applicationInfo.nativeLibraryDir, "libwireproxy.so")
            require(binary.exists()) {
                "Binary userspace libwireproxy.so tidak ditemukan di ${binary.parent}"
            }
            if (!binary.canExecute()) {
                binary.setExecutable(true, true)
            }
            binary
        }

        val binary = prepResult.getOrElse { err ->
            withContext(Dispatchers.Main) {
                onStateChanged(State.ERROR, err.message ?: "Gagal menyiapkan konfigurasi")
            }
            return
        }

        readerJob = scope.launch {
            try {
                val pb = ProcessBuilder(
                    binary.absolutePath,
                    "-config",
                    runtimeConfFile.absolutePath,
                    "-listen",
                    listenAddr
                )
                pb.redirectErrorStream(true)
                val proc = pb.start()
                process = proc

                var markedReady = false
                val lastLines = ArrayDeque<String>(6)
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.trim() == "READY") {
                            markedReady = true
                            withContext(Dispatchers.Main) {
                                onStateChanged(State.CONNECTED, null)
                            }
                        } else {
                            if (lastLines.size >= 6) lastLines.removeFirst()
                            lastLines.addLast(line)
                        }
                    }
                }

                val exitCode = proc.waitFor()
                if (!stopping) {
                    val detail = lastLines.lastOrNull()
                        ?: if (markedReady) "Tunnel berhenti (exit $exitCode)" else "Gagal terhubung (exit $exitCode)"
                    withContext(Dispatchers.Main) {
                        onStateChanged(State.ERROR, detail)
                    }
                }
            } catch (e: Exception) {
                if (!stopping) {
                    withContext(Dispatchers.Main) {
                        onStateChanged(State.ERROR, e.message ?: "Gagal menjalankan daemon")
                    }
                }
            }
        }
    }

    fun stop() {
        stopping = true
        readerJob?.cancel()
        readerJob = null
        val proc = process
        process = null
        if (proc != null) {
            runCatching {
                proc.destroy()
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    if (!proc.waitFor(1, java.util.concurrent.TimeUnit.SECONDS)) {
                        proc.destroyForcibly()
                    }
                }
            }
        }
    }

    private suspend fun prepareRuntimeConfig(): File = withContext(Dispatchers.IO) {
        val raw = activeConfFile.readText(Charsets.UTF_8)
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

    companion object {
        const val DEFAULT_LISTEN_ADDR = "127.0.0.1:18081"
    }
}
