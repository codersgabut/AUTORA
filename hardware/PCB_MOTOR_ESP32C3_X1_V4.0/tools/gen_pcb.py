"""Generate KiCad 7 PCB (Autora_MOTOR_ESP32C3_X1_V4.0.kicad_pcb) + project (.kicad_pro) for Box Hitam X1 (70x45 mm)."""
import json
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
    REVISION,
    SCH_TITLE,
)

PRJ = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
NAME = "Autora_MOTOR_ESP32C3_X1_V4.0"
PCB_PATH = os.path.join(PRJ, NAME + ".kicad_pcb")
PRO_PATH = os.path.join(PRJ, NAME + ".kicad_pro")
DSN_PATH = os.path.join(PRJ, "tools", NAME + ".dsn")
KICAD_FP_DIR = "/usr/share/kicad/footprints"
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


MOUNT_HOLES = [
    ("H1", 3.5, 3.5),
    ("H2", 66.5, 3.5),
    ("H3", 3.5, 41.5),
    ("H4", 66.5, 41.5),
]


def notched_polygon(w, h, n=2.0, inset=0.0):
    i = inset
    r = max(0.5, 2.0 - i)
    return [
        (r, i), (w - r, i),
        (w - i, r), (w - i, h - r),
        (w - r, h - i), (r, h - i),
        (i, h - r), (i, r),
    ]


