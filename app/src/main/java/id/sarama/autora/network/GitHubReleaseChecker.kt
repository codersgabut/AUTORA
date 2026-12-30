package id.sarama.autora.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class FirmwareAssetIntegrity(
    val sha256: String? = null,
    val sizeBytes: Int? = null
)

data class FirmwareVersionsManifest(
    val versions: Map<FirmwareHardwareVariant, String> = emptyMap(),
    val integrity: Map<FirmwareHardwareVariant, FirmwareAssetIntegrity> = emptyMap()
)

data class GitHubReleaseInfo(
    val tagName: String,
    val normalizedVersion: String,
    val title: String,
    val apkAssetName: String?,
    val apkDownloadUrl: String?,
    val firmwareAssetName: String?,
    val firmwareDownloadUrl: String?,
    val firmwareAssets: Map<FirmwareHardwareVariant, Pair<String, String>> = emptyMap(),
    val firmwareVersions: Map<FirmwareHardwareVariant, String> = emptyMap(),
    val firmwareIntegrity: Map<FirmwareHardwareVariant, FirmwareAssetIntegrity> = emptyMap()
) {
    fun firmwareFor(variant: FirmwareHardwareVariant): Pair<String, String>? {
        return firmwareAssets[variant]
            ?: if (variant == FirmwareHardwareVariant.ESP8266_MOTOR && !firmwareAssetName.isNullOrBlank() && !firmwareDownloadUrl.isNullOrBlank()) {
                firmwareAssetName to firmwareDownloadUrl
            } else {
                null
            }
    }

    fun firmwareVersionFor(variant: FirmwareHardwareVariant): String {
        return firmwareVersions[variant]?.takeIf { it.isNotBlank() } ?: normalizedVersion
    }
}

sealed interface ReleaseCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : ReleaseCheckResult
    data class UpToDate(val release: GitHubReleaseInfo) : ReleaseCheckResult
    data class Error(val message: String) : ReleaseCheckResult
}

object GitHubReleaseChecker {
    private const val RELEASES_BASE_URL = "https://github.com/codersgabut-smartkey/Autora-Releases/releases"
    // Repositori rilis publik lebih dulu. Repositori sumber boleh privat: hasilnya "tidak ditemukan" dan dilewati.
    private val RELEASE_REPOS = listOf(
        "codersgabut-smartkey/Autora-Releases",
        "codersgabut/AUTORA"
    )

    internal fun isAllowedGitHubHost(host: String): Boolean {
        val h = host.trim().lowercase()
        return h == "github.com" || h.endsWith(".githubusercontent.com")
    }

