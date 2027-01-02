"""Generate KiCad 7 PCB (Autora_MOBIL_ESP32C3_X3_V4.3.kicad_pcb) + project (.kicad_pro) for Box Hitam X3 (94.0 x 68.5 mm)."""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import pcbnew  # noqa: E402
from design import (  # noqa: E402
    BOARD_H,
    BOARD_W,
    CORNER_NOTCH,
    NETCLASSES,
    PARTS,
    POWER_WIRES,
    POWER_ZONES,
    WIDEN,
    REVISION,
    SCH_TITLE,
)

from power_copper import add_extra_wires, add_power_wires, add_power_zones, stitch_power_zones, widen_tracks  # noqa: E402

PRJ = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
NAME = "Autora_MOBIL_ESP32C3_X3_V4.3"
PCB_PATH = os.path.join(PRJ, NAME + ".kicad_pcb")
PRO_PATH = os.path.join(PRJ, NAME + ".kicad_pro")
DSN_PATH = os.path.join(PRJ, "tools", NAME + ".dsn")
KICAD_FP_DIR = os.environ.get("KICAD_FP_DIR", "/usr/share/kicad/footprints")
LOCAL_FP_DIR = os.path.join(PRJ, "lib")


def mm(v):
    return pcbnew.FromMM(float(v))


def pt(x, y):
    return pcbnew.VECTOR2I(mm(x), mm(y))


def load_sch_uuids():
    out = {}
    p = os.path.join(PRJ, "tools", "sch_uuids.txt")
    if os.path.exists(p):
        for line in open(p):
            parts = line.strip().split()
            if len(parts) == 2:
                out[parts[0]] = parts[1]
    return out


def write_kicad_pro():
    classes = []
    patterns = []
    for nc_name, width, clr, pats in NETCLASSES:
        classes.append({
            "bus_width": 12,
            "clearance": clr,
            "diff_pair_gap": 0.25,
            "diff_pair_via_gap": 0.25,
            "diff_pair_width": 0.2,
            "line_style": 0,
            "microvia_diameter": 0.3,
            "microvia_drill": 0.1,
            "name": nc_name,
            "pcb_color": "rgba(0, 0, 0, 0.000)",
            "schematic_color": "rgba(0, 0, 0, 0.000)",
            "track_width": width,
            "via_diameter": 0.8 if width >= 0.65 else 0.70,
            "via_drill": 0.4 if width >= 0.65 else 0.35,
            "wire_width": 6,
        })
        if nc_name != "Default":
            for p in pats:
                patterns.append({"netclass": nc_name, "pattern": p})
                patterns.append({"netclass": nc_name, "pattern": "/" + p})

    pro = {
        "board": {
            "3dviewports": [],
            "design_settings": {
                "defaults": {
                    "board_outline_line_width": 0.15,
                    "copper_line_width": 0.2,
                    "copper_text_size_h": 1.5,
                    "copper_text_size_v": 1.5,
                    "copper_text_thickness": 0.3,
                    "other_line_width": 0.15,
                    "silk_line_width": 0.15,
                    "silk_text_size_h": 0.9,
                    "silk_text_size_v": 0.9,
                    "silk_text_thickness": 0.15,
                },
                "rules": {
                    "min_clearance": 0.2,
                    "min_copper_edge_clearance": 0.35,
                    "min_hole_clearance": 0.25,
                    "min_hole_to_hole": 0.25,
                    "min_silk_clearance": 0.1,
                    "min_text_height": 0.8,
                    "min_text_thickness": 0.15,
                    "min_through_hole_diameter": 0.3,
                    "min_track_width": 0.2,
                    "min_via_annular_width": 0.15,
                    "min_via_diameter": 0.6,
                    "solder_mask_clearance": 0.05,
                    "solder_mask_min_width": 0.1,
                },
            },
            "layer_presets": [],
        },
        "boards": [],
        "cvpcb": {"equivalence_files": []},
        "erc": {"erc_exclusions": [], "meta": {"version": 0}},
        "libraries": {"pinned_footprint_libs": ["Sarama"], "pinned_symbol_libs": ["Sarama"]},
        "meta": {"filename": NAME + ".kicad_pro", "version": 1},
        "net_settings": {
            "classes": classes,
            "meta": {"version": 3},
            "net_colors": None,
            "netclass_assignments": None,
            "netclass_patterns": patterns,
        },
        "pcbnew": {"last_paths": {}, "page_layout_descr_file": ""},
        "schematic": {
            "legacy_lib_dir": "",
            "legacy_lib_list": [],
            "meta": {"version": 1},
        },
        "sheets": [],
        "text_variables": {},
    }
    with open(PRO_PATH, "w", encoding="utf-8") as f:
        json.dump(pro, f, indent=2)