def add_notched_outline(board, w, h, n=2.0):
    r = 2.0
    d = r * (1.0 - 0.70710678)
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
    arcs = [
        ((w - r, 0), (w - d, d), (w, r)),
        ((w, h - r), (w - d, h - d), (w - r, h)),
        ((r, h), (d, h - d), (0, h - r)),
        ((0, r), (d, d), (r, 0)),
    ]
    for p1, pm, p2 in arcs:
        a = pcbnew.PCB_SHAPE(board)
        a.SetShape(pcbnew.SHAPE_T_ARC)
        a.SetLayer(pcbnew.Edge_Cuts)
        a.SetWidth(mm(0.15))
        a.SetArcGeometry(pt(*p1), pt(*pm), pt(*p2))
        board.Add(a)

    for ref, hx, hy in MOUNT_HOLES:
        fp = load_fp("MountingHole:MountingHole_3.2mm_M3")
        fp.SetReference(ref)
        fp.SetValue("Hole_5.0mm")
        fp.SetPosition(pt(hx, hy))
        fp.Reference().SetVisible(False)
        fp.Value().SetVisible(False)
        for pad in fp.Pads():
            pad.SetDrillSize(pcbnew.VECTOR2I(mm(5.0), mm(5.0)))
            pad.SetSize(pcbnew.VECTOR2I(mm(5.0), mm(5.0)))
        board.Add(fp)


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
    tb.SetDate("2026-12-18")
    tb.SetComment(0, "Box Hitam X1 (70x45mm) | ESP32-C3 SuperMini BLE 5.0 + LMR14020SDDA (Iq 40uA) + SW-420/LMV358 + ADC Aki 12V")
    tb.SetComment(1, "HighCurrent Top+Bottom 2x1.4mm (Closed Mask) | Firmware: Sarama_SmartKey_ESP32C3")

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
        if hasattr(fp, "SetLocalClearance"):
            fp.SetLocalClearance(0)
        x, y, rot = p["pcb"]
        fp.SetPosition(pt(x, y))
        fp.SetOrientationDegrees(rot)
        fp.Value().SetVisible(False)
        fp.Reference().SetTextSize(pcbnew.VECTOR2I(mm(0.8), mm(0.8)))
        fp.Reference().SetTextThickness(mm(0.15))

        dense_bot_passives = {
            "R1", "R2", "R3", "R4", "R5", "R6", "R11", "R12", "R13", "R14", "R15", "R16", "R17", "R18",
            "R19", "R20", "R21", "R22",
            "C2", "C2B", "C3A", "C3B", "C3C", "C4", "C5", "C6", "C8", "C9", "C10", "C11", "C12", "C13",
            "D4", "D3", "D6", "D8", "D9", "D10", "SJ1", "Q2",
        }
        if ref.startswith(("J_", "JP")) or ref in ("U1", "SW2", "RV1", "U2", "U6") or ref in dense_bot_passives:
            fp.Reference().SetVisible(False)
        elif ref in ("K5", "K6"):
            fp.Reference().SetPosition(pt(x + 2.2, y - 1.4))
        elif ref.startswith("K"):
            fp.Reference().SetPosition(pt(x, y - 0.5))
        elif ref in ("U3", "U4"):
            fp.Reference().SetPosition(pt(x, y))
        elif ref == "C1":
            fp.Reference().SetPosition(pt(12.5, 30.2))

        if ref in sch_uuids:
            fp.SetPath(pcbnew.KIID_PATH("/" + sch_uuids[ref]))

        for pad in fp.Pads():
            num = pad.GetNumber()
            if not num:
                continue
            if ref.startswith("J_"):
                if ref in ("J_BAT", "J_GND", "J_KON"):
                    pad.SetSize(pcbnew.VECTOR2I(mm(2.7), mm(2.7)))
                    pad.SetDrillSize(pcbnew.VECTOR2I(mm(1.5), mm(1.5)))
                else:
                    pad.SetSize(pcbnew.VECTOR2I(mm(2.4), mm(2.4)))
                    pad.SetDrillSize(pcbnew.VECTOR2I(mm(1.3), mm(1.3)))
            netname = p["pins"].get(num, "NC")
            if netname != "NC":
                pad.SetNet(nets[netname])
        board.Add(fp)
        if p.get("side") == "bot":
            fp.Flip(pt(x, y), False)
            fp.SetOrientationDegrees(rot)
            if ref in ("U3", "U4", "L1", "Q1"):
                fp.Reference().SetPosition(pt(x, y))
            elif ref == "F1":
                fp.Reference().SetPosition(pt(52.1, 3.0))
            elif ref == "D2":
                fp.Reference().SetPosition(pt(52.1, 11.9))
            elif ref == "D1":
                fp.Reference().SetPosition(pt(58.6, 11.4))
            elif ref == "D7":
                fp.Reference().SetPosition(pt(47.4, 35.8))

    # BLE/Wi-Fi 2.4GHz ceramic antenna copper keepout at ESP32-C3 SuperMini upper edge
    # (U1 at 28.5, 31.2 rot=180 -> USB-C at bottom y=37.7..42.7; ceramic antenna at top y=19.9..24.2)
    add_keepout(board, 23.0, 19.5, 34.0, 24.5)

    for ref, lbl, x, y in [
        ("K4", "STANDAR", 13.9, 5.2),
        ("K3", "REM", 26.55, 5.2),
        ("K2", "START", 39.2, 5.2),
        ("K1", "KONTAK", 51.85, 5.2),
        ("K5", "JOK", 52.4, 24.4),
        ("K6", "BEEP", 52.4, 37.2),
    ]:
        add_silk(board, lbl, x, y, size=0.8, thick=0.15)
    add_silk(board, "AUTORA PRO V1.0 - ESP32-C3", 25.0, 17.5, size=0.80, thick=0.15)

    # Silkscreen kotak panduan tancap langsung modul RF 433MHz RX500 (23.5..30 x 9 mm, berdiri tegak)
    rf_box = [(1.4, 8.2), (6.0, 8.2), (6.0, 37.4), (1.4, 37.4)]
    for i in range(4):
        x1, y1 = rf_box[i]
        x2, y2 = rf_box[(i + 1) % 4]
        seg = pcbnew.PCB_SHAPE(board)
        seg.SetShape(pcbnew.SHAPE_T_SEGMENT)
        seg.SetLayer(pcbnew.F_SilkS)
        seg.SetWidth(mm(0.15))
        seg.SetStart(pt(x1, y1))
        seg.SetEnd(pt(x2, y2))
        board.Add(seg)

    for lbl, x, y in [
        ("B+", 61.3, 9.0), ("GND", 69.1, 10.8),
        ("KON", 61.3, 12.6), ("IGN", 69.1, 14.4),
        ("STD1", 61.3, 16.2), ("STD2", 69.1, 18.0),
        ("REM1", 61.3, 19.8), ("REM2", 69.1, 21.6),
        ("STR1", 61.3, 23.4), ("STR2", 69.1, 25.2),
        ("JOK", 61.3, 27.0), ("-SIR", 69.1, 28.8),
        ("+SIR", 61.3, 30.6), ("BTN2", 69.1, 32.4),
        ("BTN1", 61.3, 34.2),
    ]:
        add_silk(board, lbl, x, y, size=0.80, thick=0.15, rot=90, layer=pcbnew.F_SilkS)

    add_silk(board, "-", 7.5, 19.0, size=0.80, thick=0.15)
    add_silk(board, "DO", 7.5, 22.8, size=0.80, thick=0.15, rot=90)
    add_silk(board, "+", 7.5, 26.62, size=0.80, thick=0.15)
    add_silk(board, "RX500", 3.7, 33.0, size=0.80, thick=0.15, rot=90)
    add_silk(board, "VIB", 10.5, 42.2, size=0.80, thick=0.15)
    add_silk(board, "ESP32-C3\nBLE 5.0", 28.5, 29.5, size=0.80, thick=0.15)
    add_silk(board, "AUTORA PRO V1.0\nESP32-C3", 13.5, 6.8, size=0.80, thick=0.15, rot=0, layer=pcbnew.B_SilkS)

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
                    x1, y1 = coords[i], -coords[i + 1]
                    x2, y2 = coords[i + 2], -coords[i + 3]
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
                edge_dist = min(x, BOARD_W - x, y, BOARD_H - y)
                if edge_dist - vdia / 2.0 < 0.255 and vdia > 0.60:
                    vdia = max(0.60, round((edge_dist - 0.26) * 2.0, 2))
                    vdrl = min(vdrl, 0.30)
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


