"""Generate a JLCPCB-ready 1x2 Tab-Routed Mouse-Bites Panel (70.0 x 92.0 mm)
for Autora_MOTOR_ESP32C3_X1_V4.0 without modifying the single-board PCB or outputs.
"""
import collections
import csv
import math
import os
import re
import shutil
import subprocess
import sys
import zipfile

import pcbnew

TOOLS_DIR = os.path.dirname(os.path.abspath(__file__))
PRJ = os.path.abspath(os.path.join(TOOLS_DIR, ".."))
sys.path.insert(0, TOOLS_DIR)
from design import PARTS  # noqa: E402

BASE_NAME = "Autora_MOTOR_ESP32C3_X1_V4.0"
PANEL_NAME = f"{BASE_NAME}_Panel_1x2"
SRC_PCB = os.path.join(PRJ, f"{BASE_NAME}.kicad_pcb")
PANEL_PCB = os.path.join(TOOLS_DIR, f"{PANEL_NAME}.kicad_pcb")
DRC_REPORT = os.path.join(TOOLS_DIR, "drc_report_panel_1x2.txt")
OUT = os.path.join(PRJ, "output")
GERB_TMP = os.path.join(OUT, "_gerber_panel_tmp")

BOARD_W = 70.0
BOARD_H = 45.0
CORNER_R = 2.0
GAP_Y = 2.0
SHIFT_Y = BOARD_H + GAP_Y  # 47.0 mm
EDGE_W = 0.15

# Verified component-free & pad-free 5.0 mm breakaway tabs
TABS = [
    ("MB1", 11.2, 16.2),
    ("MB2", 24.0, 29.0),
    ("MB3", 49.6, 54.6),
]
MB_DRILL_MM = 0.50
MB_PITCH_MM = 0.80
MB_ROW_INSET_MM = 0.15  # recessed into tab for >=0.52 mm copper clearance
MB_ROWS_Y = (BOARD_H + MB_ROW_INSET_MM, SHIFT_Y - MB_ROW_INSET_MM)  # 45.15, 46.85


def run(cmd):
    print("+", " ".join(cmd))
    subprocess.run(cmd, check=True, cwd=PRJ)


def pt(x_mm, y_mm):
    return pcbnew.VECTOR2I(pcbnew.FromMM(x_mm), pcbnew.FromMM(y_mm))


def add_edge_line(board, x1, y1, x2, y2):
    seg = pcbnew.PCB_SHAPE(board)
    seg.SetShape(pcbnew.SHAPE_T_SEGMENT)
    seg.SetLayer(pcbnew.Edge_Cuts)
    seg.SetStart(pt(x1, y1))
    seg.SetEnd(pt(x2, y2))
    seg.SetWidth(pcbnew.FromMM(EDGE_W))
    board.Add(seg)


def add_edge_arc(board, x1, y1, xm, ym, x2, y2):
    arc = pcbnew.PCB_SHAPE(board)
    arc.SetShape(pcbnew.SHAPE_T_ARC)
    arc.SetLayer(pcbnew.Edge_Cuts)
    arc.SetArcGeometry(pt(x1, y1), pt(xm, ym), pt(x2, y2))
    arc.SetWidth(pcbnew.FromMM(EDGE_W))
    board.Add(arc)


