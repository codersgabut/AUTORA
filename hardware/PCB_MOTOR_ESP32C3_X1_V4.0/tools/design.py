"""
Sarama Smart Key PCB V4.0-ESP32C3-X1 (Box Hitam X1 — 70.0 x 45.0 mm, BLE 5.0 + Wi-Fi + ADC Aki 12V).
Single source of truth untuk skematik, PCB, BOM, dan JLCPCB 1-Side Bottom SMT PCBA (SMD 0805).
100% drop-in replacement kabel motor dengan PCB_V3.1_X1 (0 kabel tambahan di motor!).

Pinout ESP32-C3 SuperMini 100% sinkron dengan `firmware/Sarama_SmartKey_ESP32C3/config.h` (v4.0.0-esp32c3-ble):
  Pin 1  (GPIO5)  -> ULN2003ADR IN2/OUT2        -> Relay K1 KONTAK (C=B+, NO=PUTIH ke ECU)
  Pin 2  (GPIO6)  -> ULN2003ADR IN1+IN6/OUT1+6  -> Relay K2 STARTER (2x ORANGE) + K3 REM (2x BIRU)
  Pin 3  (GPIO7)  -> ULN2003ADR IN5/OUT5        -> Relay K4 STANDAR (2x HIJAU)
  Pin 4  (GPIO8)  -> NC (strapping / onboard LED)
  Pin 5  (GPIO9)  -> NC (strapping / BOOT)
  Pin 6  (GPIO10) <- JP1 RF 433 MHz DATA (SRX882/RX500, pembagi 2k2/3k3 -> ~3.0V)
  Pin 7  (GPIO20) -> ULN2003ADR IN4/OUT4        -> Relay K5 SEIN/HAZARD (C=B+, NO=SEIN_NO -> dioda on-board D11/D12 SS310 -> SN-L & SN-R)
  Pin 8  (GPIO21) -> ULN2003ADR IN3/OUT3        -> Relay K6 BEEP (C=B+, NO=TOSKA, Active-HIGH langsung!)
  Pin 9  (GPIO0)  <- J_BTN1 Tombol starter stang 1x KUNING (sisi lain ke GND/massa rangka; M7 + pull-up 10k ke 3V3 + 100nF)
  Pin 10 (GPIO1)  <- Sensor Voltase Aki 12V internal (R17 220k / R18 33k + C12 100nF dr +12V)
  Pin 11 (GPIO2)  -> NC (cadangan)
  Pin 12 (GPIO3)  <- OK-IN PC817SC (sensor kunci kontak PINK, pull-down 10k + 100nF)
  Pin 13 (GPIO4)  <- U6 LMV358IDR/AIDR Dual Op-Amp (SW-420 on-board: diam=LOW, getar=HIGH, push-pull)
  Pin 14 (3V3)    -> +3V3
  Pin 15 (GND)    -> GND
  Pin 16 (5V)     <- +5V (dr LMR14020SDDA 5.30V -> D7 SS34 -> ~4.98V, Iq 40uA)
"""

# ---------------------------------------------------------------------------
# Footprint shortcuts (100% SMD 0805 Basic Parts JLCPCB di Bottom)
# ---------------------------------------------------------------------------
FP_R0805 = "Resistor_SMD:R_0805_2012Metric"
FP_C0805 = "Capacitor_SMD:C_0805_2012Metric"
FP_C1206 = "Capacitor_SMD:C_1206_3216Metric"
FP_LED0805 = "LED_SMD:LED_0805_2012Metric"
FP_SOD123 = "Diode_SMD:D_SOD-123"
FP_SMA = "Diode_SMD:D_SMA"
FP_SMB = "Diode_SMD:D_SMB"
FP_FUSE2410 = "Sarama:Fuse_2410_6125Metric"
FP_OPTO_SMD = "Package_DIP:SMDIP-4_W9.53mm"
FP_SOIC8 = "Package_SO:SOIC-8_3.9x4.9mm_P1.27mm"
FP_SOP8_EP = "Package_SO:TI_SO-PowerPAD-8"
FP_SOIC16 = "Package_SO:SOIC-16_3.9x9.9mm_P1.27mm"
FP_SOT23 = "Package_TO_SOT_SMD:SOT-23"
FP_SOT23_5 = "Package_TO_SOT_SMD:SOT-23-5"
FP_SOT23_6 = "Package_TO_SOT_SMD:SOT-23-6"
FP_IND_7X6 = "Inductor_SMD:L_Bourns_SRP7028A_7.3x6.6mm"
FP_TRIMPOT = "Potentiometer_SMD:Potentiometer_Bourns_TC33X_Vertical"
FP_SJ_BRIDGED = "Jumper:SolderJumper-2_P1.3mm_Bridged_Pad1.0x1.5mm"

# Through-Hole mekanis & modul (Sisi Atas / Top)
FP_CP_RAD8 = "Capacitor_THT:CP_Radial_D8.0mm_P3.50mm"
FP_SW420 = "Sarama:SW420_Horizontal_D5.0mm_L12mm"
FP_WP1 = "Sarama:WirePad_1x01_D1.6mm"
FP_HDR4 = "Connector_PinHeader_2.54mm:PinHeader_1x04_P2.54mm_Vertical"
FP_RELAY = "Sarama:RELAY-TH_CMA51H-S-DCXX-C"
FP_ESP32C3 = "Sarama:ESP32C3_SuperMini_2x8"

