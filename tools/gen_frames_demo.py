"""Membuat 60 bingkai (res fr_*.png 512x512 RGBA, 9-slice 18% dipakai frame.frag), preview frp_*.jpg,
catalog/frames.json, dan 8 foto contoh demo_*.jpg."""
import json, os, math
import numpy as np, cv2
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
CAT = os.path.join(ROOT, 'app/src/main/assets/catalog/frames.json')
S = 512; B = 92
COL = {"putih": (250, 250, 250), "hitam": (18, 18, 22), "emas": (222, 176, 60), "merah": (214, 40, 54), "biru": (24, 52, 120), "pink": (240, 96, 160)}
def rgba(): return np.zeros((S, S, 4), np.uint8)
def rect(im, x0, y0, x1, y1, c, th=-1): cv2.rectangle(im, (x0, y0), (x1, y1), (*c, 255), th, cv2.LINE_AA)
def frame_ring(im, c, t):  # cincin tebal t px dari tepi
    rect(im, 0, 0, S - 1, S - 1, c, -1); im[t:S - t, t:S - t] = 0
def f_garis_tipis(c): im = rgba(); rect(im, 22, 22, S - 23, S - 23, c, 6); return im
def f_garis_ganda(c): im = rgba(); rect(im, 14, 14, S - 15, S - 15, c, 6); rect(im, 32, 32, S - 33, S - 33, c, 3); return im
def f_tebal(c): im = rgba(); frame_ring(im, c, 60); rect(im, 70, 70, S - 71, S - 71, c, 3); return im
def f_sudut(c):
    im = rgba(); L, t, o = 80, 9, 22
    for sx in (0, 1):
        for sy in (0, 1):
            x = o if sx == 0 else S - o; y = o if sy == 0 else S - o; dx = 1 if sx == 0 else -1; dy = 1 if sy == 0 else -1
            cv2.line(im, (x, y), (x + dx*L, y), (*c, 255), t, cv2.LINE_AA); cv2.line(im, (x, y), (x, y + dy*L), (*c, 255), t, cv2.LINE_AA)
    return im
def f_polaroid(c):
    im = rgba(); frame_ring(im, c, 88)
    sh = np.zeros((S, S), np.float32); sh[88:S - 88, 88:S - 88] = 1; sh = cv2.GaussianBlur(sh, (0, 0), 7)
    a = (1 - sh)*0.0; edge = cv2.GaussianBlur(1 - sh, (0, 0), 3)
    inner = (np.abs(cv2.GaussianBlur(sh, (0, 0), 5) - sh) > 0)  # tidak dipakai
    return im
def f_bulat(c):
    im = rgba(); rect(im, 0, 0, S - 1, S - 1, c, -1)
    m = np.zeros((S, S), np.uint8); r = 46; m2 = m.copy()
    cv2.rectangle(m2, (70 + r, 70), (S - 71 - r, S - 71), 255, -1); cv2.rectangle(m2, (70, 70 + r), (S - 71, S - 71 - r), 255, -1)
    for cx, cy in [(70 + r, 70 + r), (S - 71 - r, 70 + r), (70 + r, S - 71 - r), (S - 71 - r, S - 71 - r)]: cv2.circle(m2, (cx, cy), r, 255, -1, cv2.LINE_AA)
    im[..., 3] = 255 - m2; return im
def f_film(c):
    im = rgba(); frame_ring(im, c, 80); hole = (235, 235, 235) if sum(c) < 300 else (60, 60, 60)
    for k in range(10):
        p = 40 + k*48
        for (x, y) in [(p, 22), (p, S - 58), (22, p), (S - 58, p)]: cv2.rectangle(im, (x, y), (x + 22, y + 36 if y in (22, S - 58) else y + 22), (*hole, 255), -1, cv2.LINE_AA)
    return im
def f_renda(c):
    im = rgba(); frame_ring(im, c, 56)
    for k in range(16):
        p = int((k + 0.5)*S/16)
        for (x, y) in [(p, 56), (p, S - 57), (56, p), (S - 57, p)]: cv2.circle(im, (x, y), 17, (*c, 255), -1, cv2.LINE_AA)
    return im
def f_gradien(c):
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32); d = np.minimum(np.minimum(xx, S - 1 - xx), np.minimum(yy, S - 1 - yy))
    a = np.clip(1 - d/B, 0, 1)**1.6; im = np.zeros((S, S, 4), np.uint8); im[..., :3] = c; im[..., 3] = (a*235).astype(np.uint8); return im
