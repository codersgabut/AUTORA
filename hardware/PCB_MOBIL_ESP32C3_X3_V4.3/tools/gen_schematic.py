"""Generate KiCad 7 schematic (Autora_MOBIL_ESP32C3_X3_V4.3.kicad_sch) from design.py."""
import os
import re
import sys
import uuid

sys.path.insert(0, os.path.dirname(__file__))
from design import PARTS, SCH_TITLE, REVISION  # noqa: E402

PRJ = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
NAME = "Autora_MOBIL_ESP32C3_X3_V4.3"
SYMDIRS = {"Sarama": os.path.join(PRJ, "lib", "Sarama.kicad_sym")}
KICAD_SYM_DIR = os.environ.get("KICAD_SYM_DIR", "/usr/share/kicad/symbols")
STUB = 2.54
PAPER, SCALE = "A2", 1.40  # posisi `sch` di design.py diskalakan ke A2 agar label tidak bertumpuk
PAGE_W, PAGE_H = 594.0, 420.0


def _counter():
    i = 0
    while True:
        i += 1
        yield i


_cnt = _counter()


def u():
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "sarama-v40-esp32c3-x1/" + str(next(_cnt))))


def find_block(text, start):
    depth = 0
    i = start
    in_str = False
    while i < len(text):
        c = text[i]
        if in_str:
            if c == "\\":
                i += 1
            elif c == '"':
                in_str = False
        elif c == '"':
            in_str = True
        elif c == "(":
            depth += 1
        elif c == ")":
            depth -= 1
            if depth == 0:
                return text[start:i + 1]
        i += 1
    raise ValueError("unbalanced")


_libcache = {}
_sch_libcache = None


def _load_existing_sch_libs():
    global _sch_libcache
    if _sch_libcache is not None:
        return _sch_libcache
    _sch_libcache = {}
    sch_path = os.path.join(PRJ, NAME + ".kicad_sch")
    if not os.path.exists(sch_path):
        return _sch_libcache
    text = open(sch_path, encoding="utf-8").read()
    m = re.search(r"\(lib_symbols\b", text)
    if not m:
        return _sch_libcache
    lib_sec = find_block(text, m.start())
    for sm in re.finditer(r'\(symbol "([^"]+:[^"]+)"', lib_sec):
        lid = sm.group(1)
        blk = find_block(lib_sec, sm.start())
        lines = blk.splitlines()
        if len(lines) > 1:
            indents = [len(ln) - len(ln.lstrip(" ")) for ln in lines[1:] if ln.strip()]
            trim = min(indents) if indents else 0
            trim = max(0, trim - 2)
            blk = "\n".join([lines[0]] + [ln[trim:] if len(ln) >= trim else ln for ln in lines[1:]])
        _sch_libcache[lid] = blk
    return _sch_libcache


def lib_symbol(lib_id):
    lib, name = lib_id.split(":")
    path = SYMDIRS.get(lib, os.path.join(KICAD_SYM_DIR, f"{lib}.kicad_sym"))
    if os.path.exists(path):
        if path not in _libcache:
            _libcache[path] = open(path, encoding="utf-8").read()
        text = _libcache[path]
        m = re.search(r'\(symbol "%s"' % re.escape(name), text)
        if m:
            block = find_block(text, m.start())
            if "(extends" in block:
                raise RuntimeError(f"{lib_id} uses extends; pick a base symbol")
            block = block.replace(f'(symbol "{name}"', f'(symbol "{lib_id}"', 1)
            return block
    cached = _load_existing_sch_libs()
    if lib_id in cached:
        return cached[lib_id]
    raise KeyError(lib_id)


def pins_of(block):
    out = {}
    for m in re.finditer(r"\(pin\s+\w+\s+\w+\s*\(at ([-\d.]+) ([-\d.]+) ([-\d.]+)\)", block):
        sub = find_block(block, m.start())
        num = re.search(r'\(number "([^"]*)"', sub).group(1)
        out[num] = (float(m.group(1)), float(m.group(2)), int(float(m.group(3))))
    return out


