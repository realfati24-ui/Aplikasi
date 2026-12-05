#!/usr/bin/env python3
"""Membuat gambar pratinjau efek/transisi (res/drawable-nodpi/fx_*.webp, tr_*.webp).
Adegan contoh dirender procedural, lalu tiap efek diterapkan dengan padanan numpy dari shader GLSL (GlFx.kt).
Jalankan ulang bila menambah efek:  python3 tools/gen_fx_thumbs.py"""
import os, numpy as np
from PIL import Image
from scipy.ndimage import map_coordinates, uniform_filter, uniform_filter1d, gaussian_filter

S = 200
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "drawable-nodpi")
os.makedirs(OUT, exist_ok=True)
Y, X = np.mgrid[0:S, 0:S].astype(np.float64) / (S - 1)
U, V = X, 1 - Y

def mix(a, b, t): return a * (1 - t) + b * t
def clamp(x, lo=0, hi=1): return np.clip(x, lo, hi)
def smooth(e0, e1, x):
    t = clamp((x - e0) / (e1 - e0)); return t * t * (3 - 2 * t)
def lum(c): return (c * np.array([0.299, 0.587, 0.114])).sum(-1)
def rnd(x, y): return (np.sin(x * 12.9898 + y * 78.233) * 43758.5453) % 1.0

def scene():
    img = np.zeros((S, S, 3))
    top, mid, hor = np.array([.08, .12, .42]), np.array([.85, .30, .48]), np.array([1., .78, .38])
    t = V[..., None]
    sky = np.where(t > .45, mix(mid, top, clamp((t - .45) / .55)), mix(hor, mid, clamp((t - .2) / .25)))
    img[:] = sky
    d = np.hypot(U - .62, V - .52)
    img += (np.exp(-d * 7)[..., None] * np.array([1., .7, .35]) * .5)
    img[d < .085] = [1., .96, .75]
    for k, (col, base, amp, fr, ph) in enumerate([((.36, .16, .42), .36, .07, 9, 0), ((.22, .10, .32), .27, .06, 7, 2), ((.10, .05, .20), .17, .05, 11, 4)]):
        h = base + amp * np.sin(U * fr + ph) + .03 * np.sin(U * 31 + k)
        img[V < h] = col
    water = V < .10
    img[water] = mix(np.array([.05, .12, .22]), np.array([.9, .5, .3]), (0.5 + .5 * np.sin(V * 300))[water][:, None] * .25)
    for cx, cy, r, col in [(.18, .78, .07, (.95, .2, .25)), (.30, .70, .055, (.2, .85, .95)), (.12, .62, .05, (.98, .85, .2)), (.80, .80, .06, (.6, .35, .95))]:
        m = np.hypot(U - cx, V - cy) < r
        img[m] = col
        img[np.hypot(U - cx + r * .3, V - cy - r * .3) < r * .25] = [1, 1, 1]
    stripes = (np.abs(U - .5) < .004) & (V > .55) & (V < .95)
    img[stripes] = [1, 1, 1]
    return clamp(img)

SC = scene()

def T(u, v):
    xs = clamp(u) * (S - 1); ys = (1 - clamp(v)) * (S - 1)
    return np.stack([map_coordinates(SC[..., k], [ys, xs], order=1, mode='nearest') for k in range(3)], -1)

def boxblur(img, r): return uniform_filter(img, size=(max(1, int(r)) * 2 + 1, max(1, int(r)) * 2 + 1, 1), mode='nearest')

def edge():
    p = 1.0 / S
    return np.abs(lum(T(U + p, V)) - lum(T(U - p, V))) + np.abs(lum(T(U, V + p)) - lum(T(U, V - p)))

t_ = 1.3
EFFECTS = {}
def fx(name):
    def deco(f): EFFECTS[name] = f; return f
    return deco

@fx("vignette")
def _(a): return SC * (1 - smooth(.25, .85, np.hypot(U - .5, V - .5)) * a * 1.6)[..., None]
@fx("pixelate")
def _(a):
    n = int(mix(S, 14, a)); g = np.floor(np.stack([U, V], -1) * n) + .5; return T(g[..., 0] / n, g[..., 1] / n)