def add_panel_edge_cuts(board):
    s = math.sqrt(0.5) * CORNER_R
    y2_top = SHIFT_Y          # 47.0
    y2_bot = SHIFT_Y + BOARD_H  # 92.0
    t1_l, t1_r = TABS[0][1], TABS[0][2]
    t2_l, t2_r = TABS[1][1], TABS[1][2]
    t3_l, t3_r = TABS[2][1], TABS[2][2]

    # Single continuous closed outer loop (preserves all 8 R=2.0 mm rounded corners)
    # Board 1 top -> TR arc -> right edge -> BR arc -> right outer slot
    add_edge_line(board, CORNER_R, 0.0, BOARD_W - CORNER_R, 0.0)
    add_edge_arc(board, BOARD_W - CORNER_R, 0.0, BOARD_W - CORNER_R + s, CORNER_R - s, BOARD_W, CORNER_R)
    add_edge_line(board, BOARD_W, CORNER_R, BOARD_W, BOARD_H - CORNER_R)
    add_edge_arc(board, BOARD_W, BOARD_H - CORNER_R, BOARD_W - CORNER_R + s, BOARD_H - CORNER_R + s, BOARD_W - CORNER_R, BOARD_H)
    add_edge_line(board, BOARD_W - CORNER_R, BOARD_H, t3_r, BOARD_H)
    add_edge_line(board, t3_r, BOARD_H, t3_r, y2_top)
    add_edge_line(board, t3_r, y2_top, BOARD_W - CORNER_R, y2_top)
    # Board 2 TR arc -> right edge -> BR arc -> bottom edge -> BL arc -> left edge -> TL arc -> left outer slot
    add_edge_arc(board, BOARD_W - CORNER_R, y2_top, BOARD_W - CORNER_R + s, y2_top + CORNER_R - s, BOARD_W, y2_top + CORNER_R)
    add_edge_line(board, BOARD_W, y2_top + CORNER_R, BOARD_W, y2_bot - CORNER_R)
    add_edge_arc(board, BOARD_W, y2_bot - CORNER_R, BOARD_W - CORNER_R + s, y2_bot - CORNER_R + s, BOARD_W - CORNER_R, y2_bot)
    add_edge_line(board, BOARD_W - CORNER_R, y2_bot, CORNER_R, y2_bot)
    add_edge_arc(board, CORNER_R, y2_bot, CORNER_R - s, y2_bot - CORNER_R + s, 0.0, y2_bot - CORNER_R)
    add_edge_line(board, 0.0, y2_bot - CORNER_R, 0.0, y2_top + CORNER_R)
    add_edge_arc(board, 0.0, y2_top + CORNER_R, CORNER_R - s, y2_top + CORNER_R - s, CORNER_R, y2_top)
    add_edge_line(board, CORNER_R, y2_top, t1_l, y2_top)
    add_edge_line(board, t1_l, y2_top, t1_l, BOARD_H)
    add_edge_line(board, t1_l, BOARD_H, CORNER_R, BOARD_H)
    # Board 1 BL arc -> left edge -> TL arc
    add_edge_arc(board, CORNER_R, BOARD_H, CORNER_R - s, BOARD_H - CORNER_R + s, 0.0, BOARD_H - CORNER_R)
    add_edge_line(board, 0.0, BOARD_H - CORNER_R, 0.0, CORNER_R)
    add_edge_arc(board, 0.0, CORNER_R, CORNER_R - s, CORNER_R - s, CORNER_R, 0.0)

    # Closed Internal Slot 1 (between Tab 1 and Tab 2)
    add_edge_line(board, t1_r, BOARD_H, t2_l, BOARD_H)
    add_edge_line(board, t2_l, BOARD_H, t2_l, y2_top)
    add_edge_line(board, t2_l, y2_top, t1_r, y2_top)
    add_edge_line(board, t1_r, y2_top, t1_r, BOARD_H)

    # Closed Internal Slot 2 (between Tab 2 and Tab 3)
    add_edge_line(board, t2_r, BOARD_H, t3_l, BOARD_H)
    add_edge_line(board, t3_l, BOARD_H, t3_l, y2_top)
    add_edge_line(board, t3_l, y2_top, t2_r, y2_top)
    add_edge_line(board, t2_r, y2_top, t2_r, BOARD_H)


