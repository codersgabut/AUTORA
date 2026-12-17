"""
Sarama Smart Key PCB V3.1-X1-ECO (Box Hitam X1 — 70.0 x 45.0 mm, Hemat Aki + Sensor Getar On-Board).
Single source of truth untuk skematik, PCB, BOM, dan JLCPCB 1-Side Bottom SMT PCBA.

Peningkatan Utama V3.1-X1-ECO:
  1. Step-Down Synchronous Ultra-Low-Iq On-Board: TI TPS54302DDCR (SOT-23-6, 4.5-28V, 3A, Iq=45uA,
     Eco-Mode, Spread-Spectrum) + Induktor Shielded 10uH (tinggi 3.0mm) di sisi Bottom -> efisiensi
     beban ringan ~86% (hemat ~1.5-2.5 mA di aki vs MP1584), kolong WeMos 100% kosong & bebas short!
  2. Sensor Getar On-Board Ultra-Hemat (~66 uA = 60x lebih hemat dari modul HW-072!):
     Kapsul SW-420 berdiri di Top (Ø 4.7x12mm < 13.9mm relay) + Komparator Nanopower Push-Pull
     TI TLV7031DBVR (SOT-23-5, 315 nA!, histeresis internal) + Trimpot SMD 100k Bourns TC33X +
     LED indikator getar D8 (0 mA saat diam, berkedip hijau saat bergetar).
  3. LED Indikator Daya D3 Hemat Ekstrem: R1 = 10k (~0.2 mA) + Solder Jumper SJ1 (bisa diputus 0 mA!).
  4. Rekomendasi Receiver RF 433 MHz: SRX882 (~2.5 mA @ 5V, pinout JP1 identik RXB6).
  5. Perbaikan kritis U5 (OK-BEEP) emitter-follower & R8 pull-down GND + U3 pin 7 ke GND.

Arsitektur 2-Sisi Cerdas (Tetap 1-Side Bottom SMT Murah di JLCPCB PCBA!):
  - SISI ATAS (Top / F.Cu — 20 bagian THT/modul/pad kabel):
      * 6x Relay otomotif HKE CMA51H-S-DC12V-C formasi huruf U (4 atas + 1 kiri + 1 kanan)
      * WeMos D1 Mini horizontal di tengah-bawah (kolong kosong & zona antena WiFi bebas tembaga!)
      * Elko bulk C1 (330uF/35V radial Ø8x11.5mm < 13.9mm relay)
      * Kapsul sensor getar SW2 (SW-420 berdiri Ø4.7x12mm < 13.9mm relay)
      * 14 pad kabel motor ringkas (jalur B+ 15A terhubung internal ke K1/K5/K6) + JP1 (RF433)
  - SISI BAWAH (Bottom / B.Cu — 100% SMD tipis <= 3.5 mm):
      * Proteksi otomotif: F1 Fuse 2410 2A -> D2 SS310 (100V) -> D1 SMBJ15A -> U2 TPS54302 + L1 10uH -> D7 SS34
      * Sensor getar on-board: U6 TLV7031DBVR + RV1 TC33X 100k + R14/C10/C11 + R16/D8
      * Driver & Input: ULN2003ADR, 2x PC817SC, Q1 MMBT3904, D5 M7, SW1 Omron B3U-3000P RESET, R17/C12 filter J_RST, SJ1/R1/D3

Pinout MCU 100% identik dengan firmware `firmware/Sarama_SmartKey/config.h` (v5.5.3-sarama-ota):
  RST         <- SW1 Tombol RESET SMD tekan samping (Omron B3U-3000P, tepi kanan bawah)
  D6 (GPIO12) -> ULN2003ADR IN2/OUT2        -> Relay K1 KONTAK (C=B+, NO=PUTIH ke ECU)
  D5 (GPIO14) -> ULN2003ADR IN1+IN6/OUT1+6  -> Relay K2 STARTER (2x ORANGE) + K3 REM (2x BIRU)
  D7 (GPIO13) -> ULN2003ADR IN5/OUT5        -> Relay K4 STANDAR (2x HIJAU)
  D3 (GPIO0)  -> RC tunda + MMBT3904 -> ULN2003ADR IN4/OUT4 -> Relay K5 JOK (C=B+, NO=UNGU)
  D4 (GPIO2)  -> OK-BEEP PC817SC -> ULN2003ADR IN3/OUT3     -> Relay K6 BEEP (C=B+, NO=TOSKA)
  D1 (GPIO5)  <- JP1 RF 433 MHz DATA (SRX882/RXB6, pembagi 2k2/3k3 -> ~2.8V)
  D2 (GPIO4)  <- OK-IN PC817SC (sensor kunci kontak PINK, pull-down 10k)
  D0 (GPIO16) <- U6 TLV7031DBVR Push-Pull (SW-420 on-board: diam=LOW, getar=HIGH!)
  A0 (ADC)    <- J_BTN Tombol starter stang 2x KUNING (M7 + pull-up 10k ke 3V3)
"""

# ---------------------------------------------------------------------------
# Footprint shortcuts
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
FP_SOIC16 = "Package_SO:SOIC-16_3.9x9.9mm_P1.27mm"
FP_SOT23 = "Package_TO_SOT_SMD:SOT-23"
FP_SOT23_5 = "Package_TO_SOT_SMD:SOT-23-5"
FP_SOT23_6 = "Package_TO_SOT_SMD:SOT-23-6"
FP_IND_7X6 = "Inductor_SMD:L_Bourns_SRP7028A_7.3x6.6mm"
FP_TRIMPOT = "Potentiometer_SMD:Potentiometer_Bourns_TC33X_Vertical"
FP_SW_SIDE = "Button_Switch_SMD:SW_SPST_B3U-3000P"
FP_SJ_BRIDGED = "Jumper:SolderJumper-2_P1.3mm_Bridged_Pad1.0x1.5mm"

