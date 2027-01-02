"""Master design definition for AUTORA CAR PRO V4.3 OEM PnP (Box X3 Flagship, 94.0 x 68.5 mm).

Architecture (ESP32-C3 SuperMini + 8x Relay 15A + 2x AUX 500mA + VBAT Sensor):
  - Fits full-depth inside Box Hitam X3 (100 x 75 x 35 mm) with 4 round concave corner cutouts (R = 7.5 mm).
  - Designed for SMD-Up / Relay-Down mounting inside Box X3:
      * Top side (faces down into Box X3 cavity): 8x Relay CMA51H-S-DC12V-C (15A), ESP32-C3 SuperMini
        (USB-C facing top edge), RX500 433MHz, SW-420, C1 (330uF/35V), and 4 bottom right-angle
        locking connectors (22 pins total, flush with bottom edge Y = 68.5 mm).
      * Bottom side (1-Side PCBA JLCPCB — faces UP when opening Box X3 lid):
        - SW1 (SMD tactile RESET button, immediately accessible when lid is opened)
        - U3A (74HC595D SOIC-16) + U3B (ULN2803A SOIC-18W) driving all 8 relays (boot-safe /OE delay via U9 SN74LVC1G14 + R31/C14/D17)
        - Q1 (AO3422 55V N-MOSFET + PTC1 500mA 30V + flyback D11) driving IMMO_CUT (-)
        - 4x Optocoupler PC817C (U4 REM, U5 PINTU + D15, U7 HBK/Netral + D16, U8 IGN_SENSE)
        - VBAT Sensor (220k/33k divider + 100nF + D14 BAT54S clamp on GPIO0 — Auto-Stop Cranking >13.4V)
        - Buck TI LMR14020SDDA (4-40V -> 5.30V -> D7 -> ~4.98V, 2A, Iq=40uA) + L1 10uH 3A + Fuse F1 2A + SMBJ18A TVS + SS310 100V diodes
"""

REVISION = "CAR-PRO-V4.3-X3"
SCH_TITLE = "AUTORA CAR PRO V4.3 OEM PnP — Box X3 Flagship (8-Relay + IMMO_CUT + IGN_SENSE + VBAT)"

# Footprints
FP_RELAY      = "Sarama:RELAY-TH_CMA51H-S-DCXX-C"
FP_ESP32C3    = "Sarama:ESP32C3_SuperMini_2x8"
FP_SW420_HDR  = "Connector_PinHeader_2.54mm:PinHeader_1x03_P2.54mm_Vertical"
FP_RX500_HDR  = "Connector_PinSocket_2.54mm:PinSocket_1x04_P2.54mm_Vertical"
FP_VH7_RA     = "Connector_JST:JST_VH_S7P-VH_1x07_P3.96mm_Horizontal"
FP_XH6_RA     = "Connector_JST:JST_XH_S6B-XH-A_1x06_P2.50mm_Horizontal"
FP_XH3_RA     = "Connector_JST:JST_XH_S3B-XH-A_1x03_P2.50mm_Horizontal"
FP_TACT_SMD   = "Button_Switch_SMD:SW_SPST_PTS645"
FP_CAP_RAD    = "Capacitor_THT:CP_Radial_D8.0mm_P3.50mm"

# SMD Footprints (Bottom Side — 1-Side PCBA JLCPCB)
FP_R0805      = "Resistor_SMD:R_0805_2012Metric"
FP_C0805      = "Capacitor_SMD:C_0805_2012Metric"
FP_C1206      = "Capacitor_SMD:C_1206_3216Metric"
FP_LED0805    = "LED_SMD:LED_0805_2012Metric"
FP_FUSE2410   = "Sarama:Fuse_2410_6125Metric"
FP_SMA        = "Diode_SMD:D_SMA"
FP_SMB        = "Diode_SMD:D_SMB"
FP_SOD123     = "Diode_SMD:D_SOD-123"
FP_SOT23      = "Package_TO_SOT_SMD:SOT-23"
FP_SOT23_5    = "Package_TO_SOT_SMD:SOT-23-5"
FP_SOIC8      = "Package_SO:SOIC-8_3.9x4.9mm_P1.27mm"
FP_SOP8_EP    = "Package_SO:TI_SO-PowerPAD-8"
FP_SOIC16     = "Package_SO:SOIC-16_3.9x9.9mm_P1.27mm"
FP_SOIC18W    = "Package_SO:SOIC-18W_7.5x11.6mm_P1.27mm"
FP_IND_7X6    = "Inductor_SMD:L_Bourns_SRP7028A_7.3x6.6mm"
FP_OPTO_SMD   = "Package_DIP:SMDIP-4_W9.53mm"
FP_PTC1206    = "Fuse:Fuse_1206_3216Metric"

# Board Geometry — Box Hitam X3 (100 x 75 x 35 mm) with 4 round concave corner cutouts R=7.5mm
BOARD_W = 94.0
BOARD_H = 68.5
CORNER_NOTCH = 7.5

PARTS = {}


def part(ref, lib, value, fp, pins, pcb, sch, side="bot", lcsc="", mpn="", desc="", smt=True):
    PARTS[ref] = {
        "ref": ref, "lib": lib, "value": value, "fp": fp,
        "pins": pins, "pcb": pcb, "sch": sch, "side": side,
        "lcsc": lcsc, "mpn": mpn or value, "desc": desc, "smt": smt,
    }


# ===========================================================================
# 1. TOP SIDE (Faces DOWN into Box X3 Cavity — 8 Relays, Modules, 4 Bottom RA Sockets)
# ===========================================================================
# --- Row 1 Relays (Y = 10.5, rot=90 portrait 12.5 x 15.9 mm): Power & Ignition ---
part("K2", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_ACC_L", "3": "B_PLUS", "4": "ACC_OUT", "5": "NC"},
     pcb=(19.5, 10.5, 90), sch=(274.32, 86.36), side="top", smt=False,
     mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)", desc="Relay ACC (Audio/Spion)")

part("K1", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_KONTAK_L", "3": "B_PLUS", "4": "KONTAK_OUT", "5": "NC"},
     pcb=(32.7, 10.5, 90), sch=(274.32, 60.96), side="top", smt=False,
     mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)", desc="Relay ON / IG1 (ECU Mesin)")