MOUNT_HOLES = []


def notched_polygon(w, h, n=7.5, inset=0.0):
    """Return board polygon with 4 smooth round concave corner cutouts (R = n + inset)."""
    i = inset
    r = n + i
    pts = []
    # 4 concave quarter-circle corners: (cx, cy, start_deg, end_deg)
    corners = [
        (w, 0.0, 180.0, 90.0),   # Top-Right
        (w, h,   270.0, 180.0),  # Bottom-Right
        (0.0, h,   0.0, 270.0),  # Bottom-Left (0 -> -90)
        (0.0, 0.0, 90.0, 0.0),   # Top-Left
    ]
    # Top edge -> TR concave arc
    for cx, cy, a0, a1 in [
        (w, 0.0, 180.0, 90.0),
        (w, h,   270.0, 180.0),
        (0.0, h, 360.0, 270.0),
        (0.0, 0.0, 90.0, 0.0),
    ]:
        steps = 8
        for k in range(steps + 1):
            ang = math.radians(a0 + (a1 - a0) * k / steps)
            px = cx + r * math.cos(ang)
            py = cy + r * math.sin(ang)
            # Clamp to inset rectangle bounds
            px = max(i, min(w - i, px))
            py = max(i, min(h - i, py))
            pts.append((px, py))
    return pts


def add_notched_outline(board, w, h, n=7.5):
    """Draw 94.0 x 68.5 mm outline with 4 smooth round concave corner cutouts (R = n)."""
    r = float(n)
    d = r * 0.70710678
    segs = [
        (r, 0, w - r, 0),
        (w, r, w, h - r),
        (w - r, h, r, h),
        (0, h - r, 0, r),
    ]
    for x1, y1, x2, y2 in segs:
        s = pcbnew.PCB_SHAPE(board)
        s.SetShape(pcbnew.SHAPE_T_SEGMENT)
        s.SetLayer(pcbnew.Edge_Cuts)
        s.SetWidth(mm(0.15))
        s.SetStart(pt(x1, y1))
        s.SetEnd(pt(x2, y2))
        board.Add(s)
    # 4 concave quarter-circle arcs curving inward around the 4 corners
    arcs = [
        ((w - r, 0), (w - d, d),     (w, r)),      # Top-Right
        ((w, h - r), (w - d, h - d), (w - r, h)),  # Bottom-Right
        ((r, h),     (d, h - d),     (0, h - r)),  # Bottom-Left
        ((0, r),     (d, d),         (r, 0)),      # Top-Left
    ]
    for p1, pm, p2 in arcs:
        a = pcbnew.PCB_SHAPE(board)
        a.SetShape(pcbnew.SHAPE_T_ARC)
        a.SetLayer(pcbnew.Edge_Cuts)
        a.SetWidth(mm(0.15))
        a.SetArcGeometry(pt(*p1), pt(*pm), pt(*p2))
        board.Add(a)


def load_fp(fp_spec):
    lib, name = fp_spec.split(":")
    if lib == "Sarama":
        lib_path = os.path.join(LOCAL_FP_DIR, "Sarama.pretty")
    else:
        lib_path = os.path.join(KICAD_FP_DIR, lib + ".pretty")
    fp = pcbnew.FootprintLoad(lib_path, name)
    if fp is None:
        lib_path = os.path.join(LOCAL_FP_DIR, "Sarama.pretty")
        fp = pcbnew.FootprintLoad(lib_path, name)
    if fp is None:
        raise RuntimeError(f"Footprint not found: {fp_spec} in {lib_path}")
    fp.SetFPID(pcbnew.LIB_ID(lib, name))
    if name == "TI_SO-PowerPAD-8":
        fp.SetLocalClearance(0)
        for p in fp.Pads():
            p.SetLocalClearance(0)
    return fp


