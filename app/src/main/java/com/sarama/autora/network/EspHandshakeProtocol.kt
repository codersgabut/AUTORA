package com.sarama.autora.network

object EspHandshakeParser {
    private val SCRIPT_JSON_REGEX = Regex(
        "<script[^>]*type=[\"']application/json[\"'][^>]*>(.*?)</script>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val PRE_REGEX = Regex(
        "<pre[^>]*>(.*?)</pre>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val TITLE_REGEX = Regex(
        "<title>(.*?)</title>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val SERVER_ON_REGEX = Regex(
        """(?:server|webServer|httpServer|asyncServer)\s*\.\s*on\s*\(\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val INDEX_OF_REGEX = Regex(
        """(?:\.indexOf|\.contains|\.startsWith|\.endsWith|==\s*)\s*\(\s*["'](/[a-zA-Z0-9_\-?=&]+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val HTML_HREF_REGEX = Regex(
        """(?:href|action|fetch|get)\s*(?:=|\()\s*["'](/[a-zA-Z0-9_\-?=&% ]+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val TOKEN_REGEX = Regex(
        """(?:\b|/)(s1on|s1off|s3on|s3off|kontak%20hidup|kontak%20mati|motor%20mati|mesin%20hidup|langsung%20hidup|mode%20aman|mode%20normal|remotOn|remotOff|autoon|autooff|jarakplus|jarakmin|bunyi|senyap|sound|soundoff|jok|sleep|status)\b""",
        RegexOption.IGNORE_CASE
    )
    private val LINE_CMD_REGEX = Regex("""^\s*(?:/)?([a-zA-Z0-9_ %-]{2,30})\s*$""", RegexOption.MULTILINE)
    private val WHITESPACE_REGEX = Regex("\\s+")

    val defaultEsp8266RemotConfig: EspHandshakeConfig = EspHandshakeConfig(
        deviceName = "Autora",
        board = "Autora",
        firmwareVersion = "1.0",
        handshakeDetected = true,
        capabilities = EspModuleCapabilities(
            ignition = true,
            starter = true,
            seat = true,
            autoStart = true,
            sleep = true,
            silence = true,
            physicalRemote = true
        ),
        features = listOf(
            DynamicFeatureItem(
                id = "kontak",
                label = "Kontak Motor (S1)",
                type = DynamicControlType.SWITCH,
                commandPath = "kontak/on",
                offCommandPath = "kontak/off",
                iconKey = "power"
            ),
            DynamicFeatureItem(
                id = "starter",
                label = "Starter Motor",
                type = DynamicControlType.SWITCH,
                commandPath = "starter/tekan",
                offCommandPath = "starter/lepas",
                iconKey = "speed"
            ),
            DynamicFeatureItem(
                id = "langsung_hidup",
                label = "Nyalakan Mesin",
                type = DynamicControlType.SWITCH,
                commandPath = "mesin/start",
                offCommandPath = "kontak/off",
                iconKey = "bolt"
            ),
            DynamicFeatureItem(
                id = "mesin_hidup",
                label = "Nyalakan Mesin",
                type = DynamicControlType.SWITCH,
                commandPath = "mesin/start",
                offCommandPath = "mesin/stop",
                iconKey = "speed"
            ),
            DynamicFeatureItem(
                id = "mode_aman",
                label = "Mode Aman",
                type = DynamicControlType.SWITCH,
                commandPath = "keamanan/aman",
                offCommandPath = "keamanan/normal",
                iconKey = "lock"
            ),
            DynamicFeatureItem(
                id = "buka_jok",
                label = "Buka Jok Motor",
                type = DynamicControlType.SWITCH,
                commandPath = "jok/buka",
                offCommandPath = "jok/buka",
                iconKey = "seat"
            ),
            DynamicFeatureItem(
                id = "auto_start",
                label = "Proximity",
                type = DynamicControlType.SWITCH,
                commandPath = "fitur/proximity/on",
                offCommandPath = "fitur/proximity/off",
                iconKey = "auto"
            ),
            DynamicFeatureItem(
                id = "remote_fisik",
                label = "Remote Fisik RF",
                type = DynamicControlType.SWITCH,
                commandPath = "fitur/remote_rf/on",
                offCommandPath = "fitur/remote_rf/off",
                iconKey = "chip"
            ),
            DynamicFeatureItem(
                id = "mode_suara",
                label = "Mode Bersuara",
                type = DynamicControlType.SWITCH,
                commandPath = "fitur/senyap/off",
                offCommandPath = "fitur/senyap/on",
                iconKey = "sound"
            ),
            DynamicFeatureItem(
                id = "jarak_plus",
                label = "Jarak Proximity Jauh",
                type = DynamicControlType.SWITCH,
                commandPath = "fitur/proximity/jauh",
                offCommandPath = "fitur/proximity/jauh",
                iconKey = "sensor"
            ),
            DynamicFeatureItem(
                id = "jarak_min",
                label = "Jarak Proximity Dekat",
                type = DynamicControlType.SWITCH,
                commandPath = "fitur/proximity/dekat",
                offCommandPath = "fitur/proximity/dekat",
                iconKey = "sensor"
            ),
            DynamicFeatureItem(
                id = "mode_sleep",
                label = "Mode Hemat Daya",
                type = DynamicControlType.SWITCH,
                commandPath = "daya/hemat",
                offCommandPath = "kontak/on",
                iconKey = "sleep"
            ),
            DynamicFeatureItem(
                id = "status_modul",
                label = "Cek Status",
                type = DynamicControlType.SWITCH,
                commandPath = "sistem/status",
                offCommandPath = "sistem/status",
                iconKey = "refresh"
            )
        )
    )

    /**
     * Strict JSON-only handshake parser for live HTTP/WebSocket module responses.
     * Never falls back to arbitrary HTML link or plain-text scraping so generic routers,
     * printers, or plain "OK" responses cannot spoof a SmartKey module or wipe capabilities.
     */
    fun detectAndParseJson(rawPayload: String): EspHandshakeConfig? {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return null

        val hasExplicitSignalMarker = trimmed.contains("handshake", ignoreCase = true) ||
            trimmed.contains("ESP_HANDSHAKE", ignoreCase = true)

        val jsonCandidate = extractJsonObjectCandidate(trimmed) ?: return null
        val rootObj = runCatching { SimpleJsonParser.parse(jsonCandidate) as? Map<*, *> }.getOrNull()
            ?: return null
        return parseHandshakeFromJsonObject(rootObj, jsonCandidate, hasExplicitSignalMarker)
    }

    fun detectAndParse(rawPayload: String): EspHandshakeConfig? {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return null
        detectAndParseJson(trimmed)?.let { return it }
        // FALLBACK: Parse raw Arduino C++ sketch code, HTML links/routes, or plain command lists!
        return parseFromArduinoSketchOrHtml(trimmed)
    }

    private fun parseHandshakeFromJsonObject(
        rootObj: Map<*, *>,
        jsonCandidate: String,
        hasExplicitSignalMarker: Boolean
    ): EspHandshakeConfig? {
                val signalStr = rootObj.stringValue("signal", "type", "event", "status", "mode")?.lowercase()
                val handshakeBool = rootObj.boolValue("handshake")
                val hasHandshakeSignal = handshakeBool == true ||
                    signalStr == "handshake" ||
                    signalStr == "esp_handshake" ||
                    hasExplicitSignalMarker

                val hasFeatureSchema = rootObj.containsKey("features") ||
                    rootObj.containsKey("components") ||
                    rootObj.containsKey("controls") ||
                    rootObj.containsKey("capabilities") ||
                    rootObj.containsKey("switches") ||
                    rootObj.containsKey("sliders") ||
                    rootObj.containsKey("gauges")

                if ((hasHandshakeSignal || hasFeatureSchema) && !(handshakeBool == false && !hasFeatureSchema)) {
                    val board = rootObj.stringValue("board", "mcu", "chip", "hardware")
                        ?.ifBlank { null }
                        ?: "Autora"
                    val target = rootObj.stringValue("target")?.trim().orEmpty()
                    val pcb = rootObj.stringValue("pcb")?.trim().orEmpty()
                    val deviceName = rootObj.stringValue("device", "deviceName", "name", "module")
                        ?.ifBlank { null }
                        ?: board
                    val firmware = rootObj.stringValue("firmware", "fw", "version", "firmwareVersion")
                        ?.ifBlank { null }
                        ?: "1.0"

                    val parsedFeatures = mutableListOf<DynamicFeatureItem>()
                    val seenIds = mutableSetOf<String>()
                    var capabilities = EspModuleCapabilities()

                    fun addFeature(item: DynamicFeatureItem) {
                        if (seenIds.add(item.id)) {
                            parsedFeatures.add(item)
                        }
                    }

                    // Parse top-level capability flags if present in "capabilities" object
                    val capObj = rootObj["capabilities"] as? Map<*, *>
                    if (capObj != null) {
                        capabilities = mergeCapabilitiesFromMap(capabilities, capObj)
                    }

                    // Parse "features" / "components" / "controls" (supports both JSON Array and JSON Object map)
                    val featureContainer = rootObj["features"] ?: rootObj["components"] ?: rootObj["controls"]
                    when (featureContainer) {
                        is List<*> -> {
                            featureContainer.forEachIndexed { idx, entry ->
                                val map = entry as? Map<*, *> ?: return@forEachIndexed
                                val item = parseFeatureObject(map, fallbackId = "feature_${idx + 1}") ?: return@forEachIndexed
                                capabilities = applyCapabilityIfMatched(capabilities, item.id, item.boolState)
                                addFeature(item)
                            }
                        }
                        is Map<*, *> -> {
                            featureContainer.forEach { (rawKey, rawVal) ->
                                val key = rawKey?.toString()?.trim().orEmpty()
                                if (key.isEmpty()) return@forEach
                                when (rawVal) {
                                    is Boolean -> {
                                        capabilities = applyCapabilityIfMatched(capabilities, key, rawVal)
                                        if (!isBuiltInCapabilityKey(key) && rawVal) {
                                            addFeature(
                                                DynamicFeatureItem(
                                                    id = key,
                                                    label = humanizeKey(key),
                                                    type = DynamicControlType.SWITCH,
                                                    commandPath = "${key}_on",
                                                    offCommandPath = "${key}_off",
                                                    boolState = false,
                                                    iconKey = key
                                                )
                                            )
                                        }
                                    }
                                    is Number -> {
                                        val num = rawVal.toFloat()
                                        addFeature(
                                            DynamicFeatureItem(
                                                id = key,
                                                label = humanizeKey(key),
                                                type = DynamicControlType.GAUGE,
                                                currentValue = num,
                                                minValue = 0f,
                                                maxValue = if (num > 100f) num * 1.5f else 100f,
                                                iconKey = key
                                            )
                                        )
                                    }
                                    is Map<*, *> -> {
                                        val item = parseFeatureObject(rawVal, fallbackId = key, explicitId = key)
                                        if (item != null) {
                                            capabilities = applyCapabilityIfMatched(capabilities, item.id, true)
                                            addFeature(item)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Also support dedicated typed arrays: "switches", "sliders", "gauges"
                    parseTypedArray(rootObj["switches"], DynamicControlType.SWITCH, "switch", ::addFeature)
                    parseTypedArray(rootObj["sliders"], DynamicControlType.SLIDER, "slider", ::addFeature)
                    parseTypedArray(rootObj["gauges"], DynamicControlType.GAUGE, "gauge", ::addFeature)
                    parseTypedArray(rootObj["telemetry"], DynamicControlType.GAUGE, "telemetry", ::addFeature)

                    // Optional nested "values" or "telemetry" map updates initial live values
                    val telemetryMap = (rootObj["telemetry"] as? Map<*, *>) ?: (rootObj["values"] as? Map<*, *>)
                    val finalFeatures = if (telemetryMap != null) {
                        applyTelemetryMap(parsedFeatures, telemetryMap)
                    } else {
                        parsedFeatures
                    }

                    val wsPortVal = (rootObj["wsPort"] as? Number)?.toInt()
                        ?.takeIf { it in 1..65535 }
                        ?: 81

                    return EspHandshakeConfig(
                        deviceName = deviceName,
                        board = board,
                        target = target,
                        pcb = pcb,
                        firmwareVersion = firmware,
                        handshakeDetected = true,
                        wsPort = wsPortVal,
                        capabilities = capabilities,
                        features = finalFeatures,
                        rawJson = jsonCandidate,
                        syncedAtMs = System.currentTimeMillis()
                    )
                }
        return null
    }

    fun parseFromArduinoSketchOrHtml(raw: String): EspHandshakeConfig? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val rawEndpoints = linkedSetOf<String>()

        // 1. Arduino WebServer: server.on("/s1on", ...), webServer.on('/led', ...)
        SERVER_ON_REGEX.findAll(trimmed).forEach { m ->
            rawEndpoints.add(m.groupValues[1])
        }

        // 2. Arduino String route matching: req.indexOf("/s1on"), url.contains("...")
        INDEX_OF_REGEX.findAll(trimmed).forEach { m ->
            rawEndpoints.add(m.groupValues[1])
        }

        // 3. HTML links & forms from ESP web page: href="/s1on", action="/starter"
        HTML_HREF_REGEX.findAll(trimmed).forEach { m ->
            rawEndpoints.add(m.groupValues[1])
        }

        // 3b. Flash dump string extraction or token sequence matching (from esp8266remot firmware)
        TOKEN_REGEX.findAll(trimmed).forEach { m ->
            rawEndpoints.add(m.groupValues[1])
        }

        // 4. Fallback line-by-line commands: "/s1on", "kontak_on", "starter"
        if (rawEndpoints.isEmpty() && !trimmed.contains("{") && !trimmed.contains("<html", ignoreCase = true)) {
            LINE_CMD_REGEX.findAll(trimmed).forEach { m ->
                val cand = m.groupValues[1].trim()
                if (!isCKeyword(cand)) {
                    rawEndpoints.add(cand)
                }
            }
        }

        val validCommands = rawEndpoints.map { it.trim().removePrefix("/") }
            .filter { cmd ->
                cmd.isNotEmpty() &&
                    cmd != "favicon.ico" &&
                    cmd != "style.css" &&
                    cmd != "script.js" &&
                    cmd != "inline" &&
                    !cmd.startsWith("http://", ignoreCase = true) &&
                    !cmd.startsWith("https://", ignoreCase = true)
            }.distinct()

        if (validCommands.isEmpty()) return null

        val features = mutableListOf<DynamicFeatureItem>()
        val seenCmds = mutableSetOf<String>()
        val matchedIds = mutableSetOf<String>()

        // 5a. Explicit semantic pairing (bunyi/senyap, mode aman/mode normal, remotOn/remotOff, autoon/autooff)
        val semanticPairs = listOf(
            Pair("bunyi", "senyap"),
            Pair("sound", "soundoff"),
            Pair("mode%20aman", "mode%20normal"),
            Pair("mode aman", "mode normal"),
            Pair("remotOn", "remotOff"),
            Pair("autoon", "autooff")
        )
        for ((onCmd, offCmd) in semanticPairs) {
            val onMatch = validCommands.firstOrNull { it.equals(onCmd, ignoreCase = true) }
            val offMatch = validCommands.firstOrNull { it.equals(offCmd, ignoreCase = true) }
            if (onMatch != null && offMatch != null) {
                val id = onCmd.lowercase().replace("%20", "_").replace(" ", "_").trimEnd('_')
                if (matchedIds.add(id)) {
                    seenCmds.add(onMatch)
                    seenCmds.add(offMatch)
                    features.add(
                        DynamicFeatureItem(
                            id = id,
                            label = humanizeCommandLabel(onMatch),
                            type = DynamicControlType.SWITCH,
                            commandPath = onMatch,
                            offCommandPath = offMatch,
                            boolState = false,
                            iconKey = id
                        )
                    )
                }
            }
        }

        // 5b. Group standard ON/OFF pairs into SWITCH
        for (cmd in validCommands) {
            if (cmd in seenCmds) continue
            val lower = cmd.lowercase()
            if (lower.endsWith("on") && lower.length > 2) {
                val base = cmd.dropLast(2)
                val offCand = validCommands.firstOrNull { it.equals("${base}off", ignoreCase = true) }
                if (offCand != null) {
                    val id = base.lowercase().trimEnd('_')
                    if (matchedIds.add(id)) {
                        seenCmds.add(cmd)
                        seenCmds.add(offCand)
                        features.add(
                            DynamicFeatureItem(
                                id = id,
                                label = humanizeCommandLabel(base),
                                type = DynamicControlType.SWITCH,
                                commandPath = cmd,
                                offCommandPath = offCand,
                                boolState = false,
                                iconKey = id
                            )
                        )
                    }
                }
            }
        }

        // Add remaining commands as switches, sliders, or actions
        for (cmd in validCommands) {
            if (cmd in seenCmds) continue
            seenCmds.add(cmd)

            val lower = cmd.lowercase()
            when {
                lower.contains("pwm") || lower.contains("dimmer") || lower.contains("speed") || lower.contains("bright") -> {
                    features.add(
                        DynamicFeatureItem(
                            id = lower.replace("/", "_"),
                            label = humanizeCommandLabel(cmd),
                            type = DynamicControlType.SLIDER,
                            commandPath = cmd,
                            valueParam = "val",
                            minValue = 0f,
                            maxValue = 100f,
                            step = 5f,
                            unit = "%",
                            currentValue = 50f,
                            iconKey = "tune"
                        )
                    )
                }
                lower.contains("volt") || lower.contains("suhu") || lower.contains("temp") || lower.contains("rpm") -> {
                    features.add(
                        DynamicFeatureItem(
                            id = lower.replace("/", "_"),
                            label = humanizeCommandLabel(cmd),
                            type = DynamicControlType.GAUGE,
                            minValue = 0f,
                            maxValue = 100f,
                            currentValue = 0f,
                            iconKey = cmd
                        )
                    )
                }
                else -> {
                    features.add(
                        DynamicFeatureItem(
                            id = lower.replace("/", "_"),
                            label = humanizeCommandLabel(cmd),
                            type = DynamicControlType.SWITCH,
                            commandPath = cmd,
                            offCommandPath = "",
                            boolState = false,
                            iconKey = cmd
                        )
                    )
                }
            }
        }

        if (features.isEmpty()) return null

        val detectedBoard = "Autora"

        val normalizedCmds = validCommands
            .map { DynamicFeatureItem.normalizeControlToken(it) }
            .toSet()

        val inferredCapabilities = EspModuleCapabilities(
            ignition = normalizedCmds.any { it in setOf("s1", "s1on", "s1off", "kontak", "kontakhidup", "kontakmati", "motormati", "ignition") },
            starter = normalizedCmds.any { it in setOf("s3", "s3on", "s3off", "starter", "langsunghidup", "mesinhidup") },
            seat = normalizedCmds.any { it in setOf("jok", "bukajok", "seat", "bagasi") },
            autoStart = normalizedCmds.any { it in setOf("auto", "autoon", "autooff", "autostart") },
            sleep = normalizedCmds.any { it in setOf("sleep", "modesleep", "hematdaya") },
            silence = normalizedCmds.any { it in setOf("bunyi", "senyap", "sound", "soundoff", "silence", "modesuara", "modesenyap") },
            physicalRemote = normalizedCmds.any { it in setOf("remot", "remoton", "remotoff", "remote", "remotefisik") }
        )

        return EspHandshakeConfig(
            deviceName = detectedBoard,
            board = detectedBoard,
            firmwareVersion = "Sketch Code",
            handshakeDetected = true,
            capabilities = inferredCapabilities,
            features = features,
            rawJson = raw,
            syncedAtMs = System.currentTimeMillis()
        )
    }

    private fun humanizeCommandLabel(raw: String): String {
        val clean = raw.trim().removePrefix("/").replace("%20", " ").replace("_", " ").replace("-", " ")
        return when (clean.lowercase()) {
            "s1", "s1on", "kontak", "kontak hidup" -> "Kontak"
            "s1off", "kontak mati", "motor mati" -> "Kontak Mati"
            "s3", "s3on", "starter" -> "Starter"
            "s3off" -> "Lepas Starter"
            "langsung hidup" -> "Langsung Hidup"
            "mesin hidup" -> "Hidupkan Mesin"
            "jok", "seat" -> "Buka Jok"
            "klakson", "horn" -> "Klakson"
            "hazard" -> "Lampu Hazard"
            "headlamp", "lampu", "lampu depan" -> "Lampu Depan"
            "led" -> "Lampu LED"
            "pwm", "dimmer" -> "Dimmer LED"
            "aman", "mode aman", "lock" -> "Mode Aman (Anti Begal)"
            "normal", "mode normal", "unlock" -> "Mode Normal"
            "sleep" -> "Mode Hemat Daya"
            "senyap", "silence", "soundoff" -> "Mode Senyap"
            "bunyi", "sound" -> "Mode Bersuara"
            "remoton", "remot" -> "Remote Fisik"
            "autoon", "auto" -> "Auto Start"
            "jarakplus" -> "Sensitivitas Jarak (+)"
            "jarakmin" -> "Sensitivitas Jarak (-)"
            "status" -> "Cek Status Motor"
            else -> clean.split(" ").joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
        }
    }

    private fun isCKeyword(s: String): Boolean {
        val lower = s.lowercase()
        return lower in setOf(
            "void", "setup", "loop", "include", "define", "int", "float", "char", "bool", "boolean",
            "if", "else", "for", "while", "return", "class", "struct", "public", "private", "pinmode",
            "digitalwrite", "digitalread", "analogread", "delay", "millis", "serial", "begin", "println"
        )
    }

    fun mergeTelemetryUpdate(existing: EspHandshakeConfig, rawPayload: String): EspHandshakeConfig {
        val candidate = extractJsonObjectCandidate(rawPayload) ?: return existing
        val root = runCatching { SimpleJsonParser.parse(candidate) as? Map<*, *> }.getOrNull() ?: return existing
        val telemetryMap = (root["telemetry"] as? Map<*, *>)
            ?: (root["values"] as? Map<*, *>)
            ?: (root["state"] as? Map<*, *>)
            ?: root
        val updatedFeatures = applyTelemetryMap(existing.features, telemetryMap)
        return existing.copy(features = updatedFeatures)
    }

    private fun applyTelemetryMap(
        features: List<DynamicFeatureItem>,
        values: Map<*, *>
    ): List<DynamicFeatureItem> {
        if (features.isEmpty() || values.isEmpty()) return features
        return features.map { item ->
            val raw = values[item.id]
            when {
                raw is Boolean && item.type == DynamicControlType.SWITCH -> item.copy(boolState = raw)
                raw is Number && item.type != DynamicControlType.SWITCH ->
                    item.copy(currentValue = raw.toFloat().coerceIn(item.minValue, item.maxValue))
                else -> item
            }
        }
    }

    private fun parseTypedArray(
        container: Any?,
        forcedType: DynamicControlType,
        prefix: String,
        onAdd: (DynamicFeatureItem) -> Unit
    ) {
        when (container) {
            is List<*> -> container.forEachIndexed { idx, entry ->
                val map = entry as? Map<*, *> ?: return@forEachIndexed
                val item = parseFeatureObject(
                    map = map,
                    fallbackId = "${prefix}_${idx + 1}",
                    forcedType = forcedType
                ) ?: return@forEachIndexed
                onAdd(item)
            }
            is Map<*, *> -> container.forEach { (rawKey, rawVal) ->
                val key = rawKey?.toString()?.trim().orEmpty()
                if (key.isEmpty()) return@forEach
                when (rawVal) {
                    is Map<*, *> -> {
                        val item = parseFeatureObject(
                            map = rawVal,
                            fallbackId = key,
                            explicitId = key,
                            forcedType = forcedType
                        )
                        if (item != null) onAdd(item)
                    }
                    is Boolean -> if (forcedType == DynamicControlType.SWITCH) {
                        onAdd(
                            DynamicFeatureItem(
                                id = key,
                                label = humanizeKey(key),
                                type = DynamicControlType.SWITCH,
                                commandPath = "${key}_on",
                                offCommandPath = "${key}_off",
                                boolState = rawVal,
                                iconKey = key
                            )
                        )
                    }
                    is Number -> if (forcedType != DynamicControlType.SWITCH) {
                        val value = rawVal.toFloat()
                        onAdd(
                            DynamicFeatureItem(
                                id = key,
                                label = humanizeKey(key),
                                type = forcedType,
                                commandPath = if (forcedType == DynamicControlType.SLIDER) key else "",
                                currentValue = value,
                                minValue = 0f,
                                maxValue = if (value > 100f) value * 1.5f else 100f,
                                iconKey = key
                            )
                        )
                    }
                }
            }
        }
    }

    private fun parseFeatureObject(
        map: Map<*, *>,
        fallbackId: String,
        explicitId: String? = null,
        forcedType: DynamicControlType? = null
    ): DynamicFeatureItem? {
        val enabled = map.boolValue("enabled", "supported", "available")
        if (enabled == false && forcedType == null && map["type"] == null) {
            return null
        }

        val id = explicitId
            ?: map.stringValue("id", "key", "code")
            ?: fallbackId
        val label = map.stringValue("label", "name", "title")
            ?.ifBlank { null }
            ?: humanizeKey(id)

        val inferredType = forcedType
            ?: DynamicControlType.fromWire(map.stringValue("type", "kind", "widget", "control"))
            ?: when {
                map.containsKey("min") || map.containsKey("max") ->
                    if (map.stringValue("command", "cmd", "endpoint") != null) {
                        DynamicControlType.SLIDER
                    } else {
                        DynamicControlType.GAUGE
                    }
                else -> DynamicControlType.SWITCH
            }

        val cmd = map.stringValue("command", "cmd", "endpoint", "onCommand", "path").orEmpty()
        val offCmd = map.stringValue("offCommand", "cmdOff", "endpointOff", "offPath").orEmpty()
        val param = map.stringValue("param", "valueParam", "queryParam").orEmpty().ifBlank { "value" }
        val min = map.floatValue("min", "minValue") ?: 0f
        val max = (map.floatValue("max", "maxValue") ?: 100f).let {
            if (it <= min) min + 100f else it
        }
        val step = (map.floatValue("step", "increment") ?: 1f).coerceAtLeast(0.1f)
        val unit = map.stringValue("unit", "suffix").orEmpty()
        val value = (map.floatValue("value", "current", "default") ?: min).coerceIn(min, max)
        val boolState = map.boolValue("state", "active", "on", "checked") ?: false
        val iconKey = map.stringValue("icon", "iconKey").orEmpty().ifBlank { id }
        val warn = map.floatValue("warn", "warning", "warnThreshold", "alertAt")

        return DynamicFeatureItem(
            id = id,
            label = label,
            type = inferredType,
            commandPath = cmd.ifBlank { if (inferredType == DynamicControlType.SWITCH) "${id}_on" else if (inferredType == DynamicControlType.SLIDER) id else "" },
            offCommandPath = offCmd,
            valueParam = param,
            minValue = min,
            maxValue = max,
            step = step,
            unit = unit,
            currentValue = value,
            boolState = boolState,
            iconKey = iconKey,
            warnThreshold = warn
        )
    }

    private fun mergeCapabilitiesFromMap(
        base: EspModuleCapabilities,
        capObj: Map<*, *>
    ): EspModuleCapabilities {
        var result = base
        capObj.forEach { (rawKey, rawVal) ->
            val key = rawKey?.toString()?.trim().orEmpty()
            val boolVal = rawVal as? Boolean ?: return@forEach
            result = applyCapabilityIfMatched(result, key, boolVal)
        }
        return result
    }

    private fun isBuiltInCapabilityKey(rawKey: String): Boolean {
        return when (rawKey.lowercase().replace("_", "").replace("-", "")) {
            "ignition", "kontak",
            "starter",
            "seat", "jok", "bagasi",
            "autostart",
            "sleep", "hematdaya",
            "silence", "senyap",
            "physicalremote", "remote", "remotefisik",
            "requireserial", "useserial",
            "ble", "batteryadc",
            "hazard", "sein" -> true
            else -> false
        }
    }

    private fun applyCapabilityIfMatched(
        current: EspModuleCapabilities,
        rawKey: String,
        enabled: Boolean
    ): EspModuleCapabilities {
        return when (rawKey.lowercase().replace("_", "").replace("-", "")) {
            "ignition", "kontak" -> current.copy(ignition = enabled)
            "starter" -> current.copy(starter = enabled)
            "seat", "jok", "bagasi" -> current.copy(seat = enabled)
            "autostart" -> current.copy(autoStart = enabled)
            "sleep", "hematdaya" -> current.copy(sleep = enabled)
            "silence", "senyap" -> current.copy(silence = enabled)
            "physicalremote", "remote", "remotefisik" -> current.copy(physicalRemote = enabled)
            "ble" -> current.copy(ble = enabled)
            "batteryadc" -> current.copy(batteryAdc = enabled)
            "hazard", "sein" -> current.copy(hazard = enabled)
            else -> current
        }
    }

    private fun extractJsonObjectCandidate(raw: String): String? {
        val stripped = SCRIPT_JSON_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()
            ?: PRE_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()
            ?: run {
                val title = TITLE_REGEX.find(raw)?.groupValues?.getOrNull(1)?.trim()
                if (title != null && title.startsWith("{")) {
                    title
                } else {
                    raw
                }
            }

        val startIdx = stripped.indexOf('{')
        if (startIdx < 0) return null

        var depth = 0
        var inString = false
        var escaping = false
        for (i in startIdx until stripped.length) {
            val ch = stripped[i]
            if (inString) {
                if (escaping) {
                    escaping = false
                } else if (ch == '\\') {
                    escaping = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return stripped.substring(startIdx, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    private fun humanizeKey(key: String): String {
        return key.replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .split(WHITESPACE_REGEX)
            .filter { it.isNotEmpty() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                }
            }
            .ifEmpty { key }
    }

    private fun Map<*, *>.stringValue(vararg keys: String): String? {
        for (k in keys) {
            val v = this[k]
            if (v is String) return v.trim()
        }
        return null
    }

    private fun Map<*, *>.boolValue(vararg keys: String): Boolean? {
        for (k in keys) {
            val v = this[k]
            when (v) {
                is Boolean -> return v
                is Number -> return v.toInt() != 0
                is String -> when (v.trim().lowercase()) {
                    "true", "1", "on", "yes" -> return true
                    "false", "0", "off", "no" -> return false
                }
            }
        }
        return null
    }

    private fun Map<*, *>.floatValue(vararg keys: String): Float? {
        for (k in keys) {
            val v = this[k]
            when (v) {
                is Number -> return v.toFloat()
                is String -> v.trim().toFloatOrNull()?.let { return it }
            }
        }
        return null
    }
}