part("K8", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_IG2_L", "3": "B_PLUS", "4": "IG2_OUT", "5": "NC"},
     pcb=(45.9, 10.5, 90), sch=(274.32, 111.76), side="top", smt=False,
     mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)", desc="Relay IG2 / AC (mati saat cranking OEM)")

part("K3", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_STARTER_L", "3": "B_PLUS", "4": "STARTER_OUT", "5": "NC"},
     pcb=(59.1, 10.5, 90), sch=(274.32, 137.16), side="top", smt=False,
     mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)", desc="Relay START (Auto-Stop via VBAT)")

# --- Row 2 Relays (Y = 28.5, rot=90 portrait): Central Lock, Sirine & Sein ---
part("K4", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_UNLOCK_L", "3": "CL_UL_COM", "4": "CL_UL_NO", "5": "CL_UL_NC"},
     pcb=(19.5, 28.5, 90), sch=(274.32, 162.56), side="top", smt=False,
     mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)", desc="Relay Central Lock UNLOCK (SPDT)")

part("K5", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_LOCK_L", "3": "CL_LK_COM", "4": "CL_LK_NO", "5": "CL_LK_NC"},
     pcb=(32.7, 28.5, 90), sch=(274.32, 187.96), side="top", smt=False,
     mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)", desc="Relay Central Lock LOCK (SPDT)")

part("K6", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_BUZZER_L", "3": "B_PLUS", "4": "BUZZER_OUT", "5": "NC"},
     pcb=(45.9, 28.5, 90), sch=(274.32, 213.36), side="top", smt=False,
     mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)", desc="Relay Sirine / Buzzer / Klakson (+12V)")

part("K7", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_SEIN_L", "3": "B_PLUS", "4": "SEIN_OUT", "5": "NC"},
     pcb=(59.1, 28.5, 90), sch=(274.32, 238.76), side="top", smt=False,
     mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)", desc="Relay Sein / Hazard (+12V)")

# --- ESP32-C3 SuperMini (Top-Right, USB-C facing top edge Y=0, Antenna Keepout above) ---
part("U1", "Sarama:ESP32-C3-SuperMini", "ESP32-C3 SuperMini", FP_ESP32C3,
     {
         # Left column (top->bottom): GPIO5..10, 20, 21
         "1":  "HBK_IN",        # GPIO5  (Optocoupler U7 Rem Tangan / Netral)
         "2":  "VIB_IN",        # GPIO6  (SW-420 Sensor Getar)
         "3":  "SR_LATCH",      # GPIO7  (74HC595 STCP Latch)
         "4":  "SR_CLK",        # GPIO8  (74HC595 SHCP Clock — strapping HIGH via 10k pull-up)
         "5":  "RESET_BTN",     # GPIO9  (SW1 SMD RESET button)
         "6":  "RF_DATA",       # GPIO10 (RX500 433MHz Data)
         "7":  "IMMO_DRV",      # GPIO20 (Q1 AO3422 55V + PTC1 500mA -> IMMO_CUT - Gembok 2 Fuel Pump/ECU)
         "8":  "IGN_SENS",      # GPIO21 (Optocoupler U8 PC817SC -> Deteksi Jumper +12V IG1)
         # Right column (bottom->top counter-clockwise per DIP footprint: GPIO0..4, 3V3, GND, 5V)
         "9":  "VBAT_ADC",      # GPIO0  (ADC1_CH0 Sensor Voltase Aki 220k/33k, identik Motor V4.0)
         "10": "BTN_SENS",      # GPIO1  (Tombol Push Start-Stop)
         "11": "SR_DATA",       # GPIO2  (74HC595 DS Data — strapping HIGH via 10k pull-up)
         "12": "REM_SENS",      # GPIO3  (Optocoupler U4 Rem Kaki)
         "13": "DOOR_SENS",     # GPIO4  (Optocoupler U5 Pintu)
         "14": "+3V3",          # 3V3 Out
         "15": "GND",           # GND
         "16": "+5V",           # 5V In
     },
     pcb=(80.5, 20.5, 0), sch=(142.24, 152.40), side="top", smt=False,
     mpn="ESP32-C3 SuperMini (2x8 2.54mm Female Header, BLE 5.0 + Wi-Fi)",
     desc="Mikrokontroler Utama Car Smart Key V4.3 True Immobilizer (USB-C menghadap sisi atas)")

# --- Direct-Plug RF 433MHz RX500 (Left Edge), C1 Elko, SW-420 ---
part("JP1", "Connector_Generic:Conn_01x04", "RX500 (433MHz)", FP_RX500_HDR,
     {"1": "GND", "2": "RF_IN", "3": "RF_IN", "4": "+5V"},
     pcb=(5.5, 18.5, 0), sch=(25.40, 218.44), side="top", smt=False,
     mpn="Female Header 1x4 2.54mm (Direct-Plug RX500 433MHz)",
     desc="Soket Tancap Langsung Modul RF 433MHz RX500 (23.5x9mm berdiri, pin di ujung atas: -=GND di atas, +=5V & ANT menjulur ke bawah)")

part("C1", "Device:C_Polarized", "330uF/35V", FP_CAP_RAD,
     {"1": "+12V", "2": "GND"},
     pcb=(12.5, 45.0, 0), sch=(88.90, 53.34), side="top", smt=False,
     mpn="Electrolytic 330uF 35V 105C Radial 8x12mm",
     desc="Elko Filter Input +12V Aki Mobil")

part("J_VIB", "Connector_Generic:Conn_01x03", "SW-420 (GETAR)", FP_SW420_HDR,
     {"1": "+3V3", "2": "GND", "3": "VIB_RAW"},
     pcb=(76.0, 38.5, 90), sch=(30.48, 254.00), side="top", smt=False,
     mpn="Pin Header 1x3 2.54mm (Modul Sensor Getar SW-420)",
     desc="Header Modul Sensor Getar / Alarm SW-420")

# --- 4 Bottom Right-Angle Locking Connectors (22 Pins Total, Flush with Y = 68.5 mm) ---
part("J_PWR", "Connector_Generic:Conn_01x07", "VH3.96-7P PWR", FP_VH7_RA,
     {
         "1": "B_PLUS",       # MERAH  (+12V Aki via sekring 10A; batas 1 pin JST-VH)
         "2": "GND",          # HITAM  (Ground / Massa Body)
         "3": "ACC_OUT",      # BIRU   (ACC / Audio / Spion)
         "4": "KONTAK_OUT",   # PUTIH  (ON / IG1 ECU)
         "5": "IG2_OUT",      # HIJAU  (IG2 / AC Blower)
         "6": "STARTER_OUT",  # KUNING (START Dinamo)
         "7": "SEIN_OUT",     # COKLAT (SEIN / HAZARD +12V)
     },
     pcb=(10.3, 54.4, 0), sch=(350.52, 91.44), side="top", smt=False,
     mpn="Wafer Header VH 3.96mm 7P Siku 90° (B+, GND, ACC, IG1, IG2, START, SEIN)",
     desc="Soket Arus Besar Power, Ignition & Sein (Standar Warna OEM)")