def add_mouse_bite_footprints(board):
    total_holes = 0
    for ref, x_left, x_right in TABS:
        cx = 0.5 * (x_left + x_right)
        cy = 0.5 * (BOARD_H + SHIFT_Y)
        fp = pcbnew.FOOTPRINT(board)
        fp.SetReference(ref)
        fp.SetValue("MOUSE_BITE")
        fp.SetPosition(pt(cx, cy))
        fp.SetAttributes(pcbnew.FP_EXCLUDE_FROM_BOM | pcbnew.FP_EXCLUDE_FROM_POS_FILES)
        fp.Reference().SetVisible(False)
        fp.Value().SetVisible(False)
        hole_idx = 1
        for ry in MB_ROWS_Y:
            for k in (-2, -1, 0, 1, 2):
                dx = k * MB_PITCH_MM
                dy = ry - cy
                hx = cx + dx
                pad = pcbnew.PAD(fp)
                pad.SetNumber(str(hole_idx))
                pad.SetAttribute(pcbnew.PAD_ATTRIB_NPTH)
                pad.SetShape(pcbnew.PAD_SHAPE_CIRCLE)
                pad.SetSize(pcbnew.VECTOR2I(pcbnew.FromMM(MB_DRILL_MM), pcbnew.FromMM(MB_DRILL_MM)))
                pad.SetDrillSize(pcbnew.VECTOR2I(pcbnew.FromMM(MB_DRILL_MM), pcbnew.FromMM(MB_DRILL_MM)))
                pad.SetLayerSet(pad.UnplatedHoleMask())
                pad.SetPos0(pt(dx, dy))
                pad.SetPosition(pt(hx, ry))
                fp.Add(pad)
                hole_idx += 1
                total_holes += 1
        board.Add(fp)
    print(f"Added {len(TABS)} mouse-bite tabs ({total_holes} NPTH {MB_DRILL_MM:.2f} mm holes)")


def build_panel():
    board = pcbnew.LoadBoard(SRC_PCB)
    board.GetDesignSettings().SetAuxOrigin(pt(0.0, 0.0))

    # Snapshot all original Board 1 items before mutating the board
    orig_fps = list(board.GetFootprints())
    orig_tracks = list(board.GetTracks())
    orig_zones = list(board.Zones())
    orig_drawings = list(board.GetDrawings())

    # Remove old Edge.Cuts from Board 1
    non_edge_drawings = []
    for d in orig_drawings:
        if d.GetLayer() == pcbnew.Edge_Cuts:
            board.Remove(d)
        else:
            non_edge_drawings.append(d)

    # Create isolated Board 2 nets (B2_<name>)
    net_map = {}
    for netcode, netinfo in board.GetNetsByNetcode().items():
        if netcode == 0:
            continue
        name = netinfo.GetNetname()
        if not name:
            continue
        b2_name = f"B2_{name}"
        b2_net = pcbnew.NETINFO_ITEM(board, b2_name)
        board.Add(b2_net)
        net_map[netcode] = b2_net

    shift = pt(0.0, SHIFT_Y)

    # Clone footprints
    for fp in orig_fps:
        dup = fp.Duplicate()
        dup.SetReference(f"{fp.GetReference()}_2")
        dup.Move(shift)
        for p in dup.Pads():
            old_nc = p.GetNetCode()
            if old_nc in net_map:
                p.SetNet(net_map[old_nc])
        board.Add(dup)

    # Clone tracks & vias
    for tr in orig_tracks:
        dup = tr.Duplicate()
        dup.Move(shift)
        old_nc = tr.GetNetCode()
        if old_nc in net_map:
            dup.SetNet(net_map[old_nc])
        board.Add(dup)

    # Clone zones (copper pours and keepout rules)
    for z in orig_zones:
        dup = z.Duplicate()
        dup.Move(shift)
        old_nc = z.GetNetCode()
        if old_nc in net_map:
            dup.SetNet(net_map[old_nc])
        board.Add(dup)

    # Clone non-Edge.Cuts graphic shapes & PCB texts
    for d in non_edge_drawings:
        dup = d.Duplicate()
        dup.Move(shift)
        board.Add(dup)

    add_panel_edge_cuts(board)
    add_mouse_bite_footprints(board)

    # Refill all copper zones cleanly
    filler = pcbnew.ZONE_FILLER(board)
    filler.Fill(board.Zones())

    # Recalculate connectivity
    conn = board.GetConnectivity()
    conn.RecalculateRatsnest()
    unconn_count = conn.GetUnconnectedCount(False)

    pcbnew.SaveBoard(PANEL_PCB, board)
    bb = board.GetBoardEdgesBoundingBox()
    print(f"Saved {PANEL_PCB}")
    print(f"Panel Edge.Cuts bounding box: {pcbnew.ToMM(bb.GetWidth()):.2f} x {pcbnew.ToMM(bb.GetHeight()):.2f} mm")
    print(f"Panel footprints={len(list(board.GetFootprints()))}, tracks/vias={len(list(board.GetTracks()))}, zones={len(list(board.Zones()))}, ratsnest_unconnected={unconn_count}")

    pcbnew.WriteDRCReport(board, DRC_REPORT, pcbnew.EDA_UNITS_MILLIMETRES, True)
    drc_text = open(DRC_REPORT, encoding="utf-8").read().replace(PRJ + "/", "")
    open(DRC_REPORT, "w", encoding="utf-8").write(drc_text)
    errors = len(re.findall(r"Severity: error", drc_text))
    unconn_match = re.search(r"\*\* Found (\d+) unconnected pads \*\*", drc_text)
    unconn_drc = int(unconn_match.group(1)) if unconn_match else -1
    fp_err_match = re.search(r"\*\* Found (\d+) Footprint errors \*\*", drc_text)
    fp_errs = int(fp_err_match.group(1)) if fp_err_match else -1
    print(f"DRC result: errors={errors}, unconnected_pads={unconn_drc}, footprint_errors={fp_errs}")
    if errors > 0 or unconn_drc != 0 or fp_errs != 0 or unconn_count != 0:
        print("DRC/Connectivity check reported issues! Inspect", DRC_REPORT)
        for line in drc_text.splitlines():
            if "Severity: error" in line or "edge_clearance" in line or "hole_clearance" in line or "copper_edge" in line:
                print(" ", line)
        sys.exit(1)