    internal fun isAllowedGitHubApiHost(host: String): Boolean {
        val h = host.trim().lowercase()
        return h == "api.github.com" || h == "github.com" || h.endsWith(".githubusercontent.com")
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val noRedirectClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    suspend fun checkLatestRelease(currentVersionName: String): ReleaseCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val foundReleases = mutableListOf<GitHubReleaseInfo>()
            var lastError: ReleaseCheckResult.Error? = null

            for (ownerRepo in RELEASE_REPOS) {
                when (val outcome = fetchLatestFromRepo(ownerRepo, currentVersionName)) {
                    // Semua repositori diperiksa: salah satunya bisa tertinggal versi, dan yang terbaru yang dipakai
                    is ApiFetchOutcome.Found -> foundReleases += outcome.release
                    is ApiFetchOutcome.Failed -> if (lastError == null) lastError = outcome.error
                }
            }

            val release = foundReleases.reduceOrNull { best, candidate ->
                when {
                    isNewerVersion(candidate.normalizedVersion, best.normalizedVersion) -> candidate
                    isNewerVersion(best.normalizedVersion, candidate.normalizedVersion) -> best
                    hasNewerFirmwareThan(candidate, best) -> candidate
                    else -> best
                }
            } ?: return@withContext (lastError ?: ReleaseCheckResult.Error(
                "Belum ada pembaruan yang tersedia saat ini."
            ))

            if (isNewerVersion(release.normalizedVersion, currentVersionName)) {
                ReleaseCheckResult.UpdateAvailable(release)
            } else {
                ReleaseCheckResult.UpToDate(release)
            }
        }.getOrElse {
            ReleaseCheckResult.Error(
                "Gagal memeriksa pembaruan. Pastikan koneksi internet aktif."
            )
        }
    }

    suspend fun downloadFirmwareBinary(
        downloadUrl: String,
        onProgress: (Float) -> Unit = {}
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = downloadUrl.trim()
            if (!cleanUrl.startsWith("https://")) {
                error("Alamat unduhan pembaruan harus menggunakan koneksi aman.")
            }
            val parsedHost = runCatching { java.net.URI(cleanUrl).host?.lowercase() }.getOrNull().orEmpty()
            if (!isAllowedGitHubHost(parsedHost)) {
                error("Sumber unduhan pembaruan ditolak (bukan layanan resmi).")
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "Autora-SmartKey-OTA")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val finalHost = response.request.url.host.lowercase()
                if (!isAllowedGitHubHost(finalHost)) {
                    error("Tautan unduhan pembaruan keluar dari layanan resmi.")
                }
                if (!response.isSuccessful) {
                    error("Gagal mengunduh file pembaruan (kode ${response.code}).")
                }
                val body = response.body ?: error("File pembaruan kosong.")
                val contentLength = body.contentLength()
                if (contentLength > OtaFirmwareValidator.MAX_FIRMWARE_BYTES) {
                    error("Ukuran file pembaruan melebihi batas aman 2 MB.")
                }

                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var totalRead = 0L
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        totalRead += read
                        if (totalRead > OtaFirmwareValidator.MAX_FIRMWARE_BYTES) {
                            error("Ukuran file perangkat lunak melebihi batas aman 2 MB.")
                        }
                        out.write(buf, 0, read)
                        if (contentLength > 0L) {
                            onProgress((totalRead.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
                if (contentLength > 0L && totalRead != contentLength) {
                    error("Unduhan file pembaruan terpotong ($totalRead/$contentLength byte). Silakan coba lagi.")
                }
                onProgress(1f)
                out.toByteArray()
            }
        }
    }

    private sealed interface RedirectFetchOutcome {
        data class Found(val release: GitHubReleaseInfo) : RedirectFetchOutcome
        data object NoReleaseYet : RedirectFetchOutcome
        data object Unavailable : RedirectFetchOutcome
    }

    private sealed interface ApiFetchOutcome {
        data class Found(val release: GitHubReleaseInfo) : ApiFetchOutcome
        data class Failed(val error: ReleaseCheckResult.Error) : ApiFetchOutcome
    }

    private fun fetchLatestFromRepo(ownerRepo: String, currentVersionName: String): ApiFetchOutcome {
        // 1. Prioritaskan GitHub REST API agar URL aset .apk & .bin 100% akurat sesuai file asli di rilis.
        val apiOutcome = fetchViaGitHubApi(ownerRepo, currentVersionName)
        if (apiOutcome is ApiFetchOutcome.Found) {
            return apiOutcome
        }
        // 2. Fallback ke redirect HEAD /releases/latest bila API terkena rate-limit (HTTP 403/429).
        val releasesBaseUrl = "https://github.com/$ownerRepo/releases"
        return when (val redirectResult = fetchViaReleaseRedirect(releasesBaseUrl, currentVersionName)) {
            is RedirectFetchOutcome.Found -> ApiFetchOutcome.Found(redirectResult.release)
            is RedirectFetchOutcome.NoReleaseYet -> ApiFetchOutcome.Failed(
                ReleaseCheckResult.Error("Belum ada pembaruan yang tersedia saat ini.")
            )
            is RedirectFetchOutcome.Unavailable -> apiOutcome
        }
    }

    private fun fetchViaReleaseRedirect(releasesBaseUrl: String, currentVersionName: String): RedirectFetchOutcome {
        val request = Request.Builder()
            .url("$releasesBaseUrl/latest")
            .header("User-Agent", "Autora-SmartKey/$currentVersionName")
            .head()
            .build()

        return runCatching {
            noRedirectClient.newCall(request).execute().use { response ->
                if (!isAllowedGitHubApiHost(response.request.url.host)) {
                    return@use RedirectFetchOutcome.Unavailable
                }
                val location = response.header("Location").orEmpty()
                val locationHost = runCatching { java.net.URI(location).host }.getOrNull()
                if (!locationHost.isNullOrBlank() && !isAllowedGitHubApiHost(locationHost)) {
                    return@use RedirectFetchOutcome.Unavailable
                }
                val tagName = extractTagFromReleaseRedirect(location)
                if (tagName != null) {
                    val manifest = fetchFirmwareVersionsManifest(releasesBaseUrl, tagName, currentVersionName)
                    RedirectFetchOutcome.Found(
                        buildReleaseInfoFromTag(
                            tagName = tagName,
                            releasesBaseUrl = releasesBaseUrl,
                            firmwareVersions = manifest.versions,
                            firmwareIntegrity = manifest.integrity
                        )
                    )
                } else if (location.trimEnd('/').equals(releasesBaseUrl, ignoreCase = true) || response.code == 404) {
                    RedirectFetchOutcome.NoReleaseYet
                } else {
                    RedirectFetchOutcome.Unavailable
                }
            }
        }.getOrDefault(RedirectFetchOutcome.Unavailable)
    }

    private fun fetchFirmwareVersionsManifest(
        releasesBaseUrl: String,
        tagName: String,
        currentVersionName: String
    ): FirmwareVersionsManifest {
        val url = "$releasesBaseUrl/download/$tagName/firmware-versions.json"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Autora-SmartKey/$currentVersionName")
            .get()
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!isAllowedGitHubApiHost(response.request.url.host)) {
                    return@use FirmwareVersionsManifest()
                }
                if (!response.isSuccessful) return@use FirmwareVersionsManifest()
                val json = response.body?.string().orEmpty()
                parseFirmwareVersionsManifestFull(json)
            }
        }.getOrDefault(FirmwareVersionsManifest())
    }

    private fun fetchViaGitHubApi(ownerRepo: String, currentVersionName: String): ApiFetchOutcome {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$ownerRepo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Autora-SmartKey/$currentVersionName")
            .get()
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!isAllowedGitHubApiHost(response.request.url.host)) {
                    return@use ApiFetchOutcome.Failed(
                        ReleaseCheckResult.Error("Sumber pembaruan ditolak (bukan layanan resmi GitHub).")
                    )
                }
                if (response.code == 404) {
                    return@use ApiFetchOutcome.Failed(
                        ReleaseCheckResult.Error("Belum ada pembaruan yang tersedia saat ini.")
                    )
                }
                if (!response.isSuccessful) {
                    return@use ApiFetchOutcome.Failed(
                        ReleaseCheckResult.Error("Layanan pembaruan sedang sibuk (kode ${response.code}). Coba lagi nanti.")
                    )
                }
                val body = response.body?.string().orEmpty()
                val release = parseLatestReleaseJson(body)
                    ?: return@use ApiFetchOutcome.Failed(
                        ReleaseCheckResult.Error("Data pembaruan tidak dapat dibaca. Coba lagi nanti.")
                    )
                val releasesBaseUrl = "https://github.com/$ownerRepo/releases"
                val manifest = fetchFirmwareVersionsManifest(releasesBaseUrl, release.tagName, currentVersionName)
                val enrichedRelease = if (manifest.versions.isNotEmpty() || manifest.integrity.isNotEmpty()) {
                    release.copy(
                        firmwareVersions = release.firmwareVersions + manifest.versions,
                        firmwareIntegrity = release.firmwareIntegrity + manifest.integrity
                    )
                } else {
                    release
                }
                ApiFetchOutcome.Found(enrichedRelease)
            }
        }.getOrElse {
            ApiFetchOutcome.Failed(
                ReleaseCheckResult.Error("Gagal memeriksa pembaruan. Pastikan koneksi internet aktif.")
            )
        }
    }

    internal fun hasNewerFirmwareThan(candidate: GitHubReleaseInfo, best: GitHubReleaseInfo): Boolean {
        var candidateNewer = false
        var bestNewer = false
        for (variant in FirmwareHardwareVariant.entries) {
            val cVer = candidate.firmwareVersions[variant]?.takeIf { it.isNotBlank() }
            val bVer = best.firmwareVersions[variant]?.takeIf { it.isNotBlank() }
            if (cVer != null && bVer == null) {
                candidateNewer = true
            } else if (cVer == null && bVer != null) {
                bestNewer = true
            } else if (cVer != null && bVer != null) {
                if (isNewerVersion(cVer, bVer)) candidateNewer = true
                if (isNewerVersion(bVer, cVer)) bestNewer = true
            }
        }
        return candidateNewer && !bestNewer
    }

    internal fun extractTagFromReleaseRedirect(locationHeader: String): String? {
        val clean = locationHeader.trim().substringBefore('?').substringBefore('#')
        val marker = "/releases/tag/"
        val idx = clean.indexOf(marker)
        if (idx < 0) return null
        val tag = clean.substring(idx + marker.length).trim('/')
        return tag.takeIf { it.isNotBlank() && !it.contains('/') && !it.contains("..") }
    }

    internal fun buildReleaseInfoFromTag(
        tagName: String,
        releasesBaseUrl: String = RELEASES_BASE_URL,
        firmwareVersions: Map<FirmwareHardwareVariant, String> = emptyMap(),
        firmwareIntegrity: Map<FirmwareHardwareVariant, FirmwareAssetIntegrity> = emptyMap()
    ): GitHubReleaseInfo {
        val apkName = "Autora-$tagName.apk"
        val downloadBase = "$releasesBaseUrl/download/$tagName"
        val variantsMap = FirmwareHardwareVariant.entries.associateWith { variant ->
            val assetName = variant.expectedAssetName(tagName)
            assetName to "$downloadBase/$assetName"
        }
        val defaultFw = variantsMap[FirmwareHardwareVariant.ESP8266_MOTOR]
        return GitHubReleaseInfo(
            tagName = tagName,
            normalizedVersion = normalizeVersion(tagName),
            title = "Autora $tagName",
            apkAssetName = apkName,
            apkDownloadUrl = "$downloadBase/$apkName",
            firmwareAssetName = defaultFw?.first,
            firmwareDownloadUrl = defaultFw?.second,
            firmwareAssets = variantsMap,
            firmwareVersions = firmwareVersions,
            firmwareIntegrity = firmwareIntegrity
        )
    }

    private val PRERELEASE_PREFIX_REGEX = Regex("^(alpha|beta|pre|rc)(?:[.\\-0-9].*)?$", RegexOption.IGNORE_CASE)
    private val PRE_TOKEN_SPLIT_REGEX = Regex("(?<=[a-zA-Z])(?=[0-9])|(?<=[0-9])(?=[a-zA-Z])")

    private data class ParsedSemVer(
        val core: List<Int>,
        val preRelease: List<String>
    )

    fun normalizeVersion(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
        val withoutMeta = trimmed.substringBefore('+').trim()
        val dashIdx = withoutMeta.indexOf('-')
        if (dashIdx < 0) {
            return withoutMeta.ifBlank { trimmed }
        }
        val core = withoutMeta.substring(0, dashIdx).trim()
        if (core.isBlank()) return withoutMeta.ifBlank { trimmed }
        var suffix = withoutMeta.substring(dashIdx + 1).trim()
        // Buang penanda build non-prerelease (-release, -debug) di akhir, termasuk 2.7.11-beta.1-debug
        while (suffix.isNotEmpty()) {
            val lower = suffix.lowercase(java.util.Locale.ROOT)
            when {
                lower == "release" || lower == "debug" -> suffix = ""
                lower.endsWith("-release") -> suffix = suffix.dropLast("-release".length).trimEnd('-')
                lower.endsWith("-debug") -> suffix = suffix.dropLast("-debug".length).trimEnd('-')
                else -> break
            }
        }
        if (suffix.isNotEmpty() && PRERELEASE_PREFIX_REGEX.matches(suffix)) {
            return "$core-${suffix.lowercase(java.util.Locale.ROOT)}"
        }
        return core
    }

    private fun parseSemVer(raw: String): ParsedSemVer? {
        val normalized = normalizeVersion(raw)
        val coreStr = normalized.substringBefore('-')
        val coreParts = parseNumericParts(coreStr)
        if (coreParts.isEmpty()) return null
        val preStr = normalized.substringAfter('-', "")
        val preParts = if (preStr.isBlank()) {
            emptyList()
        } else {
            preStr.split('.', '-')
                .filter { it.isNotBlank() }
                .flatMap { segment ->
                    if (segment.all { it.isDigit() }) {
                        listOf(segment)
                    } else {
                        segment.split(PRE_TOKEN_SPLIT_REGEX).filter { it.isNotBlank() }
                    }
                }
        }
        return ParsedSemVer(core = coreParts, preRelease = preParts)
    }

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val cand = parseSemVer(candidate) ?: return false
        val curr = parseSemVer(current) ?: return false
        val maxLen = maxOf(cand.core.size, curr.core.size)
        for (i in 0 until maxLen) {
            val c = cand.core.getOrElse(i) { 0 }
            val cur = curr.core.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }
        // Aturan SemVer 2.0.0: rilis stabil (tanpa pre-release) lebih baru daripada pre-release pada core yang sama.
        if (cand.preRelease.isEmpty() && curr.preRelease.isEmpty()) return false
        if (cand.preRelease.isEmpty()) return true
        if (curr.preRelease.isEmpty()) return false

        val minPre = minOf(cand.preRelease.size, curr.preRelease.size)
        for (i in 0 until minPre) {
            val cPart = cand.preRelease[i]
            val curPart = curr.preRelease[i]
            if (cPart == curPart) continue
            val cNum = cPart.toBigIntegerOrNull()
            val curNum = curPart.toBigIntegerOrNull()
            if (cNum != null && curNum != null) {
                if (cNum != curNum) return cNum > curNum
                continue
            }
            if (cNum != null) return false
            if (curNum != null) return true
            return cPart > curPart
        }
        return cand.preRelease.size > curr.preRelease.size
    }

    /**
     * Mengenali versi firmware seri legacy (sebelum penyatuan versi rilis v2.5.6):
     * 3.0.0-sarama-ota, 4.0.0-esp32c3-ble, 4.1.1-esp32c3-car-sec.
     */
    fun isLegacyHardwareFirmwareVersion(fwVersion: String?): Boolean {
        val clean = fwVersion?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (clean.isEmpty()) return false
        return clean.contains("sarama-ota") ||
            clean.contains("esp32c3-ble") ||
            clean.contains("esp32c3-car")
    }

    /**
     * Mengenali nilai versi bawaan/placeholder yang bukan versi rilis aktual perangkat
     * (misalnya fallback offline "1.0", "Sketch Code", atau versi dev sementara).
     */
    fun isPlaceholderFirmwareVersion(fwVersion: String?): Boolean {
        val clean = fwVersion?.trim()?.removePrefix("v")?.removePrefix("V")
            ?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (clean.isEmpty()) return true
        return clean == "1.0" ||
            clean == "1.0.0" ||
            clean == "sketch code" ||
            clean == "2.2.2-dev" ||
            clean == "unknown"
    }

    /**
     * Menentukan versi rilis firmware efektif untuk perbandingan pembaruan lintas HP:
     * - Perangkat dengan versi rilis modern (misal "2.5.6") langsung dipercaya dari handshake perangkat.
     * - Versi placeholder/bawaan offline ("1.0", "Sketch Code") dan seri legacy fallback ke riwayat tag lokal bila tersedia.
     */
    fun resolveEffectiveFirmwareReleaseVersion(
        moduleFirmwareVersion: String?,
        installedReleaseTag: String?
    ): String? {
        val mod = moduleFirmwareVersion?.trim()?.removePrefix("v")?.removePrefix("V").orEmpty()
        if (mod.isNotEmpty() &&
            !isPlaceholderFirmwareVersion(mod) &&
            !isLegacyHardwareFirmwareVersion(mod) &&
            mod.first().isDigit()
        ) {
            return normalizeVersion(mod)
        }
        val tag = installedReleaseTag?.trim().orEmpty()
        if (tag.isNotEmpty() && !isPlaceholderFirmwareVersion(tag)) {
            return normalizeVersion(tag)
        }
        return null
    }

    /**
     * Format label versi firmware yang bersih dan seragam untuk ditampilkan di UI.
     */
    fun formatFirmwareDisplayVersion(
        moduleFirmwareVersion: String?,
        installedReleaseTag: String?
    ): String? {
        val effective = resolveEffectiveFirmwareReleaseVersion(moduleFirmwareVersion, installedReleaseTag)
        if (!effective.isNullOrBlank()) {
            return "v$effective"
        }
        val raw = moduleFirmwareVersion?.trim()?.removePrefix("v")?.removePrefix("V").orEmpty()
        return if (raw.isNotEmpty() && !isPlaceholderFirmwareVersion(raw)) "v$raw" else null
    }

    internal fun parseLatestReleaseJson(json: String): GitHubReleaseInfo? {
        if (json.isBlank()) return null
        val tagName = extractTopLevelString(json, "tag_name")?.takeIf { it.isNotBlank() } ?: return null
        val title = extractTopLevelString(json, "name").orEmpty().ifBlank { tagName }

        val downloadUrls = Regex(""""browser_download_url"\s*:\s*"(https://github\.com/[^"]+)"""")
            .findAll(json)
            .map { unescapeJsonString(it.groupValues[1]) }
            .toList()

        val apkUrls = downloadUrls.filter { it.endsWith(".apk", ignoreCase = true) }
        val apkUrl = apkUrls.firstOrNull { url ->
            val file = url.substringAfterLast('/')
            file.startsWith("Autora", ignoreCase = true) && !file.contains("debug", ignoreCase = true)
        } ?: apkUrls.firstOrNull { url ->
            val file = url.substringAfterLast('/')
            file.startsWith("Bikora", ignoreCase = true) && !file.contains("debug", ignoreCase = true)
        } ?: apkUrls.firstOrNull { !it.substringAfterLast('/').contains("debug", ignoreCase = true) }
            ?: apkUrls.firstOrNull()
        val binUrls = downloadUrls.filter { it.endsWith(".bin", ignoreCase = true) }
        val variantsMap = buildMap {
            binUrls.forEach { url ->
                val name = url.substringAfterLast('/')
                val lower = name.lowercase()
                when {
                    lower.contains("carsmartkey") || lower.contains("_car") ->
                        put(FirmwareHardwareVariant.ESP32C3_CAR, name to url)
                    lower.contains("esp32c3") || lower.contains("esp32-c3") ->
                        put(FirmwareHardwareVariant.ESP32C3_MOTOR, name to url)
                    lower.contains("smartkey") ->
                        put(FirmwareHardwareVariant.ESP8266_MOTOR, name to url)
                }
            }
        }
        val defaultFw = variantsMap[FirmwareHardwareVariant.ESP8266_MOTOR]
            ?: binUrls.firstOrNull()?.let { it.substringAfterLast('/') to it }
        val releaseBody = extractTopLevelString(json, "body").orEmpty()
        val parsedFirmwareVersions = parseFirmwareVersionsFromReleaseBody(releaseBody)

        return GitHubReleaseInfo(
            tagName = tagName,
            normalizedVersion = normalizeVersion(tagName),
            title = title,
            apkAssetName = apkUrl?.substringAfterLast('/'),
            apkDownloadUrl = apkUrl,
            firmwareAssetName = defaultFw?.first,
            firmwareDownloadUrl = defaultFw?.second,
            firmwareAssets = variantsMap,
            firmwareVersions = parsedFirmwareVersions
        )
    }

    internal fun parseFirmwareVersionsFromReleaseBody(body: String): Map<FirmwareHardwareVariant, String> {
        if (body.isBlank()) return emptyMap()
        val result = mutableMapOf<FirmwareHardwareVariant, String>()
        val patterns = listOf(
            FirmwareHardwareVariant.ESP8266_MOTOR to Regex("""Firmware\s+WeMos\s*\(ESP8266\)[^`\n]*`v?([0-9]+(?:\.[0-9]+)+[^`\s]*)`""", RegexOption.IGNORE_CASE),
            FirmwareHardwareVariant.ESP32C3_MOTOR to Regex("""Firmware\s+ESP32-C3\s+Motor[^`\n]*`v?([0-9]+(?:\.[0-9]+)+[^`\s]*)`""", RegexOption.IGNORE_CASE),
            FirmwareHardwareVariant.ESP32C3_CAR to Regex("""Firmware\s+ESP32-C3\s+Mobil[^`\n]*`v?([0-9]+(?:\.[0-9]+)+[^`\s]*)`""", RegexOption.IGNORE_CASE)
        )
        for ((variant, regex) in patterns) {
            val match = regex.find(body)?.groupValues?.getOrNull(1)?.trim()
            if (!match.isNullOrBlank()) {
                result[variant] = normalizeVersion(match)
            }
        }
        return result
    }

    internal fun parseFirmwareVersionsManifestJson(json: String): Map<FirmwareHardwareVariant, String> {
        return parseFirmwareVersionsManifestFull(json).versions
    }

    internal fun parseFirmwareVersionsManifestFull(json: String): FirmwareVersionsManifest {
        if (json.isBlank()) return FirmwareVersionsManifest()
        val versions = mutableMapOf<FirmwareHardwareVariant, String>()
        extractTopLevelString(json, "esp8266")?.takeIf { it.isNotBlank() }?.let {
            versions[FirmwareHardwareVariant.ESP8266_MOTOR] = normalizeVersion(it)
        }
        extractTopLevelString(json, "esp32c3_motor")?.takeIf { it.isNotBlank() }?.let {
            versions[FirmwareHardwareVariant.ESP32C3_MOTOR] = normalizeVersion(it)
        }
        extractTopLevelString(json, "esp32c3_car")?.takeIf { it.isNotBlank() }?.let {
            versions[FirmwareHardwareVariant.ESP32C3_CAR] = normalizeVersion(it)
        }

        val integrity = mutableMapOf<FirmwareHardwareVariant, FirmwareAssetIntegrity>()
        val assetsObj = extractJsonObject(json, "assets")
        if (assetsObj != null) {
            val mapping = listOf(
                "esp8266" to FirmwareHardwareVariant.ESP8266_MOTOR,
                "esp32c3_motor" to FirmwareHardwareVariant.ESP32C3_MOTOR,
                "esp32c3_car" to FirmwareHardwareVariant.ESP32C3_CAR
            )
            for ((key, variant) in mapping) {
                val entryObj = extractJsonObject(assetsObj, key) ?: continue
                val sha256 = extractTopLevelString(entryObj, "sha256")
                    ?.trim()?.lowercase()?.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
                val sizeBytes = extractTopLevelInt(entryObj, "size")?.takeIf { it > 0 }
                if (sha256 != null || sizeBytes != null) {
                    integrity[variant] = FirmwareAssetIntegrity(sha256 = sha256, sizeBytes = sizeBytes)
                }
            }
        }
        return FirmwareVersionsManifest(versions = versions, integrity = integrity)
    }

    /** Posisi nilai pertama milik [key] setelah [from], atau -1 bila tidak ada. */
    private fun indexOfJsonValue(json: String, key: String, from: Int): Int {
        val needle = "\"$key\""
        var searchFrom = from
        while (searchFrom < json.length) {
            val keyIdx = json.indexOf(needle, searchFrom)
            if (keyIdx < 0) return -1
            var idx = keyIdx + needle.length
            while (idx < json.length && json[idx].isWhitespace()) idx++
            if (idx < json.length && json[idx] == ':') {
                idx++
                while (idx < json.length && json[idx].isWhitespace()) idx++
                return idx
            }
            searchFrom = keyIdx + needle.length
        }
        return -1
    }

    private fun extractJsonObject(json: String, key: String): String? {
        var searchFrom = 0
        while (searchFrom < json.length) {
            var idx = indexOfJsonValue(json, key, searchFrom)
            if (idx < 0) return null
            if (idx >= json.length || json[idx] != '{') {
                searchFrom = idx
                continue
            }
            val start = idx
            var depth = 0
            var inString = false
            var escaped = false
            while (idx < json.length) {
                val ch = json[idx]
                if (escaped) {
                    escaped = false
                } else if (ch == '\\' && inString) {
                    escaped = true
                } else if (ch == '"') {
                    inString = !inString
                } else if (!inString) {
                    if (ch == '{') depth++
                    else if (ch == '}') {
                        depth--
                        if (depth == 0) return json.substring(start, idx + 1)
                    }
                }
                idx++
            }
            return null
        }
        return null
    }

    private fun extractTopLevelInt(json: String, key: String): Int? {
        var searchFrom = 0
        while (searchFrom < json.length) {
            var idx = indexOfJsonValue(json, key, searchFrom)
            if (idx < 0) return null
            val numStart = idx
            while (idx < json.length && json[idx].isDigit()) idx++
            if (idx > numStart) {
                return json.substring(numStart, idx).toIntOrNull()
            }
            searchFrom = idx
        }
        return null
    }

    private fun parseNumericParts(version: String): List<Int> =
        version.split('.')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }

    private fun extractTopLevelString(json: String, key: String): String? {
        var searchFrom = 0
        while (searchFrom < json.length) {
            var idx = indexOfJsonValue(json, key, searchFrom)
            if (idx < 0) return null
            if (idx >= json.length || json[idx] != '"') {
                searchFrom = idx
                continue
            }
            idx++ // skip opening quote
            val sb = StringBuilder()
            var escaped = false
            while (idx < json.length) {
                val ch = json[idx]
                if (escaped) {
                    sb.append('\\').append(ch)
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    return unescapeJsonString(sb.toString())
                } else {
                    sb.append(ch)
                }
                idx++
            }
            return null
        }
        return null
    }

    private fun unescapeJsonString(value: String): String =
        value.replace("\\/", "/")
            .replace("\\\"", "\"")
            .replace("\\r\\n", "\n")
            .replace("\\n", "\n")
            .replace("\\r", "\n")
            .replace("\\\\", "\\")
}