part("J_CL", "Connector_Generic:Conn_01x06", "XH2.54-6P CL", FP_XH6_RA,
     {
         "1": "CL_UL_NC",     # ORANYE       (UNLOCK NC)
         "2": "CL_UL_COM",    # PUTIH        (UNLOCK COM)
         "3": "CL_UL_NO",     # KUNING       (UNLOCK NO)
         "4": "CL_LK_NC",     # ORANYE/HITAM (LOCK NC)
         "5": "CL_LK_COM",    # PUTIH/HITAM  (LOCK COM)
         "6": "CL_LK_NO",     # KUNING/HITAM (LOCK NO)
     },
     pcb=(40.0, 58.6, 0), sch=(350.52, 175.26), side="top", smt=False,
     mpn="Wafer Header JST-XH 2.54mm 6P Siku 90° (Central Lock Universal 6-Wire)",
     desc="Soket Central Lock Universal 6-Kabel (Support Semua Tipe Mobil)")

part("J_SENS", "Connector_Generic:Conn_01x06", "XH2.54-6P SENS", FP_XH6_RA,
     {
         "1": "REM_IN",        # ORANYE      (Switch Rem Kaki +12V)
         "2": "DOOR_IN",       # BIRU        (Switch Pintu GND / Kap Mesin via Dioda)
         "3": "HBK_IN_EXT",    # UNGU        (Switch Rem Tangan / Netral GND)
         "4": "BUZZER_OUT",    # PINK        (+12V Sirine / Buzzer)
         "5": "IMMO_CUT_OUT",  # ABU-ABU     (IMMO_CUT -: Driver Relay Eksternal NO Fuel Pump/ECU)
         "6": "IGN_SENSE_IN",  # HIJAU/PUTIH (IGN_SENSE +12V: Deteksi Jumper Paksa IG1)
     },
     pcb=(59.2, 58.6, 0), sch=(30.48, 101.60), side="top", smt=False,
     mpn="Wafer Header JST-XH 2.54mm 6P Siku 90° (REM, PNT, HBK, +BZ, IMMO_CUT, IGN_SENSE)",
     desc="Soket Sensor Rem, Pintu, Rem Tangan, Sirine, Gembok 2 IMMO_CUT & IGN_SENSE")

part("J_BTN", "Connector_Generic:Conn_01x03", "XH2.54-3P BTN", FP_XH3_RA,
     {
         "1": "BTN_IN",       # KUNING (Signal Tombol Start-Stop)
         "2": "+5V",          # MERAH  (+5V LED Tombol)
         "3": "GND",          # HITAM  (GND Tombol)
     },
     pcb=(78.3, 58.6, 0), sch=(30.48, 144.78), side="top", smt=False,
     mpn="Wafer Header JST-XH 2.54mm 3P Siku 90° (Tombol Push Start-Stop)",
     desc="Soket Terpisah Tombol Push Start-Stop Engine 3-Pin")

# ===========================================================================
# 2. BOTTOM SIDE (1-Side PCBA JLCPCB — Faces UP when Box X3 Lid is Opened!)
# ===========================================================================
# --- Tactile RESET Button SMD (Accessible immediately when opening Box X3 lid!) ---
part("SW1", "Switch:SW_Push", "RESET (SMD)", FP_TACT_SMD,
     {"1": "RESET_BTN", "2": "GND"},
     pcb=(80.5, 46.5, 0), sch=(25.40, 279.40), side="bot", lcsc="C42416254",
     mpn="SHOU HAN SH-6X6X5H-TP (Tactile Switch SMD 6x6x5.0mm Gull-Wing, PTS645 footprint)",
     desc="Tombol Reset Wi-Fi / Setup AP (Sisi SMD, akses langsung saat tutup box dibuka)")

# --- Input Protection (F1, D2, D1) under J_PWR plastic body (Y = 64.0, 100% THT-free!) ---
part("F1", "Device:Fuse", "2A 2410", FP_FUSE2410,
     {"1": "B_PLUS", "2": "+12V_F"},
     pcb=(16.0, 64.0, 0), sch=(48.26, 43.18), side="bot", lcsc="C5220732")
part("D2", "Device:D", "SS310", FP_SMA,
     {"1": "+12V", "2": "+12V_F"},
     pcb=(24.5, 64.0, 0), sch=(63.50, 43.18), side="bot", lcsc="C7420364",
     mpn="SS310 (Schottky 3A 100V SMA)", desc="Dioda anti aki terbalik rating 100V")
part("D1", "Device:D_Zener", "SMBJ18A", FP_SMB,
     {"1": "+12V", "2": "GND"},
     pcb=(33.0, 64.0, 0), sch=(78.74, 53.34), side="bot", lcsc="C2443378",
     mpn="TSC SMBJ18A (TVS 18V 600W Unidirectional SMB)", desc="TVS proteksi lonjakan tegangan aki / load-dump")

# --- Buck TI LMR14020SDDA (HSOIC-8 PowerPAD, 4-40V -> 5.30V -> D7 -> ~4.98V, 2A, Iq 40uA — identik Motor V4.0!) ---
part("U2", "Sarama:LMR14020SDDA", "LMR14020SDDA", FP_SOP8_EP,
     {"1": "BUCK_BOOT", "2": "+12V", "3": "+12V", "4": "BUCK_RT",
      "5": "BUCK_FB", "6": "BUCK_SS", "7": "GND", "8": "BUCK_SW", "9": "GND"},
     pcb=(26.0, 9.0, 0), sch=(127.00, 45.72), side="bot", lcsc="C187824",
     mpn="TI LMR14020SDDAR / LMR14020SDDA (HSOIC-8 PowerPAD, Marking DB2SP, 4-40V 2A Iq 40uA)",
     desc="Buck converter ultra-hemat 40V-rated Iq 40uA identik PCB Motor V4.0")