# Through-Hole mekanis & modul (Sisi Atas / Top)
FP_CP_RAD8 = "Capacitor_THT:CP_Radial_D8.0mm_P3.50mm"
FP_SW420 = "Sarama:SW420_Vertical_D5.0mm_P2.54mm"
FP_WP1 = "Sarama:WirePad_1x01_D1.6mm"
FP_WP2 = "Sarama:WirePad_1x02_P3.50mm_D1.5mm"
FP_HDR3 = "Connector_PinHeader_2.54mm:PinHeader_1x03_P2.54mm_Vertical"
FP_HDR4 = "Connector_PinHeader_2.54mm:PinHeader_1x04_P2.54mm_Vertical"
FP_RELAY = "Sarama:RELAY-TH_CMA51H-S-DCXX-C"
FP_WEMOS = "Module:WEMOS_D1_mini_light"

# ---------------------------------------------------------------------------
# Board geometry (mm) — Pas masuk Box Hitam X1 (75 x 50 x 25 mm)
# ---------------------------------------------------------------------------
BOARD_W = 70.0
BOARD_H = 45.0
CORNER_NOTCH = 6.5  # Coakan 4 sudut 6.5x6.5 mm bebas tiang baut semua merek Box X1

# ---------------------------------------------------------------------------
# Parts registry
#   pcb  = (x, y, rot_deg_ccw)
#   side = "top" (THT/modul) or "bot" (100% SMD di sisi Bottom -> 1-Side PCBA JLCPCB)
#   sch  = (x, y) mm on A3 sheet
#   smt  = True jika dipasang otomatis di lini SMT JLCPCB (Bottom Side Only)
# ---------------------------------------------------------------------------
PARTS = {}


def part(ref, lib, value, fp, pins, pcb, sch, side="bot", lcsc="", mpn="", desc="", smt=True):
    PARTS[ref] = dict(lib=lib, value=value, fp=fp, pins=pins, pcb=pcb, sch=sch,
                      side=side, lcsc=lcsc, mpn=mpn or value, desc=desc, smt=smt)