def units_of(block):
    """Return ordered dict {unit_num: {pin_num: (px, py, ang)}} for multi-unit or single-unit symbols."""
    units = {}
    for m in re.finditer(r'\(symbol "([^"]+)_(\d+)_(\d+)"', block):
        unit_idx = int(m.group(2))
        style_idx = int(m.group(3))
        if style_idx not in (0, 1):
            continue
        sub = find_block(block, m.start())
        sub_pins = pins_of(sub)
        if not sub_pins:
            continue
        target_u = 1 if unit_idx == 0 else unit_idx
        units.setdefault(target_u, {}).update(sub_pins)
    if not units:
        return {1: pins_of(block)}
    return dict(sorted(units.items()))


def body_of(block, unit):
    """Kotak gambar simbol (koordinat simbol, y ke atas) untuk unit tertentu."""
    xs, ys = [0.0], [0.0]
    for m in re.finditer(r'\(symbol "([^"]+)_(\d+)_(\d+)"', block):
        if int(m.group(2)) not in (0, unit) or int(m.group(3)) not in (0, 1):
            continue
        sub = find_block(block, m.start())
        for k in re.finditer(r"\((?:start|end|mid|center|xy) ([-\d.]+) ([-\d.]+)\)", sub):
            xs.append(float(k.group(1)))
            ys.append(float(k.group(2)))
    return min(xs), min(ys), max(xs), max(ys)


_boxes = []


def reserve(box):
    _boxes.append(box)


def free_spot(x, y, rel, gap=1.3):
    """Titik grid 2,54 mm terdekat dari (x, y) yang kotaknya `rel` tidak menyentuh apa pun yang sudah ada."""
    g = 2.54
    x0, y0 = round(x / g) * g, round(y / g) * g
    cand = sorted(((i, j) for i in range(-90, 91) for j in range(-70, 71)), key=lambda c: c[0] ** 2 + (1.3 * c[1]) ** 2)
    for i, j in cand:
        cx, cy = x0 + i * g, y0 + j * g
        b = (cx + rel[0] - gap, cy + rel[1] - gap, cx + rel[2] + gap, cy + rel[3] + gap)
        if b[0] < 12 or b[1] < 12 or b[2] > PAGE_W - 12 or b[3] > PAGE_H - 12 or (b[2] > PAGE_W - 125 and b[3] > PAGE_H - 48):
            continue
        if all(b[2] <= q[0] or b[0] >= q[2] or b[3] <= q[1] or b[1] >= q[3] for q in _boxes):
            _boxes.append(b)
            return cx, cy
    raise RuntimeError("skematik penuh")


def esc(s):
    return s.replace("\\", "\\\\").replace('"', '\\"')


