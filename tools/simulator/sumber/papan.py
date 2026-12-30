"""Membuat ../papan-data.js dari berkas PCB KiCad asli dan kamus PARTS di tools/design.py. Berkas PCB hanya dibaca.

Pakai: python papan.py
"""
import importlib.util, json, math, os, re, sys

sys.dont_write_bytecode = True
SINI = os.path.dirname(os.path.abspath(__file__))
HW = os.path.join(SINI, '..', '..', '..', 'hardware')
PAPAN = {'motor': ('PCB_MOTOR_ESP32C3_X1_V4.0', 'Autora_MOTOR_ESP32C3_X1_V4.0'), 'mobil': ('PCB_MOBIL_ESP32C3_X3_V4.3', 'Autora_MOBIL_ESP32C3_X3_V4.3')}


def sexp(teks):
    st = [[]]
    for x in re.findall(r'"(?:\\.|[^"\\])*"|[()]|[^\s()]+', teks):
        if x == '(': st.append([])
        elif x == ')': y = st.pop(); st[-1].append(y)
        else: st[-1].append(x[1:-1] if x[0] == '"' else x)
    return st[0][0]


def ambil(n, k): return [x for x in n if isinstance(x, list) and x and x[0] == k]
def satu(n, k): return (ambil(n, k) or [None])[0]
def angka(v): return [float(a) for a in v if re.fullmatch(r'-?[\d.]+(?:e-?\d+)?', a)]
def b2(v): return round(v, 2) + 0.0
def sisi(lapis): return ('a' if 'F.Cu' in lapis or '*.Cu' in lapis else '') + ('b' if 'B.Cu' in lapis or '*.Cu' in lapis else '')


def baca(folder, nama):
    spec = importlib.util.spec_from_file_location('desain', os.path.join(HW, folder, 'tools', 'design.py'))
    desain = importlib.util.module_from_spec(spec); spec.loader.exec_module(desain)
    r = sexp(open(os.path.join(HW, folder, nama + '.kicad_pcb'), encoding='utf-8').read())
    nets = {n[1]: n[2] for n in ambil(r, 'net')}
    tepi = [p for g in r if isinstance(g, list) and g[0] in ('gr_line', 'gr_arc') and satu(g, 'layer')[1] == 'Edge.Cuts' for k in ('start', 'end') for p in [angka(satu(g, k)[1:])]]
    xs, ys = [p[0] for p in tepi], [p[1] for p in tepi]
    x0, y0 = min(xs), min(ys)
    T = lambda x, y: (b2(x - x0), b2(y - y0))
    bagian = []
    for f in ambil(r, 'footprint'):
        ref = next((x[2] for x in ambil(f, 'fp_text') + ambil(f, 'property') if x[1] in ('reference', 'Reference')), '')
        at = angka(satu(f, 'at')[1:]); rot = math.radians(at[2] if len(at) > 2 else 0); c, s = math.cos(rot), math.sin(rot)
        P = lambda x, y: (at[0] + x * c + y * s, at[1] - x * s + y * c)
        pads, kotak = [], []
        for q in ambil(f, 'pad'):
            a = angka(satu(q, 'at')[1:]); w, h = angka(satu(q, 'size')[1:]); x, y = P(a[0], a[1]); sudut = a[2] if len(a) > 2 else 0
            n = satu(q, 'net'); bor = angka((satu(q, 'drill') or ['drill'])[1:])
            if round(sudut) % 180 == 90: w, h = h, w
            pads.append([q[1], n[2] if n else '', *T(x, y), b2(w), b2(h), 1 if q[3] in ('circle', 'oval') else 0, sisi(satu(q, 'layers')[1:]), b2(bor[0]) if bor else 0])
            kotak += [(x - w / 2, y - h / 2), (x + w / 2, y + h / 2)]
        badan = [P(*angka(satu(g, k)[1:])) for g in ambil(f, 'fp_line') if re.search('Fab|SilkS', satu(g, 'layer')[1]) for k in ('start', 'end')] or kotak
        d = desain.PARTS.get(ref)
        if not d: continue
        bx = [p[0] for p in badan]; by = [p[1] for p in badan]
        bagian.append({'r': ref, 'v': d['value'].replace('�', '°'), 's': 'a' if satu(f, 'layer')[1] == 'F.Cu' else 'b', 'k': [*T(min(bx), min(by)), b2(max(bx) - min(bx)), b2(max(by) - min(by))], 'p': pads})
    jalur = {}
    for g in ambil(r, 'segment'):
        kunci = (nets[satu(g, 'net')[1]], sisi([satu(g, 'layer')[1]]), satu(g, 'width')[1])
        jalur.setdefault(kunci, []).append('M%g %gL%g %g' % (*T(*angka(satu(g, 'start')[1:])), *T(*angka(satu(g, 'end')[1:]))))
    bidang = {}
    for z in ambil(r, 'zone'):
        for g in ambil(z, 'filled_polygon'):
            ti = [T(*angka(p[1:])) for p in ambil(satu(g, 'pts'), 'xy')]
            bidang.setdefault((satu(z, 'net_name')[1], sisi([satu(g, 'layer')[1]])), []).append('M' + 'L'.join('%g %g' % p for p in ti) + 'Z')
    return {'nama': nama, 'w': b2(max(xs) - x0), 'h': b2(max(ys) - y0), 'bagian': bagian,
            'jalur': [[n, s, float(w), ''.join(d)] for (n, s, w), d in jalur.items()], 'bidang': [[n, s, ''.join(d)] for (n, s), d in bidang.items()],
            'via': [[nets[satu(v, 'net')[1]], *T(*angka(satu(v, 'at')[1:])), float(satu(v, 'size')[1])] for v in ambil(r, 'via')]}


if __name__ == '__main__':
    hasil = {k: baca(*v) for k, v in PAPAN.items()}
    for k, p in hasil.items():
        print(k, p['w'], 'x', p['h'], 'mm,', len(p['bagian']), 'komponen,', len(p['via']), 'via')
    with open(os.path.join(SINI, '..', 'papan-data.js'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('// Dibuat oleh sumber/papan.py dari berkas PCB asli. Jangan diubah dengan tangan.\nconst PAPAN_PCB = ' + json.dumps(hasil, ensure_ascii=False, separators=(',', ':')) + ';\n')
