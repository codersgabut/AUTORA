"""Membuat ../papan-gelombang.js: rekaman kejadian listrik dari simulasi rangkaian ngspice.

Pakai: python rangkaian.py <lokasi ngspice_con>
Nilai komponen dari hardware/*/tools/design.py. Catu daya LMR14020 dan regulator 3,3 V memakai model rata-rata,
bukan model pabrikan. Lama boot 300 ms sama dengan asumsi sim.js.
"""
import json, os, re, subprocess, sys, tempfile
from bisect import bisect_right

SINI = os.path.dirname(os.path.abspath(__file__))
BOOT = 0.3
AWAL = 0.1  # catu daya dibiarkan stabil dulu, tidak ikut direkam
MODEL = """
.model SS310 D(IS=1.5e-7 N=1.1 RS=0.08 EG=0.69 XTI=2 BV=110 IBV=1m CJO=200p)
.model SS34 D(IS=1e-6 N=1.1 RS=0.05 EG=0.69 XTI=2 BV=45 CJO=300p)
.model M7 D(IS=2e-9 N=1.8 RS=0.04 BV=1000 CJO=15p)
.model D4148 D(IS=2.7e-9 N=1.8 RS=0.6 BV=100 CJO=2p)
.model LEDIR D(IS=1e-14 N=1.75 RS=2 CJO=30p)
.model B54 D(IS=2e-7 N=1.05 RS=2 EG=0.69 XTI=2 BV=35 CJO=8p)
.model QA NPN(IS=1e-14 BF=70 XTB=1.5 RC=8)
.model QB NPN(IS=2e-13 BF=60 XTB=1.5 RC=1.5)
.model QAw NPN(IS=1.5e-13 BF=200 XTB=1.5 RC=8)
.model QBw NPN(IS=3e-12 BF=150 XTB=1.5 RC=1.5)
.model TVS D(IS=1e-14 BV=22.1 IBV=1m RS=0.35)
* ULN2003/ULN2803: contoh umum, dan contoh terburuk (ambang mati 50 uA pada 70C sesuai batas lembar data)
.subckt uln in out com
Rb in b1 2.7k
R1 b1 b2 7.2k
R2 b2 0 3k
Q1 out b1 b2 QA
Q2 out b2 0 QB
Dc out com M7
.ends
.subckt ulnw in out com
Rb in b1 2.2k
R1 b1 b2 8.6k
R2 b2 0 3.6k
Q1 out b1 b2 QAw
Q2 out b2 0 QBw
Dc out com M7
.ends
.subckt opto a k c e params: ctr=2
D1 a a1 LEDIR
Vs a1 k 0
Bx cc e I = {ctr}*I(Vs)*(abs(I(Vs))/(abs(I(Vs))+0.6m))*1.12*tanh(max(V(cc,e),0)/0.12)
Rcc c cc 1
Cx cc e 20p
.ends
.subckt relay p n
L1 p x 0.35
R1 x n 240
.ends
"""
# Aki -> F1 -> D2 -> TVS/C1 -> penurun tegangan 5,3 V -> D7 -> regulator 3,3 V
def catu(ma, c1=330):
    en = '0.5*(1+tanh((V(v12)-3.6)*20))*min(2.5,max(0,(min(5.3,0.97*V(v12))-V(k1))/0.3))'
    return f"""Rf bat f 0.06
D2 f v12 SS310
Dt 0 vt TVS
Vt v12 vt 0
C1 v12 c1x {c1}u
Rc c1x 0 0.09
C2 v12 0 5u
Bk 0 k1 I = {en}
Bin v12 0 I = {en}*V(k1)/0.88/max(V(v12),1)
Ck k1 0 30u
D7 k1 v5 SS34
C3 v5 0 15u
Bl v5 0 I = {ma}m*tanh(max(V(v5),0)/0.5)
B33 v3x 0 V = min(3.3,max(0,V(v5)-0.12))
R33 v3x v3 0.3
C33 v3 0 10u
"""


