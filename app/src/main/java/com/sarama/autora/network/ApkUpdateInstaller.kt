package com.sarama.autora.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface ApkInstallLaunchResult {
    data object Launched : ApkInstallLaunchResult
    data object NeedsInstallPermission : ApkInstallLaunchResult
    data class Error(val message: String) : ApkInstallLaunchResult
}

object ApkUpdateInstaller {
    private val TRUSTED_DOWNLOAD_PREFIXES = listOf(
        "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/",
        "https://github.com/codersgabut-smartkey/autora/releases/download/",
        "https://github.com/codersgabut-smartkey/Bikora-Releases/releases/download/",
        "https://github.com/codersgabut-smartkey/motor/releases/download/",
        "https://github.com/codersgabut/Motor/releases/download/",
        "https://github.com/codersgabut/Bikora-Releases/releases/download/"
    )
    private const val UPDATES_DIR_NAME = "updates"
    private const val MIN_VALID_APK_BYTES = 100L * 1024L
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun isTrustedApkDownloadUrl(url: String): Boolean {
        val clean = url.trim()
        return TRUSTED_DOWNLOAD_PREFIXES.any { clean.startsWith(it, ignoreCase = true) } &&
            clean.endsWith(".apk", ignoreCase = true) &&
            !clean.contains("..")
    }

    fun isTrustedRedirectHost(host: String?): Boolean {
        val clean = host?.trim()?.lowercase().orEmpty()
        return clean == "github.com" || clean.endsWith(".githubusercontent.com")
    }

    fun isValidApkArchiveHeader(headerBytes: ByteArray): Boolean =
        headerBytes.size >= 4 &&
            headerBytes[0] == 0x50.toByte() &&
            headerBytes[1] == 0x4B.toByte() &&
            headerBytes[2] == 0x03.toByte() &&
            headerBytes[3] == 0x04.toByte()

    fun isValidCachedApkFile(file: File?): Boolean {
        if (file == null || !file.exists() || !file.isFile) return false
        if (file.length() < MIN_VALID_APK_BYTES || file.length() > MAX_APK_BYTES) return false
        return runCatching {
            val header = ByteArray(4)
            val read = FileInputStream(file).use { it.read(header) }
            if (read != 4 || !isValidApkArchiveHeader(header)) return@runCatching false
            java.util.zip.ZipFile(file).use { zip ->
                zip.getEntry("AndroidManifest.xml") != null
            }
        }.getOrDefault(false)
    }

    fun findValidCachedApk(context: Context, fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME)
        val candidate = File(updatesDir, sanitizeApkFileName(fileName))
        return candidate.takeIf { isValidCachedApkFile(it) }
    }

    fun sanitizeApkFileName(rawName: String?): String {
        val base = rawName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?.takeIf { it.isNotBlank() }
            ?: "Autora-update.apk"
        return if (base.endsWith(".apk", ignoreCase = true)) base else "$base.apk"
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        fileName: String?,
        userAgentVersion: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isTrustedApkDownloadUrl(downloadUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("Tautan unduhan pembaruan tidak valid.")
            )
        }

        runCatching {
            val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
            val safeName = sanitizeApkFileName(fileName)
            val tempFile = File(updatesDir, "$safeName.part")
            val finalFile = File(updatesDir, safeName)

            val canReuseCache = !fileName.isNullOrBlank() &&
                safeName != "Autora-update.apk" &&
                safeName != "Bikora-update.apk"
            if (canReuseCache && isValidCachedApkFile(finalFile)) {
                onProgress(100)
                return@runCatching finalFile
            }

            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && (old.name.endsWith(".apk", ignoreCase = true) || old.name.endsWith(".part", ignoreCase = true))) {
                    old.delete()
                }
            }

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "Autora-SmartKey/$userAgentVersion")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val finalHost = response.request.url.host
                if (!isTrustedRedirectHost(finalHost)) {
                    throw IllegalStateException("Tautan unduhan pembaruan keluar dari layanan resmi GitHub.")
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gagal mengunduh pembaruan (HTTP ${response.code}). Coba lagi nanti.")
                }
                val body = response.body
                    ?: throw IllegalStateException("File pembaruan kosong.")
                val contentType = body.contentType()?.toString()?.lowercase().orEmpty()
                if (contentType.contains("text/html")) {
                    throw IllegalStateException("Respons unduhan berupa halaman web, bukan file APK. Pastikan internet aktif.")
                }
                val totalBytes = body.contentLength()
                if (totalBytes > MAX_APK_BYTES) {
                    throw IllegalStateException("Ukuran file pembaruan melebihi batas aman.")
                }

                var downloaded = 0L
                var lastReported = -1
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw IllegalStateException("Ukuran file pembaruan melebihi batas aman.")
                            }
                            output.write(buffer, 0, read)
                            val pct = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            } else {
                                ((downloaded / (80L * 1024L)).toInt()).coerceIn(1, 95)
                            }
                            if (pct != lastReported) {
                                lastReported = pct
                                onProgress(pct)
                            }
                        }
                        output.flush()
                    }
                }
                if (totalBytes > 0L && downloaded != totalBytes) {
                    tempFile.delete()
                    throw IllegalStateException("Unduhan APK terpotong ($downloaded/$totalBytes byte). Silakan coba lagi.")
                }
            }

            if (!isValidCachedApkFile(tempFile)) {
                tempFile.delete()
                throw IllegalStateException("File APK yang diunduh tidak valid atau terpotong. Silakan coba lagi.")
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(100)
            finalFile
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): ApkInstallLaunchResult {
        if (!isValidCachedApkFile(apkFile)) {
            return ApkInstallLaunchResult.Error("File pembaruan tidak ditemukan atau rusak. Silakan unduh ulang.")
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            return ApkInstallLaunchResult.NeedsInstallPermission
        }
        val uri = runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
        }.getOrElse {
            return ApkInstallLaunchResult.Error("Gagal menyiapkan berkas pemasangan aplikasi.")
        }

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(viewIntent) }.isSuccess) {
            return ApkInstallLaunchResult.Launched
        }

        @Suppress("DEPRECATION")
        val installFallback = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            data = uri
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_RETURN_RESULT, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(installFallback) }.isSuccess) {
            ApkInstallLaunchResult.Launched
        } else {
            ApkInstallLaunchResult.Error("Tidak dapat membuka pemasang aplikasi di perangkat ini.")
        }
    }

    fun openUnknownSourcesSettings(context: Context): Boolean = runCatching {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
