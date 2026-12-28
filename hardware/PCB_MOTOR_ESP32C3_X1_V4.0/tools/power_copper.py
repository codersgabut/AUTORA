"""Tembaga arus besar: jalur utama terkunci (sebelum autoroute) + bidang tembaga (sesudahnya).

Data ada di design.py:
  POWER_WIRES = [(net, layer "F"/"B"/"V" (via), lebar_mm, [(x, y), ...]), ...]
  POWER_ZONES = [(net, "F"/"B"/"FB", [(x, y), ...]), ...]
"""
import json
import math
import os

import pcbnew

LAYER = {"F": pcbnew.F_Cu, "B": pcbnew.B_Cu}


def _pt(x, y):
    return pcbnew.VECTOR2I(pcbnew.FromMM(float(x)), pcbnew.FromMM(float(y)))


def add_power_wires(board, wires):
    n = 0
    for net_name, lay, width, pts in wires:
        net = board.FindNet(net_name)
        if lay == "V":  # via: lebar = diameter, lubang 0,4 mm
            for x, y in pts:
                v = pcbnew.PCB_VIA(board)
                v.SetPosition(_pt(x, y))
                v.SetViaType(pcbnew.VIATYPE_THROUGH)
                v.SetLayerPair(pcbnew.F_Cu, pcbnew.B_Cu)
                v.SetWidth(pcbnew.FromMM(width))
                v.SetDrill(pcbnew.FromMM(0.40))
                v.SetNet(net)
                v.SetLocked(True)
                board.Add(v)
            continue
        for (x1, y1), (x2, y2) in zip(pts, pts[1:]):
            t = pcbnew.PCB_TRACK(board)
            t.SetStart(_pt(x1, y1))
            t.SetEnd(_pt(x2, y2))
            t.SetWidth(pcbnew.FromMM(width))
            t.SetLayer(LAYER[lay])
            t.SetNet(net)
            t.SetLocked(True)
            board.Add(t)
            n += 1
    print(f"Jalur arus besar terkunci: {n} ruas")


def widen_tracks(board, limits, clearance=0.23, edge=0.35):
    """Tebalkan tiap ruas net terpilih sampai batas `limits` {net: mm} selama jarak ke tembaga net lain & tepi tetap aman."""
    clr = pcbnew.FromMM(clearance)
    tracks = list(board.GetTracks())
    pads = [p for f in board.GetFootprints() for p in f.Pads()]
    ps = pcbnew.SHAPE_POLY_SET()
    board.GetBoardPolygonOutlines(ps)
    keep = [z.GetBoundingBox() for z in board.Zones() if z.GetIsRuleArea()]
    n = 0
    for t in tracks:
        lim = limits.get(t.GetNetname())
        if lim is None or isinstance(t, pcbnew.PCB_VIA) or t.IsLocked():
            continue
        lay, net, w0 = t.GetLayer(), t.GetNetCode(), t.GetWidth()
        others = [o for o in tracks if o.GetNetCode() != net and (isinstance(o, pcbnew.PCB_VIA) or o.GetLayer() == lay)]
        obst = [p for p in pads if (p.GetNetCode() != net or p.GetNetCode() == 0) and
                (p.IsOnLayer(lay) or p.GetAttribute() in (pcbnew.PAD_ATTRIB_PTH, pcbnew.PAD_ATTRIB_NPTH))]
        w = pcbnew.FromMM(lim)
        while w > w0:
            t.SetWidth(int(w))
            sh = t.GetEffectiveShape()
            bb = t.GetBoundingBox()
            bb.Inflate(clr)
            ok = not any(bb.Intersects(k) for k in keep)
            m = pcbnew.FromMM(edge)
            ok = ok and bb.GetLeft() + clr > m and bb.GetTop() + clr > m
            ok = ok and all(not ps.CollideEdge(q, None, int(w / 2 + m)) for q in (t.GetStart(), t.GetEnd()))
            ok = ok and all(not (bb.Intersects(o.GetBoundingBox()) and sh.Collide(o.GetEffectiveShape(), clr)) for o in others)
            ok = ok and all(not (bb.Intersects(p.GetBoundingBox()) and sh.Collide(p.GetEffectiveShape(), pcbnew.FromMM(0.25))) for p in obst)
            if ok:
                n += 1
                break
            w -= pcbnew.FromMM(0.05)
        else:
            t.SetWidth(w0)
    print(f"Ruas ditebalkan: {n}")


def _cut(board, net_code, layers, a, b, need):
    """Buang jalur GND hasil autoroute yang terpotong jalur pelengkap (bidang GND menyambungkannya lagi)."""
    from pcbnew import SEG
    gone = 0
    for t in list(board.GetTracks()):
        if t.GetNetname() != "GND" or (not isinstance(t, pcbnew.PCB_VIA) and t.GetLayer() not in layers):
            continue
        d = SEG(t.GetStart(), t.GetEnd()).Distance(SEG(a, b))
        if d < need + t.GetWidth() / 2:
            board.Remove(t)
            gone += 1
    return gone