def export_panel_bom():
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
                for (val, fp, lcsc, _mpn, _is_smt), items in groups.items():
                    refs = []
                    for r, _ in items:
                        refs.append(r)
                        refs.append(f"{r}_2")
                    w.writerow([val, ", ".join(refs), fp.split(":")[-1], lcsc])
            else:
                w.writerow(["Comment", "Designator", "Footprint", "LCSC Part #", "Qty", "Assembly", "MPN / Spesifikasi", "Keterangan"])
                for (val, fp, lcsc, mpn, is_smt), items in groups.items():
                    refs = []
                    for r, _ in items:
                        refs.append(r)
                        refs.append(f"{r}_2")
                    fp_short = fp.split(":")[-1]
                    desc = items[0][1]
                    if len(items) > 1 and items[0][0].startswith("K"):
                        desc = "Relay 12V SPDT 15A (KONTAK, STARTER, REM, STANDAR, SEIN, BEEP)"
                    asm = "JLCPCB SMT (Bottom)" if is_smt else ("Jumper Tembaga PCB (Bottom)" if items[0][0].startswith("SJ") else "Manual (Top THT/Modul)")
                    w.writerow([val, ", ".join(refs), fp_short, lcsc, len(refs), asm, mpn, f"[Panel 1x2] {desc}"])
        print("Wrote", path, f"({len(groups)} unique lines, 2x qty)")

    write_grouped(os.path.join(OUT, f"{PANEL_NAME}_BOM_JLCPCB.csv"), only_smt=False)
    write_grouped(os.path.join(OUT, f"{PANEL_NAME}_BOM_PCBA_SMT.csv"), only_smt=True)