def f_bintang(c):
    im = rgba(); rect(im, 30, 30, S - 31, S - 31, c, 4)
    for (x, y) in [(30, 30), (S - 31, 30), (30, S - 31), (S - 31, S - 31)]:
        pts = [(x + (30 if i % 2 == 0 else 13)*math.cos(-math.pi/2 + i*math.pi/5), y + (30 if i % 2 == 0 else 13)*math.sin(-math.pi/2 + i*math.pi/5)) for i in range(10)]
        cv2.fillPoly(im, [np.array(pts, np.int32)], (*c, 255), cv2.LINE_AA)
    return im
STY = [("garis_tipis", "Garis Tipis", f_garis_tipis), ("garis_ganda", "Garis Ganda", f_garis_ganda), ("tebal", "Tebal", f_tebal), ("sudut", "Sudut", f_sudut),
       ("polaroid", "Polaroid", f_polaroid), ("bulat", "Jendela Bulat", f_bulat), ("film", "Film", f_film), ("renda", "Renda", f_renda),
       ("gradien", "Gradien", f_gradien), ("bintang", "Bintang", f_bintang)]
base = Image.open(os.path.join(DRAW, 'fx_original.png')).convert('RGBA').resize((192, 192), Image.LANCZOS)
items = []
for sid, sname, fn in STY:
    for cid, c in COL.items():
        im = fn(c); pil = Image.fromarray(im, 'RGBA')
        pil.save(os.path.join(DRAW, f"fr_{sid}_{cid}.png"), optimize=True)
        pv = base.copy(); pv.alpha_composite(pil.resize((192, 192), Image.LANCZOS)); pv.convert('RGB').save(os.path.join(DRAW, f"frp_{sid}_{cid}.jpg"), quality=84)
        items.append({"id": f"{sid}_{cid}", "name": f"{sname} {cid.capitalize()}", "group": sname})
json.dump({"version": 1, "slice": 0.18, "items": items}, open(CAT, 'w'), ensure_ascii=False, separators=(',', ':'))
print("bingkai", len(items))

# ------------------------------------------------------------------ foto contoh
W, H = 1280, 960
rng = np.random.default_rng(7)
yy, xx = np.mgrid[0:H, 0:W].astype(np.float32); Y = yy/H; X = xx/W
def lerpc(a, b, t): return np.array(a, np.float32)*(1 - t[..., None]) + np.array(b, np.float32)*t[..., None]
def sky(stops):
    img = np.zeros((H, W, 3), np.float32); ys = [s[0] for s in stops]
    for k in range(3): img[..., k] = np.interp(Y, ys, [s[1][k] for s in stops])
    return img
def ridge(seed, base, amp, rough=4, oct_=5):
    r = np.random.default_rng(seed); x = np.linspace(0, 1, W); y = np.zeros(W)
    for o in range(oct_):
        n = rough*2**o; y += np.interp(x*n, np.arange(n + 2), r.random(n + 2))*amp/(2**o)
    return base + y/ (1.0)  # fraksi tinggi
def fill_below(img, ycurve, color, haze=None):
    m = (yy >= ycurve[None, :]).astype(np.float32)[..., None]; m = cv2.GaussianBlur(m[..., 0], (0, 0), 1.2)[..., None]
    col = np.array(color, np.float32); img[:] = img*(1 - m) + col*m
def glow(img, cx, cy, r, color, k=1.0):
    d = np.sqrt((X - cx)**2*(W/H)**2 + (Y - cy)**2); img += np.exp(-(d/r)**2)[..., None]*np.array(color, np.float32)*k
def disc(img, cx, cy, r, color):
    d = np.sqrt((X - cx)**2*(W/H)**2 + (Y - cy)**2); m = np.clip((r - d)*H/1.5, 0, 1)[..., None]; img[:] = img*(1 - m) + np.array(color, np.float32)*m
def stars(img, n, ymax=0.6):
    for _ in range(n):
        x, y = rng.integers(0, W), rng.integers(0, int(H*ymax)); v = rng.uniform(0.4, 1); cv2.circle(img, (int(x), int(y)), int(rng.integers(0, 2)), (v, v, v*0.95), -1, cv2.LINE_AA)
def finish(img, name, grain=0.012):
    img = img + rng.normal(0, grain, img.shape).astype(np.float32); v = 1 - 0.35*((X - .5)**2 + (Y - .5)**2)*2
    Image.fromarray((np.clip(img*v[..., None], 0, 1)*255).astype(np.uint8)).save(os.path.join(DRAW, name), quality=88, optimize=True)