def add_silk(board, text, x, y, size=0.85, thick=0.15, rot=0, layer=pcbnew.F_SilkS,
             horiz=pcbnew.GR_TEXT_H_ALIGN_CENTER):
    t = pcbnew.PCB_TEXT(board)
    t.SetText(text)
    t.SetLayer(layer)
    t.SetPosition(pt(x, y))
    t.SetTextSize(pcbnew.VECTOR2I(mm(size), mm(size)))
    t.SetTextThickness(mm(thick))
    t.SetTextAngleDegrees(rot)
    t.SetHorizJustify(horiz)
    if layer == pcbnew.B_SilkS:
        t.SetMirrored(True)
    board.Add(t)


def add_track(board, x1, y1, x2, y2, width_mm, layer, net, locked=False):
    tr = pcbnew.PCB_TRACK(board)
    tr.SetStart(pt(x1, y1))
    tr.SetEnd(pt(x2, y2))
    tr.SetWidth(mm(width_mm))
    tr.SetLayer(layer)
    tr.SetNet(net)
    tr.SetLocked(locked)
    board.Add(tr)


def add_keepout(board, x1, y1, x2, y2):
    z = pcbnew.ZONE(board)
    z.SetIsRuleArea(True)
    if hasattr(z, "SetDoNotAllowCopperPour"):
        z.SetDoNotAllowCopperPour(True)
    elif hasattr(z, "SetDoNotAllowZoneFills"):
        z.SetDoNotAllowZoneFills(True)
    z.SetDoNotAllowTracks(True)
    z.SetDoNotAllowVias(True)
    lset = pcbnew.LSET()
    lset.AddLayer(pcbnew.F_Cu)
    lset.AddLayer(pcbnew.B_Cu)
    z.SetLayerSet(lset)
    outline = z.Outline()
    outline.NewOutline()
    for px, py in [(x1, y1), (x2, y1), (x2, y2), (x1, y2)]:
        outline.Append(mm(px), mm(py))
    board.Add(z)


def add_gnd_zone(board, gnd_net, layer, clearance=0.25):
    z = pcbnew.ZONE(board)
    z.SetNet(gnd_net)
    z.SetLayer(layer)
    z.SetLocalClearance(mm(clearance))
    z.SetMinThickness(mm(0.18))
    z.SetThermalReliefGap(mm(0.20))
    z.SetThermalReliefSpokeWidth(mm(0.25))
    z.SetPadConnection(pcbnew.ZONE_CONNECTION_FULL)
    z.SetIslandRemovalMode(pcbnew.ISLAND_REMOVAL_MODE_ALWAYS)
    outline = z.Outline()
    outline.NewOutline()
    for px, py in notched_polygon(BOARD_W, BOARD_H, CORNER_NOTCH, inset=0.45):
        outline.Append(mm(px), mm(py))
    board.Add(z)
    return z