EFFECTS["mosaic"] = EFFECTS["pixelate"]
@fx("rgb_split")
def _(a):
    o = a * .03; c = SC.copy(); c[..., 0] = T(U + o, V)[..., 0]; c[..., 2] = T(U - o, V)[..., 2]; return c
@fx("glitch")
def _(a):
    line = np.floor(V * 24); on = (rnd(line, 13.) > .75).astype(float); off = (rnd(line, 16.) - .5) * a * .2 * on
    u2 = U + off; c = np.stack([T(u2 + a * .01, V)[..., 0], T(u2, V)[..., 1], T(u2 - a * .01, V)[..., 2]], -1); return c
@fx("noise")
def _(a): return clamp(SC + (rnd(U * S + t_, V * S) - .5)[..., None] * a * .6)
@fx("sharpen")
def _(a):
    p = 1 / S; s = T(U + p, V) + T(U - p, V) + T(U, V + p) + T(U, V - p); return clamp(SC * (1 + 4 * a) - s * a)
@fx("blur")
def _(a): return boxblur(SC, a * 8 * S / 200 * 1.6)
@fx("wave")
def _(a): return T(U + np.sin(V * 20 + t_ * 4) * a * .04, V + np.cos(U * 20 + t_ * 3) * a * .02)
@fx("chromatic")
def _(a):
    dx, dy = (U - .5) * a * .06, (V - .5) * a * .06; c = SC.copy(); c[..., 0] = T(U + dx, V + dy)[..., 0]; c[..., 2] = T(U - dx, V - dy)[..., 2]; return c
@fx("shake")
def _(a): return T(U + np.sin(t_ * 60) * a * .025, V + np.cos(t_ * 47) * a * .025)
@fx("glow")
def _(a): return clamp(SC + boxblur(SC, a * 8 * 1.6) * a * .9)
@fx("zoom_blur")
def _(a):
    s = 0
    for i in range(10): s = s + T(U + (.5 - U) * a * .25 * i / 10, V + (.5 - V) * a * .25 * i / 10)
    return s / 10
@fx("motion_blur")
def _(a): return uniform_filter1d(SC, size=max(3, int(a * .1 * S)), axis=1, mode='nearest')
@fx("lens_flare")
def _(a):
    fx_, fy_ = .5 + .3 * np.sin(t_ * .7), .6 + .2 * np.cos(t_ * .5); d = np.hypot(U - fx_, V - fy_)
    g = np.exp(-d * 6) + np.exp(-np.abs(d - .25) * 30) * .35; return clamp(SC + g[..., None] * np.array([1., .85, .6]) * a)
@fx("particles")
def _(a):
    gx, gy = U * 14, V * 14 + t_ * 1.5; ix, iy = np.floor(gx), np.floor(gy); fxx, fyy = gx - ix - .5, gy - iy - .5
    ox, oy = (rnd(ix + 1.7, iy + 1.7) - .5) * .6, (rnd(ix + 3.1, iy + 3.1) - .5) * .6
    sp = (1 - smooth(0, .14, np.hypot(fxx - ox, fyy - oy))) * (rnd(ix, iy) >= .65); return clamp(SC + sp[..., None] * a * 1.5)
@fx("sepia")
def _(a): l = lum(SC); return mix(SC, np.stack([l * 1.07, l * .74, l * .43], -1), a)
@fx("invert")
def _(a): return mix(SC, 1 - SC, a)
@fx("mirror")
def _(a): return T(np.where(U > .5, 1 - U, U), V)
@fx("bw")
def _(a): return mix(SC, lum(SC)[..., None].repeat(3, -1), a)
@fx("edge")
def _(a): return mix(SC, (1 - clamp(edge() * 4))[..., None].repeat(3, -1), a)
@fx("shadow")
def _(a): return SC * (1 - (1 - smooth(0, .7, V)) * a * .85)[..., None]
@fx("exposure")
def _(a): return clamp(SC + .45)
@fx("color")
def _(a): return clamp((SC - .5) * 1.8 + .5)
# --- efek baru ---
@fx("bokeh")
def _(a):
    p = a * 14 / S * 1.0; s = SC.copy(); 
    for i in range(12):
        an = i * .5236
        s = s + T(U + np.cos(an) * p, V + np.sin(an) * p) + T(U + np.cos(an) * p * .5, V + np.sin(an) * p * .5)
    return clamp(s / 25 * (1 + .25 * a))