# ---------------------------------------------------------------------------
# Board geometry (mm) — Pas masuk Box Hitam X1 (75 x 50 x 25 mm)
# ---------------------------------------------------------------------------
BOARD_W = 70.0
BOARD_H = 45.0
CORNER_NOTCH = 6.5

PARTS = {}


def part(ref, lib, value, fp, pins, pcb, sch, side="bot", lcsc="", mpn="", desc="", smt=True):
    PARTS[ref] = dict(lib=lib, value=value, fp=fp, pins=pins, pcb=pcb, sch=sch,
                      side=side, lcsc=lcsc, mpn=mpn or value, desc=desc, smt=smt)


# ===========================================================================
# 1. TOP SIDE (Full 6-Relay HKE + ESP32-C3 + C1 + SW2 + JP1 + 14 Pad Kabel)
#    (Tanpa MOSFET & tanpa pad GND ganda — K1..K6 semua relay mekanis 15A untuk keamanan korsleting maksimal!)
# ===========================================================================
part("K4", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_STANDAR_L", "3": "STANDAR_COM", "4": "STANDAR_NO", "5": "NC"},
     pcb=(13.7, 8.6, 90), sch=(256.54, 134.62), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay STANDAR (2x HIJAU paralel switch standar samping)")

part("K3", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_REM_L", "3": "REM_COM", "4": "REM_NO", "5": "NC"},
     pcb=(26.5, 8.6, 90), sch=(332.74, 58.42), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay REM (2x BIRU paralel switch rem matic)")

part("K2", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_STARTER_L", "3": "STARTER_COM", "4": "STARTER_NO", "5": "NC"},
     pcb=(39.3, 8.6, 90), sch=(294.64, 58.42), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay STARTER (2x ORANGE -> kabel body/bendik starter)")

part("K1", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_KONTAK_L", "3": "B_PLUS", "4": "KONTAK_NO", "5": "NC"},
     pcb=(52.1, 8.6, 90), sch=(256.54, 58.42), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay KONTAK (COM=B+ internal, NO=PUTIH ke ECU/body motor)")

part("K5", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_SEIN_L", "3": "B_PLUS", "4": "SEIN_NO", "5": "NC"},
     pcb=(50.4, 23.1, 0), sch=(294.64, 134.62), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay SEIN/HAZARD independen (COM=B+ internal, NO=SEIN_NO -> dioda on-board D11/D12 SS310 -> SN-L & SN-R)")

part("K6", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_BEEP_L", "3": "B_PLUS", "4": "BEEP_NO", "5": "NC"},
     pcb=(50.4, 35.8, 0), sch=(332.74, 134.62), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay BEEP (COM=B+ internal, NO=TOSKA ke + Sirine/Klakson)")

# MCU ESP32-C3 SuperMini (Vertikal di tengah-bawah, USB-C & antena tepat di tepi bawah PCB -> colok USB-C tanpa cabut!)
part("U1", "Sarama:ESP32-C3-SuperMini", "ESP32-C3 SuperMini", FP_ESP32C3,
     {
         "1": "DRV_KONTAK", "2": "DRV_STARTER", "3": "DRV_STANDAR", "4": "NC",
         "5": "NC", "6": "RF_DATA", "7": "DRV_SEIN", "8": "DRV_BEEP",
         "9": "A0_IN", "10": "BATT_ADC", "11": "NC", "12": "IGN_SENSE",
         "13": "VIB", "14": "+3V3", "15": "GND", "16": "+5V",
     },
     pcb=(28.5, 31.2, 180), sch=(48.26, 139.70), side="top", smt=False,
     mpn="ESP32-C3 SuperMini + 2x Female Header 1x8 2.54mm",
     desc="MCU BLE 5.0 + Wi-Fi; 6 relay di GPIO non-strapping (5,6,7,20,21), ADC aki di GPIO1")

part("C1", "Device:C_Polarized", "330uF/35V", FP_CP_RAD8,
     {"1": "+12V", "2": "GND"},
     pcb=(12.5, 25.5, 0), sch=(93.98, 53.34), side="top", smt=False,
     lcsc="C3022296", mpn="330uF 35V 105C Low-ESR Radial 8x11.5mm",
     desc="Elko bulk +12V (tinggi <=12mm < relay 15mm; anti brownout saat starter)")

part("SW2", "Switch:SW_SPST", "SW-420", FP_SW420,
     {"1": "VIB_SENS", "2": "GND"},
     pcb=(10.5, 38.5, 0), sch=(91.44, 215.90), side="top", smt=False,
     mpn="Kapsul Sensor Getar SW-420 Berbaring/Horizontal (NC, D4.6x12mm)",
     desc="Sensor getar on-board dipasang berbaring/horizontal (tinggi ~5mm)")

part("JP1", "Connector_Generic:Conn_01x04", "RF433 (RX500 Direct-Plug)", FP_HDR4,
     {"1": "GND", "2": "RF_OUT", "3": "RF_OUT", "4": "+5V"},
     pcb=(3.0, 10.0, 0), sch=(91.44, 177.80), side="top", smt=False,
     lcsc="C2337", mpn="Pin Header 1x4 2.54mm (Direct Plug-In RX500: 1=GND, 2=DO, 3=DO, 4=+5V)",
     desc="Slot tancap langsung tanpa kabel modul RF 433 MHz RX500 (23.5x9mm berdiri, pin di ujung atas: -=GND di atas, +=5V & ANT menjulur ke bawah)")

# --- 14 Pad Kabel Harness Motor Zig-Zag di Sisi Kanan (0 pad GND ganda; -SIR & tombol starter ke GND rangka/aki) ---
part("J_BAT", "Connector_Generic:Conn_01x01", "MERAH (B+12V)", FP_WP1,
     {"1": "B_PLUS"}, pcb=(63.6, 9.0, 0), sch=(30.48, 43.18), side="top", smt=False,
     mpn="Pad kabel 1.6mm (MERAH - +12V Aki via Sekring Luar 15A)",
     desc="Kabel MERAH: +12V Aki via sekring luar 15A -> suplai PCB, ADC aki, & C KONTAK/SEIN/BEEP")

part("J_KON", "Connector_Generic:Conn_01x01", "PUTIH (ECU)", FP_WP1,
     {"1": "KONTAK_NO"}, pcb=(63.6, 12.6, 0), sch=(276.86, 58.42), side="top", smt=False,
     mpn="Pad kabel 1.6mm (PUTIH - Output Kontak ke ECU/Body)",
     desc="Kabel PUTIH: ke kabel output kontak arah ECU/kelistrikan body motor")

part("J_STD1", "Connector_Generic:Conn_01x01", "HIJAU (STD1)", FP_WP1,
     {"1": "STANDAR_NO"}, pcb=(63.6, 16.2, 0), sch=(276.86, 134.62), side="top", smt=False,
     mpn="Pad kabel 1.6mm (HIJAU 1 - Paralel Switch Standar)",
     desc="Kabel HIJAU 1: paralel switch standar samping")

part("J_REM1", "Connector_Generic:Conn_01x01", "BIRU (REM1)", FP_WP1,
     {"1": "REM_NO"}, pcb=(63.6, 19.8, 0), sch=(353.06, 58.42), side="top", smt=False,
     mpn="Pad kabel 1.6mm (BIRU 1 - Paralel Switch Rem)",
     desc="Kabel BIRU 1: paralel switch rem motor matic")

part("J_STRT1", "Connector_Generic:Conn_01x01", "ORANGE (STR1)", FP_WP1,
     {"1": "STARTER_NO"}, pcb=(63.6, 23.4, 0), sch=(314.96, 58.42), side="top", smt=False,
     mpn="Pad kabel 1.6mm (ORANGE 1 - ke Body/Bendik Starter)",
     desc="Kabel ORANGE 1: ke kabel starter arah body/bendik")

part("J_SEIN_L", "Connector_Generic:Conn_01x01", "COKLAT-L (SN-L)", FP_WP1,
     {"1": "SEIN_L"}, pcb=(63.6, 27.0, 0), sch=(320.0, 128.0), side="top", smt=False,
     mpn="Pad kabel 1.6mm (COKLAT KIRI - Output +12V Sein Kiri terisolasi D11 SS310)",
     desc="Kabel COKLAT KIRI: langsung ke (+) lampu sein kiri (dioda D11 SS310 sudah on-board)")

part("J_SEIN_R", "Connector_Generic:Conn_01x01", "COKLAT-R (SN-R)", FP_WP1,
     {"1": "SEIN_R"}, pcb=(67.0, 28.8, 0), sch=(320.0, 142.0), side="top", smt=False,
     mpn="Pad kabel 1.6mm (COKLAT KANAN - Output +12V Sein Kanan terisolasi D12 SS310)",
     desc="Kabel COKLAT KANAN: langsung ke (+) lampu sein kanan (dioda D12 SS310 sudah on-board)")

part("J_BEEP", "Connector_Generic:Conn_01x01", "TOSKA (+SIR)", FP_WP1,
     {"1": "BEEP_NO"}, pcb=(63.6, 30.6, 0), sch=(353.06, 134.62), side="top", smt=False,
     mpn="Pad kabel 1.6mm (TOSKA - ke + Sirine SFM-27 12V)",
     desc="Kabel TOSKA: ke kutub (+) Sirine SFM-27 12V")

part("J_BTN1", "Connector_Generic:Conn_01x01", "KUNING (BTN1)", FP_WP1,
     {"1": "STR_BTN"}, pcb=(63.6, 34.2, 0), sch=(30.48, 76.20), side="top", smt=False,
     mpn="Pad kabel 1.6mm (KUNING 1 - Tombol Starter Stang)",
     desc="Kabel KUNING 1 (STR_BTN): ke tombol starter fisik stang")

part("J_GND", "Connector_Generic:Conn_01x01", "HITAM (GND)", FP_WP1,
     {"1": "GND"}, pcb=(67.0, 10.8, 0), sch=(30.48, 53.34), side="top", smt=False,
     mpn="Pad kabel 1.6mm (HITAM - Massa / Negatif Aki)",
     desc="Kabel HITAM: ke kutub negatif (-) aki langsung")

part("J_IGN", "Connector_Generic:Conn_01x01", "PINK (IGN)", FP_WP1,
     {"1": "IGN_IN"}, pcb=(67.0, 14.4, 0), sch=(30.48, 63.50), side="top", smt=False,
     mpn="Pad kabel 1.6mm (PINK - Output Rumah Kunci Kontak)",
     desc="Kabel PINK: ke output rumah kunci kontak")

part("J_STD2", "Connector_Generic:Conn_01x01", "HIJAU (STD2)", FP_WP1,
     {"1": "STANDAR_COM"}, pcb=(67.0, 18.0, 0), sch=(276.86, 144.78), side="top", smt=False,
     mpn="Pad kabel 1.6mm (HIJAU 2 - Paralel Switch Standar)",
     desc="Kabel HIJAU 2: paralel switch standar samping")

part("J_REM2", "Connector_Generic:Conn_01x01", "BIRU (REM2)", FP_WP1,
     {"1": "REM_COM"}, pcb=(67.0, 21.6, 0), sch=(353.06, 68.58), side="top", smt=False,
     mpn="Pad kabel 1.6mm (BIRU 2 - Paralel Switch Rem)",
     desc="Kabel BIRU 2: paralel switch rem motor matic")

part("J_STRT2", "Connector_Generic:Conn_01x01", "ORANGE (STR2)", FP_WP1,
     {"1": "STARTER_COM"}, pcb=(67.0, 25.2, 0), sch=(314.96, 68.58), side="top", smt=False,
     mpn="Pad kabel 1.6mm (ORANGE 2 - ke Body/Bendik Starter)",
     desc="Kabel ORANGE 2: ke kabel starter arah body/bendik")

# Catatan: pad GND ganda J_BEEP_GND (-SIR) dan J_BTN2 (BTN2) dihapus agar tidak ada duplikasi;
# negatif (-) sirine SFM-27 & sisi ground tombol starter stang langsung terhubung ke J_GND / massa rangka.

# ===========================================================================
# 2. BOTTOM SIDE (100% SMD 0805 <= 3.5 mm — 1-SIDE BOTTOM SMT PCBA JLCPCB!)
# ===========================================================================
# --- 2a. Proteksi Otomotif SMD ---
part("F1", "Device:Fuse", "2A 2410", FP_FUSE2410,
     {"1": "B_PLUS", "2": "+12V_F"},
     pcb=(52.1, 5.65, 0), sch=(48.26, 43.18), side="bot",
     lcsc="C5220732", mpn="JKSEMI 2410 T2A/250V (SMD 2410 / 6125)",
     desc="Sekring SMD 2410 2A khusus jalur logika/koil")

part("D2", "Device:D", "SS310", FP_SMA,
     {"1": "+12V", "2": "+12V_F"},
     pcb=(52.1, 9.2, 0), sch=(63.50, 43.18), side="bot",
     lcsc="C7420364", mpn="SS310 (Schottky 3A 100V SMA)",
     desc="Anti aki terbalik 100V (tahan spike negatif otomotif sebelum TVS D1)")

part("D1", "Device:D_Zener", "SMBJ18A", FP_SMB,
     {"1": "+12V", "2": "GND"},
     pcb=(58.6, 7.35, 90), sch=(78.74, 53.34), side="bot",
     lcsc="C2443378", mpn="Taiwan Semiconductor SMBJ18A (TVS Otomotif 600W 18VWM SMB)",
     desc="TVS 18V 600W tepat setelah D2 SS310 untuk menjepit lonjakan otomotif sebelum U2")

# --- 2b. Buck Converter 12V -> 5.30V (TI LMR14020SDDA / DB2SP, 4-40V 2A, Iq 40uA Ultra-Hemat!) ---
part("U2", "Sarama:LMR14020SDDA", "LMR14020SDDA", FP_SOP8_EP,
     {"1": "BUCK_BOOT", "2": "+12V", "3": "+12V", "4": "BUCK_RT",
      "5": "BUCK_FB", "6": "BUCK_SS", "7": "GND", "8": "BUCK_SW", "9": "GND"},
     pcb=(40.8, 29.2, 90), sch=(127.00, 45.72), side="bot",
     lcsc="C187824", mpn="TI LMR14020SDDAR / LMR14020SDDA (HSOIC-8 PowerPAD, Marking DB2SP, 4-40V 2A Iq 40uA)",
     desc="Buck converter ultra-hemat 40V-rated Iq 40uA (marking DB2SP, tersedia Shopee & JLCPCB)")

part("D9", "Device:D", "SS310", FP_SMA,
     {"1": "BUCK_SW", "2": "GND"},
     pcb=(39.8, 21.4, 90), sch=(142.24, 58.42), side="bot",
     lcsc="C7420364", mpn="SS310 (Schottky 3A 100V SMA)",
     desc="Dioda catch Schottky 3A 100V untuk LMR14020SDDA (margin ringing tinggi & sama dengan D2)")

part("L1", "Device:L", "10uH 3A", FP_IND_7X6,
     {"1": "BUCK_SW", "2": "+5V_BUCK"},
     pcb=(51.5, 22.8, 90), sch=(152.40, 45.72), side="bot",
     lcsc="C436542", mpn="10uH 3A SMD Shielded Inductor 7.3x6.6mm (SRP7028A / CD75)",
     desc="Induktor daya 10uH 3A SMD 7x7mm (optimal 490 kHz, phase margin 45 deg)")

part("C8", "Device:C", "100nF", FP_C0805,
     {"1": "BUCK_BOOT", "2": "BUCK_SW"},
     pcb=(43.8, 20.6, 0), sch=(142.24, 40.64), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Kapasitor bootstrap LMR14020SDDA (pin BOOT-SW)")

part("C9", "Device:C", "10nF", FP_C0805,
     {"1": "BUCK_SS", "2": "GND"},
     pcb=(38.6, 43.0, 0), sch=(111.76, 63.50), side="bot",
     lcsc="C1710", mpn="10nF 50V X7R 0805 (Samsung CL21B103KBANNNC, JLCPCB Basic)",
     desc="Kapasitor soft-start LMR14020SDDA (t_SS ~2.5 ms)")

part("R11", "Device:R", "51k", FP_R0805,
     {"1": "BUCK_RT", "2": "GND"},
     pcb=(42.6, 39.2, 90), sch=(104.14, 63.50), side="bot",
     lcsc="C17737", mpn="51k 1% 0805 (UNI-ROYAL 0805W8F5102T5E)",
     desc="Resistor frekuensi switching LMR14020SDDA (fSW ~490 kHz)")

part("R12", "Device:R", "91k", FP_R0805,
     {"1": "+5V_BUCK", "2": "BUCK_FB"},
     pcb=(45.8, 43.2, 0), sch=(162.56, 60.96), side="bot",
     lcsc="C17866", mpn="91k 1% 0805 (UNI-ROYAL 0805W8F9102T5E)",
     desc="Feedback atas LMR14020SDDA (91k/15k -> VOUT 5.30V -> ~4.98V setelah D7)")

part("R13", "Device:R", "15k", FP_R0805,
     {"1": "BUCK_FB", "2": "GND"},
     pcb=(42.2, 43.0, 0), sch=(172.72, 60.96), side="bot",
     lcsc="C17475", mpn="15k 1% 0805 (UNI-ROYAL 0805W8F1502T5E, JLCPCB Basic)",
     desc="Feedback bawah LMR14020SDDA (VFB=0.75V -> 5.30V)")

part("C2", "Device:C", "10uF/50V", FP_C1206,
     {"1": "+12V", "2": "GND"},
     pcb=(39.7, 37.8, 90), sch=(104.14, 53.34), side="bot",
     lcsc="C13585", mpn="10uF 50V X7R/X5R 1206 MLCC",
     desc="Kapasitor keramik input 50V LMR14020SDDA (aman terhadap clamping SMBJ18A ~29V)")

part("C2B", "Device:C", "100nF", FP_C0805,
     {"1": "+12V", "2": "GND"},
     pcb=(39.7, 34.4, 0), sch=(111.76, 53.34), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Decoupling frekuensi tinggi input VIN tepat di dekat LMR14020SDDA")

part("C3A", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V_BUCK", "2": "GND"},
     pcb=(54.5, 33.2, 0), sch=(162.56, 45.72), side="bot",
     lcsc="C45783", mpn="22uF 25V X5R 0805 MLCC (JLCPCB Basic)",
     desc="Kapasitor output utama LMR14020SDDA")

part("C3B", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V_BUCK", "2": "GND"},
     pcb=(54.5, 35.8, 0), sch=(170.18, 45.72), side="bot",
     lcsc="C45783", mpn="22uF 25V X5R 0805 MLCC (JLCPCB Basic)",
     desc="Kapasitor output paralel LMR14020SDDA")

part("D7", "Device:D", "SS34", FP_SMA,
     {"1": "+5V", "2": "+5V_BUCK"},
     pcb=(50.6, 35.8, 90), sch=(185.42, 43.18), side="bot",
     lcsc="C8678", mpn="SS34 (Schottky 3A 40V SMA, JLCPCB Basic)",
     desc="Anti arus balik 5V USB-C saat flashing ESP32-C3 (5.30V -> ~4.98V)")

part("C3C", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V", "2": "GND"},
     pcb=(54.5, 38.4, 0), sch=(198.12, 53.34), side="bot",
     lcsc="C45783", mpn="22uF 25V X5R 0805 MLCC (JLCPCB Basic)",
     desc="Filter output +5V setelah D7")

part("C4", "Device:C", "100nF", FP_C0805,
     {"1": "+5V", "2": "GND"},
     pcb=(23.4, 40.1, 90), sch=(205.74, 53.34), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Decoupling lokal +5V tepat di dekat pin 15-16 ESP32-C3 SuperMini")

part("C13", "Device:C", "100nF", FP_C0805,
     {"1": "+5V", "2": "GND"},
     pcb=(6.5, 28.0, 0), sch=(101.60, 187.96), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Decoupling lokal +5V tepat di dekat slot JP1 RX500 RF 433 MHz")

# --- 2c. Sensor Getar On-Board (SW-420 Berbaring + LMV358IDR/AIDR SOIC-8 + R20 33k + Trimpot SMD TC33X 50k -> GPIO4) ---
# LMV358IDR (C63813, drop-in LMV358AIDR): output push-pull (tanpa R15), V_ICR = 0 .. V+-1.0V (~2.3V).
# R20 (33k) seri di atas RV1 (50k) membatasi VIB_REF ke 0..1.99V agar 100% berada dalam V_ICR (0 dead-zone!).
# Ch1 (pin 1/2/3) -> GPIO4 VIB, Ch2 (pin 5/6/7) -> LED D8 (via R16 470R agar menyala terang).
part("U6", "Amplifier_Operational:LM2904", "LMV358IDR", FP_SOIC8,
     {"1": "VIB", "2": "VIB_REF", "3": "VIB_SENS", "4": "GND",
      "5": "VIB_REF", "6": "VIB_SENS", "7": "VIB_LED_L", "8": "+3V3"},
     pcb=(12.2, 31.8, 0), sch=(132.08, 213.36), side="bot",
     lcsc="C63813", mpn="TI LMV358IDR (SOIC-8 Dual Op-Amp, rail-to-rail out; drop-in LMV358AIDR)",
     desc="Komparator/op-amp hemat daya LMV358IDR (push-pull tanpa pull-up; Ch1->GPIO4, Ch2->LED D8)")

part("R20", "Device:R", "33k", FP_R0805,
     {"1": "+3V3", "2": "VIB_REF_TOP"},
     pcb=(13.2, 37.8, 90), sch=(111.76, 213.36), side="bot",
     lcsc="C17633", mpn="33k 1% 0805 (UNI-ROYAL 0805W8F3302T5E, JLCPCB Basic)",
     desc="Pembatas batas atas trimpot RV1 (VIB_REF 0..1.99V -> 100% di dalam V_ICR LMV358, bebas dead-zone)")

part("RV1", "Device:R_Potentiometer_Trim", "50k SENS", FP_TRIMPOT,
     {"1": "VIB_REF_TOP", "2": "VIB_REF", "3": "GND"},
     pcb=(17.2, 36.6, 180), sch=(111.76, 228.60), side="bot",
     lcsc="C913246", mpn="Bourns TC33X-2-503E (Trimpot SMD 50k 3.8x3.6mm, kode 503)",
     desc="Trimpot SMD 50k penyetel sensitivitas getar on-board (0..1.99V via R20 33k)")

part("R14", "Device:R", "100k", FP_R0805,
     {"1": "+3V3", "2": "VIB_SENS"},
     pcb=(10.5, 42.5, 0), sch=(101.60, 210.82), side="bot",
     lcsc="C149504", mpn="100k 1% 0805 (JLCPCB Basic)",
     desc="Pull-up hemat daya SW-420")

part("C10", "Device:C", "100nF", FP_C0805,
     {"1": "VIB_SENS", "2": "GND"},
     pcb=(14.5, 42.5, 0), sch=(101.60, 223.52), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Filter RC sensor getar")

part("C11", "Device:C", "100nF", FP_C0805,
     {"1": "+3V3", "2": "GND"},
     pcb=(17.8, 32.6, 90), sch=(127.00, 248.92), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Decoupling +3V3 dekat LMV358IDR")

part("R16", "Device:R", "470R", FP_R0805,
     {"1": "+3V3", "2": "VIB_LED"},
     pcb=(18.5, 42.5, 0), sch=(157.48, 233.68), side="bot",
     lcsc="C17710", mpn="470R 1% 0805 (JLCPCB Basic)",
     desc="Resistor LED indikator getar D8 (~1 mA pada KT-0805G, sama dengan R19)")

part("D8", "Device:LED", "HIJAU VIB", FP_LED0805,
     {"1": "VIB_LED_L", "2": "VIB_LED"},
     pcb=(16.8, 39.8, 0), sch=(167.64, 233.68), side="bot",
     lcsc="C2297", mpn="LED Hijau 0805 (JLCPCB Basic)",
     desc="LED indikator getar (0 mA saat diam, aktif via LMV358 Ch2)")

# --- 2d. Driver Relay ULN2003ADR (5 jalur langsung dari GPIO5,6,7,20,21 — tanpa OK-BEEP & Q1!) ---
part("U3", "Transistor_Array:ULN2003", "ULN2003ADR", FP_SOIC16,
     {
         "1": "DRV_STARTER", "2": "DRV_KONTAK", "3": "DRV_BEEP", "4": "DRV_SEIN",
         "5": "DRV_STANDAR", "6": "DRV_STARTER", "7": "GND",
         "8": "GND", "9": "+12V",
         "10": "NC", "11": "K_REM_L", "12": "K_STANDAR_L", "13": "K_SEIN_L",
         "14": "K_BEEP_L", "15": "K_KONTAK_L", "16": "K_STARTER_L",
     },
     pcb=(29.0, 30.2, 0), sch=(215.90, 129.54), side="bot",
     lcsc="C7512", mpn="TI ULN2003ADR (SOIC-16, JLCPCB Basic)",
     desc="Driver 6 relay langsung Active-HIGH dari ESP32-C3 (GPIO5,6,7,20,21)")

# --- 2e. Optocoupler Kunci Kontak Fisik (OK-IN -> GPIO3) ---
part("U4", "Isolator:PC817", "PC817SC (OK-IN)", FP_OPTO_SMD,
     {"1": "IGN_LED_A", "2": "GND", "3": "IGN_SENSE", "4": "+3V3"},
     pcb=(39.3, 7.1, 0), sch=(121.92, 106.68), side="bot",
     lcsc="C20612450", mpn="Sharp/Everlight PC817SC (SMDIP-4 W9.53mm)",
     desc="Optocoupler OK-IN sensor kunci kontak fisik (12V -> GPIO3)")

part("R2", "Device:R", "4k7", FP_R0805,
     {"1": "IGN_IN", "2": "IGN_LED_A"},
     pcb=(21.8, 5.8, 90), sch=(99.06, 104.14), side="bot",
     lcsc="C17673", mpn="4.7k 1% 0805 (JLCPCB Basic)")

part("D4", "Device:D", "1N4148W", FP_SOD123,
     {"1": "IGN_LED_A", "2": "GND"},
     pcb=(24.4, 6.0, 90), sch=(111.76, 119.38), side="bot",
     lcsc="C81598", mpn="1N4148W (SOD-123, JLCPCB Basic)")

part("R3", "Device:R", "10k", FP_R0805,
     {"1": "IGN_SENSE", "2": "GND"},
     pcb=(27.0, 5.8, 90), sch=(137.16, 114.30), side="bot",
     lcsc="C17414", mpn="10k 1% 0805 (JLCPCB Basic)")

part("C5", "Device:C", "100nF", FP_C0805,
     {"1": "IGN_SENSE", "2": "GND"},
     pcb=(29.6, 5.8, 90), sch=(144.78, 114.30), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)")

# --- 2f. Sensor Voltase Aki 12V Real-Time (GPIO1 ADC1_CH1: 220k / 33k + 100nF — rasio 3/23 identik 100k/15k!) ---
part("R17", "Device:R", "220k", FP_R0805,
     {"1": "+12V", "2": "BATT_ADC"},
     pcb=(24.2, 9.6, 0), sch=(165.10, 147.32), side="bot",
     lcsc="C17556", mpn="220k 1% 0805 (UNI-ROYAL 0805W8F2203T5E, JLCPCB Basic)",
     desc="Pembagi atas sensor voltase aki 12V (15V -> 1.96V ke GPIO1; hemat 2x arus bocor)")

part("R18", "Device:R", "33k", FP_R0805,
     {"1": "BATT_ADC", "2": "GND"},
     pcb=(29.0, 9.6, 0), sch=(182.88, 154.94), side="bot",
     lcsc="C17633", mpn="33k 1% 0805 (UNI-ROYAL 0805W8F3302T5E, JLCPCB Basic)",
     desc="Pembagi bawah sensor voltase aki 12V (rasio 33/253 = 15/115 identik)")

part("C12", "Device:C", "100nF", FP_C0805,
     {"1": "BATT_ADC", "2": "GND"},
     pcb=(27.2, 11.8, 0), sch=(193.04, 154.94), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Filter low-pass ADC voltase aki GPIO1")

part("D10", "Device:D_Schottky_Dual_Series_AKC", "BAT54S", FP_SOT23,
     {"1": "GND", "2": "+3V3", "3": "BATT_ADC"},
     pcb=(30.2, 15.8, 0), sch=(203.20, 154.94), side="bot",
     lcsc="C7420333", mpn="BAT54S (Dual Series Schottky 30V 200mA SOT-23)",
     desc="Klem proteksi overvoltage/ESD pin ADC GPIO1 (<=3.55V saat lonjakan load-dump 29V)")

# --- 2g. Pembagi RF433 (GPIO10) ---
part("R5", "Device:R", "2k2", FP_R0805,
     {"1": "RF_OUT", "2": "RF_DATA"},
     pcb=(7.8, 20.5, 270), sch=(109.22, 177.80), side="bot",
     lcsc="C17520", mpn="2.2k 1% 0805 (JLCPCB Basic)")

part("R6", "Device:R", "3k3", FP_R0805,
     {"1": "RF_DATA", "2": "GND"},
     pcb=(7.8, 25.0, 90), sch=(124.46, 187.96), side="bot",
     lcsc="C294703", mpn="3.3k 1% 0805 (UNI-ROYAL)")

# --- 2h. Pengaman Starter Stang (GPIO0 ADC1_CH0) ---
part("D5", "Device:D", "M7 (1N4007)", FP_SMA,
     {"1": "STR_BTN", "2": "STR_D5"},
     pcb=(28.5, 37.5, 180), sch=(114.30, 144.78), side="bot",
     lcsc="C95872", mpn="M7 (1N4007 SMD SMA 1A 1000V, JLCPCB Basic)",
     desc="Isolasi tegangan tinggi input starter stang GPIO0")

part("R19", "Device:R", "470R", FP_R0805,
     {"1": "STR_D5", "2": "A0_IN"},
     pcb=(23.5, 35.0, 90), sch=(121.92, 144.78), side="bot",
     lcsc="C17710", mpn="470R 1% 0805 (JLCPCB Basic)",
     desc="Pembatas arus seri proteksi ESD/spike negatif input starter stang GPIO0 (saat ditekan ~0.82V)")

part("R4", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "A0_IN"},
     pcb=(18.0, 22.0, 90), sch=(99.06, 144.78), side="bot",
     lcsc="C17414", mpn="10k 1% 0805 (JLCPCB Basic)")

part("C6", "Device:C", "100nF", FP_C0805,
     {"1": "A0_IN", "2": "GND"},
     pcb=(18.0, 29.0, 90), sch=(127.00, 144.78), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)")

# --- 2i. Dioda Isolasi Sein Kiri/Kanan On-Board (SS310 3A 100V SMA, anti back-feed) ---
part("D11", "Device:D", "SS310", FP_SMA,
     {"1": "SEIN_L", "2": "SEIN_NO"},
     pcb=(60.0, 27.0, 270), sch=(310.0, 128.0), side="bot",
     lcsc="C7420364", mpn="SS310 (Schottky 3A 100V SMA)",
     desc="Dioda isolasi on-board Sein Kiri (SEIN_NO -> SEIN_L, 3A 100V anti back-feed)")

part("D12", "Device:D", "SS310", FP_SMA,
     {"1": "SEIN_R", "2": "SEIN_NO"},
     pcb=(60.0, 34.6, 90), sch=(310.0, 142.0), side="bot",
     lcsc="C7420364", mpn="SS310 (Schottky 3A 100V SMA)",
     desc="Dioda isolasi on-board Sein Kanan (SEIN_NO -> SEIN_R, 3A 100V anti back-feed)")

# (Full 6-Relay K1..K6 driven directly by ULN2003ADR — 0 MOSFETs!)

# ---------------------------------------------------------------------------
# Netclass rules (JLCPCB 2-layer 1oz standar; jalur HighCurrent 1.4mm
# digandakan paralel Top+Bottom via gen_pcb.py --finish -> efektif 2.8mm
# dengan solder mask tetap tertutup rapih tanpa buka mask!)
# ---------------------------------------------------------------------------
NETCLASSES = [
    # Tembaga utama B+/KONTAK/SEIN/BEEP ada di POWER_WIRES + POWER_ZONES; lebar kelas hanya untuk cabang kecil.
    ("HighCurrent", 1.20, 0.18, ["B_PLUS", "KONTAK_NO"]),
    ("Actuator",    0.80, 0.18, ["SEIN_NO", "SEIN_L", "SEIN_R", "BEEP_NO"]),
    ("Starter",     0.70, 0.18, ["STARTER_NO", "STARTER_COM"]),
    ("Rem",         0.70, 0.18, ["REM_NO", "REM_COM"]),
    ("BuckSwitch",  0.55, 0.18, ["BUCK_SW", "+5V_BUCK"]),
    ("RelaySignal", 0.45, 0.18, ["STANDAR_*"]),
    ("Power12V",    0.48, 0.18, ["+12V", "+12V_F"]),
    ("Power5V",     0.40, 0.15, ["+5V", "+3V3", "GND"]),
    ("Coil",        0.30, 0.18, ["K_*_L"]),
    ("Default",     0.22, 0.15, ["*"]),
]

# ===========================================================================
# TEMBAGA ARUS BESAR: B+ dari J_BAT ke K1 di sisi Bottom, KONTAK dari K1 ke J_KON di sisi Top (tidak saling potong)
# ===========================================================================
POWER_WIRES = [
    ("B_PLUS", "B", 2.0, [(63.6, 9.0), (60.95, 10.6), (60.95, 12.9), (58.7, 15.15), (52.1, 15.15)]),
    ("B_PLUS", "F", 2.0, [(52.1, 15.1), (45.1, 15.1), (44.03, 16.2), (44.03, 23.1)]),
    ("B_PLUS", "F", 1.6, [(44.03, 23.1), (44.03, 35.8)]),
    ("KONTAK_NO", "F", 2.6, [(57.1, 2.23), (60.5, 5.6), (60.5, 10.4), (62.0, 12.2), (63.6, 12.6)]),
    ("SEIN_NO", "B", 1.8, [(56.77, 28.1), (59.1, 28.1), (60.0, 29.0), (60.0, 32.6)]),
    ("SEIN_L",  "B", 1.6, [(60.0, 25.0), (61.6, 25.0), (63.6, 27.0)]),
    ("SEIN_R",  "B", 1.6, [(60.0, 36.6), (60.6, 37.2), (64.6, 37.2), (67.0, 34.8), (67.0, 28.8)]),
    ("BEEP_NO", "F", 1.6, [(56.77, 40.8), (59.4, 38.2), (59.4, 32.4), (61.2, 30.6), (63.6, 30.6)]),
]
# Lebar maksimum (mm) penebalan otomatis per ruas setelah autoroute.
WIDEN = {"STARTER_NO": 1.6, "STARTER_COM": 1.6, "REM_NO": 1.2, "REM_COM": 1.2, "+12V": 0.8}

POWER_ZONES = [
    ("KONTAK_NO", "F", [(55.6, 0.7), (61.6, 0.7), (62.6, 2.2), (62.6, 6.9), (62.0, 7.6), (62.0, 10.6), (64.0, 11.0), (64.9, 11.5), (64.9, 13.9),
                        (60.0, 13.9), (58.7, 12.4), (58.7, 8.0), (55.6, 3.6)]),
    ("BEEP_NO", "F", [(58.2, 31.8), (60.6, 29.4), (64.8, 29.2), (64.8, 32.0), (62.0, 32.2), (62.0, 39.0), (59.6, 42.2), (55.5, 42.2), (55.5, 39.4), (58.2, 38.0)]),
    ("B_PLUS", "B", [(65.0, 7.6), (65.0, 10.4), (61.9, 11.4), (61.9, 14.2), (58.6, 16.7), (50.7, 16.7), (50.7, 13.7), (58.4, 13.7), (60.4, 10.9), (60.4, 7.6)]),
    ("B_PLUS", "F", [(53.6, 13.5), (53.6, 16.8), (48.0, 16.8), (45.3, 17.4), (45.3, 37.2), (42.5, 37.2), (42.5, 17.0), (45.6, 13.9)]),
]

SCH_TITLE = "Sarama Smart Key Autora Pro ESP32-C3 (Box X1 70x45mm)"
REVISION = "PRO-V1.0-ESP32C3-X1"