def check_overlaps(board):
    top_boxes = []
    bot_boxes = []
    tht_pads = []

    for fp in board.GetFootprints():
        ref = fp.GetReference()
        is_bot = (fp.GetLayer() == pcbnew.B_Cu)
        crtyd_layer = pcbnew.B_CrtYd if is_bot else pcbnew.F_CrtYd
        pts = []
        for g in fp.GraphicalItems():
            if g.GetLayer() == crtyd_layer:
                bb = g.GetBoundingBox()
                pts.append((bb.GetLeft(), bb.GetTop(), bb.GetRight(), bb.GetBottom()))
        if pts:
            x1 = min(p[0] for p in pts)
            y1 = min(p[1] for p in pts)
            x2 = max(p[2] for p in pts)
            y2 = max(p[3] for p in pts)
        else:
            bb = fp.GetBoundingBox(False, False)
            x1, y1, x2, y2 = bb.GetLeft(), bb.GetTop(), bb.GetRight(), bb.GetBottom()
        rec = (ref, pcbnew.ToMM(x1), pcbnew.ToMM(y1), pcbnew.ToMM(x2), pcbnew.ToMM(y2))
        if is_bot:
            bot_boxes.append(rec)
        else:
            top_boxes.append(rec)
        for pad in fp.Pads():
            if pad.GetAttribute() == pcbnew.PAD_ATTRIB_PTH:
                pbb = pad.GetBoundingBox()
                tht_pads.append((
                    f"{ref}.{pad.GetNumber()}",
                    pcbnew.ToMM(pbb.GetLeft()) - 0.20,
                    pcbnew.ToMM(pbb.GetTop()) - 0.20,
                    pcbnew.ToMM(pbb.GetRight()) + 0.20,
                    pcbnew.ToMM(pbb.GetBottom()) + 0.20,
                ))

    overlaps = []
    for side_name, boxes in [("TOP", top_boxes), ("BOT", bot_boxes)]:
        for i in range(len(boxes)):
            r1, ax1, ay1, ax2, ay2 = boxes[i]
            for j in range(i + 1, len(boxes)):
                r2, bx1, by1, bx2, by2 = boxes[j]
                ox = min(ax2, bx2) - max(ax1, bx1)
                oy = min(ay2, by2) - max(ay1, by1)
                if ox > 0.05 and oy > 0.05:
                    overlaps.append((side_name, r1, r2, ox, oy, (ax1, ay1, ax2, ay2), (bx1, by1, bx2, by2)))

    tht_hits = []
    for r, bx1, by1, bx2, by2 in bot_boxes:
        for pname, px1, py1, px2, py2 in tht_pads:
            ox = min(bx2, px2) - max(bx1, px1)
            oy = min(by2, py2) - max(by1, py1)
            if ox > 0.05 and oy > 0.05:
                tht_hits.append((r, pname, ox, oy, (bx1, by1, bx2, by2), (px1, py1, px2, py2)))

    notches = [(ref, hx - 2.8, hy - 2.8, hx + 2.8, hy + 2.8) for ref, hx, hy in MOUNT_HOLES]
    oob = []
    for r, x1, y1, x2, y2 in top_boxes + bot_boxes:
        if r.startswith("H"):
            continue
        if x1 < 0.15 or y1 < 0.15 or x2 > BOARD_W - 0.15 or y2 > BOARD_H - 0.15:
            oob.append((r, "EDGE", x1, y1, x2, y2))
        for ntag, nx1, ny1, nx2, ny2 in notches:
            if min(x2, nx2) - max(x1, nx1) > 0.05 and min(y2, ny2) - max(y1, ny1) > 0.05:
                oob.append((r, f"HOLE_{ntag}", x1, y1, x2, y2))

    print(f"Placement check: {len(top_boxes)} TOP + {len(bot_boxes)} BOT footprints, "
          f"{len(overlaps)} courtyard overlaps, {len(tht_hits)} BOT-vs-THT-pad collisions, {len(oob)} edge/notch collisions")
    for side_name, r1, r2, ox, oy, b1, b2 in overlaps:
        print(f"  OVERLAP[{side_name}] {r1} <-> {r2} by {ox:.2f}x{oy:.2f}mm  {tuple(round(v,1) for v in b1)} vs {tuple(round(v,1) for v in b2)}")
    for r, pname, ox, oy, b1, b2 in tht_hits:
        print(f"  THT_HIT {r} <-> {pname} by {ox:.2f}x{oy:.2f}mm  {tuple(round(v,1) for v in b1)} vs {tuple(round(v,1) for v in b2)}")
    for r, why, x1, y1, x2, y2 in oob:
        print(f"  {why:8s} {r}: [{x1:.1f}..{x2:.1f}, {y1:.1f}..{y2:.1f}]")
    return len(overlaps) + len(tht_hits) + len(oob)