@fx("tilt_shift")
def _(a):
    k = smooth(.12, .45, np.abs(V - .5)) * a; b = boxblur(SC, 5); out = mix(SC, b, k[..., None])
    return clamp(mix(lum(out)[..., None], out, 1.3))
@fx("duotone")
def _(a): l = lum(SC)[..., None]; return mix(SC, mix(np.array([.10, .05, .35]), np.array([1., .45, .65]), l), a)
@fx("posterize")
def _(a): n = mix(32, 3, a); return np.floor(SC * n + .5) / n
@fx("halftone")
def _(a):
    gx, gy = U * 60, V * 60; fxx, fyy = gx - np.floor(gx) - .5, gy - np.floor(gy) - .5; r = np.sqrt(lum(SC)) * .7
    dot = 1 - smooth(r - .1, r + .1, np.hypot(fxx, fyy)); return mix(SC, SC * dot[..., None], a)
@fx("vhs")
def _(a):
    wob = np.sin(V * 40 + t_ * 8) * .002 * a + (rnd(np.floor(V * 120), np.floor(t_ * 12)) - .5) * .01 * a
    u2 = U + wob; c = np.stack([T(u2 + .004 * a, V)[..., 0], T(u2, V)[..., 1], T(u2 - .004 * a, V)[..., 2]], -1)
    c = c * (.9 + .1 * np.sin(V * S * 1.5))[..., None]; return clamp(c + (rnd(U * S + t_, V * S) - .5)[..., None] * .12 * a)
@fx("light_leak")
def _(a):
    d = np.hypot(U - (.9 + .1 * np.sin(t_)), V - .8); g = np.exp(-d * 3)[..., None]
    leak = mix(np.array([1., .35, .1]), np.array([1., .8, .3]), V[..., None]); return clamp(SC + leak * g * a * 1.6)
@fx("kaleidoscope")
def _(a):
    px, py = U - .5, V - .5; r = np.hypot(px, py); an = np.arctan2(py, px); seg = 2 * np.pi / 6
    an = np.abs(np.mod(an, seg) - seg * .5); return T(np.cos(an) * r + .5, np.sin(an) * r + .5)
@fx("fisheye")
def _(a):
    px, py = U - .5, V - .5; r = np.hypot(px, py); f = 1 - a * 1.2 * (1 - smooth(0, .7, r)); return T(px * f + .5, py * f + .5)
@fx("swirl")
def _(a):
    px, py = U - .5, V - .5; r = np.hypot(px, py); an = a * 6 * (1 - smooth(0, .6, r)); cs, sn = np.cos(an), np.sin(an)
    return T(px * cs - py * sn + .5, px * sn + py * cs + .5)
@fx("ripple")
def _(a):
    px, py = U - .5, V - .5; r = np.hypot(px, py) + 1e-4; w = np.sin(r * 40 - t_ * 6) * a * .015; return T(U + px / r * w, V + py / r * w)
@fx("emboss")
def _(a): p = 1 / S; e = T(U + p, V + p) - T(U - p, V - p); return mix(SC, (.5 + lum(e) * 2)[..., None].repeat(3, -1), a)
@fx("cartoon")
def _(a):
    q = np.floor(SC * 6 + .5) / 6 * (1 - clamp(edge() * 5) * .9)[..., None]; return mix(SC, q, a)
@fx("neon")
def _(a): e = clamp(edge() * 8)[..., None]; return clamp(mix(SC, SC * .25 + e * np.array([.1, .9, 1.]), a))
@fx("thermal")
def _(a):
    l = lum(SC); t = np.stack([clamp(l * 2 - .6), clamp(1 - np.abs(l * 2 - 1)), clamp(1 - l * 2)], -1); return mix(SC, t, a)