def jalankan(net, sinyal, akhir, temp=27, langkah='0.1m'):
    d = tempfile.mkdtemp()
    f = os.path.join(d, 'a.cir')
    with open(f, 'w') as h:
        h.write(f'* sim\n{MODEL}{net}\n.temp {temp}\n.options reltol=2e-3 method=gear\n.control\ntran {langkah} {akhir} 0 {langkah}\nset wr_singlescale\nwrdata out.txt ' + ' '.join(sinyal.values()) + '\nquit\n.endc\n.end\n')
    o = subprocess.run([NG, '-b', f], capture_output=True, text=True, timeout=120, cwd=d)
    try:
        baris = [[float(x) for x in b.split()] for b in open(os.path.join(d, 'out.txt'))]
    except FileNotFoundError:
        sys.exit('ngspice gagal:\n' + (o.stdout + o.stderr)[-1500:])
    if baris[-1][0] < akhir * 0.99: sys.exit('ngspice berhenti di tengah:\n' + (o.stdout + o.stderr)[-1500:])
    return {'t': [b[0] for b in baris], **{n: [b[i + 1] for b in baris] for i, n in enumerate(sinyal)}}


def petik(h, waktu, desimal=2, awal=0.0):
    t = h['t']; out = {'t': [round(w * 1000, 1) for w in waktu]}
    for n, y in h.items():
        if n == 't': continue
        k = []
        for w in waktu:
            w += awal
            i = min(max(bisect_right(t, w), 1), len(t) - 1); a = (w - t[i - 1]) / ((t[i] - t[i - 1]) or 1)
            k.append(round(y[i - 1] + (y[i] - y[i - 1]) * min(max(a, 0), 1), desimal))
        out[n] = k
    return out


def kisi(*ruas):  # (mulai, akhir, langkah) dalam ms
    w = [a + i * s for a, b, s in ruas for i in range(int(round((b - a) / s)))]
    return [x / 1000 for x in w + [ruas[-1][1]]]


def relay(n, masuk, uln='uln'): return f'Xu{n} {masuk} l{n} v12 {uln}\nXr{n} v12 l{n} relay\n'
def arus(n): return f'(v(v12)-v(l{n}))/240*1000'
DASAR = {'B_PLUS': 'v(bat)', '+12V': 'v(v12)', '+5V': 'v(v5)', '+3V3': 'v(v3)'}


def boot(papan, buruk):
    akhir = 0.6 if papan == 'motor' else 1.6
    t0, siap = 0.02, 0.02 + BOOT
    s = f'Vb bat 0 PWL(0 0 {t0} 0 {t0 + .001} {14.4 if buruk else 12.6})\n' + catu(90)
    # sw(ctl): 1 = chip belum menjalankan firmware
    s += f'Vw w 0 PWL(0 1 {siap} 1 {siap + 1e-5} 0)\nVn n 0 PWL(0 0 {siap} 0 {siap + 1e-5} 1)\n.model SW SW(VT=0.5 VH=0.1 RON=40 ROFF=1G)\n'
    uln = 'ulnw' if buruk else 'uln'
    if papan == 'motor':
        pu = 30 if buruk else 45
        s += f'S1 v3 beep w 0 SW\nS2 beep 0 n 0 SW\n' + relay('beep', 'beep', uln)
        s += f'S3 v3 stp w 0 SW\nRs stp str {pu}k\nS4 str 0 n 0 SW\n' + relay('str', 'str', uln) + relay('rem', 'str', uln)
        s += f'S5 v3 sep w 0 SW\nRe sep sein {pu}k\nS6 sein 0 n 0 SW\n' + relay('sein', 'sein', uln)
        s += 'Rk kon 0 100Meg\nS7 kon 0 n 0 SW\n' + relay('kon', 'kon', uln)
        sig = {**DASAR, 'DRV_BEEP': 'v(beep)', 'DRV_STARTER': 'v(str)', 'DRV_SEIN': 'v(sein)', 'DRV_KONTAK': 'v(kon)',
               'I_BEEP': arus('beep'), 'I_STARTER': arus('str'), 'I_SEIN': arus('sein'), 'I_KONTAK': arus('kon')}
        w = kisi((0, 60, 1), (60, 300, 6), (300, 360, 1), (360, 600, 6))
    else:
        c, vt = (14, 1.5) if buruk else (20, 1.75)
        s += f'R31 v3 oerc 47k\nC14 oerc 0 {c}u\nD17 oerc v3 D4148\nBoe oe 0 V = V(v3)*0.5*(1-tanh((V(oerc)-{vt})*30))\n'
        # Isi 74HC595 acak saat daya masuk: diandaikan semua HIGH sampai firmware menghapusnya. Keluaran terputus selama /OE HIGH.
        s += 'Bst st 0 V = V(oe)>1.6 ? 0 : V(v3)*V(w)\nRst st str 1\n' + relay('str', 'str', uln)
        s += f'S9 v3 imp w 0 SW\nRi imp immo {30 if buruk else 45}k\nR33i immo 0 10k\nS8 immo 0 n 0 SW\n'
        sig = {**DASAR, 'SR_OE_RC': 'v(oerc)', 'SR_OE': 'v(oe)', 'DRV_STARTER': 'v(str)', 'IMMO_DRV': 'v(immo)', 'I_STARTER': arus('str')}
        w = kisi((0, 60, 1), (60, 310, 10), (310, 340, 2), (340, 1600, 10))
    return petik(jalankan(s, sig, akhir, 70 if buruk else 27), w)


