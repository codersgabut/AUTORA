package com.sarama.motor.voice

import com.sarama.motor.data.MotorAction
import com.sarama.motor.network.DynamicFeatureItem
import java.util.concurrent.ConcurrentHashMap

/**
 * 100% On-Device Offline Smart Voice Command Engine (Zero Cloud, Zero Billing, Zero Quota).
 * Understands casual Indonesian speech, multi-command sequences, live status questions,
 * full ON/OFF parity for all hardware, dynamic ESP switches, and app utility features.
 */
object SmartOfflineVoiceEngine {

    private val CLAUSE_SPLIT_REGEX = Regex(
        """\s*(?:,|;|\b(?:terus|lalu|kemudian|sama|dan|sekalian|sambil|abis itu|habis itu|lanjut)\b)\s*""",
        RegexOption.IGNORE_CASE
    )
    private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s+-]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val AUTO_WORD_REGEX = Regex("""\bauto\b""")
    private val PHONETIC_STARTER_REGEX = Regex("""\b(?:stater|setater|sater|startir)\b""")
    private val PHONETIC_REMOTE_REGEX = Regex("""\b(?:rimot|remod|remut)\b""")
    private val PHONETIC_AUTO_START_REGEX = Regex("""\b(?:otostart|oto\s+start|auto\s+star|auto\s+stat|otomatis\s+start|start\s+otomatis)\b""")
    private val PHONETIC_SENYAP_REGEX = Regex("""\b(?:senyab|sailen|silen)\b""")
    private val PHONETIC_GLOVE_REGEX = Regex("""\b(?:glov|glaf)\b""")
    private val PHONETIC_HUD_REGEX = Regex("""\b(?:had\s+stang|hat\s+stang|hot\s+stang|tampilan\s+stang)\b""")
    private val PHONETIC_BUZZER_REGEX = Regex("""\b(?:bazer|baser)\b""")
    private val WARMUP_MINUTES_REGEX = Regex("""\b(\d{1,2})\s*(?:menit|mnt|minute|minutes)?\b""")
    private val SHORT_WORD_REGEX_CACHE = ConcurrentHashMap<String, Regex>()

    private val WORD_NUMBERS = listOf(
        "lima belas" to 15, "sepuluh" to 10, "sembilan" to 9, "delapan" to 8,
        "tujuh" to 7, "enam" to 6, "lima" to 5, "empat" to 4,
        "tiga" to 3, "dua" to 2, "satu" to 1, "semenit" to 1
    )
    private val CONFIRM_NEGATIVE_WORDS = setOf(
        "tidak", "nggak", "gak", "ga", "gk", "enggak",
        "jangan", "batal", "batalkan", "cancel", "stop"
    )
    private val CONFIRM_AFFIRMATIVE_WORDS = setOf(
        "ya", "iya", "iyalah", "yakin", "lanjut", "lanjutkan",
        "matikan", "ok", "oke", "okey", "setuju", "konfirmasi",
        "betul", "benar", "sip"
    )

    private val ON_KEYWORDS = arrayOf(
        "hidup", "nyala", "nyalain", "nyalakan", "menyalakan", "hidupin", "hidupkan", "menghidupkan",
        "aktif", "aktifkan", "mengaktifkan", "idup", "idupin", "start", "mulai", "pasang", "pakai", "bikin on", "on"
    )
    private val OFF_KEYWORDS = arrayOf(
        "mati", "matiin", "matikan", "mematikan", "nonaktif", "nonaktifkan", "menonaktifkan", "padam",
        "berhenti", "hentikan", "menghentikan", "stop", "tutup", "keluar", "lepas", "cabut", "off"
    )
    // Strict explicit power verbs allowed for context-free short commands (Rule N),
    // preventing UI/ambient words like "tutup", "keluar", "stop", "pakai", "mulai" from killing or cranking the engine.
    private val EXPLICIT_SHORT_ON_VERBS = arrayOf(
        "hidupkan", "hidupin", "menghidupkan", "nyalakan", "nyalain", "menyalakan", "idupin"
    )
    private val EXPLICIT_SHORT_OFF_VERBS = arrayOf(
        "matikan", "matiin", "mematikan"
    )

    fun interpret(
        spokenRaw: String,
        context: OfflineMotorVoiceContext
    ): OfflineVoiceDecision {
        val rawTrimmed = spokenRaw.trim()
        if (rawTrimmed.isEmpty()) {
            return OfflineVoiceDecision(
                actions = emptyList(),
                reply = "Perintah suara kosong.",
                understood = false
            )
        }

        val normalizedFull = normalizeSpeechText(rawTrimmed)
        val customStart = normalizeSpeechText(context.customStartPhrase)
        val customStop = normalizeSpeechText(context.customStopPhrase)

        // 0. Negation / cancel guard ("jangan matikan", "tidak jadi", "batal")
        if (isCancellationIntent(normalizedFull)) {
            return OfflineVoiceDecision(
                actions = emptyList(),
                reply = "Baik, perintah dibatalkan.",
                understood = true
            )
        }

        // 0b. Voice capabilities help ("bisa perintah apa saja", "daftar perintah", "bantuan suara")
        if (isHelpQuestion(normalizedFull)) {
            val helpReply = if (context.isCarMode) {
                "Anda bisa bilang: hidupkan mobil, matikan mobil, hidupkan kontak, kunci pintu, buka pintu, " +
                    "hidupkan atau matikan AC, nyalakan hazard, nyalakan atau matikan sirine, mode aman atau normal, mode senyap, proximity, atau cek status."
            } else {
                val seatPart = if (context.hasSeatActuator) "buka jok, " else ""
                "Anda bisa bilang: hidupkan motor, matikan mesin, panaskan 5 menit, mode aman atau normal, " +
                    "mode senyap, auto start, remote fisik, sensor getar, ${seatPart}cari motor, tombol melayang, sambungkan motor, atau cek status."
            }
            return OfflineVoiceDecision(
                actions = emptyList(),
                reply = helpReply,
                understood = true
            )
        }

        // 1. Exact custom phrases take top priority
        val vehicleWord = if (context.isCarMode) "mobil" else "motor"
        val startAction = if (context.isCarMode) MotorAction.CAR_ENGINE_START else MotorAction.DIRECT_START
        val stopAction = if (context.isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
        val normalAction = if (context.isCarMode) MotorAction.CAR_MODE_NORMAL else MotorAction.MODE_NORMAL

        if (customStart.isNotEmpty() && normalizedFull == customStart) {
            if (context.isModuleConnected && !context.lockModeAman && context.ignitionOn && context.engineStartedInCycle) {
                return OfflineVoiceDecision(
                    actions = emptyList(),
                    reply = "${context.motorName} sudah dalam keadaan hidup.",
                    understood = true
                )
            }
            val actions = buildList {
                if (context.lockModeAman) add(normalAction)
                add(startAction)
            }
            return OfflineVoiceDecision(
                actions = actions,
                reply = context.customStartReply.ifBlank { "Siap, $vehicleWord langsung dihidupkan." },
                understood = true
            )
        }
        if (customStop.isNotEmpty() && normalizedFull == customStop) {
            if (context.isModuleConnected && !context.ignitionOn && !context.isWarmUpRunning) {
                return OfflineVoiceDecision(
                    actions = emptyList(),
                    reply = "Mesin dan kontak ${context.motorName} memang sudah mati.",
                    understood = true
                )
            }
            return OfflineVoiceDecision(
                actions = listOf(stopAction),
                reply = context.customStopReply.ifBlank { "Siap, $vehicleWord dimatikan." },
                understood = true,
                cancelWarmUp = context.isWarmUpRunning
            )
        }

        // 2. Live status questions ("motor lagi nyala?", "mode senyap aktif gak?", "auto start hidup?")
        if (isStatusQuestion(normalizedFull)) {
            return buildStatusAnswer(normalizedFull, context)
        }

        // 2b. Keep engine running without warm-up timer
        if (containsAny(normalizedFull, "lanjutkan mesin", "tetap nyala", "batalkan timer", "batal timer", "lepas timer") &&
            context.isWarmUpRunning
        ) {
            return OfflineVoiceDecision(
                actions = emptyList(),
                reply = "Timer pemanas dibatalkan, mesin $vehicleWord tetap dibiarkan menyala.",
                understood = true,
                appActions = listOf(VoiceAppAction.KEEP_WARM_UP_RUNNING)
            )
        }

        // 2c. Warm-up timer intents ("panaskan mesin", "panasin motor 5 menit", "matikan pemanasan")
        if (containsAny(normalizedFull, "panas", "panasin", "panaskan", "memanaskan", "pemanas", "pemanasan", "warm up", "warmup")) {
            val wantsStop = hasOffKeyword(normalizedFull)
            if (wantsStop) {
                if (context.isModuleConnected && !context.ignitionOn && !context.isWarmUpRunning) {
                    return OfflineVoiceDecision(
                        actions = emptyList(),
                        reply = "Pemanasan dan mesin ${context.motorName} memang sudah mati.",
                        understood = true
                    )
                }
                return OfflineVoiceDecision(
                    actions = listOf(stopAction),
                    reply = "Pemanasan mesin dihentikan dan $vehicleWord dimatikan.",
                    understood = true,
                    cancelWarmUp = true
                )
            }
            if (context.isWarmUpRunning) {
                return OfflineVoiceDecision(
                    actions = emptyList(),
                    reply = "Pemanasan mesin ${context.motorName} masih berjalan.",
                    understood = true
                )
            }
            val minutes = extractWarmUpMinutes(normalizedFull)
            val alreadyRunning = context.isModuleConnected && !context.lockModeAman && context.ignitionOn && context.engineStartedInCycle
            return OfflineVoiceDecision(
                actions = if (alreadyRunning) emptyList() else listOf(startAction),
                reply = if (alreadyRunning) {
                    "Mesin ${context.motorName} sudah menyala, timer pemanasan $minutes menit diaktifkan."
                } else {
                    "Siap, kontak dinyalakan dulu lalu memanaskan ${context.motorName} selama $minutes menit."
                },
                understood = true,
                warmUpMinutes = minutes
            )
        }

        // 3. Parse one or multiple clauses in order (max 3 hardware actions + app actions)
        val clauses = splitClauses(normalizedFull)
        val plannedActions = mutableListOf<MotorAction>()
        val plannedAppActions = mutableListOf<VoiceAppAction>()
        val plannedDynamic = mutableListOf<DynamicSwitchVoiceCommand>()
        val statusNotes = mutableListOf<String>()

        fun absorbMatch(matched: ClauseMatch) {
            if (matched.statusNote != null && !statusNotes.contains(matched.statusNote)) {
                statusNotes.add(matched.statusNote)
            }
            for (act in matched.actions) {
                if (!plannedActions.contains(act) && plannedActions.size < 3) {
                    plannedActions.add(act)
                }
            }
            for (appAct in matched.appActions) {
                if (!plannedAppActions.contains(appAct) && plannedAppActions.size < 4) {
                    plannedAppActions.add(appAct)
                }
            }
            for (dyn in matched.dynamicCommands) {
                if (plannedDynamic.none { it.feature.id == dyn.feature.id } && plannedDynamic.size < 3) {
                    plannedDynamic.add(dyn)
                }
            }
        }

        for (clause in clauses) {
            if (clause.isBlank()) continue
            absorbMatch(matchClause(clause, context, customStart, customStop))
        }

        // 4. Fallback: try whole normalized sentence if clause split produced nothing
        if (plannedActions.isEmpty() && plannedAppActions.isEmpty() && plannedDynamic.isEmpty() && statusNotes.isEmpty()) {
            absorbMatch(matchClause(normalizedFull, context, customStart, customStop))
        }

        if (plannedActions.isEmpty() && plannedAppActions.isEmpty() && plannedDynamic.isEmpty()) {
            if (statusNotes.isNotEmpty()) {
                return OfflineVoiceDecision(
                    actions = emptyList(),
                    reply = statusNotes.joinToString(" "),
                    understood = true
                )
            }
            return OfflineVoiceDecision(
                actions = emptyList(),
                reply = if (context.isCarMode) {
                    "Maaf, saya belum menangkap perintah. Coba ucapkan hidupkan mobil, matikan mobil, kunci pintu, buka pintu, mode aman, atau cek status."
                } else {
                    "Maaf, saya belum menangkap perintah. Coba ucapkan hidupkan motor, matikan mesin, mode aman, mode senyap, auto start, atau mode stang."
                },
                understood = false
            )
        }

        val cancelWarmUpNow = context.isWarmUpRunning && (
            plannedActions.contains(MotorAction.IGNITION_OFF) ||
                plannedActions.contains(MotorAction.CAR_ENGINE_STOP) ||
                plannedActions.contains(MotorAction.CAR_KONTAK_OFF)
            )
        val baseReply = buildNaturalVoiceReply(
            actions = plannedActions,
            appActions = plannedAppActions,
            dynamicCommands = plannedDynamic,
            context = context
        )
        val finalReply = if (!context.isModuleConnected && (plannedActions.any { it != MotorAction.STATUS } || plannedDynamic.isNotEmpty())) {
            "Perangkat $vehicleWord belum terhubung. $baseReply"
        } else {
            baseReply
        }

        return OfflineVoiceDecision(
            actions = plannedActions,
            reply = finalReply,
            understood = true,
            cancelWarmUp = cancelWarmUpNow,
            appActions = plannedAppActions,
            dynamicSwitchCommands = plannedDynamic
        )
    }

    fun interpretClassic(
        spokenRaw: String,
        customStartPhrase: String,
        customStopPhrase: String,
        customStartReply: String,
        customStopReply: String,
        isCarMode: Boolean = false
    ): Pair<MotorAction, String>? {
        val text = normalizeSpeechText(spokenRaw)
        val customStart = normalizeSpeechText(customStartPhrase)
        val customStop = normalizeSpeechText(customStopPhrase)

        if (isCarMode) {
            return when {
                text == "kontak hidup" || text == "hidupkan kontak" || text == "kontak on" ->
                    MotorAction.CAR_KONTAK_ON to "kontak mobil akan dihidupkan"
                text == "matikan kontak" || text == "kontak off" ->
                    MotorAction.CAR_KONTAK_OFF to "kontak mobil dimatikan"
                text == "matikan mesin" || text == "matikan mobil" ||
                    (customStop.isNotEmpty() && text == customStop) ->
                    MotorAction.CAR_ENGINE_STOP to customStopReply.ifBlank { "mesin mobil dimatikan" }
                text == "hidupkan mesin" || text == "hidupkan mobil" || text == "langsung hidup" ||
                    text == "panaskan mesin" || text == "panasin mesin" || text == "memanaskan mesin" ||
                    text == "panaskan mobil" || text == "panasin mobil" || text == "memanaskan mobil" ||
                    text == "pemanasan" || text == "pemanas" ||
                    (customStart.isNotEmpty() && text == customStart) ->
                    MotorAction.CAR_ENGINE_START to if (text.contains("panas")) {
                        "Siap, memanaskan mesin mobil dimulai."
                    } else {
                        customStartReply.ifBlank { "ok, mesin mobil akan saya hidupkan." }
                    }
                text == "mode aman" || text == "hidupkan mode aman" || text == "aktifkan mode aman" ->
                    MotorAction.CAR_MODE_AMAN to "mode aman mobil telah diaktifkan."
                text == "mode normal" || text == "matikan mode aman" || text == "nonaktifkan mode aman" ->
                    MotorAction.CAR_MODE_NORMAL to "sistem mobil kembali ke mode normal"
                text == "kunci pintu" || text == "kunci mobil" ->
                    MotorAction.CAR_LOCK to "pintu mobil dikunci"
                text == "buka pintu" || text == "buka kunci pintu" ->
                    MotorAction.CAR_UNLOCK to "pintu mobil dibuka"
                text == "hidupkan ac" || text == "nyalakan ac" || text == "ac on" ->
                    MotorAction.CAR_AC_ON to "AC dan audio mobil dihidupkan"
                text == "matikan ac" || text == "ac off" ->
                    MotorAction.CAR_AC_OFF to "AC dan audio mobil dimatikan"
                text == "hazard" || text == "nyalakan hazard" || text == "lampu hazard" || text == "matikan hazard" ->
                    MotorAction.CAR_HAZARD_TOGGLE to "lampu hazard mobil diubah"
                text == "nyalakan sirine" || text == "hidupkan sirine" || text == "cari mobil" || text == "bunyikan mobil" ->
                    MotorAction.CAR_SIRINE_ON to "sirine pencarian mobil dibunyikan"
                text == "matikan sirine" || text == "sirine off" ->
                    MotorAction.CAR_SIRINE_OFF to "sirine mobil dimatikan"
                text == "mode senyap" || text == "senyap" || text == "hidupkan mode senyap" || text == "matikan suara" ->
                    MotorAction.CAR_SILENT_ON to "mode senyap mobil diaktifkan"
                text == "mode suara" || text == "bunyi" || text == "mode bersuara" || text == "matikan mode senyap" || text == "hidupkan suara" ->
                    MotorAction.CAR_SILENT_OFF to "mode bersuara mobil diaktifkan"
                text == "hidupkan proximity" || text == "aktifkan proximity" || text == "hidupkan auto start" || text == "proximity on" ->
                    MotorAction.CAR_PROXIMITY_ON to "proximity mobil diaktifkan"
                text == "matikan proximity" || text == "nonaktifkan proximity" || text == "matikan auto start" || text == "proximity off" ->
                    MotorAction.CAR_PROXIMITY_OFF to "proximity mobil dimatikan"
                text == "cek status" || text == "status" || text == "cek kondisi" ||
                    text == "status mobil" || text == "status kendaraan" ||
                    text == "cek kendaraan" || text == "cek modul" ||
                    text == "kondisi mobil" || text == "kondisi kendaraan" ->
                    MotorAction.STATUS to "Mengecek kondisi kendaraan."
                else -> null
            }
        }

        return when {
            text == "kontak hidup" || text == "hidupkan kontak" || text == "kontak on" ->
                MotorAction.IGNITION_ON to "kontak motor akan dihidupkan"
            text == "matikan mesin" || text == "matikan kontak" || text == "kontak off" ||
                (customStop.isNotEmpty() && text == customStop) ->
                MotorAction.IGNITION_OFF to customStopReply
            text == "hidupkan mesin" ->
                MotorAction.ENGINE_START to "ok, mesin motor akan saya hidupkan."
            text == "langsung hidup" ||
                text == "panaskan mesin" || text == "panasin mesin" || text == "memanaskan mesin" ||
                text == "panaskan motor" || text == "panasin motor" || text == "memanaskan motor" ||
                text == "pemanasan" || text == "pemanas" ||
                (customStart.isNotEmpty() && text == customStart) ->
                MotorAction.DIRECT_START to if (text.contains("panas")) {
                    "Siap, memanaskan mesin motor dimulai."
                } else {
                    customStartReply
                }
            text == "mode aman" || text == "hidupkan mode aman" || text == "aktifkan mode aman" ->
                MotorAction.MODE_AMAN to "mode aman telah diaktifkan."
            text == "mode normal" || text == "matikan mode aman" || text == "nonaktifkan mode aman" ->
                MotorAction.MODE_NORMAL to "sistem kembali ke mode normal"
            text == "buka bagasi" || text == "buka jok" ->
                MotorAction.SEAT to "bagasi motor akan dibuka"
            text == "cari motor" || text == "dimana motor" || text == "posisi motor" || text == "bunyi cari motor" || text == "answer back" ->
                MotorAction.FIND_MOTOR to "membunyikan penanda untuk mencari posisi motor"
            text == "tambah jarak" || text == "jarak plus" ->
                MotorAction.JARAK_PLUS to "sensitivitas jarak ditingkatkan"
            text == "kurang jarak" || text == "jarak min" ->
                MotorAction.JARAK_MIN to "sensitivitas jarak dikurangi"
            text == "mode senyap" || text == "senyap" || text == "hidupkan mode senyap" || text == "matikan suara" ->
                MotorAction.SILENCE to "mode senyap diaktifkan"
            text == "mode suara" || text == "bunyi" || text == "mode bersuara" || text == "matikan mode senyap" || text == "hidupkan suara" ->
                MotorAction.SOUND to "mode bersuara diaktifkan"
            text == "hidupkan auto start" || text == "auto start on" ->
                MotorAction.AUTO_START_ON to "auto start diaktifkan"
            text == "matikan auto start" || text == "auto start off" ->
                MotorAction.AUTO_START_OFF to "auto start dimatikan"
            text == "hidupkan remote" || text == "remote on" ->
                MotorAction.REMOTE_ON to "remote fisik diaktifkan"
            text == "matikan remote" || text == "remote off" ->
                MotorAction.REMOTE_OFF to "remote fisik dimatikan"
            text == "hidupkan sensor getar" || text == "aktifkan sensor getar" || text == "sensor getar on" ->
                MotorAction.VIBRATION_SENSOR_ON to "sensor getar motor diaktifkan"
            text == "matikan sensor getar" || text == "nonaktifkan sensor getar" || text == "sensor getar off" ->
                MotorAction.VIBRATION_SENSOR_OFF to "sensor getar motor dimatikan"
            text == "cek status" || text == "status" || text == "cek kondisi" ||
                text == "status motor" || text == "status kendaraan" ||
                text == "cek kendaraan" || text == "cek modul" ||
                text == "kondisi motor" || text == "kondisi kendaraan" ->
                MotorAction.STATUS to "Mengecek kondisi kendaraan."
            text == "mode sleep" || text == "tidur" ->
                MotorAction.SLEEP to "mode hemat daya diaktifkan"
            else -> null
        }
    }

    private fun matchClause(
        clause: String,
        context: OfflineMotorVoiceContext,
        customStart: String,
        customStop: String
    ): ClauseMatch {
        val clauseStartAction = if (context.isCarMode) MotorAction.CAR_ENGINE_START else MotorAction.DIRECT_START
        val clauseStopAction = if (context.isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
        val clauseNormalAction = if (context.isCarMode) MotorAction.CAR_MODE_NORMAL else MotorAction.MODE_NORMAL

        if (customStart.isNotEmpty() && clause == customStart) {
            if (context.isModuleConnected && !context.lockModeAman && context.ignitionOn && context.engineStartedInCycle) {
                return ClauseMatch(statusNote = "${context.motorName} sudah dalam keadaan hidup.")
            }
            val actions = buildList {
                if (context.lockModeAman) add(clauseNormalAction)
                add(clauseStartAction)
            }
            return ClauseMatch(actions = actions)
        }
        if (customStop.isNotEmpty() && clause == customStop) {
            if (context.isModuleConnected && !context.ignitionOn && !context.isWarmUpRunning) {
                return ClauseMatch(statusNote = "Mesin dan kontak ${context.motorName} memang sudah mati.")
            }
            return ClauseMatch(actions = listOf(clauseStopAction))
        }

        val hasOn = hasOnKeyword(clause)
        val hasOff = hasOffKeyword(clause)
        val hasOpen = containsAny(clause, "buka", "bukain", "bukakan", "lepas")

        // 1. App-level Utility & Setting ON/OFF features
        // 1a. HUD Stang / Glove Mode
        if (containsAny(clause, "hud stang", "hud", "glove mode", "glove", "mode stang", "layar stang")) {
            val targetOff = hasOff && !hasOn
            return if (targetOff) {
                if (!context.gloveModeActive) {
                    ClauseMatch(statusNote = "Mode Stang memang sudah tidak aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.GLOVE_MODE_OFF))
                }
            } else {
                if (context.gloveModeActive) {
                    ClauseMatch(statusNote = "Mode Stang sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.GLOVE_MODE_ON))
                }
            }
        }

        // 1b. Tombol Melayang (Floating Overlay)
        if (containsAny(clause, "melayang", "floating", "mengambang", "overlay")) {
            val targetOff = hasOff && !hasOn
            return if (targetOff) {
                if (!context.floatingServiceRunning) {
                    ClauseMatch(statusNote = "Tombol Melayang sudah tidak aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.FLOATING_OFF))
                }
            } else {
                if (context.floatingServiceRunning) {
                    ClauseMatch(statusNote = "Tombol Melayang sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.FLOATING_ON))
                }
            }
        }

        // 1c. Layar Tetap Menyala
        if (containsAny(clause, "layar tetap", "layar menyala", "layar nyala", "layar mati", "layar redup", "keep screen", "screen on")) {
            val targetOff = (hasOff || containsAny(clause, "redup", "normal", "biasa")) && !containsAny(clause, "tetap nyala", "tetap menyala")
            return if (targetOff) {
                if (!context.keepScreenOn) {
                    ClauseMatch(statusNote = "Layar normal memang sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.KEEP_SCREEN_OFF))
                }
            } else {
                if (context.keepScreenOn) {
                    ClauseMatch(statusNote = "Layar tetap menyala sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.KEEP_SCREEN_ON))
                }
            }
        }

        // 1d-0. Sensor Getar Motor (Pin D0 — HW-072)
        if (containsAny(clause, "sensor getar", "sensor getaran", "getar motor", "sensor guncangan", "sensor goyang")) {
            return when {
                hasOff && !hasOn -> {
                    if (context.isModuleConnected && !context.vibrationSensorEnabled) {
                        ClauseMatch(statusNote = "Sensor getar motor memang sudah mati.")
                    } else {
                        ClauseMatch(actions = listOf(MotorAction.VIBRATION_SENSOR_OFF))
                    }
                }
                hasOn && !hasOff -> {
                    if (context.isModuleConnected && context.vibrationSensorEnabled) {
                        ClauseMatch(statusNote = "Sensor getar motor sudah aktif.")
                    } else {
                        ClauseMatch(actions = listOf(MotorAction.VIBRATION_SENSOR_ON))
                    }
                }
                else -> ClauseMatch(
                    actions = listOf(
                        if (context.vibrationSensorEnabled) MotorAction.VIBRATION_SENSOR_OFF else MotorAction.VIBRATION_SENSOR_ON
                    )
                )
            }
        }

        // 1d-1. Notifikasi Alarm / Alarm Getar (sebelum haptik HP agar "alarm getar" tidak tertangkap haptik)
        if (containsAny(clause, "notifikasi alarm", "notif alarm", "alarm getar", "peringatan alarm", "notifikasi getar", "notifikasi mode aman", "notif mode aman", "peringatan mode aman")) {
            return if (hasOff && !hasOn) {
                if (!context.alarmNotificationEnabled) {
                    ClauseMatch(statusNote = "Notifikasi peringatan Mode Aman memang sudah mati.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.ALARM_NOTIF_OFF))
                }
            } else {
                if (context.alarmNotificationEnabled) {
                    ClauseMatch(statusNote = "Notifikasi peringatan Mode Aman sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.ALARM_NOTIF_ON))
                }
            }
        }

        // 1d. Getaran Haptik HP (kecualikan sensor getar motor & notifikasi alarm)
        if (containsAny(clause, "haptik", "haptic", "vibrasi", "vibrate", "getar sentuh", "getar tombol") ||
            (containsAny(clause, "getar", "getaran") && !containsAny(clause, "sensor", "alarm", "notifikasi", "notif"))
        ) {
            return if (hasOff && !hasOn) {
                if (!context.hapticEnabled) {
                    ClauseMatch(statusNote = "Getar sentuh memang sudah mati.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.HAPTIC_OFF))
                }
            } else {
                if (context.hapticEnabled) {
                    ClauseMatch(statusNote = "Getar sentuh sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.HAPTIC_ON))
                }
            }
        }

        // 1e. Mode Gelap / Mode Terang
        if (containsAny(clause, "mode gelap", "tema gelap", "dark mode", "layar gelap")) {
            return if (hasOff && !hasOn) {
                if (!context.darkTheme) {
                    ClauseMatch(statusNote = "Mode terang memang sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.DARK_THEME_OFF))
                }
            } else {
                if (context.darkTheme) {
                    ClauseMatch(statusNote = "Mode gelap sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.DARK_THEME_ON))
                }
            }
        }
        if (containsAny(clause, "mode terang", "tema terang", "light mode", "layar terang")) {
            return if (hasOff && !hasOn) {
                if (context.darkTheme) {
                    ClauseMatch(statusNote = "Mode gelap memang sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.DARK_THEME_ON))
                }
            } else {
                if (!context.darkTheme) {
                    ClauseMatch(statusNote = "Mode terang sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.DARK_THEME_OFF))
                }
            }
        }

        // 1f. Auto Reconnect
        if (containsAny(clause, "auto reconnect", "reconnect otomatis", "sambung otomatis", "konek otomatis", "koneksi otomatis")) {
            return if (hasOff && !hasOn) {
                if (!context.autoReconnectEnabled) {
                    ClauseMatch(statusNote = "Sambung otomatis memang sudah mati.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.AUTO_RECONNECT_OFF))
                }
            } else {
                if (context.autoReconnectEnabled) {
                    ClauseMatch(statusNote = "Sambung otomatis sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.AUTO_RECONNECT_ON))
                }
            }
        }

        // 1g. Peringatan Menjauh (Walk-Away Alert)
        if (containsAny(clause, "peringatan menjauh", "alarm menjauh", "walk away", "notifikasi menjauh")) {
            return if (hasOff && !hasOn) {
                if (!context.walkAwayAlertEnabled) {
                    ClauseMatch(statusNote = "Peringatan menjauh memang sudah mati.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.WALK_AWAY_OFF))
                }
            } else {
                if (context.walkAwayAlertEnabled) {
                    ClauseMatch(statusNote = "Peringatan menjauh sudah aktif.")
                } else {
                    ClauseMatch(appActions = listOf(VoiceAppAction.WALK_AWAY_ON))
                }
            }
        }

        // 1h. Simpan Lokasi Parkir GPS
        if (containsAny(clause, "lokasi parkir", "simpan parkir", "catat parkir", "tandai parkir", "posisi parkir", "tandai motor", "simpan lokasi")) {
            return ClauseMatch(appActions = listOf(VoiceAppAction.CAPTURE_PARKING))
        }

        // 1j. Scan IP & Sambung Ulang Perangkat
        if (containsAny(
                clause,
                "scan modul", "scan perangkat", "scan ip",
                "cari modul", "cari perangkat", "cari alat", "cari ip",
                "deteksi modul", "deteksi perangkat", "pindai"
            )
        ) {
            return ClauseMatch(appActions = listOf(VoiceAppAction.SCAN_MODULE_IP))
        }
        if (containsAny(
                clause,
                "sambung ulang", "sambungkan ulang", "sambungkan perangkat",
                "hubungkan ulang", "hubungkan modul", "hubungkan perangkat",
                "konek ulang", "reconnect"
            )
        ) {
            return ClauseMatch(appActions = listOf(VoiceAppAction.QUICK_RECONNECT))
        }

        // 1k. Mode Mobil (AUTORA PRO): perintah khusus mobil agar 100% sesuai fitur yang tersedia
        if (context.isCarMode) {
            if (containsAny(clause, "pintu")) {
                return when {
                    containsAny(clause, "buka", "unlock") -> ClauseMatch(actions = listOf(MotorAction.CAR_UNLOCK))
                    containsAny(clause, "kunci", "tutup", "lock") -> ClauseMatch(actions = listOf(MotorAction.CAR_LOCK))
                    else -> ClauseMatch()
                }
            }
            if (containsAny(clause, "ac", "audio", "acc", "pendingin")) {
                return when {
                    hasOff && !hasOn -> ClauseMatch(actions = listOf(MotorAction.CAR_AC_OFF))
                    else -> ClauseMatch(actions = listOf(MotorAction.CAR_AC_ON))
                }
            }
            if (containsAny(clause, "hazard", "lampu hazard", "lampu darurat")) {
                return ClauseMatch(actions = listOf(MotorAction.CAR_HAZARD_TOGGLE))
            }
            if (containsAny(clause, "sirine", "sirene", "cari mobil", "bunyikan mobil", "klakson")) {
                return if (hasOff && !hasOn) {
                    ClauseMatch(actions = listOf(MotorAction.CAR_SIRINE_OFF))
                } else {
                    ClauseMatch(actions = listOf(MotorAction.CAR_SIRINE_ON))
                }
            }
            if (containsAny(clause, "proximity", "auto start", "otomatis", "keyless")) {
                return if (hasOff && !hasOn) {
                    ClauseMatch(actions = listOf(MotorAction.CAR_PROXIMITY_OFF))
                } else {
                    ClauseMatch(actions = listOf(MotorAction.CAR_PROXIMITY_ON))
                }
            }
            if (containsAny(clause, "senyap", "silent", "diam", "mute")) {
                return if (hasOff && !hasOn) {
                    ClauseMatch(actions = listOf(MotorAction.CAR_SILENT_OFF))
                } else {
                    ClauseMatch(actions = listOf(MotorAction.CAR_SILENT_ON))
                }
            }
            if (containsAny(clause, "mode normal", "buka kunci", "buka aman")) {
                return ClauseMatch(actions = listOf(MotorAction.CAR_MODE_NORMAL))
            }
            if (containsAny(clause, "mode aman", "kunci aman", "kunci mobil")) {
                return if (hasOff && !hasOn) {
                    ClauseMatch(actions = listOf(MotorAction.CAR_MODE_NORMAL))
                } else {
                    ClauseMatch(actions = listOf(MotorAction.CAR_MODE_AMAN))
                }
            }
            if (containsAny(clause, "kontak")) {
                return if (hasOff && !hasOn) {
                    ClauseMatch(actions = listOf(MotorAction.CAR_KONTAK_OFF))
                } else {
                    ClauseMatch(actions = listOf(MotorAction.CAR_KONTAK_ON))
                }
            }
            if (containsAny(clause, "mobil", "mesin", "starter")) {
                return if (hasOff && !hasOn) {
                    ClauseMatch(actions = listOf(MotorAction.CAR_ENGINE_STOP))
                } else if (hasOn) {
                    ClauseMatch(actions = listOf(MotorAction.CAR_ENGINE_START))
                } else {
                    ClauseMatch()
                }
            }
            if (containsAny(
                    clause,
                    "jok", "bagasi", "seat", "mode hemat", "hemat daya", "hemat aki",
                    "sleep", "tidur", "istirahat", "mode stang", "hud stang", "glove",
                    "sensor getar", "jarak", "radius", "sensitivitas"
                )
            ) {
                return ClauseMatch(statusNote = "Perintah tersebut tidak tersedia pada mode mobil.")
            }
        }

        // 1l. Cari Motor / Answer Back (buzzer beep 3x — evaluated before generic "motor" start/stop rule)
        if (containsAny(clause, "cari motor", "dimana motor", "di mana motor", "posisi motor", "answer back", "bunyikan motor", "klakson cari") ||
            (containsAny(clause, "cari", "temukan", "lacak") && containsAny(clause, "motor", "sepeda", "unit") && !containsAny(clause, "modul", "perangkat", "ip", "parkir"))
        ) {
            return ClauseMatch(actions = listOf(MotorAction.FIND_MOTOR))
        }

        // 2. Dynamic Custom ESP Handshake Switches (e.g. extra switches defined by user firmware)
        if (context.customDynamicSwitches.isNotEmpty()) {
            val matchedDynamic = matchDynamicSwitch(clause, context.customDynamicSwitches, hasOn, hasOff)
            if (matchedDynamic != null) {
                if (context.isModuleConnected && matchedDynamic.feature.boolState == matchedDynamic.targetState) {
                    val stateWord = if (matchedDynamic.targetState) "aktif" else "mati"
                    return ClauseMatch(statusNote = "${matchedDynamic.feature.label} sudah dalam keadaan $stateWord.")
                }
                return ClauseMatch(dynamicCommands = listOf(matchedDynamic))
            }
        }

        // 3. Hardware / Smart Keyless Features
        // A. Buka Jok / Bagasi
        if (containsAny(clause, "jok", "bagasi", "seat")) {
            return if (!context.hasSeatActuator) {
                ClauseMatch(statusNote = "Fitur buka jok tidak tersedia pada profil motor ini.")
            } else {
                ClauseMatch(actions = listOf(MotorAction.SEAT))
            }
        }

        // D. Sensitivitas Jarak / Radius (jarakplus / jarakmin)
        if (containsAny(clause, "jarak", "radius", "sensitivitas")) {
            return when {
                containsAny(
                    clause,
                    "tambah", "tambahkan", "tambahi", "plus", "naik", "naikkan",
                    "jauh", "perjauh", "jauhkan", "besar", "besarkan", "perbesar", "tinggi", "maksimal", "+"
                ) || (hasOn && !hasOff) ->
                    ClauseMatch(actions = listOf(MotorAction.JARAK_PLUS))
                containsAny(
                    clause,
                    "kurang", "kurangi", "kurangkan", "min", "minus", "turun", "turunkan",
                    "dekat", "perdekat", "dekatkan", "kecil", "kecilkan", "perkecil", "pendek", "rendah", "minimal", "-"
                ) || (hasOff && !hasOn) ->
                    ClauseMatch(actions = listOf(MotorAction.JARAK_MIN))
                else -> ClauseMatch()
            }
        }

        // E. Mode Sleep / Hemat Daya
        if (containsAny(clause, "sleep", "tidur", "hemat daya", "hemat aki", "mode hemat", "istirahat")) {
            return ClauseMatch(actions = listOf(MotorAction.SLEEP))
        }

        // F. Mode Senyap / Mode Bersuara (senyap / bunyi) with smart negation handling!
        if (containsAny(clause, "senyap", "silent", "diam", "bisu", "tanpa suara", "mute")) {
            return if (hasOff && !hasOn) {
                if (context.isModuleConnected && !context.silenceMode) {
                    ClauseMatch(statusNote = "Mode bersuara sudah aktif.")
                } else {
                    ClauseMatch(actions = listOf(MotorAction.SOUND))
                }
            } else {
                if (context.isModuleConnected && context.silenceMode) {
                    ClauseMatch(statusNote = "Mode senyap sudah aktif.")
                } else {
                    ClauseMatch(actions = listOf(MotorAction.SILENCE))
                }
            }
        }
        if (containsAny(clause, "bunyi", "bersuara", "mode suara", "buzzer", "bip", "suara modul") ||
            (containsAny(clause, "suara") && (hasOn || hasOff) && !containsAny(clause, "perintah suara", "asisten suara"))
        ) {
            return if (hasOff && !hasOn) {
                if (context.isModuleConnected && context.silenceMode) {
                    ClauseMatch(statusNote = "Mode senyap sudah aktif.")
                } else {
                    ClauseMatch(actions = listOf(MotorAction.SILENCE))
                }
            } else {
                if (context.isModuleConnected && !context.silenceMode) {
                    ClauseMatch(statusNote = "Mode bersuara sudah aktif.")
                } else {
                    ClauseMatch(actions = listOf(MotorAction.SOUND))
                }
            }
        }

        // G. Remote Fisik (remotOn / remotOff)
        if (containsAny(clause, "remote", "remot", "kunci fisik")) {
            return when {
                hasOff && !hasOn -> {
                    if (context.isModuleConnected && !context.remoteFisikOn) {
                        ClauseMatch(statusNote = "Remote fisik memang sudah mati.")
                    } else {
                        ClauseMatch(actions = listOf(MotorAction.REMOTE_OFF))
                    }
                }
                hasOn && !hasOff -> {
                    if (context.isModuleConnected && context.remoteFisikOn) {
                        ClauseMatch(statusNote = "Remote fisik sudah aktif.")
                    } else {
                        ClauseMatch(actions = listOf(MotorAction.REMOTE_ON))
                    }
                }
                else -> ClauseMatch(
                    actions = listOf(if (context.remoteFisikOn) MotorAction.REMOTE_OFF else MotorAction.REMOTE_ON)
                )
            }
        }

        // H. Auto Start (autoon / autooff) — strip feature name "auto start" / "start" so "matikan auto start" does not trigger hasOn
        if (containsAny(clause, "auto start", "mode auto", "fitur auto", "otomatis") ||
            AUTO_WORD_REGEX.containsMatchIn(clause)
        ) {
            val autoPolarityClause = clause.replace("auto start", " ").replace("start", " ")
            val autoHasOn = hasOnKeyword(autoPolarityClause)
            val autoHasOff = hasOffKeyword(autoPolarityClause)
            return when {
                autoHasOff && !autoHasOn -> {
                    if (context.isModuleConnected && !context.autoStartEnabled) {
                        ClauseMatch(statusNote = "Fitur Auto Start memang sudah mati.")
                    } else {
                        ClauseMatch(actions = listOf(MotorAction.AUTO_START_OFF))
                    }
                }
                autoHasOn && !autoHasOff -> {
                    if (context.isModuleConnected && context.autoStartEnabled) {
                        ClauseMatch(statusNote = "Fitur Auto Start sudah aktif.")
                    } else {
                        ClauseMatch(actions = listOf(MotorAction.AUTO_START_ON))
                    }
                }
                else -> ClauseMatch(
                    actions = listOf(if (context.autoStartEnabled) MotorAction.AUTO_START_OFF else MotorAction.AUTO_START_ON)
                )
            }
        }

        // J. Mode Aman / Mode Normal (mode%20aman / mode%20normal)
        if (containsAny(clause, "mode normal", "normal", "buka kunci", "unlock", "lepas kunci") ||
            (containsAny(clause, "mode aman", "anti begal", "kunci aman") && (hasOff || hasOpen))
        ) {
            return if (context.isModuleConnected && !context.lockModeAman) {
                ClauseMatch(statusNote = "Sistem sudah dalam Mode Normal.")
            } else {
                ClauseMatch(actions = listOf(MotorAction.MODE_NORMAL))
            }
        }
        if (containsAny(clause, "mode aman", "anti begal", "kunci aman", "kunci motor", "kunciin", "gembok")) {
            return if (context.isModuleConnected && context.lockModeAman && !context.ignitionOn) {
                ClauseMatch(statusNote = "Mode Aman sudah aktif dan motor terkunci.")
            } else {
                ClauseMatch(actions = listOf(MotorAction.MODE_AMAN))
            }
        }

        // K. Kontak Only (s1on / s1off)
        if (containsAny(clause, "kontak", "kelistrikan", "kunci kontak")) {
            return when {
                hasOff && !hasOn -> {
                    if (context.isModuleConnected && !context.ignitionOn) {
                        ClauseMatch(statusNote = "Kontak motor memang sudah mati.")
                    } else {
                        ClauseMatch(actions = listOf(MotorAction.IGNITION_OFF))
                    }
                }
                hasOn && !hasOff -> {
                    if (context.isModuleConnected && !context.lockModeAman && context.ignitionOn) {
                        ClauseMatch(statusNote = "Kontak motor sudah menyala.")
                    } else {
                        val actions = buildList {
                            if (context.lockModeAman) add(MotorAction.MODE_NORMAL)
                            add(MotorAction.IGNITION_ON)
                        }
                        ClauseMatch(actions = actions)
                    }
                }
                else -> {
                    val actions = if (context.ignitionOn) {
                        listOf(MotorAction.IGNITION_OFF)
                    } else {
                        buildList {
                            if (context.lockModeAman) add(MotorAction.MODE_NORMAL)
                            add(MotorAction.IGNITION_ON)
                        }
                    }
                    ClauseMatch(actions = actions)
                }
            }
        }

        // L. Starter / Mesin / Direct Start
        if (containsAny(clause, "langsung hidup", "langsung nyala", "langsung start")) {
            if (context.isModuleConnected && !context.lockModeAman && context.ignitionOn && context.engineStartedInCycle) {
                return ClauseMatch(statusNote = "Mesin motor sudah dalam keadaan hidup.")
            }
            val actions = buildList {
                if (context.lockModeAman) add(MotorAction.MODE_NORMAL)
                add(MotorAction.DIRECT_START)
            }
            return ClauseMatch(actions = actions)
        }
        if (containsAny(clause, "starter", "engkol")) {
            if (context.isModuleConnected && context.ignitionOn && context.engineStartedInCycle) {
                return ClauseMatch(statusNote = "Mesin motor sudah hidup, tidak perlu starter ulang.")
            }
            val actions = if (context.ignitionOn && !context.lockModeAman) {
                listOf(MotorAction.ENGINE_START)
            } else {
                buildList {
                    if (context.lockModeAman) add(MotorAction.MODE_NORMAL)
                    add(MotorAction.DIRECT_START)
                }
            }
            return ClauseMatch(actions = actions)
        }
        if (containsAny(clause, "mesin", "motor")) {
            return when {
                hasOff && !hasOn -> {
                    if (context.isModuleConnected && !context.ignitionOn && !context.isWarmUpRunning) {
                        ClauseMatch(statusNote = "Mesin motor memang sudah mati.")
                    } else {
                        ClauseMatch(actions = listOf(MotorAction.IGNITION_OFF))
                    }
                }
                hasOn && !hasOff -> {
                    if (context.isModuleConnected && !context.lockModeAman && context.ignitionOn && context.engineStartedInCycle) {
                        ClauseMatch(statusNote = "Mesin motor sudah dalam keadaan hidup.")
                    } else {
                        val actions = buildList {
                            if (context.lockModeAman) add(MotorAction.MODE_NORMAL)
                            add(if (context.ignitionOn) MotorAction.ENGINE_START else MotorAction.DIRECT_START)
                        }
                        ClauseMatch(actions = actions)
                    }
                }
                else -> ClauseMatch()
            }
        }

        // M. Status check command ("cek status", "status kendaraan", "cek kondisi motor", "refresh status")
        if (containsAny(
                clause,
                "cek status", "status motor", "status kendaraan", "status modul", "status",
                "cek modul", "cek koneksi", "cek kondisi", "kondisi motor", "kondisi kendaraan",
                "cek kendaraan", "laporan status", "laporan kondisi", "info motor", "info modul",
                "kabar motor", "sinkron", "refresh"
            )
        ) {
            return ClauseMatch(actions = listOf(MotorAction.STATUS))
        }

        // N. Short verb-only commands (strictly explicit power verbs only — never "tutup"/"keluar"/"pakai"/"mulai")
        val hasExplicitOff = containsAny(clause, *EXPLICIT_SHORT_OFF_VERBS)
        val hasExplicitOn = containsAny(clause, *EXPLICIT_SHORT_ON_VERBS)
        val vehicleWordCap = if (context.isCarMode) "Mobil" else "Motor"
        if (hasExplicitOff && !hasExplicitOn) {
            if (context.isModuleConnected && !context.ignitionOn && !context.isWarmUpRunning) {
                return ClauseMatch(statusNote = "$vehicleWordCap memang sudah dalam keadaan mati.")
            }
            return ClauseMatch(actions = listOf(clauseStopAction))
        }
        if (hasExplicitOn && !hasExplicitOff) {
            if (context.isModuleConnected && !context.lockModeAman && context.ignitionOn && context.engineStartedInCycle) {
                return ClauseMatch(statusNote = "$vehicleWordCap sudah dalam keadaan hidup.")
            }
            val actions = buildList {
                if (context.lockModeAman) add(clauseNormalAction)
                add(clauseStartAction)
            }
            return ClauseMatch(actions = actions)
        }

        return ClauseMatch()
    }

    private fun matchDynamicSwitch(
        clause: String,
        switches: List<DynamicFeatureItem>,
        hasOn: Boolean,
        hasOff: Boolean
    ): DynamicSwitchVoiceCommand? {
        for (item in switches) {
            val labelTokens = normalizeSpeechText(item.label)
                .split(" ")
                .filter { it.length >= 3 && it !in setOf("mode", "fitur", "saklar", "tombol", "switch") }
            val idToken = normalizeSpeechText(item.id.replace('_', ' '))
            val matched = (idToken.length >= 3 && containsAny(clause, idToken)) ||
                (labelTokens.isNotEmpty() && labelTokens.all { containsAny(clause, it) })
            if (matched) {
                val targetState = when {
                    hasOff && !hasOn -> false
                    hasOn && !hasOff -> true
                    else -> !item.boolState
                }
                return DynamicSwitchVoiceCommand(feature = item, targetState = targetState)
            }
        }
        return null
    }

    private fun isCancellationIntent(normalized: String): Boolean {
        return containsAny(
            normalized,
            "jangan matikan", "jangan mati", "jangan hidupkan", "jangan nyalakan",
            "tidak jadi", "gak jadi", "ga jadi", "nggak jadi", "gk jadi", "batal perintah"
        )
    }

    private fun isHelpQuestion(normalized: String): Boolean {
        return containsAny(
            normalized,
            "bisa apa", "perintah apa", "daftar perintah", "bantuan suara",
            "menu suara", "cara pakai suara", "fitur suara", "bisa perintah"
        )
    }

    private fun isStatusQuestion(normalized: String): Boolean {
        val hasActionVerb = containsAny(
            normalized,
            "hidupin", "hidupkan", "nyalain", "nyalakan", "matiin", "matikan",
            "aktifkan", "nonaktifkan", "buka", "bukain", "kunciin", "gembok"
        )
        val questionCue = containsAny(
            normalized,
            "apakah", "gimana", "bagaimana", "lagi ", "sedang ", "sudah ", "udah ",
            "belum", "atau mati", "atau hidup", "aktif gak", "aktif nggak", "nyala gak",
            "nyala nggak", "mati gak", "mati nggak", "terkunci gak", "kondisi",
            "berapa", "kabar", "laporan", "info "
        ) || (containsAny(normalized, "cek") && !hasActionVerb)
        val statusTopic = containsAny(
            normalized,
            "motor", "mesin", "kontak", "aman", "kunci", "status", "koneksi", "modul",
            "kendaraan", "senyap", "buzzer", "suara", "auto start", "remote", "remot",
            "pemanas", "pemanasan", "sinyal", "jaringan", "wifi", "aki", "tegangan",
            "voltase", "baterai", "suhu"
        )
        return questionCue && statusTopic
    }

    private fun buildStatusAnswer(
        normalized: String,
        context: OfflineMotorVoiceContext
    ): OfflineVoiceDecision {
        return OfflineVoiceDecision(
            actions = listOf(MotorAction.STATUS),
            reply = buildSmartLiveStatusReport(context, normalized),
            understood = true
        )
    }

    /**
     * Composes an engaging, natural, and accurate Indonesian spoken report
     * based strictly on the real live condition of the motorcycle and WiFi module.
     */
    fun buildSmartLiveStatusReport(
        context: OfflineMotorVoiceContext,
        queryRaw: String = "cek status"
    ): String = buildSmartLiveStatusReportImpl(context, queryRaw)

    private fun splitClauses(normalized: String): List<String> =
        normalized.split(CLAUSE_SPLIT_REGEX).map { it.trim() }.filter { it.isNotEmpty() }

    internal fun normalizeSpeechText(input: String): String {
        var text = input.lowercase()
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        // Normalize common Indonesian Speech-to-Text phonetic variations
        text = text
            .replace(PHONETIC_STARTER_REGEX, "starter")
            .replace(PHONETIC_REMOTE_REGEX, "remote")
            .replace(PHONETIC_AUTO_START_REGEX, "auto start")
            .replace(PHONETIC_SENYAP_REGEX, "senyap")
            .replace(PHONETIC_GLOVE_REGEX, "glove")
            .replace(PHONETIC_HUD_REGEX, "hud stang")
            .replace(PHONETIC_BUZZER_REGEX, "buzzer")
        return text
    }

    private fun hasOnKeyword(text: String): Boolean = containsAny(text, *ON_KEYWORDS)

    private fun hasOffKeyword(text: String): Boolean = containsAny(text, *OFF_KEYWORDS)

    private fun extractWarmUpMinutes(normalized: String): Int {
        val digitMatch = WARMUP_MINUTES_REGEX.findAll(normalized)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .firstOrNull { it in 1..15 }
        if (digitMatch != null) return digitMatch

        for ((word, value) in WORD_NUMBERS) {
            if (normalized.contains(word)) return value
        }
        return 3
    }

    fun parseVoiceConfirmationResponse(spokenRaw: String): Boolean? {
        val normalized = normalizeSpeechText(spokenRaw)
        if (normalized.isEmpty()) return null
        val words = normalized.split(" ").filter { it.isNotBlank() }
        if (words.any { it in CONFIRM_NEGATIVE_WORDS }) return false
        if (words.any { it in CONFIRM_AFFIRMATIVE_WORDS }) return true
        return null
    }

    internal fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { keyword ->
            if (keyword.isNotEmpty() && keyword.all { it.isLetter() }) {
                val pattern = SHORT_WORD_REGEX_CACHE.computeIfAbsent(keyword.lowercase()) { key ->
                    Regex("""\b${Regex.escape(key)}\b""", RegexOption.IGNORE_CASE)
                }
                pattern.containsMatchIn(text)
            } else {
                text.contains(keyword, ignoreCase = true)
            }
        }
}
