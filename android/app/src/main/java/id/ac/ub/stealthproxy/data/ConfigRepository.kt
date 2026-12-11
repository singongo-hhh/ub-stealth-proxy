package id.ac.ub.stealthproxy.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ConfigStatus(
    val hasConfig: Boolean,
    val fileName: String,
    val remainingDays: Int,
    val expiryDateFormatted: String,
    val savedAtMillis: Long
)

class ConfigRepository(
    private val context: Context,
    private val prefs: AppPreferences
) {
    val configFile: File = File(context.filesDir, CONFIG_FILE_NAME)

    init {
        val legacyFile = File(context.filesDir, LEGACY_CONFIG_FILE_NAME)
        if ((!configFile.exists() || configFile.length() == 0L) &&
            legacyFile.exists() && legacyFile.length() > 0L
        ) {
            runCatching {
                legacyFile.copyTo(configFile, overwrite = true)
                if (prefs.configSavedAt == 0L) {
                    val lastModified = legacyFile.lastModified()
                    if (lastModified > 0L) {
                        prefs.configSavedAt = lastModified
                    }
                }
            }
        }
    }

    fun hasConfig(): Boolean = configFile.exists() && configFile.length() > 0L

    fun getStatus(nowMillis: Long = System.currentTimeMillis()): ConfigStatus {
        val available = hasConfig()
        if (available && prefs.configSavedAt <= 0L) {
            prefs.configSavedAt = configFile.lastModified().takeIf { it > 0L } ?: nowMillis
        }
        return ConfigStatus(
            hasConfig = available,
            fileName = CONFIG_FILE_NAME,
            remainingDays = if (available) prefs.remainingDays(nowMillis) else 0,
            expiryDateFormatted = if (available) prefs.expiryDateFormatted() else "-",
            savedAtMillis = prefs.configSavedAt
        )
    }

    fun isValidWireGuardText(rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        val hasInterface = lower.contains("[interface]")
        val hasPeer = lower.contains("[peer]")
        val hasPrivateKey = PRIVATE_KEY_REGEX.containsMatchIn(trimmed)
        val hasEndpoint = ENDPOINT_REGEX.containsMatchIn(trimmed)
        return hasInterface && hasPeer && hasPrivateKey && hasEndpoint
    }

    suspend fun saveFromText(rawText: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            writeValidatedConfig(
                rawText = rawText,
                invalidMessage = "Format config WireGuard tidak valid. Pastikan memuat [Interface] (PrivateKey) dan [Peer] (Endpoint)."
            )
        }
    }

    suspend fun saveFromUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Tidak dapat membaca file yang dipilih")
            writeValidatedConfig(
                rawText = content,
                invalidMessage = "File bukan konfigurasi WireGuard (.conf) yang valid"
            )
        }
    }

    private fun writeValidatedConfig(rawText: String, invalidMessage: String) {
        val normalized = rawText.replace("\r\n", "\n").trim()
        require(isValidWireGuardText(normalized)) { invalidMessage }
        configFile.writeText(normalized + "\n", Charsets.UTF_8)
        prefs.configSavedAt = System.currentTimeMillis()
    }

    companion object {
        const val CONFIG_FILE_NAME = "brone.conf"
        private const val LEGACY_CONFIG_FILE_NAME = "active.conf"
        private val PRIVATE_KEY_REGEX = Regex("""(?im)^\s*privatekey\s*=\s*\S+""")
        private val ENDPOINT_REGEX = Regex("""(?im)^\s*endpoint\s*=\s*\S+""")
    }
}
