"""Export manufacturing, JLCPCB Bottom-SMT PCBA, and EasyEDA deliverables for Sarama Car SmartKey V4.3 Box X3 Flagship (94x68.5 mm)."""
import collections
import csv
import os
import shutil
import subprocess
import sys
import zipfile

sys.path.insert(0, os.path.dirname(__file__))
from design import PARTS  # noqa: E402

PRJ = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
NAME = "Autora_MOBIL_ESP32C3_X3_V4.3"
OUT = os.path.join(PRJ, "output")
GERB = os.path.join(OUT, "_gerber_tmp")


def run(cmd):
    print("+", " ".join(cmd))
    subprocess.run(cmd, check=True, cwd=PRJ)


def export_bom():
    def write_grouped(path, only_smt=False):
        groups = collections.OrderedDict()
        for ref, p in PARTS.items():
            if ref.startswith("H"):
                continue
            if only_smt and not p.get("smt", True):
                continue
            key = (p["value"], p["fp"], p["lcsc"], p["mpn"], p.get("smt", True))
            groups.setdefault(key, []).append((ref, p["desc"]))

        with open(path, "w", newline="", encoding="utf-8") as f:
            w = csv.writer(f)
            if only_smt:
                w.writerow(["Comment", "Designator", "Footprint", "LCSC Part #"])
                for (val, fp, lcsc, mpn, _is_smt), items in groups.items():
                    refs = ", ".join(r for r, _ in items)
                    w.writerow([val, refs, fp.split(":")[-1], lcsc])
            else:
                w.writerow(["Comment", "Designator", "Footprint", "LCSC Part #", "Qty", "Assembly", "MPN / Spesifikasi", "Keterangan"])
                for (val, fp, lcsc, mpn, is_smt), items in groups.items():
                    refs = ", ".join(r for r, _ in items)
                    fp_short = fp.split(":")[-1]
                    desc = items[0][1]
                    if len(items) > 1 and items[0][0].startswith("K"):
                        desc = "Relay 12V SPDT 15A (ON/IG1, ACC, IG2/AC, START, UNLOCK, LOCK, SIRINE, SEIN)"
                    elif len(items) > 1 and val == "PC817SC":
                        desc = "Isolasi Optocoupler Input Mobil (U4 REM, U5 PINTU, U7 HBK, U8 IGN_SENSE)"
                    asm = "JLCPCB SMT (Bottom)" if is_smt else ("Jumper Tembaga PCB (Bottom)" if items[0][0].startswith("SJ") else "Manual (Top THT/Modul)")
                    w.writerow([val, refs, fp_short, lcsc, len(items), asm, mpn, desc])
        print("Wrote", path, f"({len(groups)} unique lines)")

    write_grouped(os.path.join(OUT, f"{NAME}_BOM_JLCPCB.csv"), only_smt=False)
    write_grouped(os.path.join(OUT, f"{NAME}_BOM_PCBA_SMT.csv"), only_smt=True)


def export_jlcpcb_smt_cpl(raw_pos_csv):
    rot_offsets = {
        "SOIC-8_3.9x4.9mm_P1.27mm": -90,
        "TI_SO-PowerPAD-8": -90,
        "SOIC-16_3.9x9.9mm_P1.27mm": -90,
        "SOIC-18W_7.5x11.6mm_P1.27mm": -90,
        "SMDIP-4_W9.53mm": -90,
        "SOT-23": 0,
        "SOT-23-5": 0,
        "SOT-23-6": 0,
        "D_SMA": 180,
        "D_SMB": 180,
        "D_SOD-123": 180,
        "LED_0805_2012Metric": 180,
        "SW_SPST_PTS645": 0,
        "Potentiometer_Bourns_TC33X_Vertical": 0,
        "L_Bourns_SRP7028A_7.3x6.6mm": 0,
    }
    smt_refs = {ref for ref, p in PARTS.items() if p.get("smt", True)}
    out_cpl = os.path.join(OUT, f"{NAME}_CPL_PCBA_SMT.csv")
    rows_written = 0
    with open(raw_pos_csv, encoding="utf-8") as fin, open(out_cpl, "w", newline="", encoding="utf-8") as fout:
        r = csv.DictReader(fin)
        w = csv.writer(fout)
        w.writerow(["Designator", "Mid X", "Mid Y", "Layer", "Rotation"])
        for row in r:
            ref = row["Ref"]
            if ref not in smt_refs:
                continue
            pkg = row["Package"]
            px = float(row["PosX"])
            py = float(row["PosY"])
            side = "Top" if row["Side"].lower() == "top" else "Bottom"
            rot = (float(row["Rot"]) + rot_offsets.get(pkg, 0)) % 360
            w.writerow([ref, f"{px:.4f}mm", f"{py:.4f}mm", side, f"{rot:.1f}"])
            rows_written += 1
    print("Wrote", out_cpl, f"({rows_written} SMD parts)")
    print("  NOTE: Always verify Pin-1 & polarity of U2/U3A/U3B/U4/U5/U7/U8/U9/Q1/D1/D2/D5/D7/D8/D9/D11/D13/D14/D15/D16/D17 in JLCPCB 3D Preview before checkout.")