def main():
    root_uuid = u()
    lib_blocks = {}
    items = []

    def prop(name, value, x, y, hide=False, justify="left"):
        h = " hide" if hide else ""
        return (f'    (property "{esc(name)}" "{esc(value)}" (at {x:.2f} {y:.2f} 0)\n'
                f'      (effects (font (size 1.27 1.27)) (justify {justify}){h}))\n')

    def label(net, x, y, ang):
        just = "left bottom" if ang in (0, 90) else "right bottom"
        items.append(f'  (label "{esc(net)}" (at {x:.2f} {y:.2f} {ang}) (fields_autoplaced)\n'
                     f'    (effects (font (size 1.27 1.27)) (justify {just}))\n    (uuid {u()}))\n')

    def wire(x1, y1, x2, y2):
        items.append(f'  (wire (pts (xy {x1:.2f} {y1:.2f}) (xy {x2:.2f} {y2:.2f}))\n'
                     f'    (stroke (width 0) (type default)) (uuid {u()}))\n')

    def noconn(x, y):
        items.append(f'  (no_connect (at {x:.2f} {y:.2f}) (uuid {u()}))\n')

    def text(t, x, y, size=1.8):
        x, y = x * SCALE, y * SCALE
        reserve((x, y - size * 1.3, x + len(t) * size * 0.95, y + size * 0.5))
        items.append(f'  (text "{esc(t)}" (at {x:.2f} {y:.2f} 0)\n'
                     f'    (effects (font (size {size} {size})) (justify left bottom)) (uuid {u()}))\n')

    def place(ref, lib_id, value, fp, pins, sx, sy, fields):
        if lib_id not in lib_blocks:
            lib_blocks[lib_id] = lib_symbol(lib_id)
        sym_units = units_of(lib_blocks[lib_id])
        for idx, (unit_num, sym_pins) in enumerate(sym_units.items()):
            bx1, by1, bx2, by2 = body_of(lib_blocks[lib_id], unit_num)
            rel = [bx1, -by2, bx2, -by1]
            side = False  # ada pin yang keluar ke kanan?
            for num, (px, py, ang) in sym_pins.items():
                out_ang = (ang + 180) % 360
                dx, dy = {0: (1, 0), 90: (0, -1), 180: (-1, 0), 270: (0, 1)}[out_ang]
                side = side or dx > 0
                net = pins.get(num) or ""
                ln = 1.5 if net == "NC" else STUB + 1.25 * len(net) + 0.6
                ex, ey = px + dx * ln, -py + dy * ln
                pad = 2.2
                rel = [min(rel[0], ex - (0 if dx else pad)), min(rel[1], ey - (0 if dy else pad)),
                       max(rel[2], ex + (0 if dx else 0.4)), max(rel[3], ey + (0 if dy else 0.4))]
            tw = 1.25 * max(len(ref), len(value))
            if side:  # tulisan di atas badan, di kanan kabel atas
                fx, fy1, fy2 = 2.6, -by2 - 4.2, -by2 - 1.9
            else:     # sisi kanan bebas: tulisan di kanan badan
                fx, fy1, fy2 = bx2 + 1.6, -1.2, 1.2
            rel = [min(rel[0], fx), min(rel[1], fy1 - 1.0), max(rel[2], fx + tw), max(rel[3], fy2 + 1.0)]
            ux, uy = free_spot((sx + idx * 25.4) * SCALE, sy * SCALE, rel)
            suid = u()
            if idx == 0:
                PARTS_UUID[ref] = suid
            s = (f'  (symbol (lib_id "{lib_id}") (at {ux:.2f} {uy:.2f} 0) (unit {unit_num})\n'
                 f'    (in_bom yes) (on_board yes) (dnp no)\n    (uuid {suid})\n')
            s += prop("Reference", ref, ux + fx, uy + fy1)
            s += prop("Value", value, ux + fx, uy + fy2)
            s += prop("Footprint", fp, ux, uy, hide=True)
            s += prop("Datasheet", "", ux, uy, hide=True)
            for k, v in fields.items():
                if v:
                    s += prop(k, v, ux, uy, hide=True)
            for num in sym_pins:
                s += f'    (pin "{num}" (uuid {u()}))\n'
            s += (f'    (instances (project "{NAME}" (path "/{root_uuid}" '
                  f'(reference "{ref}") (unit {unit_num}))))\n  )\n')
            items.append(s)
            for num, (px, py, ang) in sym_pins.items():
                ax, ay = ux + px, uy - py
                net = pins.get(num)
                if net is None:
                    raise KeyError(f"{ref} pin {num} has no net assignment")
                out_ang = (ang + 180) % 360
                dx, dy = {0: (1, 0), 90: (0, -1), 180: (-1, 0), 270: (0, 1)}[out_ang]
                if net == "NC":
                    noconn(ax, ay)
                    continue
                ex, ey = ax + dx * STUB, ay + dy * STUB
                wire(ax, ay, ex, ey)
                label(net, ex, ey, out_ang)

    PARTS_UUID = {}
    text("1. CATU DAYA B+ (SEKRING LUAR 10A) -> F1 2A + D2 SS310 (100V) + D1 SMBJ18A -> BUCK TI LMR14020SDDA (5.30V -> D7 -> ~4.98V, Iq 40uA)", 22.86, 30.48, 1.8)
    text("2. MCU ESP32-C3 SUPERMINI (BLE 5.0 + Wi-Fi): 74HC595D (GPIO2/7/8, /OE via U9 74LVC1G14) -> ULN2803A -> 8x RELAY + IMMO_CUT + IGN_SENSE", 22.86, 104.14, 1.55)
    text("3. INPUT SMD BOTTOM: VBAT (GPIO0 220k/33k+BAT54S), BTN (GPIO1), REM U4 (GPIO3), PINTU U5 (GPIO4), HBK U7 (GPIO5), SW-420 (GPIO6), RESET (GPIO9), RF433 (GPIO10), IGN U8 (GPIO21)", 22.86, 98.0, 1.35)
    text("4. DRIVER SMD BOTTOM: 74HC595D + U9 SN74LVC1G14 (/OE ~480ms 0-GLITCH) + ULN2803A (8-CH) + Q1 AO3422 55V + PTC1 500mA (IMMO_CUT)", 165.1, 106.68, 1.45)
    text("5. 8x RELAY HKE CMA51H 15A (TOP): K1 IG1, K2 ACC, K8 IG2/AC, K3 START, K4 UNLOCK, K5 LOCK, K6 SIRINE, K7 SEIN", 248.92, 27.94, 1.7)
    text("Box Hitam X3 (94.0 x 68.5 mm, R=7.5 mm) AUTORA CAR PRO V4.3 OEM PnP — 1-Side Bottom SMT PCBA JLCPCB", 248.92, 33.02, 1.45)

    for ref, p in PARTS.items():
        sx, sy = p["sch"]
        place(ref, p["lib"], p["value"], p["fp"], p["pins"], sx, sy,
              {"LCSC": p["lcsc"], "MPN": p["mpn"], "Keterangan": p["desc"]})

    for i, net in enumerate(["+12V", "GND", "B_PLUS", "+5V", "+3V3"]):
        ref = f"#FLG0{i + 1}"
        lib_id = "power:PWR_FLAG"
        if lib_id not in lib_blocks:
            lib_blocks[lib_id] = lib_symbol(lib_id)
        sx, sy = free_spot(40.64 + 25.4 * i, 22.86, (-6, -5, 6, STUB + 1.25 * len(net) + 0.6))
        items.append(
            f'  (symbol (lib_id "{lib_id}") (at {sx:.2f} {sy:.2f} 0) (unit 1)\n'
            f'    (in_bom yes) (on_board yes) (dnp no)\n    (uuid {u()})\n'
            + prop("Reference", ref, sx, sy - 4, hide=True)
            + prop("Value", "PWR_FLAG", sx, sy - 4)
            + prop("Footprint", "", sx, sy, hide=True)
            + prop("Datasheet", "~", sx, sy, hide=True)
            + f'    (pin "1" (uuid {u()}))\n'
            + f'    (instances (project "{NAME}" (path "/{root_uuid}" (reference "{ref}") (unit 1))))\n  )\n')
        wire(sx, sy, sx, sy + STUB)
        label(net, sx, sy + STUB, 270)

    title = (f'  (title_block\n    (title "{SCH_TITLE} {REVISION}")\n    (date "2026-12-28")\n'
             f'    (rev "{REVISION}")\n    (company "codersgabut / Autora SmartKey")\n'
             f'    (comment 1 "Box Hitam X3 (94.0x68.5mm) | ESP32-C3 SuperMini BLE 5.0 + LMR14020SDDA (Iq 40uA) + 74HC595D/U9 + ULN2803A + 8x Relay 15A + IMMO_CUT + IGN_SENSE + VBAT")\n'
             f'    (comment 2 "Firmware: Sarama_CarSmartKey_ESP32C3 (PCB_V43_X3=1, CDCOnBoot=cdc, VBAT 220k/33k)")\n  )\n')
    out = [f'(kicad_sch (version 20230121) (generator eeschema)\n  (uuid {root_uuid})\n  (paper "{PAPER}")\n',
           title, "  (lib_symbols\n"]
    for blk in lib_blocks.values():
        out.append("    " + blk.replace("\n", "\n    ") + "\n")
    out.append("  )\n")
    out.extend(items)
    out.append('  (sheet_instances (path "/" (page "1")))\n)\n')
    with open(os.path.join(PRJ, NAME + ".kicad_sch"), "w", encoding="utf-8") as f:
        f.write("".join(out))

    with open(os.path.join(PRJ, "tools", "sch_uuids.txt"), "w") as f:
        for ref, su in PARTS_UUID.items():
            f.write(f"{ref} {su}\n")

    net_pins = {}
    for ref, p in PARTS.items():
        for pin, net in p["pins"].items():
            if net != "NC":
                net_pins.setdefault(net, []).append(f"{ref}.{pin}")
    singles = [n for n, lst in net_pins.items() if len(lst) < 2]
    print(f"schematic written: {len(PARTS_UUID)} symbols, {len(net_pins)} nets, {len(singles)} single-pin nets")
    if singles:
        print("  WARNING single-pin nets:", singles)


if __name__ == "__main__":
    main()