def build_placed_board():
    write_kicad_pro()
    board = pcbnew.NewBoard(PCB_PATH)

    tb = board.GetTitleBlock()
    tb.SetTitle(f"{SCH_TITLE} {REVISION}")
    tb.SetRevision(REVISION)
    tb.SetCompany("codersgabut / Autora")
    tb.SetDate("2026-12-28")
    tb.SetComment(0, "Box Hitam X3 (94.0x68.5mm) | ESP32-C3 SuperMini BLE 5.0 + LMR14020SDDA (Iq 40uA) + 8x CMA51H + IMMO_CUT + IGN_SENSE")
    tb.SetComment(1, "Arus besar: bidang tembaga lebar sisi Top | Firmware: Sarama_CarSmartKey_ESP32C3")

    ds = board.GetDesignSettings()
    ds.SetCopperLayerCount(2)
    ds.m_TrackMinWidth = mm(0.2)
    ds.m_ViasMinSize = mm(0.6)
    ds.m_ViasMinDrill = mm(0.3)
    ds.m_MinClearance = mm(0.15)
    ds.m_CopperEdgeClearance = mm(0.25)
    ds.m_HoleToHoleMin = mm(0.25)
    ds.m_HoleClearance = mm(0.25)
    ds.m_MinSilkTextHeight = mm(0.8)
    ds.m_MinSilkTextThickness = mm(0.15)
    ds.m_SilkClearance = mm(0.1)

    nc_def = ds.m_NetSettings.GetDefaultNetclass() if hasattr(ds.m_NetSettings, "GetDefaultNetclass") else ds.m_NetSettings.m_DefaultNetClass
    nc_def.SetTrackWidth(mm(0.25))
    nc_def.SetClearance(mm(0.15))
    nc_def.SetViaDiameter(mm(0.60))
    nc_def.SetViaDrill(mm(0.30))

    add_notched_outline(board, BOARD_W, BOARD_H, n=CORNER_NOTCH)

    net_names = sorted({n for p in PARTS.values() for n in p["pins"].values() if n != "NC"})
    nets = {}
    for i, name in enumerate(net_names, 1):
        ni = pcbnew.NETINFO_ITEM(board, name, i)
        board.Add(ni)
        nets[name] = ni

    sch_uuids = load_sch_uuids()
    for ref, p in PARTS.items():
        fp = load_fp(p["fp"])
        fp.SetReference(ref)
        fp.SetValue(p["value"])
        x, y, rot = p["pcb"]
        fp.SetPosition(pt(x, y))
        fp.SetOrientationDegrees(rot)
        fp.Value().SetVisible(False)
        fp.Reference().SetTextSize(pcbnew.VECTOR2I(mm(0.8), mm(0.8)))
        fp.Reference().SetTextThickness(mm(0.15))

        dense_bot_passives = {
            "R1", "R2", "R3", "R4", "R5", "R6", "R7", "R8", "R11", "R12", "R13", "R14", "R15", "R16",
            "R17", "R18", "R23", "R24", "R25", "R26", "R27", "R28", "R29", "R30",
            "R31", "R32", "R33", "R34", "R35", "R36", "R37", "R38",
            "C2", "C2B", "C3A", "C3B", "C3C", "C4", "C5", "C6", "C7", "C8", "C9", "C10", "C11", "C12",
            "C13", "C14", "C15", "C16", "C17",
            "D4", "D3", "D5", "D6", "D8", "D9", "D10", "D11", "D12", "D13", "D14", "D15", "D16", "D17",
            "PTC1", "SJ1", "U6",
        }
        if ref.startswith(("J_", "JP")) or ref in ("U1", "SW1", "SW2", "U2") or ref in dense_bot_passives:
            fp.Reference().SetVisible(False)
        elif ref.startswith("K"):
            fp.Reference().SetPosition(pt(x, y - 0.5))
        elif ref in ("U3A", "U3B", "U4", "U5", "U7", "U8", "U9", "Q1", "Q2"):
            fp.Reference().SetPosition(pt(x, y))
        elif ref == "C1":
            fp.Reference().SetPosition(pt(12.5, 40.2))

        if ref in sch_uuids:
            fp.SetPath(pcbnew.KIID_PATH("/" + sch_uuids[ref]))

        for pad in fp.Pads():
            num = pad.GetNumber()
            if not num:
                continue
            netname = p["pins"].get(num, "NC")
            if netname != "NC":
                pad.SetNet(nets[netname])
        board.Add(fp)
        if p.get("side") == "bot":
            fp.Flip(pt(x, y), False)
            fp.SetOrientationDegrees(rot)
            if ref in ("U3A", "U3B", "U4", "U5", "U7", "U8", "L1"):
                fp.Reference().SetPosition(pt(x, y))
            elif ref in ("F1", "D2", "D1", "D7", "D9", "Q1", "U9"):
                fp.Reference().SetVisible(False)

    # BLE/Wi-Fi antenna copper keepout at ESP32-C3 SuperMini top-right antenna edge (U1 at 80.5, 20.5)
    add_keepout(board, 75.5, 1.5, 85.5, 5.5)

    # Silkscreen 8 Relay Mobil (HKE CMA51H-S-DC12V-C) — 2 baris x 4 relay
    for ref, lbl, x, y in [
        ("K2", "ACC",    19.5, 7.2),
        ("K1", "ON/IG1", 32.7, 7.2),
        ("K8", "IG2/AC", 45.9, 7.2),
        ("K3", "START",  59.1, 7.2),
        ("K4", "UNLOCK", 19.5, 25.2),
        ("K5", "LOCK",   32.7, 25.2),
        ("K6", "SIRINE", 45.9, 25.2),
        ("K7", "SEIN",   59.1, 25.2),
    ]:
        add_silk(board, lbl, x, y, size=0.80, thick=0.15)
    add_silk(board, "AUTORA CAR PRO\nV4.3 X3 FLAGSHIP", 40.0, 44.5, size=0.85, thick=0.15)

    # Silkscreen kotak panduan tancap langsung modul RF 433MHz RX500 (23.5 x 9 mm berdiri; pin di ujung atas)
    rf_box = [(3.7, 16.8), (9.1, 16.8), (9.1, 41.0), (3.7, 41.0)]
    for i in range(4):
        x1, y1 = rf_box[i]
        x2, y2 = rf_box[(i + 1) % 4]
        seg = pcbnew.PCB_SHAPE(board)
        seg.SetShape(pcbnew.SHAPE_T_SEGMENT)
        seg.SetLayer(pcbnew.F_SilkS)
        seg.SetWidth(mm(0.14))
        seg.SetStart(pt(x1, y1))
        seg.SetEnd(pt(x2, y2))
        board.Add(seg)

    # Label 4 soket siku di tepi bawah. Tinggi huruf 0,8 mm / tebal 0,15 mm = batas cetak JLCPCB.
    for lyr, y_pwr, y_xh in [(pcbnew.F_SilkS, 51.6, 55.2), (pcbnew.B_SilkS, 57.0, 61.0)]:
        for x0, pitch, y, names in [
            (10.3, 3.96, y_pwr, ["B+", "GND", "ACC", "IG1", "IG2", "STR", "SEIN"]),
            (40.0, 2.50, y_xh, ["UNC", "UC", "UNO", "LNC", "LC", "LNO"]),
            (59.2, 2.50, y_xh, ["REM", "PNT", "HBK", "+BZ", "IMM", "IGN"]),
            (78.3, 2.50, y_xh, ["BTN", "5V", "GND"]),
        ]:
            for i, lbl in enumerate(names):
                add_silk(board, lbl, x0 + i * pitch, y, size=0.80, thick=0.15, rot=90 if pitch < 3 else 0, layer=lyr)
    for lbl, x in [("CENTRAL LOCK", 46.2), ("SENSOR", 65.4), ("TOMBOL", 80.8)]:
        add_silk(board, lbl, x, 53.0, size=0.80, thick=0.15)

    # Label sisi Top (relay/modul)
    add_silk(board, "SW-420", 78.5, 42.5, size=0.80, thick=0.15)
    add_silk(board, "-", 2.8, 18.5, size=0.70, thick=0.14)
    add_silk(board, "DO", 2.8, 22.3, size=0.70, thick=0.14, rot=90)
    add_silk(board, "+", 2.8, 26.12, size=0.70, thick=0.14)
    add_silk(board, "RX500", 6.4, 33.0, size=0.80, thick=0.15, rot=90)
    add_silk(board, "ANT", 6.4, 39.5, size=0.65, thick=0.14)
    add_silk(board, "ESP32-C3\nBLE 5.0", 80.5, 20.5, size=0.80, thick=0.15)

    # Label sisi Bottom (SMD, terlihat saat tutup box dibuka)
    add_silk(board, "AUTORA CAR PRO V4.3 - BOX X3 - REV 2026-12-28", 47.0, 1.7, size=0.80, thick=0.15, layer=pcbnew.B_SilkS)
    add_silk(board, "RESET 5s", 80.5, 41.6, size=0.80, thick=0.15, layer=pcbnew.B_SilkS)
    add_silk(board, "PWR", 69.5, 39.2, size=0.80, thick=0.15, layer=pcbnew.B_SilkS)

    add_power_wires(board, POWER_WIRES)

    overlaps = check_overlaps(board)
    board.Save(PCB_PATH)
    ok = pcbnew.ExportSpecctraDSN(board, DSN_PATH)
    print(f"Saved {PCB_PATH}; ExportSpecctraDSN -> {ok} ({DSN_PATH})")
    return overlaps