part("C2", "Device:C", "10uF/50V", FP_C1206,
     {"1": "+12V", "2": "GND"},
     pcb=(19.5, 7.7, 0), sch=(104.14, 53.34), side="bot", lcsc="C13585",
     mpn="10uF 50V X7R/X5R 1206 MLCC", desc="Kapasitor input 50V aman terhadap clamping SMBJ18A (~29.2V)")
part("C2B", "Device:C", "100nF", FP_C0805,
     {"1": "+12V", "2": "GND"},
     pcb=(19.5, 10.3, 0), sch=(111.76, 53.34), side="bot", lcsc="C49678")
part("D9", "Device:D", "SS310", FP_SMA,
     {"1": "BUCK_SW", "2": "GND"},
     pcb=(34.5, 9.0, 0), sch=(142.24, 53.34), side="bot", lcsc="C7420364",
     mpn="SS310 (Schottky 3A 100V SMA)", desc="Catch diode 100V Buck LMR14020SDDA (identik D2 & PCB Motor V4.0)")
part("L1", "Device:L", "10uH 3A", FP_IND_7X6,
     {"1": "BUCK_SW", "2": "+5V_BUCK"},
     pcb=(45.9, 9.2, 0), sch=(152.40, 45.72), side="bot", lcsc="C436542",
     mpn="10uH 3A SMD Shielded Inductor 7.3x6.6mm (SRP7028A / CD75)",
     desc="Induktor daya 10uH 3A SMD identik PCB Motor V4.0 (optimal 490 kHz)")
part("C8", "Device:C", "100nF", FP_C0805,
     {"1": "BUCK_BOOT", "2": "BUCK_SW"},
     pcb=(26.0, 18.0, 0), sch=(142.24, 40.64), side="bot", lcsc="C49678",
     desc="Kapasitor bootstrap LMR14020SDDA (BOOT-SW)")
part("C9", "Device:C", "10nF", FP_C0805,
     {"1": "BUCK_SS", "2": "GND"},
     pcb=(18.0, 21.0, 0), sch=(111.76, 63.50), side="bot", lcsc="C1710",
     mpn="10nF 50V X7R 0805 (JLCPCB Basic)", desc="Kapasitor soft-start LMR14020SDDA (t_SS ~2.5 ms)")
part("R11", "Device:R", "51k", FP_R0805,
     {"1": "BUCK_RT", "2": "GND"},
     pcb=(14.0, 18.0, 0), sch=(104.14, 63.50), side="bot", lcsc="C17737",
     mpn="51k 1% 0805 (UNI-ROYAL)", desc="Resistor frekuensi switching LMR14020SDDA (fSW ~490 kHz)")
part("R12", "Device:R", "91k", FP_R0805,
     {"1": "+5V_BUCK", "2": "BUCK_FB"},
     pcb=(34.5, 4.9, 0), sch=(162.56, 60.96), side="bot", lcsc="C17866",
     mpn="91k 1% 0805 (UNI-ROYAL)", desc="Feedback atas LMR14020SDDA (91k/15k -> 5.30V -> ~4.98V setelah D7)")
part("R13", "Device:R", "15k", FP_R0805,
     {"1": "BUCK_FB", "2": "GND"},
     pcb=(31.1, 4.9, 180), sch=(172.72, 60.96), side="bot", lcsc="C17475",
     mpn="15k 1% 0805 (UNI-ROYAL 0805W8F1502T5E, JLCPCB Basic)", desc="Feedback bawah LMR14020SDDA (VFB=0.75V -> 5.30V)")
part("C3A", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V_BUCK", "2": "GND"},
     pcb=(53.5, 9.0, 0), sch=(162.56, 45.72), side="bot", lcsc="C45783")
part("C3B", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V_BUCK", "2": "GND"},
     pcb=(54.0, 18.0, 0), sch=(170.18, 45.72), side="bot", lcsc="C45783",
     desc="Kapasitor output paralel LMR14020SDDA (anti kering)")
part("D7", "Device:D", "SS34", FP_SMA,
     {"1": "+5V", "2": "+5V_BUCK"},
     pcb=(60.0, 9.0, 0), sch=(185.42, 43.18), side="bot", lcsc="C8678")
part("C3C", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V", "2": "GND"},
     pcb=(66.5, 7.7, 0), sch=(198.12, 53.34), side="bot", lcsc="C45783")
part("C4", "Device:C", "100nF", FP_C0805,
     {"1": "+5V", "2": "GND"},
     pcb=(66.5, 10.3, 0), sch=(205.74, 53.34), side="bot", lcsc="C49678")

# --- Power LED (Visible immediately when opening Box X3 lid!) ---
part("R1", "Device:R", "10k", FP_R0805,
     {"1": "+5V", "2": "LED_PWR"},
     pcb=(69.5, 34.0, 0), sch=(226.06, 48.26), side="bot", lcsc="C17414")
part("D3", "Device:LED", "HIJAU PWR", FP_LED0805,
     {"1": "GND", "2": "LED_PWR"},
     pcb=(69.5, 37.0, 0), sch=(226.06, 60.96), side="bot", lcsc="C2297")

# --- 8-Relay Driver Chain: U3A (74HC595D) + U3B (ULN2803A) in Wide Open Corridor Y = 43.5 ---
part("U3A", "74xx:74HC595", "74HC595D", FP_SOIC16,
     {
         "1":  "DRV_ACC",      # QB -> K2 ACC
         "2":  "DRV_STARTER",  # QC -> K3 START
         "3":  "DRV_UNLOCK",   # QD -> K4 UNLOCK
         "4":  "DRV_LOCK",     # QE -> K5 LOCK
         "5":  "DRV_BUZZER",   # QF -> K6 SIRINE
         "6":  "DRV_SEIN",     # QG -> K7 SEIN
         "7":  "DRV_IG2",      # QH -> K8 IG2/AC
         "8":  "GND",          # GND
         "9":  "NC",           # QH'
         "10": "+3V3",         # /MR (inactive; boot-safe gating handled cleanly by /OE Schmitt delay)
         "11": "SR_CLK",       # SHCP (GPIO8 + 10k pull-up)
         "12": "SR_LATCH",     # STCP (GPIO7 + 10k pull-down)
         "13": "SR_OE",        # /OE (HIGH ~480ms at power-up via U9 SN74LVC1G14 -> 0 relay glitch!)
         "14": "SR_DATA",      # DS   (GPIO2 + 10k pull-up)
         "15": "DRV_KONTAK",   # QA -> K1 ON/IG1
         "16": "+3V3",         # VCC
     },
     pcb=(54.0, 42.3, 90), sch=(193.04, 129.54), side="bot", lcsc="C5947",
     mpn="74HC595D (SOIC-16, 8-Bit Shift Register)")