# 1 gunung senja + danau
img = sky([(0, (0.16, 0.12, 0.38)), (0.35, (0.75, 0.32, 0.45)), (0.55, (1.0, 0.65, 0.35)), (1, (1.0, 0.8, 0.5))]); glow(img, 0.5, 0.52, 0.2, (1, .7, .3), 0.9); disc(img, 0.5, 0.52, 0.045, (1, .95, .75))
for k, (b, a, col) in enumerate([(0.52, 0.12, (0.55, 0.3, 0.5)), (0.58, 0.14, (0.38, 0.2, 0.4)), (0.66, 0.15, (0.2, 0.12, 0.3)), (0.74, 0.12, (0.08, 0.06, 0.14))]):
    fill_below(img, ridge(10 + k, b, a, 3 + k)*H, col)
water = Y > 0.8; refl = img[::-1][int(H*0.05):int(H*0.05) + H].copy() if False else None
mir = np.flipud(img)[int(H*0.18):int(H*0.18) + int(H*0.2)]; band = cv2.resize(mir, (W, int(H*0.2)))
band = cv2.GaussianBlur(band, (0, 0), 3)*0.75 + 0.05; band += 0.04*np.sin(np.arange(band.shape[0])[:, None, None]*0.9 + np.arange(W)[None, :, None]*0.02)
img[int(H*0.8):] = band[:H - int(H*0.8)]; finish(img, 'demo_01.jpg')
# 2 kota malam
img = sky([(0, (0.02, 0.03, 0.12)), (0.6, (0.12, 0.12, 0.38)), (1, (0.5, 0.3, 0.5))]); stars(img, 220, 0.5); glow(img, 0.78, 0.18, 0.12, (0.6, .7, 1), .4); disc(img, 0.78, 0.18, 0.035, (0.95, 0.95, 0.9))
for k, (hmin, hmax, col) in enumerate([(0.45, 0.7, (0.1, 0.09, 0.22)), (0.55, 0.8, (0.05, 0.05, 0.13))]):
    x = 0
    while x < W:
        w = int(rng.integers(40, 110)); h = int(rng.uniform(hmin, hmax)*H*0.9 + 0.1*H); top = H - h
        img[top:, x:x + w] = col
        for wy in range(top + 12, H - 6, 18):
            for wx in range(x + 8, x + w - 8, 14):
                if rng.random() < (0.3 if k == 0 else 0.5): img[wy:wy + 8, wx:wx + 6] = (1, 0.85, 0.5)
        x += w + int(rng.integers(0, 8))
finish(img, 'demo_02.jpg')
# 3 pantai
img = sky([(0, (0.35, 0.6, 0.95)), (0.4, (1.0, 0.75, 0.7)), (0.5, (1.0, 0.85, 0.6)), (1, (1, .9, .7))]); glow(img, 0.5, 0.48, 0.25, (1, .8, .5), .5); disc(img, 0.5, 0.48, 0.04, (1, .97, .85))
sea = (Y > 0.5)*(Y < 0.78); sg = lerpc((0.2, 0.7, 0.8), (0.05, 0.3, 0.5), np.clip((Y - 0.5)/0.28, 0, 1))
sg += (np.exp(-((X - 0.5)*7)**2)*np.clip(0.8 - (Y - 0.5)*2, 0, 1)*(0.5 + 0.5*np.sin(Y*500)))[..., None]*np.array((1, .8, .5))*0.5
img = np.where(sea[..., None], sg, img); sand = np.sin(X*3 + 1)*0.03 + 0.78
fill_below(img, np.sin(np.linspace(0, 3, W) + 1)*0.03*H + 0.78*H, (0.93, 0.8, 0.6)); finish(img, 'demo_03.jpg')
# 4 hutan berkabut
img = sky([(0, (0.6, 0.78, 0.7)), (1, (0.85, 0.92, 0.85))])
for k in range(5):
    col = np.array((0.15, 0.4, 0.3))*(0.45 + 0.13*k) + (0.85 - 0.17*k)*0.35*np.array((0.8, 0.9, 0.85))*(1 - k/5.0)
    base_y = 0.45 + 0.1*k
    for _ in range(26):
        cx = rng.uniform(-0.05, 1.05)*W; h = rng.uniform(0.25, 0.42)*H; w = h*0.28; by = base_y*H + 0.15*H
        pts = np.array([(cx, by - h), (cx - w, by), (cx + w, by)], np.int32); cv2.fillPoly(img, [pts], tuple(float(v) for v in col), cv2.LINE_AA)
    fog = np.exp(-((Y - (base_y + 0.2))/0.12)**2)[..., None]*np.array((0.85, 0.92, 0.88))*0.45; img = img*(1 - fog*0.6) + fog*0.6