@fx("hue_shift")
def _(a):
    an = a * 2 * np.pi; y = lum(SC); i = (SC * np.array([.596, -.274, -.322])).sum(-1); q = (SC * np.array([.211, -.523, .312])).sum(-1)
    i2, q2 = i * np.cos(an) - q * np.sin(an), i * np.sin(an) + q * np.cos(an)
    return clamp(np.stack([y + .956 * i2 + .621 * q2, y - .272 * i2 - .647 * q2, y - 1.106 * i2 + 1.703 * q2], -1))
@fx("fade_film")
def _(a): c = mix(SC, SC * .85 + .12, a); return mix(c, lum(c)[..., None].repeat(3, -1), a * .25)
@fx("tile")
def _(a): n = np.floor(1 + a * 3 + .5); return T((U * n) % 1.0, (V * n) % 1.0)
@fx("scanlines")
def _(a): return SC * (1 - a * .5 * (((V * 120) % 1.0) >= .5))[..., None]
@fx("old_film")
def _(a):
    l = lum(SC); s = np.stack([l * 1.07, l * .74, l * .43], -1); s = s * (1 - smooth(.3, .9, np.hypot(U - .5, V - .5)) * .8)[..., None]
    s = s + (rnd(U * S + t_, V * S) - .5)[..., None] * .15; s = s * (.93 + .07 * np.sin(t_ * 40)); s = s + (rnd(np.floor(U * 300), np.floor(t_ * 12)) >= .998)[..., None] * .4
    return clamp(mix(SC, s, a))
@fx("dream")
def _(a):
    b = boxblur(SC, 4); c = 1 - (1 - SC) * (1 - b * a * .8); return clamp(c + np.array([.05, .02, .08]) * a)
@fx("cinema_bars")
def _(a): h = a * .12; c = SC.copy(); c[(V < h) | (V > 1 - h)] = 0; return c
@fx("strobe")
def _(a): return clamp(SC + .8 * a * 1.0)
@fx("vibrance")
def _(a): return clamp(mix(lum(SC)[..., None].repeat(3, -1), SC, 1 + a * 1.5))
@fx("pulse")
def _(a): s = 1 + a * .15 * abs(np.sin(t_ * 6)); return T((U - .5) / s + .5, (V - .5) / s + .5)
@fx("mirror_v")
def _(a): return T(U, np.where(V > .5, 1 - V, V))

# transisi (frame di tengah transisi)
TR = {
    "fade": lambda a: SC * (1 - a),
    "flash": lambda a: clamp(SC + a),
    "zoom": lambda a: T((U - .5) / (1 + a * .6) + .5, (V - .5) / (1 + a * .6) + .5) * (1 - a * .5),
    "camera": lambda a: T((U - .5) / (1 + a * .6) + .5, (V - .5) / (1 + a * .6) + .5) * (1 - a * .5),
    "spin": lambda a: T(*(lambda an, px, py: ((px * np.cos(an) - py * np.sin(an)) / (1 + a) + .5, (px * np.sin(an) + py * np.cos(an)) / (1 + a) + .5))(a * np.pi, U - .5, V - .5)) * (1 - a * .6),
    "slide": lambda a: np.where((U + a > 1)[..., None], 0., T(U + a, V)),
    "wipe": lambda a: np.where((U > 1 - a)[..., None], 0., SC),
}
TR["3d"] = TR["spin"]
TR["glitch"] = EFFECTS["glitch"]; TR["blur"] = EFFECTS["blur"]

def save(arr, name):
    im = Image.fromarray((clamp(arr) * 255).astype(np.uint8))
    im.save(os.path.join(OUT, name + ".webp"), quality=80, method=6)

if __name__ == "__main__":
    for n, f in EFFECTS.items(): save(f(.6), "fx_" + n)
    for n, f in TR.items(): save(f(.55), "tr_" + n)
    save(SC, "fx_original")
    print(len(EFFECTS), "efek,", len(TR), "transisi")
