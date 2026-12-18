package com.sarama.autora.viewmodel

import androidx.lifecycle.viewModelScope
import com.sarama.autora.data.AppSettings
import com.sarama.autora.data.MotorAction
import com.sarama.autora.data.MotorEntity
import com.sarama.autora.network.DiscoveredHost
import com.sarama.autora.network.LocalNetworkSnapshot
import com.sarama.autora.network.MotorCommandResult
import com.sarama.autora.network.NetworkValidator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

private fun DiscoveredHost.matchesActiveVehicleMode(isCarMode: Boolean): Boolean {
    if (vehicleType.isBlank()) return true
    return if (isCarMode) vehicleType.equals("car", ignoreCase = true)
    else vehicleType.equals("motor", ignoreCase = true)
}

internal fun WifiMotorViewModel.buildReconnectCandidates(
    settings: AppSettings,
    snapshot: LocalNetworkSnapshot,
    motor: MotorEntity?
): List<Pair<String, Int>> {
    val activePort = motor?.port ?: settings.activePort
    val livePrefix = snapshot.subnetPrefix
    return buildList {
        // 1. Instant Hotspot ARP clients (Espressif MACs sorted first)
        snapshot.arpCandidateIps.forEach { arpIp ->
            add(arpIp to activePort)
        }
        // 2. Last connected IP & active IP (prioritize those on the live Hotspot subnet)
        val savedIps = buildList {
            if (settings.lastConnectedIp.isNotBlank()) {
                add(settings.lastConnectedIp to settings.lastConnectedPort)
            }
            val activeIp = if (settings.autoIpMode) settings.activeIp else (motor?.ipAddress ?: settings.activeIp)
            add(activeIp to activePort)
            if (motor != null && motor.ipAddress.isNotBlank()) {
                add(motor.ipAddress to motor.port)
            }
        }
        if (!livePrefix.isNullOrBlank()) {
            savedIps.filter { (ip, _) -> ip.startsWith("$livePrefix.") }.forEach { add(it) }
            savedIps.filterNot { (ip, _) -> ip.startsWith("$livePrefix.") }.forEach { add(it) }
        } else {
            addAll(savedIps)
        }
        snapshot.suggestedGatewayIp?.let { gw -> add(gw to 80) }
    }.distinctBy { "${it.first}:${it.second}" }
        .filter { (ip, _) ->
            NetworkValidator.isPrivateLanIp(ip) && !snapshot.ownIps.contains(ip)
        }
}