def starter(papan, buruk):
    ma = 350 if buruk else 120
    if buruk: titik = [(0, 11.9), (.115, 11.9), (.12, 4.0), (.22, 4.0), (.27, 7.0)]
    else: titik = [(0, 12.6), (.115, 12.6), (.12, 9.2), (.15, 9.2), (.2, 10.4), (.45, 10.2), (.6, 10.6), (.8, 10.4), (.82, 13.0), (.95, 13.9), (1.2, 13.9)]
    def deck(tt, reset=None):
        s = 'Vb s 0 PWL(' + ' '.join(f'{a + AWAL if a else 0} {b}' for a, b in tt) + ')\nRi s bat 0.02\n' + catu(ma, 264 if buruk else 330)
        if reset: kon, st = f'PWL(0 3.2 {reset} 3.2 {reset + .001} 0 {reset + .05 + BOOT} 0 {reset + .051 + BOOT} 3.2)', f'PWL(0 0 0.2 0 0.2001 3.2 {reset} 3.2 {reset + .001} 0)'
        else: kon, st = 'DC 3.2', 'PWL(0 0 0.2 0 0.2001 3.2 0.92 3.2 0.921 0)'
        s += f'Vk kon 0 {kon}\nVs2 str 0 {st}\n' + relay('kon', 'kon') + relay('str', 'str') + (relay('rem', 'str') if papan == 'motor' else '')
        return jalankan(s, {**DASAR, 'DRV_KONTAK': 'v(kon)', 'DRV_STARTER': 'v(str)', 'I_KONTAK': arus('kon'), 'I_STARTER': arus('str')}, 1.2 + AWAL)
    h = deck(titik + ([(1.2, 7.0)] if buruk else [])); w = kisi((0, 100, 5), (100, 300, 2), (300, 1200, 10))
    mati = next((t for t, v in zip(h['t'], h['+3V3']) if t > .1 + AWAL and v < 3.0), None)
    if mati:  # chip restart: starter lepas 10 ms kemudian, aki naik lagi, kontak pulih setelah boot
        lepas = mati + .01; vb = next(v for t, v in zip(h['t'], h['B_PLUS']) if t >= lepas)
        l0 = lepas - AWAL; h = deck([p for p in titik if p[0] < l0] + [(l0, round(vb, 2)), (l0 + .03, 11.4), (1.2, 11.8)], mati)
    r = petik(h, w, awal=AWAL)
    if mati: r['reset'] = round((mati - AWAL) * 1000)
    return r