def add_thermal_and_stitching_vias(board, gnd_net):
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

    # 4x thermal/GND vias under U2 (LMR14020SDDA PowerPAD at 40.8, 29.2)
    u2_thermal = [
        (40.1, 28.5), (41.5, 28.5),
        (40.1, 29.9), (41.5, 29.9),
    ]
    # Candidate GND stitching vias around board perimeter & key blocks (avoiding antenna keepout y=19.5..24.5)
    stitch = [
        (58.6, 4.2), (56.0, 12.2), (46.5, 14.5),
        (37.5, 24.5), (43.5, 32.0), (48.0, 32.0),
        (58.0, 36.5), (58.0, 42.0), (35.0, 43.2),
        (25.5, 43.2), (16.5, 43.2), (8.5, 35.5),
        (8.5, 23.0), (8.5, 14.5), (18.5, 15.5),
        (18.5, 3.2), (4.5, 12.0), (4.5, 30.0),
        (30.0, 43.2), (49.5, 43.2), (61.5, 41.5),
    ]
    placed = 0
    for vx, vy in u2_thermal + stitch:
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
    print(f"Placed {placed} thermal/GND stitching vias (clearance-checked)")


def reinforce_high_current_dual_layer(board, net_names=("B_PLUS", "KONTAK_NO"),
                                      min_width_mm=1.15, min_clr=0.22):
    """Duplicate HighCurrent (B_PLUS, KONTAK_NO) tracks onto the opposite copper layer
    with 0.80/0.40 mm stitching vias (keeping solder mask 100% closed for a clean finish).
    Only commits segments whose opposite-layer mirror is DRC-clear and anchored at both ends."""
    import math

    def _pt_seg_dist(px, py, x1, y1, x2, y2):
        dx, dy = x2 - x1, y2 - y1
        l2 = dx * dx + dy * dy
        if l2 < 1e-12:
            return math.hypot(px - x1, py - y1)
        t = max(0.0, min(1.0, ((px - x1) * dx + (py - y1) * dy) / l2))
        return math.hypot(px - (x1 + t * dx), py - (y1 + t * dy))

    def _orient(ax, ay, bx, by, cx, cy):
        return (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)

    def _segs_intersect(ax1, ay1, ax2, ay2, bx1, by1, bx2, by2):
        o1 = _orient(ax1, ay1, ax2, ay2, bx1, by1)
        o2 = _orient(ax1, ay1, ax2, ay2, bx2, by2)
        o3 = _orient(bx1, by1, bx2, by2, ax1, ay1)
        o4 = _orient(bx1, by1, bx2, by2, ax2, ay2)
        return (o1 * o2 < 0) and (o3 * o4 < 0)

    def _seg_seg_dist(ax1, ay1, ax2, ay2, bx1, by1, bx2, by2):
        if _segs_intersect(ax1, ay1, ax2, ay2, bx1, by1, bx2, by2):
            return 0.0
        return min(
            _pt_seg_dist(ax1, ay1, bx1, by1, bx2, by2),
            _pt_seg_dist(ax2, ay2, bx1, by1, bx2, by2),
            _pt_seg_dist(bx1, by1, ax1, ay1, ax2, ay2),
            _pt_seg_dist(bx2, by2, ax1, ay1, ax2, ay2),
        )

    def _seg_rect_dist(x1, y1, x2, y2, rx1, ry1, rx2, ry2):
        if (rx1 <= x1 <= rx2 and ry1 <= y1 <= ry2) or (rx1 <= x2 <= rx2 and ry1 <= y2 <= ry2):
            return 0.0
        edges = [
            (rx1, ry1, rx2, ry1), (rx2, ry1, rx2, ry2),
            (rx2, ry2, rx1, ry2), (rx1, ry2, rx1, ry1),
        ]
        return min(_seg_seg_dist(x1, y1, x2, y2, ex1, ey1, ex2, ey2) for ex1, ey1, ex2, ey2 in edges)

    def _in_keepout_or_edge(x1, y1, x2, y2, half_w):
        margin = half_w + 0.35
        if min(x1, x2) < margin or max(x1, x2) > BOARD_W - margin:
            return True
        if min(y1, y2) < margin or max(y1, y2) > BOARD_H - margin:
            return True
        # Corner mounting holes (Ø5.0 mm -> radius 2.5 mm)
        for _ref, hx, hy in MOUNT_HOLES:
            if _pt_seg_dist(hx, hy, x1, y1, x2, y2) < 2.5 + half_w + 0.30:
                return True
        # BLE/Wi-Fi 2.4 GHz ceramic antenna keepout (23.0..34.0, 19.5..24.5)
        if _seg_rect_dist(x1, y1, x2, y2, 23.0, 19.5, 34.0, 24.5) < half_w + 0.25:
            return True
        return False

    def _track_clear(x1, y1, x2, y2, width_mm, target_layer, net_code):
        half_w = width_mm / 2.0
        if _in_keepout_or_edge(x1, y1, x2, y2, half_w):
            return False
        for tr in board.GetTracks():
            if tr.GetNetCode() == net_code:
                # Avoid overlapping an existing identical-layer parallel segment
                if not isinstance(tr, pcbnew.PCB_VIA) and tr.GetLayer() == target_layer:
                    s, e = tr.GetStart(), tr.GetEnd()
                    sx, sy, ex, ey = s.x / 1e6, s.y / 1e6, e.x / 1e6, e.y / 1e6
                    mid_x, mid_y = (x1 + x2) / 2.0, (y1 + y2) / 2.0
                    if _pt_seg_dist(mid_x, mid_y, sx, sy, ex, ey) < 0.25:
                        return False
                continue
            if isinstance(tr, pcbnew.PCB_VIA):
                c = tr.GetPosition()
                d = _pt_seg_dist(c.x / 1e6, c.y / 1e6, x1, y1, x2, y2) - tr.GetWidth() / 2e6 - half_w
                if d < min_clr:
                    return False
            elif tr.GetLayer() == target_layer:
                s, e = tr.GetStart(), tr.GetEnd()
                d = _seg_seg_dist(x1, y1, x2, y2, s.x / 1e6, s.y / 1e6, e.x / 1e6, e.y / 1e6) - tr.GetWidth() / 2e6 - half_w
                if d < min_clr:
                    return False
        for fp in board.GetFootprints():
            for pad in fp.Pads():
                if pad.GetNetCode() == net_code:
                    continue
                is_pth = pad.GetAttribute() in (pcbnew.PAD_ATTRIB_PTH, pcbnew.PAD_ATTRIB_NPTH)
                if not is_pth and not pad.IsOnLayer(target_layer):
                    continue
                bb = pad.GetBoundingBox()
                d = _seg_rect_dist(
                    x1, y1, x2, y2,
                    bb.GetLeft() / 1e6, bb.GetTop() / 1e6,
                    bb.GetRight() / 1e6, bb.GetBottom() / 1e6,
                ) - half_w
                if d < min_clr:
                    return False
        return True

    def _via_clear(vx, vy, net_code, via_r=0.40):
        if _in_keepout_or_edge(vx, vy, vx, vy, via_r):
            return False
        for tr in board.GetTracks():
            if tr.GetNetCode() == net_code:
                if isinstance(tr, pcbnew.PCB_VIA):
                    c = tr.GetPosition()
                    if math.hypot(vx - c.x / 1e6, vy - c.y / 1e6) < 0.95:
                        return False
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
                bb = pad.GetBoundingBox()
                cx = max(bb.GetLeft() / 1e6, min(vx, bb.GetRight() / 1e6))
                cy = max(bb.GetTop() / 1e6, min(vy, bb.GetBottom() / 1e6))
                dist = math.hypot(vx - cx, vy - cy)
                if pad.GetNetCode() == net_code:
                    # Don't drop a via on top of a same-net PTH hole
                    if pad.GetAttribute() == pcbnew.PAD_ATTRIB_PTH and dist < via_r + 0.35:
                        return False
                    continue
                if dist < via_r + min_clr:
                    return False
        return True

    def _has_same_net_anchor(px, py, net_code, tol=0.55):
        for fp in board.GetFootprints():
            for pad in fp.Pads():
                if pad.GetNetCode() == net_code and pad.GetAttribute() == pcbnew.PAD_ATTRIB_PTH:
                    c = pad.GetPosition()
                    if math.hypot(px - c.x / 1e6, py - c.y / 1e6) <= tol:
                        return True
        for tr in board.GetTracks():
            if isinstance(tr, pcbnew.PCB_VIA) and tr.GetNetCode() == net_code:
                c = tr.GetPosition()
                if math.hypot(px - c.x / 1e6, py - c.y / 1e6) <= tol:
                    return True
        return False

    def _qpt(x, y):
        return (round(x, 2), round(y, 2))

    total_segs = 0
    total_vias = 0
    for net_name in net_names:
        net = board.FindNet(net_name)
        if net is None:
            continue
        net_code = net.GetNetCode()
        # Snapshot existing wide segments on this net
        orig_segs = []
        for tr in list(board.GetTracks()):
            if isinstance(tr, pcbnew.PCB_VIA) or tr.GetNetCode() != net_code:
                continue
            w = tr.GetWidth() / 1e6
            if w < min_width_mm:
                continue
            lay = tr.GetLayer()
            if lay not in (pcbnew.F_Cu, pcbnew.B_Cu):
                continue
            s, e = tr.GetStart(), tr.GetEnd()
            x1, y1, x2, y2 = s.x / 1e6, s.y / 1e6, e.x / 1e6, e.y / 1e6
            if math.hypot(x2 - x1, y2 - y1) < 0.25:
                continue
            opp = pcbnew.F_Cu if lay == pcbnew.B_Cu else pcbnew.B_Cu
            if _track_clear(x1, y1, x2, y2, w, opp, net_code):
                orig_segs.append((x1, y1, x2, y2, w, opp))

        # Prune any dangling leaf segments whose loose endpoint cannot be anchored
        active = list(orig_segs)
        changed = True
        while changed and active:
            changed = False
            deg = {}
            for x1, y1, x2, y2, _w, opp in active:
                k1, k2 = (_qpt(x1, y1), opp), (_qpt(x2, y2), opp)
                deg[k1] = deg.get(k1, 0) + 1
                deg[k2] = deg.get(k2, 0) + 1
            kept = []
            for seg in active:
                x1, y1, x2, y2, _w, opp = seg
                ok = True
                for px, py in ((x1, y1), (x2, y2)):
                    if deg[(_qpt(px, py), opp)] == 1:
                        if not (_has_same_net_anchor(px, py, net_code) or _via_clear(px, py, net_code)):
                            ok = False
                            break
                if ok:
                    kept.append(seg)
                else:
                    changed = True
            active = kept

        if not active:
            continue

        # Commit mirrored segments
        via_candidates = []
        seen_pts = set()
        for x1, y1, x2, y2, w, opp in active:
            add_track(board, x1, y1, x2, y2, w, opp, net, locked=False)
            total_segs += 1
            for px, py in ((x1, y1), (x2, y2)):
                k = _qpt(px, py)
                if k not in seen_pts:
                    seen_pts.add(k)
                    via_candidates.append((px, py))
            seg_len = math.hypot(x2 - x1, y2 - y1)
            if seg_len >= 4.0:
                n_mid = max(1, int(seg_len // 3.0))
                for m in range(1, n_mid + 1):
                    frac = m / (n_mid + 1.0)
                    via_candidates.append((x1 + frac * (x2 - x1), y1 + frac * (y2 - y1)))

        # Place 0.80/0.40 mm high-current stitching vias along duplicated tracks
        for vx, vy in via_candidates:
            if _has_same_net_anchor(vx, vy, net_code):
                continue
            if _via_clear(vx, vy, net_code, via_r=0.40):
                via = pcbnew.PCB_VIA(board)
                via.SetPosition(pt(vx, vy))
                via.SetViaType(pcbnew.VIATYPE_THROUGH)
                via.SetLayerPair(pcbnew.F_Cu, pcbnew.B_Cu)
                via.SetWidth(mm(0.80))
                via.SetDrill(mm(0.40))
                via.SetNet(net)
                board.Add(via)
                total_vias += 1

    print(f"Dual-layer HighCurrent reinforcement (closed solder mask): "
          f"+{total_segs} mirrored segments (1.40mm) + {total_vias} stitching vias (0.80/0.40mm)")


def finish_board(ses_path):
    board = pcbnew.LoadBoard(PCB_PATH)
    import_ses_direct(board, ses_path)

    reinforce_high_current_dual_layer(board)

    gnd = board.FindNet("GND")
    add_thermal_and_stitching_vias(board, gnd)
    add_gnd_zone(board, gnd, pcbnew.B_Cu, clearance=0.25)
    add_gnd_zone(board, gnd, pcbnew.F_Cu, clearance=0.25)

    filler = pcbnew.ZONE_FILLER(board)
    filler.Fill(board.Zones())

    board.Save(PCB_PATH)
    print(f"Saved routed board {PCB_PATH}")


if __name__ == "__main__":
    if len(sys.argv) >= 2 and sys.argv[1] == "--finish":
        finish_board(sys.argv[2])
    else:
        build_placed_board()