def _parse_sexp(text):
    import re
    tokens = re.findall(r'\(|\)|"(?:[^"\\]|\\.)*"|[^\s()]+', text)
    stack = [[]]
    for tok in tokens:
        if tok == "(":
            stack.append([])
        elif tok == ")":
            node = stack.pop()
            stack[-1].append(node)
        else:
            stack[-1].append(tok[1:-1] if tok.startswith('"') else tok)
    return stack[0][0]


def _keep_in(x, y, width):
    """Geser jalur yang menempel tepi agar tembaga >= 0,275 mm dari garis papan."""
    m = 0.275 + width / 2.0
    return max(m, min(BOARD_W - m, x)), max(m, min(BOARD_H - m, y))


def import_ses_direct(board, ses_path):
    root = _parse_sexp(open(ses_path, encoding="utf-8").read())
    routes = next(x for x in root if isinstance(x, list) and x[0] == "routes")
    res = next(x for x in routes if isinstance(x, list) and x[0] == "resolution")
    unit, mult = res[1], float(res[2])
    scale_mm = 1.0 / (mult * 1000.0) if unit == "um" else 0.0254 / mult
    net_out = next(x for x in routes if isinstance(x, list) and x[0] == "network_out")

    layer_map = {"F.Cu": pcbnew.F_Cu, "B.Cu": pcbnew.B_Cu}
    ntracks = 0
    nvias = 0
    for item in net_out[1:]:
        if not (isinstance(item, list) and item[0] == "net"):
            continue
        netname = item[1]
        net = board.FindNet(netname)
        if net is None:
            print("  WARN: net not found in board:", netname)
            continue
        for elem in item[2:]:
            if not isinstance(elem, list):
                continue
            if elem[0] == "wire":
                path = next((c for c in elem[1:] if isinstance(c, list) and c[0] == "path"), None)
                if not path:
                    continue
                layer = layer_map.get(path[1])
                if layer is None:
                    continue
                width_mm = float(path[2]) * scale_mm
                coords = [float(v) * scale_mm for v in path[3:]]
                for i in range(0, len(coords) - 2, 2):
                    x1, y1 = _keep_in(coords[i], -coords[i + 1], width_mm)
                    x2, y2 = _keep_in(coords[i + 2], -coords[i + 3], width_mm)
                    if abs(x1 - x2) < 1e-4 and abs(y1 - y2) < 1e-4:
                        continue
                    add_track(board, x1, y1, x2, y2, width_mm, layer, net, locked=False)
                    ntracks += 1
            elif elem[0] == "via":
                import re
                m = re.search(r"_(\d+):(\d+)_um", elem[1])
                vdia = int(m.group(1)) / 1000.0 if m else 0.65
                vdrl = int(m.group(2)) / 1000.0 if m else 0.30
                x = float(elem[2]) * scale_mm
                y = -float(elem[3]) * scale_mm
                via = pcbnew.PCB_VIA(board)
                via.SetPosition(pt(x, y))
                via.SetViaType(pcbnew.VIATYPE_THROUGH)
                via.SetLayerPair(pcbnew.F_Cu, pcbnew.B_Cu)
                via.SetWidth(mm(vdia))
                via.SetDrill(mm(vdrl))
                via.SetNet(net)
                board.Add(via)
                nvias += 1
    print(f"Imported {ntracks} track segments and {nvias} vias from {ses_path}")


