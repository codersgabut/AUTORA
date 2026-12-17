package com.sarama.autora

import com.sarama.autora.network.ApkUpdateInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkUpdateInstallerTest {

    @Test
    fun isTrustedApkDownloadUrl_acceptsOnlyOfficialReleaseApks() {
        assertTrue(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/codersgabut/Bikora-Releases/releases/download/v3.3.14-release/Bikora-v3.3.14-release.apk"
            )
        )
        assertTrue(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/codersgabut-smartkey/Bikora-Releases/releases/download/v2.6.57/Autora-v2.6.57.apk"
            )
        )
        assertTrue(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/codersgabut-smartkey/Autora-Releases/releases/download/v2.6.63/Autora-v2.6.63.apk"
            )
        )
        assertTrue(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/codersgabut-smartkey/autora/releases/download/v2.6.63/Autora-v2.6.63.apk"
            )
        )
        assertFalse(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/codersgabut-smartkey/motor/releases/download/v2.6.6/Bikora-v2.6.6.apk"
            )
        )
        assertFalse(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "http://github.com/codersgabut/Bikora-Releases/releases/download/v3.3.14-release/Bikora-v3.3.14-release.apk"
            )
        )
        assertFalse(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/evil/Repo/releases/download/v1.0/app.apk"
            )
        )
        assertFalse(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/codersgabut/Bikora-Releases/releases/download/v3.3.14-release/firmware.bin"
            )
        )
        assertFalse(
            ApkUpdateInstaller.isTrustedApkDownloadUrl(
                "https://github.com/codersgabut/Bikora-Releases/releases/download/../../evil.apk"
            )
        )
    }

    @Test
    fun sanitizeApkFileName_cleansUnsafeCharacters() {
        assertEquals(
            "Bikora-v3.3.14-release.apk",
            ApkUpdateInstaller.sanitizeApkFileName("Bikora-v3.3.14-release.apk")
        )
        assertEquals(
            "evil.apk",
            ApkUpdateInstaller.sanitizeApkFileName("../../evil.apk")
        )
        assertEquals(
            "Autora-update.apk",
            ApkUpdateInstaller.sanitizeApkFileName(null)
        )
        assertEquals(
            "update_file.apk",
            ApkUpdateInstaller.sanitizeApkFileName("update file")
        )
    }

    @Test
    fun isTrustedRedirectHost_acceptsOnlyGitHubHosts() {
        assertTrue(ApkUpdateInstaller.isTrustedRedirectHost("github.com"))
        assertTrue(ApkUpdateInstaller.isTrustedRedirectHost("objects.githubusercontent.com"))
        assertTrue(ApkUpdateInstaller.isTrustedRedirectHost("release-assets.githubusercontent.com"))
        assertFalse(ApkUpdateInstaller.isTrustedRedirectHost("evil-github.com"))
        assertFalse(ApkUpdateInstaller.isTrustedRedirectHost(""))
        assertFalse(ApkUpdateInstaller.isTrustedRedirectHost(null))
    }

    @Test
    fun isValidApkArchiveHeader_acceptsZipMagicAndRejectsHtmlErrorPages() {
        val validZip = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        val htmlPage = "<!DOCTYPE html><html>".encodeToByteArray()
        assertTrue(ApkUpdateInstaller.isValidApkArchiveHeader(validZip))
        assertFalse(ApkUpdateInstaller.isValidApkArchiveHeader(htmlPage))
        assertFalse(ApkUpdateInstaller.isValidApkArchiveHeader(byteArrayOf(0x50, 0x4B)))
    }
}