def export_panel_cpl():
    raw_pos = os.path.join(OUT, f"_{PANEL_NAME}_raw_pos.csv")
    run([
        "kicad-cli", "pcb", "export", "pos",
        "--format", "csv",
        "--units", "mm",
        "--use-drill-file-origin",
        "-o", raw_pos,
        PANEL_PCB,
    ])
    rot_offsets = {
        "SOIC-8_3.9x4.9mm_P1.27mm": -90,
        "TI_SO-PowerPAD-8": -90,
        "SOIC-16_3.9x9.9mm_P1.27mm": -90,
        "SMDIP-4_W9.53mm": -90,
        "SOT-23": 0,
        "SOT-23-5": 0,
        "SOT-23-6": 0,
        "D_SMA": 180,
        "D_SMB": 180,
        "D_SOD-123": 180,
        "LED_0805_2012Metric": 180,
        "Potentiometer_Bourns_TC33X_Vertical": 0,
        "L_Bourns_SRP7028A_7.3x6.6mm": 0,
    }
    base_smt = {ref for ref, p in PARTS.items() if p.get("smt", True)}
    smt_refs = base_smt | {f"{r}_2" for r in base_smt}
    out_cpl = os.path.join(OUT, f"{PANEL_NAME}_CPL_PCBA_SMT.csv")
    rows = 0
    with open(raw_pos, encoding="utf-8") as fin, open(out_cpl, "w", newline="", encoding="utf-8") as fout:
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
            rows += 1
    os.remove(raw_pos)
    expected = len(smt_refs)
    assert rows == expected, f"Expected {expected} SMD rows in CPL, got {rows}"
    print("Wrote", out_cpl, f"({rows} SMD parts = {len(base_smt)} x 2)")


def export_panel_gerbers():
    if os.path.exists(GERB_TMP):
        shutil.rmtree(GERB_TMP)
    os.makedirs(GERB_TMP, exist_ok=True)
    layers = "F.Cu,B.Cu,F.Paste,B.Paste,F.SilkS,B.SilkS,F.Mask,B.Mask,Edge.Cuts"
    run([
        "kicad-cli", "pcb", "export", "gerbers",
        "--layers", layers,
        "--subtract-soldermask",
        "--use-drill-file-origin",
        "-o", GERB_TMP + "/",
        PANEL_PCB,
    ])
    run([
        "kicad-cli", "pcb", "export", "drill",
        "--format", "excellon",
        "--excellon-units", "mm",
        "--generate-map",
        "--map-format", "gerberx2",
        "-o", GERB_TMP + "/",
        PANEL_PCB,
    ])
    zip_path = os.path.join(OUT, f"{PANEL_NAME}_Gerber_JLCPCB.zip")
    with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as zf:
        for fn in sorted(os.listdir(GERB_TMP)):
            zf.write(os.path.join(GERB_TMP, fn), fn)
    shutil.rmtree(GERB_TMP)
    print("Wrote", zip_path)


def export_panel_pngs():
    top_svg = os.path.join(OUT, "_panel_top.svg")
    bot_svg = os.path.join(OUT, "_panel_bot.svg")
    run([
        "kicad-cli", "pcb", "export", "svg",
        "--layers", "F.Cu,F.SilkS,F.Mask,Edge.Cuts",
        "--page-size-mode", "2",
        "--exclude-drawing-sheet",
        "-o", top_svg, PANEL_PCB,
    ])
    run([
        "kicad-cli", "pcb", "export", "svg",
        "--layers", "B.Cu,B.SilkS,B.Mask,Edge.Cuts",
        "--page-size-mode", "2",
        "--exclude-drawing-sheet",
        "--mirror",
        "-o", bot_svg, PANEL_PCB,
    ])
    run(["rsvg-convert", "-w", "1600", "-b", "#14191e", top_svg, "-o", os.path.join(OUT, f"{PANEL_NAME}_Top.png")])
    run(["rsvg-convert", "-w", "1600", "-b", "#14191e", bot_svg, "-o", os.path.join(OUT, f"{PANEL_NAME}_Bottom.png")])
    os.remove(top_svg)
    os.remove(bot_svg)
    print("Wrote panel visual PNGs")


def main():
    os.makedirs(OUT, exist_ok=True)
    build_panel()
    export_panel_bom()
    export_panel_cpl()
    export_panel_gerbers()
    export_panel_pngs()
    print("PANEL 1x2 EXPORTS COMPLETE in", OUT)


if __name__ == "__main__":
    main()