internal fun WifiMotorViewModel.performStartSubnetScan(
    customPrefix: String?,
    port: Int,
    autoBindFirstResult: Boolean
) {
    scanJob?.cancel()
    scanJob = viewModelScope.launch {
        val snapshot = refreshLocalNetworkNow()
        val settings = uiState.value.settings
        val isCarMode = uiState.value.isCarMode
        val targetPrefix = customPrefix?.trim()?.takeIf { it.isNotEmpty() }
            ?: snapshot.subnetPrefix
            ?: settings.lastConnectedIp.takeIf { it.isNotBlank() }?.split(".")?.take(3)?.joinToString(".")
            ?: settings.activeIp.split(".").take(3).joinToString(".")

        val priorityIps = buildList {
            // Prioritaskan klien ARP Hotspot (ESP32-C3 / ESP8266 paling atas) + IP tersimpan
            addAll(snapshot.arpCandidateIps.filter { it.startsWith("$targetPrefix.") })
            if (settings.lastConnectedIp.isNotBlank()) add(settings.lastConnectedIp)
            add(settings.activeIp)
            snapshot.suggestedGatewayIp?.let { add(it) }
        }.filter { NetworkValidator.isPrivateLanIp(it) && !snapshot.ownIps.contains(it) }.distinct()

        val verifiedHosts = linkedMapOf<String, DiscoveredHost>()
        val checkedIps = ConcurrentHashMap.newKeySet<String>()

        fun sortedDiscovered(): List<DiscoveredHost> = verifiedHosts.values.sortedWith(
            compareByDescending<DiscoveredHost> { it.matchesActiveVehicleMode(isCarMode) }
                .thenByDescending { it.isLastConnected }
                .thenBy { it.latencyMs }
        )

        var didAutoBind = false
        transientState.update {
            it.copy(
                scanState = ScanUiState(
                    isScanning = true,
                    scannedCount = 0,
                    totalCount = priorityIps.size.coerceAtLeast(1),
                    subnetLabel = "$targetPrefix.*",
                    discoveredHosts = emptyList(),
                    statusNote = "Mencari perangkat kendaraan di Hotspot HP..."
                )
            )
        }

        // Jalankan UDP Broadcast & pemindaian subnet secara paralel agar jauh lebih cepat
        val udpHosts = if (snapshot.hasLocalLan) {
            repository.discoverUdpModules(snapshot = snapshot, timeoutMs = 450L, stopOnFirst = false)
        } else {
            emptyList()
        }
        udpHosts.forEach { host ->
            if (checkedIps.add(host.ip)) {
                verifiedHosts[host.ip] = host
            }
        }
        if (verifiedHosts.isNotEmpty()) {
            val instantList = sortedDiscovered()
            if (autoBindFirstResult && !didAutoBind) {
                val first = instantList.first()
                didAutoBind = true
                repository.updateActiveIpAndPort(first.ip, first.port)
                executeAction(MotorAction.STATUS)
            }
            transientState.update {
                it.copy(
                    scanState = it.scanState.copy(
                        discoveredHosts = instantList,
                        statusNote = "Ditemukan ${instantList.size} perangkat — melengkapi pemindaian..."
                    )
                )
            }
        }

        repository.scanSubnet(
            subnetPrefix = targetPrefix,
            port = port,
            excludeIps = snapshot.ownIps,
            priorityIps = (verifiedHosts.keys + priorityIps).distinct(),
            lastConnectedIp = settings.lastConnectedIp,
            timeoutMs = 240,
            fullHotspotSweep = snapshot.hasLocalLan
        ).collect { progress ->
            val uncheckedCandidates = progress.discoveredHosts.filter { checkedIps.add(it.ip) }
            if (uncheckedCandidates.isNotEmpty()) {
                val newlyVerified = coroutineScope {
                    uncheckedCandidates.map { candidate ->
                        async {
                            val info = repository.fetchSetupApInfo(candidate.ip, candidate.port, timeoutMs = 600).getOrNull()
                            if (info != null) {
                                val detectedType = if (info.deviceName.contains("Car", ignoreCase = true)) "car" else "motor"
                                candidate.copy(
                                    vehicleType = detectedType,
                                    deviceName = info.deviceName
                                )
                            } else {
                                null
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
                newlyVerified.forEach { host ->
                    verifiedHosts[host.ip] = host
                }
            }

            val filteredList = sortedDiscovered()

            if (autoBindFirstResult && !didAutoBind && filteredList.isNotEmpty()) {
                val first = filteredList.first()
                didAutoBind = true
                repository.updateActiveIpAndPort(first.ip, first.port)
                executeAction(MotorAction.STATUS)
            }

            transientState.update {
                it.copy(
                    scanState = ScanUiState(
                        isScanning = !progress.isFinished,
                        scannedCount = progress.scannedCount,
                        totalCount = progress.totalCount,
                        subnetLabel = progress.subnetLabel,
                        discoveredHosts = filteredList,
                        statusNote = if (progress.isFinished) {
                            if (filteredList.isEmpty()) {
                                "Pencarian selesai — belum ada perangkat kendaraan yang aktif."
                            } else {
                                "Ditemukan ${filteredList.size} perangkat kendaraan aktif."
                            }
                        } else {
                            "Mencari perangkat (${progress.scannedCount}/${progress.totalCount})..."
                        }
                    )
                )
            }
        }
    }
}

internal fun WifiMotorViewModel.performStopSubnetScan() {
    scanJob?.cancel()
    transientState.update {
        it.copy(
            scanState = it.scanState.copy(
                isScanning = false,
                statusNote = "Pencarian dihentikan."
            )
        )
    }
}

/**
 * Lightweight foreground watcher called periodically while offline & Auto-IP mode is active.
 * Immediately detects Hotspot ON/OFF, dynamic 10.x.y.z subnet changes, or newly booted ESP8266
 * clients in ARP without spamming error toasts while waiting.
 */
internal suspend fun WifiMotorViewModel.performForegroundHotspotAutoDetectCycle(forceScan: Boolean) {
    val current = transientState.value
    if (current.isModuleConnected || current.isQuickReconnecting || current.scanState.isScanning) {
        return
    }
    val settings = repository.getSettingsOnce()
    val motor = repository.getSelectedMotorOnce()
    val activeSerial = motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial
    if ((!settings.autoIpMode && !settings.autoReconnectEnabled) || activeSerial.trim().length < 6) return

    val snapshot = refreshLocalNetworkNow()
    val hasHotspotOrLocalLan = snapshot.hasLocalLan
    if (!hasHotspotOrLocalLan) {
        lastObservedHotspotPrefix = null
        lastObservedArpClients = emptyList()
        return
    }

    // Jika Hotspot/WiFi baru aktif kembali, segera coba sambungkan ulang WebSocket & loop auto-reconnect
    if (settings.autoReconnectEnabled && !current.isWebSocketConnected) {
        if (snapshot.isHotspotActive || current.isModuleConnected) {
            if (!repository.retryWebSocketNow(resetBackoff = false)) {
                ensureWebSocketConnected()
            }
        }
        if (!current.isAutoReconnecting) {
            startAutoReconnectLoop(immediate = true)
        }
    }

    if (!settings.autoIpMode) return

    val prefixChanged = snapshot.subnetPrefix != null && snapshot.subnetPrefix != lastObservedHotspotPrefix
    val arpChanged = snapshot.arpCandidateIps.isNotEmpty() && snapshot.arpCandidateIps != lastObservedArpClients
    lastObservedHotspotPrefix = snapshot.subnetPrefix
    lastObservedArpClients = snapshot.arpCandidateIps

    val now = System.currentTimeMillis()
    val cooldownElapsed = now - lastForegroundAutoScanAtMs >= 20_000L
    if (prefixChanged || arpChanged || (forceScan && cooldownElapsed && snapshot.isHotspotActive)) {
        lastForegroundAutoScanAtMs = now
        autoScanAndSaveModuleIp(silent = true)
    } else if (forceScan && cooldownElapsed) {
        lastForegroundAutoScanAtMs = now
        quickReconnect(autoFallbackScan = false)
    }
}

/**
 * Hotspot Auto Scanner:
 * Automatically detects the live phone Hotspot subnet (including dynamic Android 10.x.y.z,
 * 192.168.x.z, and 172.16-31.x.z ranges), checks ARP clients & mDNS first, sweeps port 80
 * across all active local subnets, and immediately persists the latest module IP.
 */
internal fun WifiMotorViewModel.performAutoScanAndSaveModuleIp(
    customPrefix: String?,
    port: Int,
    silent: Boolean
) {
    scanJob?.cancel()
    scanJob = viewModelScope.launch {
        val snapshot = refreshLocalNetworkNow()
        val settings = uiState.value.settings
        val customClean = customPrefix?.trim()?.trimEnd('.')?.takeIf { it.isNotEmpty() }

        val subnetsToScan = buildList {
            // Prioritaskan subnet Hotspot/LAN aktif HP terlebih dahulu agar tidak pernah meleset
            snapshot.subnetPrefix?.let { add(it) }
            if (customClean != null) {
                add(customClean)
            }
            addAll(snapshot.allLocalSubnets)
            if (isEmpty()) {
                settings.lastConnectedIp.takeIf { it.isNotBlank() }?.split(".")?.take(3)?.joinToString(".")?.let { add(it) }
                settings.activeIp.split(".").take(3).joinToString(".").takeIf { it != "192.168.4" }?.let { add(it) }
                add("192.168.43")
            }
        }.distinct()

        val primaryPrefix = subnetsToScan.firstOrNull() ?: "192.168.43"

        val priorityIps = buildList {
            // 1. Klien ARP aktif di Hotspot HP (MAC Espressif ESP8266 diurutkan paling atas)
            addAll(snapshot.arpCandidateIps)
            // 2. IP terakhir & IP aktif yang berada di subnet Hotspot saat ini
            if (settings.lastConnectedIp.isNotBlank() && subnetsToScan.any { settings.lastConnectedIp.startsWith("$it.") }) {
                add(settings.lastConnectedIp)
            }
            if (subnetsToScan.any { settings.activeIp.startsWith("$it.") }) {
                add(settings.activeIp)
            }
        }.filter { NetworkValidator.isPrivateLanIp(it) && !snapshot.ownIps.contains(it) }.distinct()

        val isCarMode = uiState.value.isCarMode
        val vehicleWord = if (isCarMode) "mobil" else "motor"

        transientState.update {
            it.copy(
                connectionState = ConnectionBannerState.Sending("Mencari perangkat $vehicleWord di Hotspot HP..."),
                scanState = ScanUiState(
                    isScanning = true,
                    scannedCount = 0,
                    totalCount = priorityIps.size.coerceAtLeast(1),
                    subnetLabel = "$primaryPrefix.*",
                    discoveredHosts = emptyList(),
                    statusNote = "Memindai paralel UDP, ARP & mDNS di Hotspot HP...",
                    autoSavedIp = null
                )
            )
        }

        val winnerMutex = Mutex()
        var winnerHost: DiscoveredHost? = null
        var winnerResult: MotorCommandResult.Success? = null
        val fallbackMutex = Mutex()
        var fallbackHttpCandidate: DiscoveredHost? = null
        val checkedIps = ConcurrentHashMap.newKeySet<String>()
        val foundSignal = AtomicBoolean(false)

        suspend fun recordFallbackIfBetter(host: DiscoveredHost) {
            fallbackMutex.withLock {
                val existing = fallbackHttpCandidate
                if (existing == null ||
                    (host.matchesActiveVehicleMode(isCarMode) && !existing.matchesActiveVehicleMode(isCarMode))
                ) {
                    fallbackHttpCandidate = host
                }
            }
        }

        suspend fun verifyAndTryClaim(candidate: DiscoveredHost, alreadyVerified: Boolean): Boolean {
            if (foundSignal.get()) return false
            if (!checkedIps.add(candidate.ip)) return false
            val verifiedOk = alreadyVerified ||
                repository.isGenuineSmartKeyModule(candidate.ip, candidate.port, timeoutMs = 550)
            if (!verifiedOk) return false
            val cmdResult = probeStatusFlexible(candidate.ip, candidate.port)
            if (cmdResult is MotorCommandResult.Success) {
                return winnerMutex.withLock {
                    if (!foundSignal.get()) {
                        foundSignal.set(true)
                        winnerHost = candidate
                        winnerResult = cmdResult
                        true
                    } else {
                        false
                    }
                }
            } else if (cmdResult is MotorCommandResult.Failure && cmdResult.statusCode in 400..499) {
                recordFallbackIfBetter(candidate)
            }
            return false
        }

        // Stage 1: Balapan paralel instan — ARP/IP tersimpan + UDP Broadcast + mDNS sekaligus (< 100–600 ms)
        coroutineScope {
            val firstWinner = CompletableDeferred<Boolean>()
            val stage1Jobs = mutableListOf<kotlinx.coroutines.Job>()

            // 1a. Probe paralel semua IP prioritas (ARP Espressif & IP tersimpan pada subnet aktif)
            if (priorityIps.isNotEmpty()) {
                stage1Jobs += launch {
                    coroutineScope {
                        priorityIps.map { ip ->
                            async {
                                if (foundSignal.get()) return@async
                                val host = repository.probeSingleHost(
                                    ip = ip,
                                    port = port,
                                    timeoutMs = 280,
                                    isLastConnected = ip == settings.lastConnectedIp
                                ) ?: return@async
                                if (verifyAndTryClaim(host, alreadyVerified = false)) {
                                    firstWinner.complete(true)
                                }
                            }
                        }.awaitAll()
                    }
                }
            }

            // 1b. UDP Broadcast terarah ke Hotspot (langsung menembus subnet acak Android 11+ & filter tipe kendaraan)
            if (snapshot.hasLocalLan) {
                stage1Jobs += launch {
                    val udpHosts = repository.discoverUdpModules(
                        snapshot = snapshot,
                        timeoutMs = 550L,
                        stopOnFirst = false
                    ).sortedWith(
                        compareByDescending<DiscoveredHost> { it.matchesActiveVehicleMode(isCarMode) }
                            .thenByDescending { it.isLastConnected }
                            .thenBy { it.latencyMs }
                    )
                    for (udpHost in udpHosts) {
                        if (foundSignal.get()) break
                        if (verifyAndTryClaim(udpHost, alreadyVerified = true)) {
                            firstWinner.complete(true)
                            break
                        }
                    }
                }
            }

            // 1c. mDNS paralel (_sarama._tcp. & _http._tcp.)
            if (snapshot.hasLocalLan) {
                stage1Jobs += launch {
                    val mdnsHost = repository.discoverMdnsModule(550L) ?: return@launch
                    if (!foundSignal.get() && verifyAndTryClaim(mdnsHost, alreadyVerified = false)) {
                        firstWinner.complete(true)
                    }
                }
            }

            val watcher = launch {
                stage1Jobs.forEach { it.join() }
                firstWinner.complete(foundSignal.get())
            }

            val hitInStage1 = firstWinner.await()
            stage1Jobs.forEach { it.cancel() }
            watcher.cancel()
            hitInStage1
        }

        val stage1Winner = winnerHost
        val stage1Result = winnerResult
        if (stage1Winner != null && stage1Result != null) {
            saveVerifiedIpToDataStore(stage1Winner.ip, stage1Winner.port, stage1Result, silent = silent)
            return@launch
        }

        var foundAndSaved = false

        // Stage 2: Smart Streaming /24 Hotspot Sweep (hanya bila Stage 1 meleset akibat SELinux blokir ARP & UDP drop)
        val verifiedInSweep = ConcurrentHashMap<String, DiscoveredHost>()
        if (snapshot.hasLocalLan) {
            for (targetPrefix in subnetsToScan) {
                if (foundAndSaved) break
                transientState.update {
                    it.copy(
                        scanState = it.scanState.copy(
                            subnetLabel = "$targetPrefix.*",
                            statusNote = "Memindai cepat subnet Hotspot ($targetPrefix.*)..."
                        )
                    )
                }

                coroutineScope {
                    val sweepJob = launch {
                        val sweepScope = this
                        repository.scanSubnet(
                            subnetPrefix = targetPrefix,
                            port = port,
                            excludeIps = snapshot.ownIps,
                            priorityIps = priorityIps.filter { it.startsWith("$targetPrefix.") },
                            lastConnectedIp = settings.lastConnectedIp,
                            timeoutMs = 200,
                            fullHotspotSweep = true
                        ).collect { progress ->
                            val newCandidates = progress.discoveredHosts.filter { !checkedIps.contains(it.ip) }
                            if (newCandidates.isNotEmpty() && !foundSignal.get()) {
                                coroutineScope {
                                    newCandidates.map { host ->
                                        async {
                                            if (verifyAndTryClaim(host, alreadyVerified = false)) {
                                                verifiedInSweep[host.ip] = host
                                            }
                                        }
                                    }.awaitAll()
                                }
                                if (foundSignal.get()) {
                                    foundAndSaved = true
                                }
                            }

                            transientState.update {
                                it.copy(
                                    scanState = it.scanState.copy(
                                        scannedCount = progress.scannedCount,
                                        totalCount = progress.totalCount,
                                        discoveredHosts = verifiedInSweep.values.toList(),
                                        statusNote = if (progress.isFinished || foundAndSaved) {
                                            it.scanState.statusNote
                                        } else {
                                            "Memindai Hotspot (${progress.scannedCount}/${progress.totalCount})..."
                                        }
                                    )
                                )
                            }
                            if (foundAndSaved) {
                                sweepScope.cancel()
                            }
                        }
                    }
                    sweepJob.join()
                }
            }
        }

        if (foundAndSaved) {
            val wHost = winnerHost
            val wRes = winnerResult
            if (wHost != null && wRes != null) {
                saveVerifiedIpToDataStore(wHost.ip, wHost.port, wRes, silent = silent)
                return@launch
            }
        }

        // Jika ada host HTTP port-80 yang merespons 404/401/429 (Serial Number berbeda/belum diisi),
        // cek /setup/info untuk memastikan itu modul Sarama SmartKey dan tampilkan petunjuk Serial-nya
        val host = if (!foundAndSaved) fallbackHttpCandidate else null
        if (host != null) {
            val setupInfo = repository.fetchSetupApInfo(host.ip, host.port).getOrNull()
            val snHintText = setupInfo?.serialHint?.takeIf { it.isNotBlank() }?.let { " (Petunjuk kode: $it)" }.orEmpty()
            val activeModeLabel = if (uiState.value.isCarMode) "Mobil" else "Motor"
            val activeProfile = uiState.value.selectedMotor?.name?.takeIf { it.isNotBlank() }
                ?.let { "$activeModeLabel • $it" } ?: activeModeLabel
            val profileGuidance = "Periksa profil kendaraan di dekat Kokpit (aktif: $activeProfile) agar tidak salah pilih antara Motor dan Mobil."
            repository.updateActiveIpAndPort(host.ip, host.port)
            transientState.update {
                it.copy(
                    isModuleConnected = false,
                    isWebSocketConnected = false,
                    connectionState = ConnectionBannerState.Offline(
                        "Perangkat ditemukan, namun tidak cocok$snHintText. $profileGuidance"
                    ),
                    scanState = it.scanState.copy(
                        isScanning = false,
                        autoSavedIp = host.ip,
                        statusNote = "Perangkat ditemukan, namun Kode Perangkat tidak cocok$snHintText. $profileGuidance"
                    )
                )
            }
            if (!silent) {
                emitCommandFeedback(
                    message = "Perangkat ditemukan, namun tidak cocok$snHintText. $profileGuidance",
                    isError = true
                )
            }
            return@launch
        }

        if (!foundAndSaved) {
            transientState.update {
                it.copy(
                    connectionState = ConnectionBannerState.Offline(
                        if (silent) {
                            "Menunggu perangkat $vehicleWord di Hotspot HP..."
                        } else {
                            "Perangkat $vehicleWord belum ditemukan di Hotspot HP."
                        }
                    ),
                    scanState = it.scanState.copy(
                        isScanning = false,
                        statusNote = if (silent) {
                            "Pencarian otomatis aktif — menunggu perangkat $vehicleWord menyala."
                        } else {
                            "Selesai: Perangkat $vehicleWord belum ditemukan."
                        }
                    )
                )
            }
            if (!silent) {
                emitCommandFeedback(
                    message = "Perangkat belum ditemukan di Hotspot HP. Pastikan Hotspot & perangkat aktif.",
                    isError = true
                )
            }
        }
    }
}

internal suspend fun WifiMotorViewModel.saveVerifiedIpToDataStore(
    ip: String,
    port: Int,
    result: MotorCommandResult.Success,
    silent: Boolean = false
) {
    repository.updateActiveIpAndPort(ip, port)
    hadActiveConnection = true
    consecutivePollFailures = 0
    stopAutoReconnectLoop()
    ensureWebSocketConnected(ip)
    applyParsedStatus(result.parsedStatus, result.latencyMs, "Terhubung ke perangkat motor")
    transientState.update {
        it.copy(
            isModuleConnected = true,
            connectionState = ConnectionBannerState.Online(
                message = "Perangkat motor terhubung & tersimpan",
                latencyMs = result.latencyMs
            ),
            scanState = it.scanState.copy(
                isScanning = false,
                autoSavedIp = ip,
                statusNote = "Perangkat ditemukan dan tersimpan otomatis!"
            )
        )
    }
}

internal fun WifiMotorViewModel.buildSerialMismatchMessage(): String {
    val state = uiState.value
    val activeSerial = state.selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
        ?: state.settings.deviceSerial
    val clean = activeSerial.trim()
    val activeModeLabel = if (state.isCarMode) "Mobil" else "Motor"
    val activeProfile = state.selectedMotor?.name?.takeIf { it.isNotBlank() }
        ?.let { "$activeModeLabel • $it" } ?: activeModeLabel
    val profileHint = "Periksa profil kendaraan di dekat Kokpit (aktif: $activeProfile) agar tidak salah pilih antara Motor dan Mobil."
    return if (clean.isEmpty()) {
        "Akses ditolak: Kode Perangkat belum diisi. $profileHint"
    } else {
        "Akses ditolak: Kode di aplikasi (${NetworkValidator.maskSerialNumber(clean)}, ${clean.length} karakter) tidak cocok dengan perangkat. $profileHint"
    }
}

internal suspend fun WifiMotorViewModel.verifyConnectionWithUpdatedSerial() {
    transientState.update {
        it.copy(
            isModuleConnected = false,
            isWebSocketConnected = false,
            connectionState = ConnectionBannerState.Sending("Memverifikasi Kode Perangkat baru...")
        )
    }
    val result = repository.executeAction(
        action = MotorAction.STATUS,
        triggerHaptic = false,
        isBackgroundPoll = false
    )
    when (result) {
        is MotorCommandResult.Success -> {
            hadActiveConnection = true
            consecutivePollFailures = 0
            stopAutoReconnectLoop()
            ensureWebSocketConnected()
            applyParsedStatus(result.parsedStatus, result.latencyMs, "Kode Perangkat cocok — terhubung")
        }
        is MotorCommandResult.Failure -> {
            if (result.statusCode == 401 || result.statusCode == 404 || result.statusCode == 429) {
                val authMsg = if (result.statusCode == 429) {
                    "Terlalu banyak percobaan Kode salah — tunggu 20 detik."
                } else {
                    buildSerialMismatchMessage()
                }
                transientState.update {
                    it.copy(
                        isModuleConnected = false,
                        isWebSocketConnected = false,
                        connectionState = ConnectionBannerState.Offline(authMsg)
                    )
                }
                emitCommandFeedback(message = authMsg, isError = true)
            } else {
                // Setelah install ulang atau pindah HP, IP bawaan (192.168.43.100) sering belum sesuai
                // dengan IP DHCP Hotspot HP saat ini — langsung jalankan UDP Discovery + Auto-Scan!
                quickReconnect(autoFallbackScan = true)
            }
        }
    }
}
