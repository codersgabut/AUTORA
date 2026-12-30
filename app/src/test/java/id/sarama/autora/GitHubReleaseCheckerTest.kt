package id.sarama.autora

import id.sarama.autora.network.FirmwareHardwareVariant
import id.sarama.autora.network.GitHubReleaseChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseCheckerTest {

    @Test
    fun normalizeVersion_stripsPrefixAndSuffix() {
        assertEquals("3.3.12", GitHubReleaseChecker.normalizeVersion("v3.3.12-release"))
        assertEquals("3.3.12", GitHubReleaseChecker.normalizeVersion("V3.3.12"))
        assertEquals("3.4.0", GitHubReleaseChecker.normalizeVersion("3.4.0+build12"))
        assertEquals("2.7.15", GitHubReleaseChecker.normalizeVersion("2.7.15-debug"))
        assertEquals("2.7.11-beta.1", GitHubReleaseChecker.normalizeVersion("v2.7.11-beta.1"))
        assertEquals("2.7.11-beta.1", GitHubReleaseChecker.normalizeVersion("2.7.11-beta.1-debug"))
        assertEquals("2.7.11-rc.2", GitHubReleaseChecker.normalizeVersion("v2.7.11-RC.2+build7"))
    }

    @Test
    fun isNewerVersion_comparesNumericSegmentsCorrectly() {
        assertTrue(GitHubReleaseChecker.isNewerVersion("v3.3.13-release", "3.3.12"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("v3.10.0", "3.3.12"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("v4.0.0-release", "3.9.99"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("v3.3.12-release", "3.3.12"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("v3.3.11-release", "3.3.12"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("v2.7.15", "2.7.15-debug"))
    }

    @Test
    fun isNewerVersion_handlesSemVerPreReleasePrecedence() {
        // Rilis stabil selalu lebih baru dibanding pra-rilis pada core yang sama
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.11", "2.7.11-beta.1"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("v2.7.11", "2.7.11-beta.1-debug"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.11-release", "2.7.11-rc.2"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("2.7.11-beta.1", "2.7.11"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("2.7.11-rc.1", "2.7.11"))

        // Urutan antar pra-rilis (numerik & tahap alpha < beta < pre < rc)
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.10-beta.4", "2.7.10-beta.3"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.10-beta.14", "2.7.10-beta.4"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("2.7.10-beta.3", "2.7.10-beta.4"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("2.7.10-beta.4", "2.7.10-beta.4"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.10-beta.1", "2.7.10-alpha.9"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.10-pre.1", "2.7.10-beta.14"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.10-rc.1", "2.7.10-pre.2"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.10-beta.1", "2.7.10-beta"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.10-beta10", "2.7.10-beta2"))

        // Core lebih tinggi tetap menang atas stabil versi lebih rendah
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.7.12-beta.1", "2.7.11"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("2.7.11", "2.7.12-beta.1"))
    }

    @Test
    fun parseLatestReleaseJson_extractsReleaseAndAssets() {
        val sampleJson = """
            {
              "tag_name": "v3.3.13-release",
              "name": "Bikora v3.3.13-release",
              "html_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/tag/v3.3.13-release",
              "published_at": "2026-12-04T10:00:00Z",
              "assets": [
                {
                  "name": "Bikora-v3.3.13-release.apk",
                  "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v3.3.13-release/Bikora-v3.3.13-release.apk"
                },
                {
                  "name": "Sarama_SmartKey-v3.3.13-release-ota.bin",
                  "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v3.3.13-release/Sarama_SmartKey-v3.3.13-release-ota.bin"
                }
              ]
            }
        """.trimIndent()

        val info = GitHubReleaseChecker.parseLatestReleaseJson(sampleJson)
        assertNotNull(info)
        info!!
        assertEquals("v3.3.13-release", info.tagName)
        assertEquals("3.3.13", info.normalizedVersion)
        assertEquals("Bikora v3.3.13-release", info.title)
        assertEquals("Bikora-v3.3.13-release.apk", info.apkAssetName)
        assertEquals("Sarama_SmartKey-v3.3.13-release-ota.bin", info.firmwareAssetName)
    }

    @Test
    fun parseLatestReleaseJson_returnsNullOnBlankOrInvalidJson() {
        assertNull(GitHubReleaseChecker.parseLatestReleaseJson(""))
        assertNull(GitHubReleaseChecker.parseLatestReleaseJson("{}"))
    }

    @Test
    fun extractTagFromReleaseRedirect_extractsTagSafely() {
        assertEquals(
            "v3.3.14-release",
            GitHubReleaseChecker.extractTagFromReleaseRedirect(
                "https://github.com/codersgabut-smartkey/Autora-Releases/releases/tag/v3.3.14-release"
            )
        )
        assertNull(
            GitHubReleaseChecker.extractTagFromReleaseRedirect(
                "https://github.com/codersgabut-smartkey/Autora-Releases/releases"
            )
        )
        assertNull(
            GitHubReleaseChecker.extractTagFromReleaseRedirect(
                "https://github.com/codersgabut-smartkey/Autora-Releases/releases/tag/../evil"
            )
        )
    }

    @Test
    fun buildReleaseInfoFromTag_buildsTrustedAssetUrls() {
        val info = GitHubReleaseChecker.buildReleaseInfoFromTag("v3.3.15-release")
        assertEquals("3.3.15", info.normalizedVersion)
        assertEquals(
            "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v3.3.15-release/Autora-v3.3.15-release.apk",
            info.apkDownloadUrl
        )
        assertEquals(
            "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v3.3.15-release/Sarama_SmartKey-v3.3.15-release-ota.bin",
            info.firmwareDownloadUrl
        )
        assertTrue(id.sarama.autora.network.ApkUpdateInstaller.isTrustedApkDownloadUrl(info.apkDownloadUrl!!))
        assertTrue(
            id.sarama.autora.network.ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/codersgabut-smartkey/autora/releases/download/v2.6.63/Autora-v2.6.63.apk"
            )
        )
        assertEquals(
            "Sarama_SmartKey-ESP32C3-v3.3.15-release-ota.bin",
            info.firmwareFor(id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_MOTOR)?.first
        )
        assertEquals(
            "Sarama_CarSmartKey-ESP32C3-v3.3.15-release-ota.bin",
            info.firmwareFor(id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_CAR)?.first
        )
    }

    @Test
    fun parseLatestReleaseJson_mapsAllThreeHardwareBinariesWithoutMixup() {
        val sampleJson = """
            {
              "tag_name": "v2.5.1",
              "name": "Bikora v2.5.1",
              "html_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/tag/v2.5.1",
              "assets": [
                { "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.5.1/Bikora-v2.5.1.apk" },
                { "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.5.1/Sarama_CarSmartKey-ESP32C3-v2.5.1-ota.bin" },
                { "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.5.1/Sarama_SmartKey-ESP32C3-v2.5.1-ota.bin" },
                { "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.5.1/Sarama_SmartKey-v2.5.1-ota.bin" }
              ]
            }
        """.trimIndent()
        val info = GitHubReleaseChecker.parseLatestReleaseJson(sampleJson)!!
        assertEquals(
            "Sarama_SmartKey-v2.5.1-ota.bin",
            info.firmwareFor(id.sarama.autora.network.FirmwareHardwareVariant.ESP8266_MOTOR)?.first
        )
        assertEquals(
            "Sarama_SmartKey-ESP32C3-v2.5.1-ota.bin",
            info.firmwareFor(id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_MOTOR)?.first
        )
        assertEquals(
            "Sarama_CarSmartKey-ESP32C3-v2.5.1-ota.bin",
            info.firmwareFor(id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_CAR)?.first
        )
    }

    @Test
    fun unifiedFirmwareVersion_resolvesModernModuleDirectlyAndHandlesLegacySafely() {
        // Modern unified module version works across any phone even without local OTA history
        assertEquals(
            "2.5.6",
            GitHubReleaseChecker.resolveEffectiveFirmwareReleaseVersion("2.5.6", null)
        )
        assertEquals(
            "v2.5.6",
            GitHubReleaseChecker.formatFirmwareDisplayVersion("2.5.6", null)
        )
        assertFalse(GitHubReleaseChecker.isNewerVersion("2.5.6", "2.5.6"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("2.5.7", "2.5.6"))

        // Legacy hardware-line versions must NOT look newer than v2.5.6
        assertTrue(GitHubReleaseChecker.isLegacyHardwareFirmwareVersion("3.0.0-sarama-ota"))
        assertTrue(GitHubReleaseChecker.isLegacyHardwareFirmwareVersion("4.0.0-esp32c3-ble"))
        assertTrue(GitHubReleaseChecker.isLegacyHardwareFirmwareVersion("4.1.1-esp32c3-car-sec"))
        assertNull(GitHubReleaseChecker.resolveEffectiveFirmwareReleaseVersion("3.0.0-sarama-ota", null))
        assertEquals(
            "2.5.5",
            GitHubReleaseChecker.resolveEffectiveFirmwareReleaseVersion("3.0.0-sarama-ota", "v2.5.5")
        )
        assertEquals(
            "v2.5.5",
            GitHubReleaseChecker.formatFirmwareDisplayVersion("3.0.0-sarama-ota", "v2.5.5")
        )
    }

    @Test
    fun placeholderFirmwareVersions_areIgnoredAndFallbackToInstalledTag() {
        for (placeholder in listOf("", "1.0", "v1.0", "1.0.0", "Sketch Code", "2.2.2-dev", "unknown")) {
            assertTrue(
                "Expected placeholder: $placeholder",
                GitHubReleaseChecker.isPlaceholderFirmwareVersion(placeholder)
            )
            assertNull(
                "Expected null effective version without history for: $placeholder",
                GitHubReleaseChecker.resolveEffectiveFirmwareReleaseVersion(placeholder, null)
            )
            assertNull(
                "Expected null display version without history for: $placeholder",
                GitHubReleaseChecker.formatFirmwareDisplayVersion(placeholder, null)
            )
            assertEquals(
                "2.6.30",
                GitHubReleaseChecker.resolveEffectiveFirmwareReleaseVersion(placeholder, "v2.6.30")
            )
            assertEquals(
                "v2.6.30",
                GitHubReleaseChecker.formatFirmwareDisplayVersion(placeholder, "v2.6.30")
            )
        }
        assertFalse(GitHubReleaseChecker.isPlaceholderFirmwareVersion("2.6.30"))
        assertEquals("v2.6.30", GitHubReleaseChecker.formatFirmwareDisplayVersion("2.6.30", null))
    }

    @Test
    fun parseLatestReleaseJson_prefersNonDebugBikoraApk() {
        val json = """
            {
              "tag_name": "v2.6.32",
              "name": "Bikora v2.6.32",
              "html_url": "https://github.com/codersgabut-smartkey/autora/releases/tag/v2.6.32",
              "assets": [
                {
                  "name": "app-debug.apk",
                  "browser_download_url": "https://github.com/codersgabut-smartkey/autora/releases/download/v2.6.32/app-debug.apk"
                },
                {
                  "name": "Bikora-v2.6.32.apk",
                  "browser_download_url": "https://github.com/codersgabut-smartkey/autora/releases/download/v2.6.32/Bikora-v2.6.32.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = GitHubReleaseChecker.parseLatestReleaseJson(json)!!
        assertEquals("Bikora-v2.6.32.apk", parsed.apkAssetName)
        assertEquals(
            "https://github.com/codersgabut-smartkey/autora/releases/download/v2.6.32/Bikora-v2.6.32.apk",
            parsed.apkDownloadUrl
        )
    }

    @Test
    fun parseLatestReleaseJson_prefersNonDebugAutoraApkOverLegacyAndDebug() {
        val json = """
            {
              "tag_name": "v2.6.57",
              "name": "Autora v2.6.57",
              "html_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/tag/v2.6.57",
              "assets": [
                {
                  "name": "Autora-debug.apk",
                  "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.6.57/Autora-debug.apk"
                },
                {
                  "name": "Bikora-v2.6.57.apk",
                  "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.6.57/Bikora-v2.6.57.apk"
                },
                {
                  "name": "Autora-v2.6.57.apk",
                  "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.6.57/Autora-v2.6.57.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = GitHubReleaseChecker.parseLatestReleaseJson(json)!!
        assertEquals("Autora-v2.6.57.apk", parsed.apkAssetName)
        assertEquals(
            "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.6.57/Autora-v2.6.57.apk",
            parsed.apkDownloadUrl
        )
    }

    @Test
    fun parseLatestReleaseJson_extractsIndependentFirmwareVersionsFromLongBodyAndManifest() {
        val longPadding = "x".repeat(1200)
        val json = """
            {
              "tag_name": "v2.6.43",
              "name": "Bikora v2.6.43",
              "html_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/tag/v2.6.43",
              "body": "Release APK & firmware OTA.\n\n### Info Build\n- **Firmware WeMos (ESP8266):** `3.0.0`\n- **Firmware ESP32-C3 Motor (Box X1):** `3.0.1`\n- **Firmware ESP32-C3 Mobil (Box X3):** `3.1.0`\n\n### Checksums\n$longPadding",
              "assets": [
                { "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.6.43/Bikora-v2.6.43.apk" },
                { "browser_download_url": "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.6.43/Sarama_SmartKey-v2.6.43-ota.bin" }
              ]
            }
        """.trimIndent()
        val parsed = GitHubReleaseChecker.parseLatestReleaseJson(json)!!
        assertEquals("2.6.43", parsed.normalizedVersion)
        assertEquals("3.0.0", parsed.firmwareVersionFor(FirmwareHardwareVariant.ESP8266_MOTOR))
        assertEquals("3.0.1", parsed.firmwareVersionFor(FirmwareHardwareVariant.ESP32C3_MOTOR))
        assertEquals("3.1.0", parsed.firmwareVersionFor(FirmwareHardwareVariant.ESP32C3_CAR))

        val manifest = """{"app":"2.6.43","esp8266":"3.0.0","esp32c3_motor":"3.0.1","esp32c3_car":"3.1.0"}"""
        val fromManifest = GitHubReleaseChecker.parseFirmwareVersionsManifestJson(manifest)
        assertEquals("3.0.0", fromManifest[FirmwareHardwareVariant.ESP8266_MOTOR])
        assertEquals("3.0.1", fromManifest[FirmwareHardwareVariant.ESP32C3_MOTOR])
        assertEquals("3.1.0", fromManifest[FirmwareHardwareVariant.ESP32C3_CAR])
    }

    @Test
    fun parseFirmwareVersionsManifestFull_parsesSha256AndSizeAndKeepsLegacyCompatible() {
        val legacy = """{"app":"2.6.86","esp8266":"3.0.20","esp32c3_motor":"3.0.22","esp32c3_car":"3.0.16"}"""
        val parsedLegacy = GitHubReleaseChecker.parseFirmwareVersionsManifestFull(legacy)
        assertEquals("3.0.20", parsedLegacy.versions[FirmwareHardwareVariant.ESP8266_MOTOR])
        assertTrue(parsedLegacy.integrity.isEmpty())

        val sha8266 = "a".repeat(64)
        val shaMotor = "b".repeat(64)
        val shaCar = "c".repeat(64)
        val hardened = """{"app":"2.7.3","esp8266":"3.0.20","esp32c3_motor":"3.0.23","esp32c3_car":"3.0.17","assets":{"esp8266":{"sha256":"$sha8266","size":418208},"esp32c3_motor":{"sha256":"$shaMotor","size":1365344},"esp32c3_car":{"sha256":"$shaCar","size":1340080}}}"""
        val parsedHardened = GitHubReleaseChecker.parseFirmwareVersionsManifestFull(hardened)
        assertEquals("3.0.23", parsedHardened.versions[FirmwareHardwareVariant.ESP32C3_MOTOR])
        assertEquals(sha8266, parsedHardened.integrity[FirmwareHardwareVariant.ESP8266_MOTOR]?.sha256)
        assertEquals(418208, parsedHardened.integrity[FirmwareHardwareVariant.ESP8266_MOTOR]?.sizeBytes)
        assertEquals(shaMotor, parsedHardened.integrity[FirmwareHardwareVariant.ESP32C3_MOTOR]?.sha256)
        assertEquals(1365344, parsedHardened.integrity[FirmwareHardwareVariant.ESP32C3_MOTOR]?.sizeBytes)
        assertEquals(shaCar, parsedHardened.integrity[FirmwareHardwareVariant.ESP32C3_CAR]?.sha256)
        assertEquals(1340080, parsedHardened.integrity[FirmwareHardwareVariant.ESP32C3_CAR]?.sizeBytes)
    }

    @Test
    fun isAllowedGitHubApiHost_acceptsOnlyGitHubDomainsAndRejectsCaptivePortals() {
        assertTrue(GitHubReleaseChecker.isAllowedGitHubApiHost("api.github.com"))
        assertTrue(GitHubReleaseChecker.isAllowedGitHubApiHost("github.com"))
        assertTrue(GitHubReleaseChecker.isAllowedGitHubApiHost("objects.githubusercontent.com"))
        assertTrue(GitHubReleaseChecker.isAllowedGitHubApiHost("release-assets.githubusercontent.com"))
        assertTrue(GitHubReleaseChecker.isAllowedGitHubApiHost("GITHUB.COM"))

        assertFalse(GitHubReleaseChecker.isAllowedGitHubApiHost("evil-github.com"))
        assertFalse(GitHubReleaseChecker.isAllowedGitHubApiHost("github.com.evil.test"))
        assertFalse(GitHubReleaseChecker.isAllowedGitHubApiHost("captive.apple.com"))
        assertFalse(GitHubReleaseChecker.isAllowedGitHubApiHost("192.168.4.1"))
        assertFalse(GitHubReleaseChecker.isAllowedGitHubApiHost(""))
    }
}