def terbalik(buruk):
    # Terburuk: 85C, bocor balik D2 sekitar 0,1 mA
    s = 'Vb bat 0 PWL(0 0 20m 0 21m -14)\n' + catu(0) + ('Rb2 f v12 140k\n' if buruk else '') + 'Rdiv v12 0 253k\n'
    return petik(jalankan(s, DASAR, .2, 85 if buruk else 27), kisi((0, 60, 2), (60, 200, 10)))


def lonjakan(buruk):
    lama = .4 if buruk else .04
    s = f'Vb s 0 EXP(14 35 200m 2m 205m {lama / 2.3})\nRi s bat 1\n' + catu(120)
    r = petik(jalankan(s, {**DASAR, 'I_TVS': 'abs(i(vt))', 'P_TVS': 'abs(i(vt))*v(v12)'}, .7 + AWAL), kisi((0, 95, 5), (95, 160, 1), (160, 700, 6)), awal=AWAL)
    # Batas daya 600 W pada 1 ms, turun kira-kira sebanding akar lama pulsa
    t, p = r['t'], r['P_TVS']; r['energi'] = round(sum((p[i] + p[i - 1]) / 2 * (t[i] - t[i - 1]) / 1000 for i in range(1, len(t))), 1); r['batas'] = round(600 * (.001 / lama) ** .5 * lama, 1)
    return r


def acuan():  # Titik kerja diam untuk menguji rumus tegangan langsung di papan.js
    out = []
    for T in (-10, 27, 70):
        for vb in (9.0, 12.6, 14.4):
            for ma in (40, 90, 200):
                # Beban hanya kira-kira tetap daya: ma dihitung di sisi 5 V
                h = jalankan(f'Vb bat 0 {vb}\n' + catu(ma) + 'Vd d 0 3.2\n' + relay('z', 'd') + 'R17 v12 a 220k\nR18 a 0 33k\nR4 v3 b 10k\nR19 b bb 470\nD5 bb 0 M7\nR2 bat la 4.7k\nXo la 0 v3 ig opto\nR3 ig 0 10k\n',
                             {'+12V': 'v(v12)', '+5V': 'v(v5)', 'K': 'v(lz)', 'BATT_ADC': 'v(a)', 'A0': 'v(b)', 'IGN': 'v(ig)', 'I12': 'abs(i(vb))'}, .3, T, '1m')
                out.append({'T': T, 'vb': vb, 'ma': ma, **{k: round(y[-1], 3) for k, y in h.items() if k != 't'}})
    return out


if __name__ == '__main__':
    NG = sys.argv[1]
    hasil = {k: {'boot': [boot(k, b) for b in (0, 1)], 'starter': [starter(k, b) for b in (0, 1)]} for k in ('motor', 'mobil')}
    hasil['terbalik'] = [terbalik(b) for b in (0, 1)]; hasil['lonjakan'] = [lonjakan(b) for b in (0, 1)]
    hasil['acuan'] = acuan()
    with open(os.path.join(SINI, '..', 'papan-gelombang.js'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('// Dibuat oleh sumber/rangkaian.py (ngspice). Jangan diubah dengan tangan.\nconst GELOMBANG = ' + json.dumps(hasil, separators=(',', ':')) + ';\n')
    r = lambda h, n: f'{n} {min(h[n]):.2f}..{max(h[n]):.2f}'
    for k in ('motor', 'mobil'):
        for e in ('boot', 'starter'):
            for i, h in enumerate(hasil[k][e]): print(k, e, ['normal', 'terburuk'][i], h.get('reset', ''), *[r(h, n) for n in h if n not in ('t', 'reset')])
    for e in ('terbalik', 'lonjakan'):
        for h in hasil[e]: print(e, h.get('energi'), h.get('batas'), *[r(h, n) for n in h if isinstance(h[n], list) and n != 't'])
    print(hasil['acuan'][13])