part("U3B", "Transistor_Array:ULN2803A", "ULN2803A", FP_SOIC18W,
     {
         # Urutan kanal dipilih agar jalur U3A -> U3B -> relay tidak saling silang (kanal ULN identik, firmware tidak berubah)
         "1": "DRV_SEIN", "2": "DRV_STARTER", "3": "DRV_IG2", "4": "DRV_BUZZER",
         "5": "DRV_LOCK", "6": "DRV_UNLOCK", "7": "DRV_KONTAK", "8": "DRV_ACC",
         "9": "GND", "10": "+12V",
         "11": "K_ACC_L", "12": "K_KONTAK_L", "13": "K_UNLOCK_L", "14": "K_LOCK_L",
         "15": "K_BUZZER_L", "16": "K_IG2_L", "17": "K_STARTER_L", "18": "K_SEIN_L",
     },
     pcb=(35.5, 42.3, 90), sch=(226.06, 129.54), side="bot", lcsc="C110443",
     mpn="ULN2803AG (SOIC-18W, 8-Ch 500mA Darlington Relay Driver)")

# 74HC595 Decoupling, Boot-Safe /OE Delay (U9 SN74LVC1G14 + R31 47k + C14 22uF + D17 1N4148W), & Strapping Pull-Ups
part("C13", "Device:C", "100nF", FP_C0805,
     {"1": "+3V3", "2": "GND"},
     pcb=(62.5, 41.5, 0), sch=(193.04, 104.14), side="bot", lcsc="C49678")
part("R31", "Device:R", "47k", FP_R0805,
     {"1": "+3V3", "2": "SR_OE_RC"},
     pcb=(62.5, 44.0, 0), sch=(180.34, 114.30), side="bot", lcsc="C17713",
     desc="Resistor delay /OE 74HC595 (47k x 22uF kompensasi derating DC bias C14 X5R -> tahan Hi-Z ~500-650ms saat ESP32 boot)")
part("C14", "Device:C", "22uF/25V", FP_C0805,
     {"1": "SR_OE_RC", "2": "GND"},
     pcb=(62.5, 46.5, 0), sch=(180.34, 121.92), side="bot", lcsc="C45783",
     desc="Kapasitor timing delay /OE 74HC595 (anti klik relay saat power-up)")
part("D17", "Device:D", "1N4148W", FP_SOD123,
     {"1": "+3V3", "2": "SR_OE_RC"},
     pcb=(51.8, 48.4, 0), sch=(167.64, 114.30), side="bot", lcsc="C81598",
     mpn="1N4148W (SOD-123, JLCPCB Basic)",
     desc="Dioda fast-discharge C14 saat +3V3 turun/brownout agar delay /OE selalu reset penuh")
part("U9", "Sarama:SN74LVC1G14", "SN74LVC1G14DBVR", FP_SOT23_5,
     {"1": "NC", "2": "SR_OE_RC", "3": "GND", "4": "SR_OE", "5": "+3V3"},
     pcb=(57.2, 48.4, 0), sch=(167.64, 124.46), side="bot", lcsc="C7835",
     mpn="TI SN74LVC1G14DBVR (Single Schmitt-Trigger Inverter SOT-23-5)",
     desc="Inverter Schmitt-trigger pembentuk pulsa /OE 74HC595 tajam (<5ns) 0-glitch saat boot")
part("R23", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "SR_DATA"},
     pcb=(80.5, 16.0, 0), sch=(180.34, 134.62), side="bot", lcsc="C17414",
     desc="Strapping pull-up GPIO2 (HIGH at boot)")
part("R24", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "SR_CLK"},
     pcb=(80.5, 19.0, 0), sch=(180.34, 142.24), side="bot", lcsc="C17414",
     desc="Strapping pull-up GPIO8 (HIGH at boot)")
part("R32", "Device:R", "10k", FP_R0805,
     {"1": "SR_LATCH", "2": "GND"},
     pcb=(80.5, 22.0, 0), sch=(180.34, 149.86), side="bot", lcsc="C17414",
     desc="Pull-down GPIO7 (STCP latch stable at boot)")

# --- Gembok 2 IMMO_CUT (-) Driver (Q1 AO3422 55V + R33 10k + PTC1 500mA/30V + D11 M7 Flyback) ---
part("Q1", "Device:Q_NMOS_GSD", "AO3422", FP_SOT23,
     {"1": "IMMO_DRV", "2": "GND", "3": "IMMO_DRAIN"},
     pcb=(68.5, 43.5, 0), sch=(215.90, 213.36), side="bot", lcsc="C37130",
     mpn="AOS AO3422 (SOT-23 N-MOSFET 55V 2.1A Logic-Level)", desc="Driver Gembok 2 IMMO_CUT (-) Relay Eksternal NO Fuel Pump/ECU (rating 55V aman load-dump)")
part("R33", "Device:R", "10k", FP_R0805,
     {"1": "IMMO_DRV", "2": "GND"},
     pcb=(68.5, 47.5, 0), sch=(203.20, 213.36), side="bot", lcsc="C17414",
     desc="Pull-down Gate Q1 (0-glitch OFF saat boot)")
part("PTC1", "Device:Polyfuse", "500mA 30V 1206", FP_PTC1206,
     {"1": "IMMO_DRAIN", "2": "IMMO_CUT_OUT"},
     pcb=(64.0, 49.2, 0), sch=(222.25, 213.36), side="bot", lcsc="C883126",
     mpn="BHFUSE BSMD1206-050-30V (PTC 500mA Hold 30V 1206)", desc="Proteksi arus lebih / korslet +12V pada jalur IMMO_CUT (500mA hold aman untuk koil relay otomotif 150-200mA)")
part("D11", "Device:D", "M7", FP_SMA,
     {"1": "+12V", "2": "IMMO_CUT_OUT"},
     pcb=(64.0, 52.5, 0), sch=(228.60, 213.36), side="bot", lcsc="C95872",
     desc="Flyback diode proteksi koil Relay Eksternal NO IMMO_CUT")