def add_u2_thermal_vias(board, gnd_net):
    import math
    gnd_code = gnd_net.GetNetCode()

    def _pt_seg_dist(px, py, x1, y1, x2, y2):
        dx, dy = x2 - x1, y2 - y1
        l2 = dx * dx + dy * dy
        if l2 == 0:
            return math.hypot(px - x1, py - y1)
        t = max(0.0, min(1.0, ((px - x1) * dx + (py - y1) * dy) / l2))
        return math.hypot(px - (x1 + t * dx), py - (y1 + t * dy))

    def _via_clear(vx, vy, via_r=0.30, min_clr=0.32):
        for tr in board.GetTracks():
            if tr.GetNetCode() == gnd_code:
                continue
            if isinstance(tr, pcbnew.PCB_VIA):
                c = tr.GetPosition()
                d = math.hypot(vx - c.x / 1e6, vy - c.y / 1e6) - tr.GetWidth() / 2e6 - via_r
            else:
                s, e = tr.GetStart(), tr.GetEnd()
                d = _pt_seg_dist(vx, vy, s.x / 1e6, s.y / 1e6, e.x / 1e6, e.y / 1e6) - tr.GetWidth() / 2e6 - via_r
            if d < min_clr:
                return False
        for fp in board.GetFootprints():
            for pad in fp.Pads():
                if pad.GetNetCode() == gnd_code:
                    continue
                bb = pad.GetBoundingBox()
                cx = max(bb.GetLeft() / 1e6, min(vx, bb.GetRight() / 1e6))
                cy = max(bb.GetTop() / 1e6, min(vy, bb.GetBottom() / 1e6))
                if math.hypot(vx - cx, vy - cy) < via_r + min_clr:
                    return False
        return True

    # 4x thermal/GND vias under U2 (LMR14020SDDA PowerPAD at 26.0, 9.0)
    placed = 0
    for vx, vy in [(25.3, 8.3), (26.7, 8.3), (25.3, 9.7), (26.7, 9.7)]:
        if _via_clear(vx, vy):
            via = pcbnew.PCB_VIA(board)
            via.SetPosition(pt(vx, vy))
            via.SetViaType(pcbnew.VIATYPE_THROUGH)
            via.SetLayerPair(pcbnew.F_Cu, pcbnew.B_Cu)
            via.SetWidth(mm(0.60))
            via.SetDrill(mm(0.30))
            via.SetNet(gnd_net)
            board.Add(via)
            placed += 1
    print(f"Placed {placed} U2 PowerPAD thermal vias (clearance-checked)")


def finish_board(ses_path):
    board = pcbnew.LoadBoard(PCB_PATH)
    import_ses_direct(board, ses_path)

    add_extra_wires(board, os.path.join(PRJ, "tools", "extra_wires.json"))
    widen_tracks(board, WIDEN)

    gnd = board.FindNet("GND")
    add_u2_thermal_vias(board, gnd)
    add_gnd_zone(board, gnd, pcbnew.B_Cu, clearance=0.25)
    add_gnd_zone(board, gnd, pcbnew.F_Cu, clearance=0.25)

    add_power_zones(board, POWER_ZONES)

    filler = pcbnew.ZONE_FILLER(board)
    filler.Fill(board.Zones())
    stitch_power_zones(board, POWER_ZONES)
    filler.Fill(board.Zones())

    board.Save(PCB_PATH)
    print(f"Saved routed board {PCB_PATH}")


if __name__ == "__main__":
    if len(sys.argv) >= 2 and sys.argv[1] == "--finish":
        finish_board(sys.argv[2])
    else:
        build_placed_board()