def add_extra_wires(board, path):
    """Pelengkap sambungan yang tidak selesai oleh autorouter (tools/extra_wires.json)."""
    if not os.path.exists(path):
        return
    cut = n = 0
    for w in json.load(open(path)):
        net = board.FindNet(w["net"])
        if "via" in w:
            v = pcbnew.PCB_VIA(board)
            v.SetPosition(_pt(*w["via"]))
            v.SetViaType(pcbnew.VIATYPE_THROUGH)
            v.SetLayerPair(pcbnew.F_Cu, pcbnew.B_Cu)
            v.SetWidth(pcbnew.FromMM(0.60))
            v.SetDrill(pcbnew.FromMM(0.30))
            v.SetNet(net)
            cut += _cut(board, 0, (pcbnew.F_Cu, pcbnew.B_Cu), _pt(*w["via"]), _pt(*w["via"]), pcbnew.FromMM(0.30 + 0.17))
            board.Add(v)
        else:
            a, b = w["pts"]
            cut += _cut(board, 0, (LAYER[w["layer"]],), _pt(*a), _pt(*b), pcbnew.FromMM(w["width"] / 2 + 0.17))
            t = pcbnew.PCB_TRACK(board)
            t.SetStart(_pt(*a))
            t.SetEnd(_pt(*b))
            t.SetWidth(pcbnew.FromMM(w["width"]))
            t.SetLayer(LAYER[w["layer"]])
            t.SetNet(net)
            board.Add(t)
        n += 1
    print(f"Jalur pelengkap: {n} ruas, {cut} jalur GND diganti bidang GND")


def add_power_zones(board, zones, clearance=0.25):
    """Satu zona per net per sisi (poligon digabung). Net yang ditulis lebih dulu menang bila bersinggungan."""
    order, polys = [], {}
    for net_name, lays, pts in zones:
        for lay in lays:
            key = (net_name, lay)
            if key not in polys:
                order.append(key)
                polys[key] = pcbnew.SHAPE_POLY_SET()
            p = pcbnew.SHAPE_POLY_SET()
            p.NewOutline()
            for x, y in pts:
                p.Append(pcbnew.FromMM(float(x)), pcbnew.FromMM(float(y)))
            polys[key].BooleanAdd(p, pcbnew.SHAPE_POLY_SET.PM_FAST)
    for i, key in enumerate(order):
        net_name, lay = key
        z = pcbnew.ZONE(board)
        z.SetNet(board.FindNet(net_name))
        z.SetLayer(LAYER[lay])
        z.SetLocalClearance(pcbnew.FromMM(clearance))
        z.SetMinThickness(pcbnew.FromMM(0.30))
        z.SetPadConnection(pcbnew.ZONE_CONNECTION_FULL)
        z.SetIslandRemovalMode(pcbnew.ISLAND_REMOVAL_MODE_ALWAYS)
        z.SetAssignedPriority(100 - i)
        z.SetZoneName(f"PWR_{net_name}_{lay}")
        out = z.Outline()
        for k in range(polys[key].OutlineCount()):
            chain = polys[key].Outline(k)
            out.NewOutline()
            for j in range(chain.PointCount()):
                c = chain.CPoint(j)
                out.Append(c.x, c.y)
        board.Add(z)


def stitch_power_zones(board, zones, pitch=2.4, dia=0.8, drill=0.4, margin=0.30):
    """Via penjahit hanya di titik yang tembaga net-nya sudah penuh di kedua sisi."""
    by = {}
    for z in board.Zones():
        if z.GetIsRuleArea() or not z.GetZoneName().startswith("PWR_"):
            continue
        by.setdefault(z.GetNetname(), {}).setdefault(z.GetLayer(), []).append(z)
    pads = [(p.GetPosition(), max(p.GetSize().x, p.GetSize().y) / 2) for f in board.GetFootprints() for p in f.Pads()]
    r = pcbnew.FromMM(dia / 2 + margin)
    ring = [(0, 0)] + [(r * math.cos(a * math.pi / 6), r * math.sin(a * math.pi / 6)) for a in range(12)]
    n = 0
    vias = [t.GetPosition() for t in board.GetTracks() if isinstance(t, pcbnew.PCB_VIA)]
    for net_name, layers in by.items():
        if len(layers) < 2:
            continue
        bb = [z.GetBoundingBox() for zs in layers.values() for z in zs]
        x0, x1 = min(b.GetLeft() for b in bb), max(b.GetRight() for b in bb)
        y0, y1 = min(b.GetTop() for b in bb), max(b.GetBottom() for b in bb)
        step = pcbnew.FromMM(pitch / 3)
        y = y0
        while y <= y1:
            x = x0
            while x <= x1:
                ok = all(any(all(z.HitTestFilledArea(l, pcbnew.VECTOR2I(int(x + dx), int(y + dy))) for dx, dy in ring)
                             for z in zs) for l, zs in layers.items())
                if ok and all(math.hypot(x - v.x, y - v.y) >= pcbnew.FromMM(pitch) for v in vias) and \
                        all(math.hypot(x - p.x, y - p.y) >= rad + pcbnew.FromMM(dia / 2 + 0.3) for p, rad in pads):
                    v = pcbnew.PCB_VIA(board)
                    v.SetPosition(pcbnew.VECTOR2I(int(x), int(y)))
                    v.SetViaType(pcbnew.VIATYPE_THROUGH)
                    v.SetLayerPair(pcbnew.F_Cu, pcbnew.B_Cu)
                    v.SetWidth(pcbnew.FromMM(dia))
                    v.SetDrill(pcbnew.FromMM(drill))
                    v.SetNet(board.FindNet(net_name))
                    board.Add(v)
                    vias.append(v.GetPosition())
                    n += 1
                x += step
            y += step
    print(f"Via penjahit arus besar: {n}")