# --- Deteksi Jumper Paksa IGN_SENSE (+12V -> U8 PC817SC -> GPIO21 Active-LOW) ---
part("U8", "Isolator:PC817", "PC817SC", FP_OPTO_SMD,
     {"1": "IGN_LED_A", "2": "GND", "3": "GND", "4": "IGN_SENS"},
     pcb=(18.0, 40.0, 0), sch=(215.90, 241.30), side="bot", lcsc="C20612450",
     mpn="Sharp/Everlight PC817SC (SMDIP-4 W9.53mm Optocoupler)", desc="Isolasi Optocoupler Deteksi Jumper +12V IG1")
part("D13", "Device:D", "M7", FP_SMA,
     {"1": "IGN_PROT", "2": "IGN_SENSE_IN"},
     pcb=(12.0, 50.0, 0), sch=(195.58, 238.76), side="bot", lcsc="C95872",
     desc="Dioda anti-reverse seri input IGN_SENSE (+12V)")
part("R37", "Device:R", "2k2", FP_R0805,
     {"1": "IGN_PROT", "2": "IGN_LED_A"},
     pcb=(19.5, 50.0, 0), sch=(205.74, 238.76), side="bot", lcsc="C17520",
     desc="Resistor pembatas arus LED optocoupler IGN_SENSE (~4.6mA @12V)")
part("R38", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "IGN_SENS"},
     pcb=(80.5, 33.0, 0), sch=(228.60, 238.76), side="bot", lcsc="C17414",
     desc="Pull-up +3V3 output optocoupler IGN_SENSE (GPIO21)")
part("C17", "Device:C", "100nF", FP_C0805,
     {"1": "IGN_SENS", "2": "GND"},
     pcb=(80.5, 35.6, 0), sch=(236.22, 246.38), side="bot", lcsc="C49678",
     desc="Filter noise optocoupler IGN_SENSE")

# --- Sensor Voltase Aki VBAT (220k / 33k + 100nF + D14 BAT54S -> GPIO0 ADC1_CH0, only 0.05mA standby, identik Motor V4.0!) ---
part("R35", "Device:R", "220k", FP_R0805,
     {"1": "+12V", "2": "VBAT_ADC"},
     pcb=(80.5, 25.0, 0), sch=(104.14, 114.30), side="bot", lcsc="C17556",
     desc="Pembagi tegangan atas VBAT (220k, hemat daya 0.05mA, tanpa clipping ADC hingga 18V)")
part("R36", "Device:R", "33k", FP_R0805,
     {"1": "VBAT_ADC", "2": "GND"},
     pcb=(80.5, 27.6, 0), sch=(104.14, 124.46), side="bot", lcsc="C17633",
     desc="Pembagi tegangan bawah VBAT (33k -> 15.0V = 1.96V ADC, 16.0V = 2.09V ADC)")
part("C15", "Device:C", "100nF", FP_C0805,
     {"1": "VBAT_ADC", "2": "GND"},
     pcb=(80.5, 30.2, 0), sch=(114.30, 124.46), side="bot", lcsc="C49678",
     desc="Filter noise ADC sensor VBAT")
part("D14", "Device:D_Schottky_Dual_Series_AKC", "BAT54S", FP_SOT23,
     {"1": "GND", "2": "+3V3", "3": "VBAT_ADC"},
     pcb=(76.5, 32.0, 0), sch=(121.92, 124.46), side="bot", lcsc="C7420333",
     mpn="BAT54S (Dual Series Schottky 30V 200mA SOT-23)",
     desc="Klem proteksi overvoltage/ESD pin ADC GPIO0 (<=3.55V saat load-dump 29.2V)")

# --- 3x Optocoupler PC817SC SMD (U4 REM, U5 PINTU, U7 HBK) under bottom connector bodies (Y = 64.0) ---
part("U4", "Isolator:PC817", "PC817SC", FP_OPTO_SMD,
     {"1": "REM_LED_A", "2": "GND", "3": "GND", "4": "REM_RAW"},
     pcb=(44.5, 64.0, 0), sch=(73.66, 86.36), side="bot", lcsc="C20612450",
     mpn="Sharp/Everlight PC817SC (SMDIP-4 W9.53mm Optocoupler)", desc="Isolasi Optocoupler Switch Rem (+12V)")
part("D8", "Device:D", "M7", FP_SMA,
     {"1": "REM_PROT", "2": "REM_IN"},
     pcb=(44.5, 52.5, 0), sch=(53.34, 83.82), side="bot", lcsc="C95872",
     desc="Dioda anti-reverse seri input Rem (+12V)")
part("R16", "Device:R", "2k2", FP_R0805,
     {"1": "REM_PROT", "2": "REM_LED_A"},
     pcb=(38.5, 52.0, 0), sch=(63.50, 83.82), side="bot", lcsc="C17520",
     desc="Resistor pembatas arus LED optocoupler Rem (~4.6mA @12V)")
part("R17", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "REM_RAW"},
     pcb=(38.5, 54.6, 0), sch=(86.36, 83.82), side="bot", lcsc="C17414")
part("R18", "Device:R", "1k", FP_R0805,
     {"1": "REM_RAW", "2": "REM_SENS"},
     pcb=(49.8, 52.0, 0), sch=(93.98, 86.36), side="bot", lcsc="C17513")
part("C11", "Device:C", "100nF", FP_C0805,
     {"1": "REM_SENS", "2": "GND"},
     pcb=(49.8, 54.6, 0), sch=(101.60, 93.98), side="bot", lcsc="C49678")

part("U5", "Isolator:PC817", "PC817SC", FP_OPTO_SMD,
     {"1": "DOOR_LED_A", "2": "DOOR_IN", "3": "GND", "4": "DOOR_RAW"},
     pcb=(57.5, 64.0, 0), sch=(73.66, 114.30), side="bot", lcsc="C20612450",
     mpn="Sharp/Everlight PC817SC (SMDIP-4 W9.53mm Optocoupler)", desc="Isolasi Optocoupler Switch Pintu (GND)")
part("D15", "Device:D", "1N4148W", FP_SOD123,
     {"1": "DOOR_LED_A", "2": "DOOR_IN"},
     pcb=(56.5, 58.0, 90), sch=(66.04, 121.92), side="bot", lcsc="C81598",
     mpn="1N4148W (SOD-123, JLCPCB Basic)", desc="Dioda anti-reverse paralel LED optocoupler U5 PINTU")