def export_gerbers():
    if os.path.exists(GERB):
        shutil.rmtree(GERB)
    os.makedirs(GERB, exist_ok=True)
    layers = "F.Cu,B.Cu,F.Paste,B.Paste,F.SilkS,B.SilkS,F.Mask,B.Mask,Edge.Cuts"
    run([
        "kicad-cli", "pcb", "export", "gerbers",
        "--layers", layers,
        "--subtract-soldermask",
        "--use-drill-file-origin",
        "-o", GERB + "/",
        f"{NAME}.kicad_pcb",
    ])
    run([
        "kicad-cli", "pcb", "export", "drill",
        "--format", "excellon",
        "--excellon-units", "mm",
        "--generate-map",
        "--map-format", "gerberx2",
        "-o", GERB + "/",
        f"{NAME}.kicad_pcb",
    ])
    zip_path = os.path.join(OUT, f"{NAME}_Gerber_JLCPCB.zip")
    with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as zf:
        for fn in sorted(os.listdir(GERB)):
            zf.write(os.path.join(GERB, fn), fn)
    shutil.rmtree(GERB)
    print("Wrote", zip_path)


def export_easyeda_zip():
    zip_path = os.path.join(OUT, f"{NAME}_Import_EasyEDA_Pro.zip")
    include_files = [
        f"{NAME}.kicad_pro",
        f"{NAME}.kicad_sch",
        f"{NAME}.kicad_pcb",
        "sym-lib-table",
        "fp-lib-table",
    ]
    with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as zf:
        for fn in include_files:
            zf.write(os.path.join(PRJ, fn), fn)
        lib_dir = os.path.join(PRJ, "lib")
        for root, _, files in os.walk(lib_dir):
            for fn in sorted(files):
                full = os.path.join(root, fn)
                rel = os.path.relpath(full, PRJ)
                zf.write(full, rel)
    print("Wrote", zip_path)


def export_drc_report():
    import pcbnew
    board = pcbnew.LoadBoard(os.path.join(PRJ, f"{NAME}.kicad_pcb"))
    path = os.path.join(PRJ, "tools", "drc_report.txt")
    pcbnew.WriteDRCReport(board, path, pcbnew.EDA_UNITS_MILLIMETRES, True)
    text = open(path, encoding="utf-8").read().replace(PRJ + "/", "")
    open(path, "w", encoding="utf-8").write(text)
    print("Wrote", path)


def export_visuals_and_docs():
    run(["kicad-cli", "sch", "export", "pdf", "-o", os.path.join(OUT, f"{NAME}_Schematic.pdf"), f"{NAME}.kicad_sch"])
    sch_svg_dir = os.path.join(OUT, "_sch_svg")
    os.makedirs(sch_svg_dir, exist_ok=True)
    run(["kicad-cli", "sch", "export", "svg", "-o", sch_svg_dir, f"{NAME}.kicad_sch"])
    for fn in os.listdir(sch_svg_dir):
        if fn.endswith(".svg"):
            run(["rsvg-convert", "-w", "2200", os.path.join(sch_svg_dir, fn),
                 "-o", os.path.join(OUT, f"{NAME}_Schematic.png")])
    shutil.rmtree(sch_svg_dir)

    pos_csv = os.path.join(OUT, f"{NAME}_CPL.csv")
    run(["kicad-cli", "pcb", "export", "pos", "--format", "csv", "--units", "mm",
         "--use-drill-file-origin", "-o", pos_csv, f"{NAME}.kicad_pcb"])
    export_jlcpcb_smt_cpl(pos_csv)

    top_svg = os.path.join(OUT, "_top.svg")
    bot_svg = os.path.join(OUT, "_bot.svg")
    run(["kicad-cli", "pcb", "export", "svg",
         "--layers", "F.Cu,F.SilkS,F.Mask,Edge.Cuts",
         "--page-size-mode", "2",
         "--exclude-drawing-sheet",
         "-o", top_svg, f"{NAME}.kicad_pcb"])
    run(["kicad-cli", "pcb", "export", "svg",
         "--layers", "B.Cu,B.SilkS,B.Mask,Edge.Cuts",
         "--page-size-mode", "2",
         "--exclude-drawing-sheet",
         "--mirror",
         "-o", bot_svg, f"{NAME}.kicad_pcb"])
    run(["rsvg-convert", "-w", "1800", "-b", "#14191e", top_svg, "-o", os.path.join(OUT, f"{NAME}_Top.png")])
    run(["rsvg-convert", "-w", "1800", "-b", "#14191e", bot_svg, "-o", os.path.join(OUT, f"{NAME}_Bottom.png")])
    os.remove(top_svg)
    os.remove(bot_svg)
    print("Wrote visual PNGs and Schematic PDF")


def main():
    os.makedirs(OUT, exist_ok=True)
    export_bom()
    if "--bom-only" in sys.argv:
        print("BOM-ONLY EXPORT COMPLETE in", OUT)
        return
    export_gerbers()
    export_easyeda_zip()
    export_visuals_and_docs()
    export_drc_report()
    print("ALL EXPORTS COMPLETE in", OUT)


if __name__ == "__main__":
    main()
