"""Generate KiCad 7 schematic (Autora_MOTOR_ESP8266_X1_V3.1.kicad_sch) from design.py."""
import os
import re
import sys
import uuid

sys.path.insert(0, os.path.dirname(__file__))
from design import PARTS, SCH_TITLE, REVISION  # noqa: E402

PRJ = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
NAME = "Autora_MOTOR_ESP8266_X1_V3.1"
SYMDIRS = {"Sarama": os.path.join(PRJ, "lib", "Sarama.kicad_sym")}
KICAD_SYM_DIR = "/usr/share/kicad/symbols"
if not os.path.isdir(KICAD_SYM_DIR):
    for _cand in [
        os.path.expandvars(r"%LOCALAPPDATA%\Programs\KiCad\10.0\share\kicad\symbols"),
        r"C:\Program Files\KiCad\10.0\share\kicad\symbols",
        r"C:\Program Files\KiCad\8.0\share\kicad\symbols",
        r"C:\Program Files\KiCad\7.0\share\kicad\symbols",
    ]:
        if os.path.isdir(_cand):
            KICAD_SYM_DIR = _cand
            break
STUB = 2.54


def _counter():
    i = 0
    while True:
        i += 1
        yield i


_cnt = _counter()


def u():
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "sarama-v31-x1/" + str(next(_cnt))))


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


_existing_sch = None


def lib_symbol(lib_id):
    global _existing_sch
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
    # Fallback: reuse embedded symbol from existing schematic if KiCad 10 renamed/removed it
    sch_path = os.path.join(PRJ, f"{NAME}.kicad_sch")
    if _existing_sch is None and os.path.exists(sch_path):
        _existing_sch = open(sch_path, encoding="utf-8").read()
    if _existing_sch:
        m = re.search(r'\(symbol "%s"' % re.escape(lib_id), _existing_sch)
        if m:
            return find_block(_existing_sch, m.start())
    raise KeyError(lib_id)


def pins_of(block):
    out = {}
    for m in re.finditer(r"\(pin\s+\w+\s+\w+\s*\(at ([-\d.]+) ([-\d.]+) ([-\d.]+)\)", block):
        sub = find_block(block, m.start())
        num = re.search(r'\(number "([^"]*)"', sub).group(1)
        out[num] = (float(m.group(1)), float(m.group(2)), int(float(m.group(3))))
    return out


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
        items.append(f'  (text "{esc(t)}" (at {x:.2f} {y:.2f} 0)\n'
                     f'    (effects (font (size {size} {size})) (justify left bottom)) (uuid {u()}))\n')

    def place(ref, lib_id, value, fp, pins, sx, sy, fields):
        if lib_id not in lib_blocks:
            lib_blocks[lib_id] = lib_symbol(lib_id)
        sym_pins = pins_of(lib_blocks[lib_id])
        suid = u()
        PARTS_UUID[ref] = suid
        s = (f'  (symbol (lib_id "{lib_id}") (at {sx:.2f} {sy:.2f} 0) (unit 1)\n'
             f'    (in_bom yes) (on_board yes) (dnp no)\n    (uuid {suid})\n')
        s += prop("Reference", ref, sx + 3.0, sy - 8.5)
        s += prop("Value", value, sx + 3.0, sy - 6.5)
        s += prop("Footprint", fp, sx, sy, hide=True)
        s += prop("Datasheet", "", sx, sy, hide=True)
        for k, v in fields.items():
            if v:
                s += prop(k, v, sx, sy, hide=True)
        for num in sym_pins:
            s += f'    (pin "{num}" (uuid {u()}))\n'
        s += (f'    (instances (project "{NAME}" (path "/{root_uuid}" '
              f'(reference "{ref}") (unit 1))))\n  )\n')
        items.append(s)
        for num, (px, py, ang) in sym_pins.items():
            ax, ay = sx + px, sy - py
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
    for ref, p in PARTS.items():
        sx, sy = p["sch"]
        place(ref, p["lib"], p["value"], p["fp"], p["pins"], sx, sy,
              {"LCSC": p["lcsc"], "MPN": p["mpn"], "Keterangan": p["desc"]})

    for i, net in enumerate(["+12V", "GND", "B_PLUS", "IGN_IN", "STR_BTN"]):
        ref = f"#FLG0{i + 1}"
        lib_id = "power:PWR_FLAG"
        if lib_id not in lib_blocks:
            lib_blocks[lib_id] = lib_symbol(lib_id)
        sx, sy = 30.48 + 20.32 * i, 22.86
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

    text("1. CATU DAYA B+ (15A) -> F1 2A + PROTEKSI OTOMOTIF -> BUCK SYNCHRONOUS TPS54302 (5.18V -> D7 -> ~4.88V)", 22.86, 30.48, 1.8)
    text("2. MCU WEMOS D1 MINI + PINOUT RESET (J_RST)", 22.86, 104.14, 1.9)
    text("3. INPUT SMD BOTTOM: OK-IN (D2), STARTER 2x KUNING (A0), RF433 (D1), SENSOR GETAR ON-BOARD SW-420 + TLV7031 (D0)", 88.9, 88.9, 1.7)
    text("4. DRIVER SMD BOTTOM: ULN2003ADR, OK-BEEP (D4), JOK BOOT-SAFE (D3)", 165.1, 83.82, 1.8)
    text("5. 6x RELAY HKE CMA51H (TOP) | B_PLUS INTERNAL KE COM K1/K5/K6", 248.92, 27.94, 1.9)
    text("Box Hitam X1 (70x45mm) ECO: Top=6x HKE+WeMos+C1+SW420 | Bottom=100% SMD (TPS54302+TLV7031)", 248.92, 33.02, 1.45)

    title = (f'  (title_block\n    (title "{SCH_TITLE} {REVISION}")\n    (date "2026-12-02")\n'
             f'    (rev "{REVISION}")\n    (company "codersgabut / Bikora")\n'
             f'    (comment 1 "Box Hitam X1 (70x45mm) ECO | Buck TPS54302 + Sensor Getar SW-420/TLV7031 On-Board")\n'
             f'    (comment 2 "Firmware: Sarama_SmartKey v5.5.3-sarama-ota (config.h tanpa perubahan)")\n  )\n')
    out = [f'(kicad_sch (version 20230121) (generator eeschema)\n  (uuid {root_uuid})\n  (paper "A3")\n',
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

    # Quick netlist integrity audit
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