part("R25", "Device:R", "3k3", FP_R0805,
     {"1": "+12V", "2": "DOOR_LED_A"},
     pcb=(57.8, 52.0, 0), sch=(58.42, 111.76), side="bot", lcsc="C294703",
     mpn="3.3k 1% 0805 (UNI-ROYAL)")
part("R26", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "DOOR_RAW"},
     pcb=(53.8, 54.6, 0), sch=(86.36, 111.76), side="bot", lcsc="C17414")
part("R27", "Device:R", "1k", FP_R0805,
     {"1": "DOOR_RAW", "2": "DOOR_SENS"},
     pcb=(53.8, 52.0, 0), sch=(93.98, 114.30), side="bot", lcsc="C17513")
part("C12", "Device:C", "100nF", FP_C0805,
     {"1": "DOOR_SENS", "2": "GND"},
     pcb=(57.8, 54.6, 0), sch=(101.60, 121.92), side="bot", lcsc="C49678")

part("U7", "Isolator:PC817", "PC817SC", FP_OPTO_SMD,
     {"1": "HBK_LED_A", "2": "HBK_IN_EXT", "3": "GND", "4": "HBK_RAW"},
     pcb=(70.5, 64.0, 0), sch=(73.66, 139.70), side="bot", lcsc="C20612450",
     mpn="Sharp/Everlight PC817SC (SMDIP-4 W9.53mm Optocoupler)", desc="Isolasi Optocoupler Rem Tangan / Netral (GND, Low-Power 0.8mA)")
part("D16", "Device:D", "1N4148W", FP_SOD123,
     {"1": "HBK_LED_A", "2": "HBK_IN_EXT"},
     pcb=(70.5, 56.0, 0), sch=(66.04, 147.32), side="bot", lcsc="C81598",
     mpn="1N4148W (SOD-123, JLCPCB Basic)", desc="Dioda anti-reverse paralel LED optocoupler U7 HBK (aman jika salah sambung +12V)")
part("R28", "Device:R", "2k2", FP_R0805,
     {"1": "+5V", "2": "HBK_LED_A"},
     pcb=(46.0, 27.2, 0), sch=(58.42, 137.16), side="bot", lcsc="C17520",
     desc="Resistor LED optocoupler HBK (~1.73mA @5V, >2x margin saturasi aman di kabin panas 70-85C)")
part("R29", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "HBK_RAW"},
     pcb=(46.0, 29.8, 0), sch=(86.36, 137.16), side="bot", lcsc="C17414")
part("R30", "Device:R", "1k", FP_R0805,
     {"1": "HBK_RAW", "2": "HBK_IN"},
     pcb=(59.0, 27.2, 0), sch=(93.98, 139.70), side="bot", lcsc="C17513")
part("C16", "Device:C", "100nF", FP_C0805,
     {"1": "HBK_IN", "2": "GND"},
     pcb=(59.0, 29.8, 0), sch=(101.60, 147.32), side="bot", lcsc="C49678")

# --- Tombol Start-Stop Protection (D5, R4, R5, C5 — Active-LOW ke GND, blokir +12V eksternal) ---
part("D5", "Device:D", "M7", FP_SMA,
     {"1": "BTN_IN", "2": "BTN_PROT"},
     pcb=(81.5, 64.0, 90), sch=(48.26, 152.40), side="bot", lcsc="C95872",
     desc="Dioda isolasi Active-LOW tombol Push Start-Stop (blokir tegangan tinggi)")
part("R4", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "BTN_PROT"},
     pcb=(88.0, 50.0, 0), sch=(60.96, 144.78), side="bot", lcsc="C17414")
part("R5", "Device:R", "1k", FP_R0805,
     {"1": "BTN_PROT", "2": "BTN_SENS"},
     pcb=(88.0, 52.6, 0), sch=(68.58, 152.40), side="bot", lcsc="C17513")
part("C5", "Device:C", "100nF", FP_C0805,
     {"1": "BTN_SENS", "2": "GND"},
     pcb=(88.0, 55.2, 0), sch=(78.74, 160.02), side="bot", lcsc="C49678")

# --- RF 433MHz Level-Shifter & RC Filter (R14 2k2 / R15 3k3 -> 3.00V @5V, C10) in Relay Row 2 center corridor ---
part("R14", "Device:R", "2k2", FP_R0805,
     {"1": "RF_IN", "2": "RF_DATA"},
     pcb=(19.5, 26.2, 0), sch=(48.26, 218.44), side="bot", lcsc="C17520")
part("R15", "Device:R", "3k3", FP_R0805,
     {"1": "RF_DATA", "2": "GND"},
     pcb=(19.5, 28.8, 0), sch=(58.42, 226.06), side="bot", lcsc="C294703",
     mpn="3.3k 1% 0805 (UNI-ROYAL)")
part("C10", "Device:C", "1nF", FP_C0805,
     {"1": "RF_DATA", "2": "GND"},
     pcb=(32.7, 27.2, 0), sch=(68.58, 226.06), side="bot", lcsc="C46653",
     mpn="Samsung CL21B102KBCNNNC (1nF 50V X7R 0805, JLCPCB Basic)")

# --- SW-420 Filter (R2, C6) ---
part("R2", "Device:R", "1k", FP_R0805,
     {"1": "VIB_RAW", "2": "VIB_IN"},
     pcb=(64.0, 36.5, 0), sch=(48.26, 254.00), side="bot", lcsc="C17513")
part("C6", "Device:C", "100nF", FP_C0805,
     {"1": "VIB_IN", "2": "GND"},
     pcb=(64.0, 39.0, 0), sch=(58.42, 261.62), side="bot", lcsc="C49678")

# Netclasses. Arus besar TIDAK mengandalkan lebar kelas ini: tembaga utamanya ada di POWER_WIRES + POWER_ZONES di bawah.
NETCLASSES = [
    ("POWER_HIGH", 1.20, 0.22, ["B_PLUS", "KONTAK_OUT", "ACC_OUT", "IG2_OUT", "STARTER_OUT", "SEIN_OUT"]),
    ("POWER_AUX", 0.80, 0.20, [
        "BUZZER_OUT", "CL_UL_NC", "CL_UL_COM", "CL_UL_NO", "CL_LK_NC", "CL_LK_COM", "CL_LK_NO",
    ]),
    ("POWER_MED",  0.55, 0.18, [
        "+12V", "+12V_F", "BUCK_SW", "+5V_BUCK", "+5V", "IMMO_CUT_OUT", "IMMO_DRAIN",
    ]),
]