fill_below(img, np.full(W, 0.9*H), (0.05, 0.14, 0.1)); finish(img, 'demo_04.jpg')
# 5 gurun
img = sky([(0, (0.3, 0.55, 0.9)), (0.55, (1.0, 0.8, 0.55)), (1, (1, .9, .65))]); glow(img, 0.7, 0.4, 0.2, (1, .85, .5), .6); disc(img, 0.7, 0.4, 0.05, (1, .98, .85))
for k, col in enumerate([(0.85, 0.6, 0.35), (0.75, 0.48, 0.26), (0.62, 0.36, 0.2), (0.45, 0.25, 0.14)]):
    xs = np.linspace(0, 1, W); curve = (0.55 + 0.1*k + 0.05*np.sin(xs*(3 + k) + k*2) + 0.03*np.sin(xs*9 + k))*H
    fill_below(img, curve, col)
    shade = (np.sin(xs*(3 + k) + k*2 + 1.2) > 0.2)[None, :, None]*((yy >= curve[None, :])[..., None])*0.18; img *= (1 - shade)
finish(img, 'demo_05.jpg')
# 6 aurora
img = sky([(0, (0.01, 0.02, 0.08)), (1, (0.04, 0.1, 0.2))]); stars(img, 300, 0.7)
for k, (c, ph) in enumerate([((0.2, 1.0, 0.5), 0.0), ((0.5, 0.4, 1.0), 1.7), ((0.2, 0.9, 0.9), 3.1)]):
    cy = 0.3 + 0.08*np.sin(X*6 + ph) + 0.04*np.sin(X*13 + ph*2); a = np.exp(-((Y - cy)/0.09)**2)*(0.5 + 0.5*np.sin(X*40 + ph*3))**0.5*0.8
    img += a[..., None]*np.array(c, np.float32)*0.7
img = cv2.GaussianBlur(img, (0, 0), 2)
fill_below(img, ridge(31, 0.72, 0.1, 3)*H, (0.78, 0.86, 0.96)); fill_below(img, ridge(32, 0.82, 0.08, 4)*H, (0.9, 0.95, 1.0)); finish(img, 'demo_06.jpg')
# 7 padang bunga
img = sky([(0, (0.35, 0.65, 0.98)), (0.55, (0.75, 0.9, 1.0)), (1, (0.85, 0.95, 1))])
for _ in range(14): cv2.ellipse(img, (int(rng.uniform(0, W)), int(rng.uniform(0.05, 0.35)*H)), (int(rng.uniform(60, 160)), int(rng.uniform(16, 36))), 0, 0, 360, (1, 1, 1), -1, cv2.LINE_AA)
img = cv2.GaussianBlur(img, (0, 0), 3)
fill_below(img, ridge(41, 0.5, 0.08, 3)*H, (0.35, 0.65, 0.35)); fill_below(img, ridge(42, 0.6, 0.06, 4)*H, (0.25, 0.55, 0.25))
for _ in range(2200):
    y = rng.uniform(0.62, 1.0); x = rng.uniform(0, 1); r = int(1 + (y - 0.6)*14); c = [(1, .45, .6), (1, .9, .3), (1, 1, 1), (.8, .5, 1)][rng.integers(4)]
    cv2.circle(img, (int(x*W), int(y*H)), r, tuple(float(v) for v in c), -1, cv2.LINE_AA)
finish(img, 'demo_07.jpg')
# 8 planet
img = np.zeros((H, W, 3), np.float32) + np.array((0.02, 0.01, 0.06), np.float32)
for o, (c, s) in enumerate([((0.5, 0.2, 0.9), 6), ((0.1, 0.5, 0.9), 11), ((0.9, 0.3, 0.6), 16)]):
    n = cv2.resize(rng.random((s, int(s*1.33))).astype(np.float32), (W, H), interpolation=cv2.INTER_CUBIC); img += np.clip(n - 0.45, 0, 1)[..., None]*np.array(c, np.float32)*0.9
stars(img, 500, 1.0)
cx, cy, r = 0.4, 0.55, 0.22; d = np.sqrt((X - cx)**2*(W/H)**2 + (Y - cy)**2); m = np.clip((r - d)*H/1.5, 0, 1)
lt = np.clip(((X - cx)*-0.7 + (Y - cy)*-0.7)/r*(W/H)*0.4 + 0.6, 0.1, 1); bands = 0.85 + 0.15*np.sin((Y - cy)*60 + np.sin(X*8)*2)
pl = lt[..., None]*bands[..., None]*np.array((0.95, 0.6, 0.35), np.float32); img = img*(1 - m[..., None]) + pl*m[..., None]
ring = np.exp(-((np.sqrt(((X - cx)*(W/H))**2 + ((Y - cy)*3.2)**2) - 0.38)/0.025)**2)*0.8*(1 - m*(Y < cy + 0.01))
img += ring[..., None]*np.array((0.9, 0.75, 0.6), np.float32)*0.7; finish(img, 'demo_08.jpg', 0.008)
print("demo selesai")