# ===========================================================================
# 1. TOP SIDE (20 bagian THT/modul/pad kabel — bebas tumpukan MP1584!)
# ===========================================================================
# Baris Atas: 4x Relay HKE (K1 KONTAK & K2 STARTER ditaruh paling dekat blok kabel kanan!)
part("K5", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_JOK_L", "3": "B_PLUS", "4": "JOK_NO", "5": "NC"},
     pcb=(13.3, 8.4, 90), sch=(294.64, 134.62), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay JOK (COM=B+ internal, NO=UNGU ke + Selenoid bagasi)")

part("K6", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_BEEP_L", "3": "B_PLUS", "4": "BEEP_NO", "5": "NC"},
     pcb=(26.0, 8.4, 90), sch=(332.74, 134.62), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay BEEP (COM=B+ internal, NO=TOSKA ke + Sirine SFM-27)")

part("K2", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_STARTER_L", "3": "STARTER_COM", "4": "STARTER_NO", "5": "NC"},
     pcb=(38.7, 8.4, 90), sch=(294.64, 58.42), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay STARTER (2x ORANGE -> kabel body/bendik starter)")

part("K1", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_KONTAK_L", "3": "B_PLUS", "4": "KONTAK_NO", "5": "NC"},
     pcb=(51.4, 8.4, 90), sch=(256.54, 58.42), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay KONTAK (COM=B+ internal, NO=PUTIH ke ECU/body motor)")

# Sisi Kiri & Kanan Bawah: 2x Relay HKE (K3 REM & K4 STANDAR — K4 digeser kanan agar celah WeMos 1.2mm!)
part("K3", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_REM_L", "3": "REM_COM", "4": "REM_NO", "5": "NC"},
     pcb=(7.08, 26.6, 90), sch=(332.74, 58.42), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay REM (2x BIRU paralel switch rem matic)")

part("K4", "Sarama:CMA51H-S-DC12V-C", "CMA51H-S-DC12V-C", FP_RELAY,
     {"1": "+12V", "2": "K_STANDAR_L", "3": "STANDAR_COM", "4": "STANDAR_NO", "5": "NC"},
     pcb=(55.0, 26.6, 90), sch=(256.54, 134.62), side="top", smt=False,
     lcsc="C125689", mpn="HKE CMA51H-S-DC12V-C (12V SPDT 15A)",
     desc="Relay STANDAR (2x HIJAU paralel switch standar samping)")

# MCU WeMos D1 Mini (Horizontal di Tengah-Bawah: jarak ke K3 = 1.0mm, jarak ke K4 = 1.3mm!)
part("U1", "MCU_Module:WeMos_D1_mini", "WeMos D1 Mini", FP_WEMOS,
     {
         "1": "RST", "2": "A0_IN", "3": "VIB", "4": "DRV_STARTER",
         "5": "DRV_KONTAK", "6": "DRV_STANDAR", "7": "NC", "8": "+3V3",
         "9": "+5V", "10": "GND", "11": "BEEP_N", "12": "JOK_GPIO0",
         "13": "IGN_SENSE", "14": "RF_DATA", "15": "NC", "16": "NC",
     },
     pcb=(22.0, 42.1, 90), sch=(45.72, 139.7), side="top", smt=False,
     lcsc="C718237", mpn="WeMos D1 Mini (ESP8266) + 2x Female Header 1x8 2.54mm",
     desc="MCU utama di soket 2x8 pin; zona antena kiri bebas tembaga")

# C1: Elko bulk radial THT berdiri di kanan bawah (kolong K4, tinggi 11.5mm < 13.9mm relay!)
part("C1", "Device:C_Polarized", "330uF/35V", FP_CP_RAD8,
     {"1": "+12V", "2": "GND"},
     pcb=(55.0, 39.5, 0), sch=(93.98, 53.34), side="top", smt=False,
     lcsc="C3022296", mpn="330uF 35V 105C Low-ESR Radial 8x11.5mm (atau 470uF 25V/35V D8mm)",
     desc="Elko bulk +12V (tinggi <=12mm < relay 13.9mm; anti WeMos restart saat starter)")

# SW2: Kapsul Sensor Getar SW-420 berdiri di kiri bawah (di bawah K3, bebas H3!)
part("SW2", "Switch:SW_SPST", "SW-420", FP_SW420,
     {"1": "VIB_SENS", "2": "GND"},
     pcb=(10.2, 37.5, 0), sch=(91.44, 215.90), side="top", smt=False,
     mpn="Kapsul Sensor Getar SW-420 (NC, D4.5x12mm, cabut dari modul HW-072 atau beli satuan)",
     desc="Sensor getar on-board berdiri (tinggi 12mm < 13.9mm relay; muat langsung di Box X1!)")

# --- 16 Pad Kabel Harness Motor Zig-Zag (8+8, termasuk J_RST) di Sisi Kanan + 1 Header 4-Pin RF433 RX500 (Kiri) ---
part("JP1", "Connector_Generic:Conn_01x04", "RF433 (RX500)", FP_HDR4,
     {"1": "GND", "2": "RF_OUT", "3": "RF_OUT", "4": "+5V"},
     pcb=(3.2, 9.2, 0), sch=(91.44, 177.8), side="top", smt=False,
     lcsc="C2337", mpn="Pin Header 1x4 2.54mm (1=GND/-, 2=DO, 3=DO, 4=+5V/+ -> 1:1 modul RF RX500 433MHz)",
     desc="Header 4-pin modul receiver RF 433 MHz RX500 (urutan 1=GND, 2=DO, 3=DO, 4=+5V, kabel pita 4-pin lurus)")

# Kolom Dalam Zig-Zag (x = 63.6, 8 pin, y = 9.0..34.2 step 3.6mm)
part("J_BAT", "Connector_Generic:Conn_01x01", "MERAH (B+12V)", FP_WP1,
     {"1": "B_PLUS"},
     pcb=(63.6, 9.0, 0), sch=(30.48, 43.18), side="top", smt=False,
     mpn="Pad kabel 1.6mm (MERAH - +12V Aki via Sekring Luar 15A)",
     desc="Kabel MERAH tunggal: +12V Aki (via sekring luar 15A) -> otomatis suplai PCB & C KONTAK/JOK/BEEP")

part("J_KON", "Connector_Generic:Conn_01x01", "PUTIH (ECU)", FP_WP1,
     {"1": "KONTAK_NO"},
     pcb=(63.6, 12.6, 0), sch=(276.86, 58.42), side="top", smt=False,
     mpn="Pad kabel 1.6mm (PUTIH - Output Kontak ke ECU/Body)",
     desc="Kabel PUTIH: ke kabel output kontak arah ECU/kelistrikan body motor")

part("J_BEEP", "Connector_Generic:Conn_01x01", "TOSKA (+SIR)", FP_WP1,
     {"1": "BEEP_NO"},
     pcb=(63.6, 16.2, 0), sch=(353.06, 134.62), side="top", smt=False,
     mpn="Pad kabel 1.6mm (TOSKA - ke + Sirine SFM-27 12V)",
     desc="Kabel TOSKA: ke kutub (+) Sirine SFM-27 12V (bersebelahan dengan J_BEEP_GND)")

part("J_JOK", "Connector_Generic:Conn_01x01", "UNGU (+JOK)", FP_WP1,
     {"1": "JOK_NO"},
     pcb=(63.6, 19.8, 0), sch=(314.96, 134.62), side="top", smt=False,
     mpn="Pad kabel 1.6mm (UNGU - ke + Selenoid Pembuka Jok)",
     desc="Kabel UNGU: ke kutub (+) selenoid pembuka jok (kutub - ke GND; opsional)")

part("J_STD1", "Connector_Generic:Conn_01x01", "HIJAU (STD1)", FP_WP1,
     {"1": "STANDAR_NO"},
     pcb=(63.6, 23.4, 0), sch=(276.86, 134.62), side="top", smt=False,
     mpn="Pad kabel 1.6mm (HIJAU 1 - Paralel Switch Standar)",
     desc="Kabel HIJAU 1: paralel switch standar samping (tanpa potong)")

part("J_STRT1", "Connector_Generic:Conn_01x01", "ORANGE (STR1)", FP_WP1,
     {"1": "STARTER_NO"},
     pcb=(63.6, 27.0, 0), sch=(314.96, 58.42), side="top", smt=False,
     mpn="Pad kabel 1.6mm (ORANGE 1 - ke Body/Bendik Starter)",
     desc="Kabel ORANGE 1: ke kabel starter arah body/bendik (dipisah dari tombol)")

part("J_REM1", "Connector_Generic:Conn_01x01", "BIRU (REM1)", FP_WP1,
     {"1": "REM_NO"},
     pcb=(63.6, 30.6, 0), sch=(353.06, 58.42), side="top", smt=False,
     mpn="Pad kabel 1.6mm (BIRU 1 - Paralel Switch Rem)",
     desc="Kabel BIRU 1: paralel switch rem motor matic (tanpa potong)")

part("J_BTN1", "Connector_Generic:Conn_01x01", "KUNING (BTN1)", FP_WP1,
     {"1": "STR_BTN"},
     pcb=(63.6, 34.2, 0), sch=(30.48, 76.20), side="top", smt=False,
     mpn="Pad kabel 1.6mm (KUNING 1 - Tombol Starter Stang)",
     desc="Kabel KUNING 1 (STR_BTN): ke tombol starter fisik stang")

# Kolom Luar Zig-Zag (x = 67.0, 8 pin termasuk J_RST, y = 10.8..36.0 step 3.6mm)
part("J_GND", "Connector_Generic:Conn_01x01", "HITAM (GND)", FP_WP1,
     {"1": "GND"},
     pcb=(67.0, 10.8, 0), sch=(30.48, 53.34), side="top", smt=False,
     mpn="Pad kabel 1.6mm (HITAM - Massa / Negatif Aki)",
     desc="Kabel HITAM: ke kutub negatif (-) aki langsung")

part("J_IGN", "Connector_Generic:Conn_01x01", "PINK (IGN)", FP_WP1,
     {"1": "IGN_IN"},
     pcb=(67.0, 14.4, 0), sch=(30.48, 63.50), side="top", smt=False,
     mpn="Pad kabel 1.6mm (PINK - Output Rumah Kunci Kontak)",
     desc="Kabel PINK: ke output rumah kunci kontak (dipisah pakai soket PNP)")

part("J_BEEP_GND", "Connector_Generic:Conn_01x01", "HITAM (-SIR)", FP_WP1,
     {"1": "GND"},
     pcb=(67.0, 18.0, 0), sch=(353.06, 144.78), side="top", smt=False,
     mpn="Pad kabel 1.6mm (HITAM - ke - Sirine SFM-27 12V langsung dr PCB)",
     desc="Kabel HITAM (-SIR): kutub negatif (-) Sirine SFM-27 langsung dari GND PCB, bersebelahan J_BEEP")

part("J_STD2", "Connector_Generic:Conn_01x01", "HIJAU (STD2)", FP_WP1,
     {"1": "STANDAR_COM"},
     pcb=(67.0, 21.6, 0), sch=(276.86, 144.78), side="top", smt=False,
     mpn="Pad kabel 1.6mm (HIJAU 2 - Paralel Switch Standar)",
     desc="Kabel HIJAU 2: paralel switch standar samping (tanpa potong)")

part("J_STRT2", "Connector_Generic:Conn_01x01", "ORANGE (STR2)", FP_WP1,
     {"1": "STARTER_COM"},
     pcb=(67.0, 25.2, 0), sch=(314.96, 68.58), side="top", smt=False,
     mpn="Pad kabel 1.6mm (ORANGE 2 - ke Body/Bendik Starter)",
     desc="Kabel ORANGE 2: ke kabel starter arah body/bendik (dipisah dari tombol)")

part("J_REM2", "Connector_Generic:Conn_01x01", "BIRU (REM2)", FP_WP1,
     {"1": "REM_COM"},
     pcb=(67.0, 28.8, 0), sch=(353.06, 68.58), side="top", smt=False,
     mpn="Pad kabel 1.6mm (BIRU 2 - Paralel Switch Rem)",
     desc="Kabel BIRU 2: paralel switch rem motor matic (tanpa potong)")

part("J_BTN2", "Connector_Generic:Conn_01x01", "KUNING (BTN2)", FP_WP1,
     {"1": "GND"},
     pcb=(67.0, 32.4, 0), sch=(30.48, 86.36), side="top", smt=False,
     mpn="Pad kabel 1.6mm (KUNING 2 - GND Tombol Starter Stang)",
     desc="Kabel KUNING 2 (GND): ke sisi lain tombol starter fisik stang")

part("J_RST", "Connector_Generic:Conn_01x01", "RESET (EXT)", FP_WP1,
     {"1": "RST_EXT"},
     pcb=(67.0, 36.0, 0), sch=(25.4, 132.08), side="top", smt=False,
     mpn="Pad kabel 1.6mm (RESET eksternal — hubungkan sesaat ke GND/BTN2 untuk reset)",
     desc="Pinout RESET eksternal sejajar di blok zig-zag kanan (lewat filter RC R17/C12 ke RST WeMos)")

# ===========================================================================
# 2. BOTTOM SIDE (100% SMD <= 3.5 mm — 1-SIDE BOTTOM SMT PCBA DI JLCPCB!)
# ===========================================================================

# --- 2a. Proteksi Otomotif SMD (di kolong K5 JOK & kolong K4 STANDAR) ---
part("F1", "Device:Fuse", "2A 2410", FP_FUSE2410,
     {"1": "B_PLUS", "2": "+12V_F"},
     pcb=(51.4, 5.5, 0), sch=(48.26, 43.18), side="bot",
     lcsc="C5220732", mpn="JKSEMI 2410 T2A/250V (SMD 2410 / 6125)",
     desc="Sekring SMD 2410 2A khusus jalur logika/koil (kontak 15A langsung dr B+)")

part("D2", "Device:D", "SS310", FP_SMA,
     {"1": "+12V", "2": "+12V_F"},
     pcb=(51.4, 9.2, 0), sch=(63.50, 43.18), side="bot",
     lcsc="C14996", mpn="SS310 (Schottky 3A 100V SMA)",
     desc="Anti aki terbalik rating 100V tanpa putus sekring")

part("D1", "Device:D_Zener", "SMBJ15A", FP_SMB,
     {"1": "+12V", "2": "GND"},
     pcb=(52.9, 25.4, 90), sch=(78.74, 53.34), side="bot",
     lcsc="C2688171", mpn="SMBJ15A (TVS 600W 15VWM Vc=24.4V SMB)",
     desc="TVS 600W wajib pelindung TPS54302 (clamping <24.4V di bawah batas 28V)")

# --- 2b. Synchronous Eco-Mode Buck On-Board (TI TPS54302DDCR, 5.18V -> D7 -> ~4.88V!) ---
part("U2", "Regulator_Switching:TPS54302", "TPS54302DDCR", FP_SOT23_6,
     {"1": "GND", "2": "BUCK_SW", "3": "+12V", "4": "BUCK_FB", "5": "NC", "6": "BUCK_BOOT"},
     pcb=(39.6, 22.8, 0), sch=(127.00, 45.72), side="bot",
     lcsc="C311983", mpn="TI TPS54302DDCR (SOT-23-6, 4.5-28V, 3A, Iq=45uA Eco-Mode)",
     desc="Buck converter synchronous hemat aki on-board (~86% efisiensi beban ringan, rendah EMI)")

part("L1", "Device:L", "10uH 3A", FP_IND_7X6,
     {"1": "BUCK_SW", "2": "+5V_BUCK"},
     pcb=(44.0, 29.8, 90), sch=(152.40, 45.72), side="bot",
     lcsc="C436542", mpn="PSPMAA0603-100M-ANF (10uH 3A/7A sat Molded Shielded 7.1x6.6x3.0mm)",
     desc="Induktor daya shielded 10uH profil tipis 3.0mm untuk TPS54302 (rendah EMI WiFi/RF)")

part("C2", "Device:C", "10uF/50V", FP_C1206,
     {"1": "+12V", "2": "GND"},
     pcb=(44.0, 21.7, 0), sch=(104.14, 53.34), side="bot",
     lcsc="C13585", mpn="10uF 50V X7R/X5R 1206 MLCC",
     desc="Kapasitor keramik input 50V TPS54302 (aman terhadap clamping SMBJ15A ~24.4V)")

part("C2B", "Device:C", "100nF", FP_C0805,
     {"1": "+12V", "2": "GND"},
     pcb=(44.0, 24.1, 0), sch=(111.76, 53.34), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Decoupling frekuensi tinggi input VIN TPS54302")

part("C8", "Device:C", "100nF", FP_C0805,
     {"1": "BUCK_BOOT", "2": "BUCK_SW"},
     pcb=(39.2, 26.8, 90), sch=(142.24, 38.10), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Kapasitor bootstrap TPS54302 (BOOT <-> SW)")

part("R12", "Device:R", "100k", FP_R0805,
     {"1": "+5V_BUCK", "2": "BUCK_FB"},
     pcb=(40.9, 35.5, 0), sch=(165.10, 58.42), side="bot",
     lcsc="C149504", mpn="100k 1% 0805 (UNI-ROYAL 0805W8F1003T5E, JLCPCB Basic)",
     desc="Resistor feedback atas TPS54302 (bersama R13=13k -> Vbuck = 5.18V)")

part("C9", "Device:C", "100pF", FP_C0805,
     {"1": "+5V_BUCK", "2": "BUCK_FB"},
     pcb=(40.9, 37.8, 0), sch=(172.72, 58.42), side="bot",
     lcsc="C1790", mpn="100pF 50V C0G 0805 (Samsung, JLCPCB Basic)",
     desc="Kapasitor feedforward feedback TPS54302 untuk respon transien WiFi cepat")

part("R13", "Device:R", "13k", FP_R0805,
     {"1": "BUCK_FB", "2": "GND"},
     pcb=(37.0, 26.8, 90), sch=(165.10, 68.58), side="bot",
     lcsc="C17455", mpn="13k 1% 0805 (UNI-ROYAL 0805W8F1302T5E, JLCPCB Basic)",
     desc="Resistor feedback bawah TPS54302 (0.596*(1+100/13)=5.18V; setelah D7 = ~4.88V)")

part("C3A", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V_BUCK", "2": "GND"},
     pcb=(44.5, 35.8, 0), sch=(162.56, 45.72), side="bot",
     lcsc="C45783", mpn="22uF 25V X5R 0805 MLCC (Samsung CL21A226MAQNNNE, JLCPCB Basic)",
     desc="Kapasitor output utama TPS54302 (+5V_BUCK sebelum D7; anti kering panas mesin)")

part("C3B", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V_BUCK", "2": "GND"},
     pcb=(44.5, 38.0, 0), sch=(170.18, 45.72), side="bot",
     lcsc="C45783", mpn="22uF 25V X5R 0805 MLCC (Samsung CL21A226MAQNNNE, JLCPCB Basic)",
     desc="Kapasitor output paralel TPS54302 (total 44uF MLCC di +5V_BUCK)")

part("D7", "Device:D", "SS34", FP_SMA,
     {"1": "+5V", "2": "+5V_BUCK"},
     pcb=(49.5, 37.8, 90), sch=(185.42, 43.18), side="bot",
     lcsc="C8678", mpn="SS34 (Schottky 3A 40V SMA, JLCPCB Basic)",
     desc="Anti arus balik 5V USB ke TPS54302 saat flashing WeMos di meja")

part("C3C", "Device:C", "22uF/25V", FP_C0805,
     {"1": "+5V", "2": "GND"},
     pcb=(44.5, 40.3, 0), sch=(198.12, 53.34), side="bot",
     lcsc="C45783", mpn="22uF 25V X5R 0805 MLCC (Samsung CL21A226MAQNNNE, JLCPCB Basic)",
     desc="Filter output +5V setelah D7 untuk menahan lonjakan TX WiFi WeMos")

part("C4", "Device:C", "100nF", FP_C0805,
     {"1": "+5V", "2": "GND"},
     pcb=(44.5, 42.5, 0), sch=(205.74, 53.34), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)")

# LED Indikator Daya Ekstra Hemat (~0.2 mA, bisa diputus total 0 mA lewat jumper SJ1!)
part("SJ1", "Jumper:SolderJumper_2_Bridged", "LED_EN", FP_SJ_BRIDGED,
     {"1": "+5V", "2": "LED_EN"},
     pcb=(49.5, 42.9, 0), sch=(215.90, 43.18), side="bot", smt=False,
     mpn="Jumper tembaga bawaan PCB (terhubung default; potong tipis bila ingin LED 0 mA total)",
     desc="Pemutus opsional LED daya D3 untuk mode parkir ultra-hemat 0 mA")

part("R1", "Device:R", "10k", FP_R0805,
     {"1": "LED_EN", "2": "LED_PWR"},
     pcb=(53.5, 42.6, 0), sch=(226.06, 48.26), side="bot",
     lcsc="C17414", mpn="10k 1% 0805 (JLCPCB Basic)",
     desc="Resistor LED daya ultra-hemat (~0.2 mA nonstop; potong SJ1 jika ingin 0 mA)")

part("D3", "Device:LED", "HIJAU PWR", FP_LED0805,
     {"1": "GND", "2": "LED_PWR"},
     pcb=(57.5, 42.6, 0), sch=(226.06, 60.96), side="bot",
     lcsc="C2297", mpn="LED Hijau 0805 (KT-0805G 430mcd, JLCPCB Basic)",
     desc="LED indikator suplai 5V aktif (sisi bawah tepi belakang)")

# --- 2c. Sensor Getar On-Board Ultra-Hemat (~66 uA = 60x lebih hemat dr HW-072!) ---
# TI TLV7031DBVR (SOT-23-5, 315nA, Push-Pull, histeresis internal; pinout = MCP6561-OT!)
part("U6", "Comparator:MCP6561-OT", "TLV7031DBVR", FP_SOT23_5,
     {"1": "VIB", "2": "GND", "3": "VIB_SENS", "4": "VIB_REF", "5": "+3V3"},
     pcb=(55.2, 17.5, 0), sch=(127.00, 215.90), side="bot",
     lcsc="C2869832", mpn="TI TLV7031DBVR (SOT-23-5, 315nA, Push-Pull, Internal Hysteresis)",
     desc="Komparator nanopower sensor getar on-board (diam=0V LOW, getar=3.3V HIGH ke D0)")

part("RV1", "Device:R_Potentiometer_Trim", "100k SENS", FP_TRIMPOT,
     {"1": "+3V3", "2": "VIB_REF", "3": "GND"},
     pcb=(57.8, 25.0, 90), sch=(111.76, 226.06), side="bot",
     lcsc="C719186", mpn="Bourns TC33X-2-104E (Trimpot SMD 100k 3.8x3.6x1.5mm)",
     desc="Trimpot penyetel sensitivitas getar on-board (putar obeng mini hingga LED D8 padam saat diam)")

part("R14", "Device:R", "100k", FP_R0805,
     {"1": "+3V3", "2": "VIB_SENS"},
     pcb=(10.5, 42.0, 0), sch=(101.60, 210.82), side="bot",
     lcsc="C149504", mpn="100k 1% 0805 (UNI-ROYAL 0805W8F1003T5E, JLCPCB Basic)",
     desc="Pull-up hemat daya SW-420 (cuma 33 uA saat parkir diam vs 330 uA di HW-072)")

part("C10", "Device:C", "100nF", FP_C0805,
     {"1": "VIB_SENS", "2": "GND"},
     pcb=(14.5, 42.0, 0), sch=(101.60, 223.52), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Filter RC sensor getar (tau=10ms: saring noise angin/EMI, tangkap ketukan nyata)")

part("C11", "Device:C", "100nF", FP_C0805,
     {"1": "+3V3", "2": "GND"},
     pcb=(58.6, 33.2, 0), sch=(127.00, 231.14), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Decoupling +3V3 dekat TLV7031DBVR")

part("R16", "Device:R", "2k2", FP_R0805,
     {"1": "VIB", "2": "VIB_LED"},
     pcb=(57.8, 35.6, 0), sch=(144.78, 215.90), side="bot",
     lcsc="C17520", mpn="2.2k 1% 0805 (JLCPCB Basic)",
     desc="Resistor LED indikator getar D8 (~0.6mA hanya saat bergetar, 0 mA saat diam)")

part("D8", "Device:LED", "HIJAU VIB", FP_LED0805,
     {"1": "GND", "2": "VIB_LED"},
     pcb=(53.0, 36.4, 0), sch=(154.94, 215.90), side="bot",
     lcsc="C2297", mpn="LED Hijau 0805 (KT-0805G 430mcd, JLCPCB Basic)",
     desc="LED indikator getar (padam 0 mA saat diam, berkedip saat sensor getar terpicu)")

# (SW1 SMD dihapus — tombol reset cukup 1 via pinout J_RST di blok zig-zag kanan!)

# --- 2d. Driver Relay & Optocoupler SMD (di kolong tengah WeMos & kolong K6 BEEP) ---
part("U3", "Transistor_Array:ULN2003", "ULN2003ADR", FP_SOIC16,
     {
         "1": "DRV_STARTER", "2": "DRV_KONTAK", "3": "BEEP_DRV", "4": "JOK_DRV",
         "5": "DRV_STANDAR", "6": "DRV_STARTER", "7": "GND",
         "8": "GND", "9": "+12V",
         "10": "NC", "11": "K_REM_L", "12": "K_STANDAR_L", "13": "K_JOK_L",
         "14": "K_BEEP_L", "15": "K_KONTAK_L", "16": "K_STARTER_L",
     },
     pcb=(30.5, 24.5, 90), sch=(215.9, 129.54), side="bot",
     lcsc="C7512", mpn="TI ULN2003ADR (SOIC-16, JLCPCB Basic)",
     desc="Driver 7-kanal Darlington + dioda flyback internal ke +12V (pin 7 ke GND anti floating)")

part("U4", "Isolator:PC817", "PC817SC (OK-IN)", FP_OPTO_SMD,
     {"1": "IGN_LED_A", "2": "GND", "3": "IGN_SENSE", "4": "+3V3"},
     pcb=(29.8, 31.8, 0), sch=(121.92, 106.68), side="bot",
     lcsc="C20612450", mpn="Sharp/Everlight PC817SC (SMDIP-4 W9.53mm)",
     desc="Optocoupler OK-IN sensor kunci kontak fisik (12V -> D2)")

# FIXED: U5 emitter-follower (4=+5V, 3=BEEP_DRV) + R8 pull-down GND -> D4 HIGH=Diam (0mA), D4 LOW=Bunyi!
part("U5", "Isolator:PC817", "PC817SC (OK-BEEP)", FP_OPTO_SMD,
     {"1": "BEEP_LED_A", "2": "BEEP_N", "3": "BEEP_DRV", "4": "+5V"},
     pcb=(38.6, 7.1, 0), sch=(180.34, 149.86), side="bot",
     lcsc="C20612450", mpn="Sharp/Everlight PC817SC (SMDIP-4 W9.53mm)",
     desc="Optocoupler OK-BEEP inverter Active-LOW (D4 HIGH=Diam 0mA, D4 LOW=Sirine ON)")

# --- 2e. Driver JOK Boot-Safe (D3/GPIO0 -> Q1 MMBT3904 -> ULN2003 IN4) ---
part("Q1", "Device:Q_NPN_BEC", "MMBT3904", FP_SOT23,
     {"1": "JOK_RC", "2": "JOK_DRV", "3": "JOK_C"},
     pcb=(38.0, 31.8, 0), sch=(198.12, 193.04), side="bot",
     lcsc="C20526", mpn="MMBT3904 (NPN SOT-23, 1=B 2=E 3=C, JLCPCB Basic)",
     desc="Buffer boot-safe JOK (D3): bebas klik saat boot/reset")

part("R9", "Device:R", "47k", FP_R0805,
     {"1": "JOK_GPIO0", "2": "JOK_RC"},
     pcb=(27.0, 37.6, 90), sch=(160.02, 185.42), side="bot",
     lcsc="C17713", mpn="47k 1% 0805 (JLCPCB Basic)")

part("D6", "Device:D", "1N4148W", FP_SOD123,
     {"1": "JOK_GPIO0", "2": "JOK_RC"},
     pcb=(30.0, 37.6, 90), sch=(160.02, 175.26), side="bot",
     lcsc="C81598", mpn="1N4148W (SOD-123, JLCPCB Basic)")

part("C7", "Device:C", "4.7uF/25V", FP_C0805,
     {"1": "JOK_RC", "2": "GND"},
     pcb=(33.0, 37.6, 90), sch=(172.72, 200.66), side="bot",
     lcsc="C1779", mpn="4.7uF 25V X5R 0805 MLCC (JLCPCB Basic)")

part("R10", "Device:R", "1M", FP_R0805,
     {"1": "JOK_RC", "2": "GND"},
     pcb=(35.8, 37.6, 90), sch=(182.88, 200.66), side="bot",
     lcsc="C17514", mpn="1M 1% 0805 (JLCPCB Basic)")

part("R11", "Device:R", "470R", FP_R0805,
     {"1": "+5V", "2": "JOK_C"},
     pcb=(37.8, 37.6, 90), sch=(198.12, 177.8), side="bot",
     lcsc="C17710", mpn="470R 1% 0805 (JLCPCB Basic)")

# --- 2f. Pendukung OK-IN (D2) & OK-BEEP (D4) di kolong K1 KONTAK ---
part("R2", "Device:R", "4k7", FP_R0805,
     {"1": "IGN_IN", "2": "IGN_LED_A"},
     pcb=(21.5, 5.4, 90), sch=(99.06, 104.14), side="bot",
     lcsc="C17673", mpn="4.7k 1% 0805 (JLCPCB Basic)")

part("D4", "Device:D", "1N4148W", FP_SOD123,
     {"1": "IGN_LED_A", "2": "GND"},
     pcb=(24.3, 5.4, 90), sch=(111.76, 119.38), side="bot",
     lcsc="C81598", mpn="1N4148W (SOD-123, JLCPCB Basic)")

part("R3", "Device:R", "10k", FP_R0805,
     {"1": "IGN_SENSE", "2": "GND"},
     pcb=(27.1, 5.4, 90), sch=(137.16, 114.3), side="bot",
     lcsc="C17414", mpn="10k 1% 0805 (JLCPCB Basic)")

part("C5", "Device:C", "100nF", FP_C0805,
     {"1": "IGN_SENSE", "2": "GND"},
     pcb=(29.8, 5.4, 90), sch=(144.78, 114.3), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)")

part("R7", "Device:R", "1k", FP_R0805,
     {"1": "+3V3", "2": "BEEP_LED_A"},
     pcb=(23.5, 9.6, 0), sch=(160.02, 147.32), side="bot",
     lcsc="C17513", mpn="1k 1% 0805 (JLCPCB Basic)")

part("R8", "Device:R", "10k", FP_R0805,
     {"1": "BEEP_DRV", "2": "GND"},
     pcb=(28.5, 9.6, 0), sch=(193.04, 154.94), side="bot",
     lcsc="C17414", mpn="10k 1% 0805 (JLCPCB Basic)",
     desc="Pull-down BEEP_DRV ke GND agar relay K6 BEEP 100% OFF (0 mA) saat diam")

# --- 2g. Pembagi RF433 (D1) di kolong K2 STARTER ---
part("R5", "Device:R", "2k2", FP_R0805,
     {"1": "RF_OUT", "2": "RF_DATA"},
     pcb=(10.5, 7.0, 90), sch=(109.22, 177.8), side="bot",
     lcsc="C17520", mpn="2.2k 1% 0805 (JLCPCB Basic)")

part("R6", "Device:R", "3k3", FP_R0805,
     {"1": "RF_DATA", "2": "GND"},
     pcb=(14.5, 7.0, 90), sch=(124.46, 187.96), side="bot",
     lcsc="C294703", mpn="3.3k 1% 0805 (UNI-ROYAL)")

# --- 2h. Pengaman Starter Stang A0 di kolong K3 REM ---
part("D5", "Device:D", "M7 (1N4007)", FP_SMA,
     {"1": "STR_BTN", "2": "A0_IN"},
     pcb=(11.1, 24.0, 0), sch=(114.3, 144.78), side="bot",
     lcsc="C95872", mpn="M7 (1N4007 SMD SMA 1A 1000V, JLCPCB Basic)",
     desc="Isolasi tegangan tinggi input starter stang A0")

part("R4", "Device:R", "10k", FP_R0805,
     {"1": "+3V3", "2": "A0_IN"},
     pcb=(8.6, 27.6, 0), sch=(99.06, 144.78), side="bot",
     lcsc="C17414", mpn="10k 1% 0805 (JLCPCB Basic)")

part("C6", "Device:C", "100nF", FP_C0805,
     {"1": "A0_IN", "2": "GND"},
     pcb=(13.6, 27.6, 0), sch=(127.0, 144.78), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)")

# --- 2i. Filter ESD / Noise Pengapian Pad J_RST Eksternal (tanpa ganggu auto-reset USB WeMos) ---
part("R17", "Device:R", "1k", FP_R0805,
     {"1": "RST_EXT", "2": "RST"},
     pcb=(61.0, 36.5, 90), sch=(38.10, 132.08), side="bot",
     lcsc="C17513", mpn="1k 1% 0805 (JLCPCB Basic)",
     desc="Resistor seri proteksi ESD/noise pengapian dari kabel reset eksternal J_RST")

part("C12", "Device:C", "100nF", FP_C0805,
     {"1": "RST_EXT", "2": "GND"},
     pcb=(61.0, 40.2, 90), sch=(33.02, 139.70), side="bot",
     lcsc="C49678", mpn="100nF 50V X7R 0805 (JLCPCB Basic)",
     desc="Kapasitor filter noise pada sisi eksternal J_RST (aman terhadap auto-reset USB WeMos)")

# ---------------------------------------------------------------------------
# Netclass rules (JLCPCB 2-layer 1oz standar; jalur HighCurrent 1.2mm
# + rekomendasi penebalan timah/kawat tembaga jika beban kontinu >5A)
# ---------------------------------------------------------------------------
NETCLASSES = [
    ("HighCurrent", 1.20, 0.18, ["B_PLUS", "KONTAK_NO"]),
    ("Actuator",    0.65, 0.18, ["JOK_NO", "BEEP_NO"]),
    ("BuckSwitch",  0.40, 0.18, ["BUCK_SW", "+5V_BUCK"]),
    ("Power12V",    0.48, 0.18, ["+12V", "+12V_F"]),
    ("RelaySignal", 0.35, 0.18, ["STARTER_*", "REM_*", "STANDAR_*"]),
    ("Power5V",     0.40, 0.18, ["+5V", "+3V3", "GND"]),
    ("Coil",        0.30, 0.18, ["K_*_L"]),
    ("Default",     0.22, 0.18, ["*"]),
]

SCH_TITLE = "Sarama Smart Key (Box X1 70x45mm)"
REVISION = "V3.1-X1-ECO"