# ===========================================================================
# 3. TEMBAGA ARUS BESAR (sisi Top/F.Cu, tidak saling menyilang)
#    B+ : J_PWR.1 -> sisi kiri -> tepi atas -> turun ke COM tiap relay.
#    Keluaran: NO relay -> turun di sebelah kanan COM -> J_PWR, urutannya sama dengan urutan pin.
# ===========================================================================
_BUS = 1.62
POWER_WIRES = [
    ("B_PLUS", "F", 2.6, [(10.3, 54.4), (9.2, 51.5), (9.2, 9.5), (10.6, 5.0), (11.0, 3.2)]),
    ("B_PLUS", "F", 2.1, [(11.0, 3.2), (12.4, _BUS), (57.9, _BUS)]),
    ("B_PLUS", "F", 2.0, [(9.2, 19.4), (17.0, 19.4), (19.5, 16.87)]),
] + [
    ("B_PLUS", "F", 2.4, [(cx - 1.2, _BUS), (cx - 1.2, 15.0), (cx, 16.87)]) for cx in (19.5, 32.7, 45.9, 59.1)
] + [
    ("B_PLUS", "F", 2.4, [(cx, 16.87), (cx - 0.2, 20.0), (cx - 0.2, 32.5), (cx, 34.87)]) for cx in (45.9, 59.1)
] + [
    ("ACC_OUT", "F", 2.0, [(24.5, 4.13), (22.05, 6.6), (22.05, 35.7), (20.45, 37.4), (18.22, 39.6), (18.22, 54.4)]),
    ("KONTAK_OUT", "F", 2.0, [(37.7, 4.13), (35.2, 6.6), (35.2, 39.0), (34.3, 39.9), (23.3, 39.9), (22.18, 41.0), (22.18, 54.4)]),
    ("IG2_OUT", "F", 2.0, [(50.9, 4.13), (48.4, 6.6), (48.4, 41.9), (47.5, 42.8), (27.3, 42.8), (26.14, 44.0), (26.14, 54.4)]),
    ("STARTER_OUT", "F", 2.0, [(64.1, 4.13), (61.6, 6.6), (61.6, 44.8), (60.7, 45.7), (31.3, 45.7), (30.10, 46.9), (30.10, 54.4)]),
    ("SEIN_OUT", "F", 2.0, [(64.1, 22.13), (66.6, 24.6), (66.6, 47.7), (65.7, 48.6), (35.2, 48.6), (34.06, 49.8), (34.06, 54.4)]),
]


def _out(cx, y2):
    """Bidang keluaran satu relay: pad NO, lorong kanan COM, lalu turun sampai y2."""
    return [(cx + 1.0, 5.0), (cx + 3.0, 2.95), (cx + 6.6, 2.95), (cx + 6.6, 12.9), (cx + 3.75, 13.2), (cx + 3.75, 18.2),
            (cx + 6.6, 18.6), (cx + 6.6, y2), (cx + 1.0, y2), (cx + 1.0, 18.4), (cx + 1.3, 17.0), (cx + 0.7, 13.5), (cx + 0.7, 5.0)]


# (net, sisi, poligon). Poligon satu net digabung; pad/jalur net lain otomatis diberi jarak oleh pengisi zona.
# Lebar maksimum (mm) penebalan otomatis per ruas setelah autoroute.
WIDEN = {"BUZZER_OUT": 1.6, "CL_UL_NC": 1.4, "CL_UL_COM": 1.4, "CL_UL_NO": 1.4, "CL_LK_NC": 1.4, "CL_LK_COM": 1.4, "CL_LK_NO": 1.4, "+12V": 0.8}

POWER_ZONES = [
    ("ACC_OUT", "F", _out(19.5, 34.0)),
    ("ACC_OUT", "F", [(20.4, 33.0), (26.0, 33.0), (24.6, 36.0), (20.2, 40.5), (20.2, 56.6), (16.3, 56.6), (16.3, 39.0), (19.0, 36.2)]),
    ("KONTAK_OUT", "F", _out(32.7, 37.0)),
    ("KONTAK_OUT", "F", [(39.2, 36.0), (39.2, 41.2), (24.05, 41.2), (24.05, 56.6), (20.4, 56.6), (20.4, 40.6), (24.7, 36.3)]),
    ("IG2_OUT", "F", _out(45.9, 42.0)),
    ("IG2_OUT", "F", [(52.4, 36.0), (52.4, 44.1), (28.0, 44.1), (28.0, 56.6), (24.3, 56.6), (24.3, 41.4), (46.9, 41.4)]),
    ("STARTER_OUT", "F", _out(59.1, 20.9)),
    ("STARTER_OUT", "F", [(60.1, 18.4), (62.85, 18.4), (62.85, 23.6), (64.7, 23.6), (64.7, 47.0), (31.95, 47.0), (31.95, 56.6), (28.25, 56.6),
                          (28.25, 44.3), (60.1, 44.3)]),
    ("SEIN_OUT", "F", [(62.9, 20.9), (65.4, 20.9), (69.3, 24.0), (69.3, 50.4), (36.1, 50.4), (36.1, 56.6), (32.2, 56.6), (32.2, 47.2),
                       (64.9, 47.2), (64.9, 23.4), (62.9, 23.4)]),
    ("B_PLUS", "FB", [(6.9, 9.4), (9.9, 4.0), (12.0, 0.45), (59.9, 0.45), (59.9, 2.75), (13.1, 2.75), (13.1, 21.2), (11.9, 26.0), (11.9, 56.6),
                      (8.4, 56.6), (6.9, 52.0)]),
] + [
    ("B_PLUS", "F", [(cx - 6.6, 0.45), (cx + 0.6, 0.45), (cx + 0.6, 13.6), (cx + 1.2, 16.8), (cx + 0.8, 18.3), (cx + 0.8, 20.8), (cx - 6.6, 20.8)])
    for cx in (19.5, 32.7, 45.9, 59.1)
] + [
    ("B_PLUS", "F", [(cx - 6.6, 18.2), (cx + 0.8, 18.2), (cx + 0.8, 33.4), (cx + 1.2, 35.0), (cx + 0.8, 36.6), (cx - 6.6, 36.6)])
    for cx in (45.9, 59.1)
]
