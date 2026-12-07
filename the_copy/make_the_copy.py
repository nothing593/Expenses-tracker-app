#!/usr/bin/env python3
"""THE COPY - a stick-figure horror short.

Renders every frame procedurally (ink lines on paper, hand-drawn "line boil")
and synthesizes the full sound design, then muxes both with ffmpeg.

    python3 make_the_copy.py [output.mp4]
"""
import bisect
import math
import os
import subprocess
import sys
import wave
from multiprocessing import Pool

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H, S, FPS = 1280, 720, 2, 24
SR = 44100
PAPER = (242, 239, 230)
INK = (24, 23, 22)
RED = (168, 50, 46)
DARK = (150, 147, 141)
FONT_TITLE = "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"
FONT_MONO = "/usr/share/fonts/truetype/jetbrains-mono/JetBrainsMono-Bold.ttf"


def clamp(x, a=0.0, b=1.0):
    return max(a, min(b, x))


def ease(x):
    x = clamp(x)
    return x * x * (3 - 2 * x)


def lerp(a, b, f):
    return a + (b - a) * f


def seg(t, a, b):
    return ease((t - a) / (b - a))


# ----------------------------------------------------------------------------
# Shared timeline (used by both picture and sound)
# ----------------------------------------------------------------------------
_r = np.random.default_rng(7)

T_TITLE_END = 3.2
S1 = (3.2, 13.0)    # the late shift
S2A = (13.0, 18.6)  # feet close-up
S2B = (18.6, 22.0)  # leaning back / bump
S3 = (22.0, 32.0)   # behind the glass
S4 = (32.0, 40.0)   # empty room
MSG = "I'M RIGHT BEHIND YOU"


def _typing():
    ev, t = [], 3.6
    while t < 16.6:
        if 8.6 < t < 12.6:
            t = 12.6
            continue
        ev.append(t)
        if t < 14.6:
            dt = _r.uniform(0.08, 0.2)
            if _r.random() < 0.08:
                dt += 0.35
        else:
            dt = _r.uniform(0.22, 0.3) + (t - 14.6) * 0.3
        t += dt
    return ev


TYPING = _typing()


def _keys():
    ks, t = [], 42.9
    for i, c in enumerate(MSG):
        ks.append(t)
        dt = 0.3 + _r.uniform(-0.04, 0.07)
        if c == " ":
            dt += 0.18
        if i == 9:  # hesitation before BEHIND
            dt += 0.55
        t += dt
    return ks


KEYS = _keys()
S5 = (40.0, KEYS[-1] + 1.6)
S6 = (S5[1], S5[1] + 5.6)
T_SNAP = S6[0] + 4.3      # light clicks off
T_FADE_TITLE = T_SNAP + 2.6
DUR = T_FADE_TITLE + 3.2


def _heart():
    b, t = [], 17.0
    while t < 31.25:
        b.append(t)
        t += lerp(1.0, 0.42, (t - 17.0) / 14.0)
    return b


HEART = _heart()

FLICKER = [(5.2, 5.27), (5.33, 5.38), (10.9, 11.0), (20.4, 20.46),
           (26.0, 26.12), (26.2, 26.24), (S6[0] + 2.0, S6[0] + 2.08)]


def light(t):
    for a, b in FLICKER:
        if a <= t < b:
            return 0.25
    return 1.0


def key_pulse(t, events, width=0.1):
    i = bisect.bisect_right(events, t) - 1
    if i < 0:
        return 0.0, 0
    d = t - events[i]
    return (max(0.0, 1 - d / width), i)


# ----------------------------------------------------------------------------
# Ink pen with camera transform and line boil
# ----------------------------------------------------------------------------
class Pen:
    def __init__(self, img, t, cam=(640, 360, 1.0), shake=(0, 0), amp=1.0, rate=8):
        self.img = img
        self.d = ImageDraw.Draw(img)
        self.boil = int(t * rate)
        self.amp = amp
        self.cx, self.cy, self.z = cam
        self.sx, self.sy = shake

    def tf(self, p):
        return ((p[0] - self.cx) * self.z + W / 2 + self.sx,
                (p[1] - self.cy) * self.z + H / 2 + self.sy)

    def _rng(self, seed, still=False):
        b = 0 if still else self.boil
        return np.random.default_rng((seed * 7919 + b * 104729) % (2 ** 32))

    def line(self, pts, w=3.0, amp=None, seed=0, col=INK, closed=False, still=False):
        a = self.amp if amp is None else amp
        rng = self._rng(seed, still)
        pts = [self.tf(p) for p in pts]
        if closed:
            pts = pts + [pts[0]]
        out = []
        for i in range(len(pts) - 1):
            (x1, y1), (x2, y2) = pts[i], pts[i + 1]
            L = math.hypot(x2 - x1, y2 - y1)
            n = max(1, int(L / 16))
            nx, ny = ((-(y2 - y1) / L, (x2 - x1) / L) if L > 0 else (0, 0))
            for k in range(n):
                f = k / n
                j = rng.normal() * a
                out.append((x1 + (x2 - x1) * f + nx * j, y1 + (y2 - y1) * f + ny * j))
        lx, ly = pts[-1]
        out.append((lx + rng.normal() * a * 0.4, ly + rng.normal() * a * 0.4))
        if closed:
            out[-1] = out[0]
        ww = max(1, int(w * self.z ** 0.7 * S))
        sc = [(x * S, y * S) for x, y in out]
        self.d.line(sc, fill=col, width=ww, joint="curve")
        if not closed:
            r = ww / 2
            for x, y in (sc[0], sc[-1]):
                self.d.ellipse((x - r, y - r, x + r, y + r), fill=col)

    def ellipse(self, c, rx, ry=None, rot=0.0, w=3.0, amp=None, seed=0, col=INK,
                fill=None, still=False):
        ry = rx if ry is None else ry
        a = self.amp if amp is None else amp
        rng = self._rng(seed + 500, still)
        n = 28
        pts = []
        cr, sr = math.cos(rot), math.sin(rot)
        for k in range(n):
            th = 2 * math.pi * k / n
            jr = 1 + rng.normal() * a * 0.012
            x, y = rx * math.cos(th) * jr, ry * math.sin(th) * jr
            pts.append((c[0] + x * cr - y * sr, c[1] + x * sr + y * cr))
        if fill is not None:
            self.poly(pts, fill)
        self.line(pts, w=w, amp=a * 0.4, seed=seed, col=col, closed=True, still=still)

    def poly(self, pts, fill):
        sc = [(self.tf(p)[0] * S, self.tf(p)[1] * S) for p in pts]
        self.d.polygon(sc, fill=fill)

    def dot(self, c, r, col=INK, ry=None):
        x, y = self.tf(c)
        rr = r * self.z ** 0.8 * S
        ryy = rr if ry is None else ry * self.z ** 0.8 * S
        self.d.ellipse((x * S - rr, y * S - ryy, x * S + rr, y * S + ryy), fill=col)

    def rect(self, x1, y1, x2, y2, **kw):
        self.line([(x1, y1), (x2, y1), (x2, y2), (x1, y2)], closed=True, **kw)


def ik(s, tg, l1, l2, bend=1):
    dx, dy = tg[0] - s[0], tg[1] - s[1]
    d = math.hypot(dx, dy)
    d = clamp(d, abs(l1 - l2) + 0.01, l1 + l2 - 0.01)
    a = math.atan2(dy, dx)
    c = clamp((l1 * l1 + d * d - l2 * l2) / (2 * l1 * d), -1, 1)
    ang = a + bend * math.acos(c)
    e = (s[0] + l1 * math.cos(ang), s[1] + l1 * math.sin(ang))
    h = (s[0] + d * math.cos(a), s[1] + d * math.sin(a))
    return e, h


def add(p, q, k=1.0):
    return (p[0] + q[0] * k, p[1] + q[1] * k)


# ----------------------------------------------------------------------------
# Figures and props
# ----------------------------------------------------------------------------
def figure_profile(p, hip, lean=0.35, tilt=0.0, look=1, hands=None, s=1.0, w=3.4,
                   amp=None, seed=10, col=INK, arml=58, eye=True):
    """Seated stick figure in profile facing right. Returns head centre."""
    T, R = 85 * s, 24 * s
    neck = (hip[0] + math.sin(lean) * T, hip[1] - math.cos(lean) * T)
    hc = (neck[0] + math.sin(lean + tilt) * (R + 6 * s),
          neck[1] - math.cos(lean + tilt) * (R + 6 * s))
    sh = add(neck, (hip[0] - neck[0], hip[1] - neck[1]), 0.1)
    hands = hands or [(hip[0] + 110 * s, hip[1] - 40 * s)] * 2
    # far side first
    for i, (dx, dy) in enumerate([(6, -2), (0, 0)]):
        knee = (hip[0] + (60 + dx) * s, hip[1] + (3 + dy) * s)
        foot = (knee[0] + 4 * s, knee[1] + 85 * s)
        p.line([hip, knee, foot, (foot[0] + 14 * s, foot[1])], w=w, amp=amp, seed=seed + i, col=col)
    for i, hd in enumerate(hands):
        e, h = ik(sh, hd, arml * s, arml * s, bend=1)
        p.line([sh, e, h], w=w, amp=amp, seed=seed + 5 + i, col=col)
    p.line([hip, neck], w=w, amp=amp, seed=seed + 9, col=col)
    p.ellipse(hc, R, w=w, amp=amp, seed=seed + 11, col=col, fill=PAPER)
    if eye:
        ex = hc[0] + look * R * 0.5 * math.cos(tilt * 0.5)
        ey = hc[1] - R * 0.08 + math.sin(tilt) * R * 0.45 * look
        p.dot((ex, ey), 3.2 * s, col=col)
    return hc


def chair_profile(p, hip, s=1.0, seed=40):
    x, y = hip
    p.line([(x - 35 * s, y + 9 * s), (x + 32 * s, y + 9 * s)], w=3.2, seed=seed)
    p.line([(x - 35 * s, y + 9 * s), (x - 48 * s, y - 70 * s)], w=3.2, seed=seed + 1)
    p.line([(x - 4 * s, y + 9 * s), (x - 4 * s, y + 65 * s)], w=3.2, seed=seed + 2)
    p.line([(x - 40 * s, y + 70 * s), (x + 32 * s, y + 70 * s)], w=3.2, seed=seed + 3)
    for wx in (-40, 32):
        p.ellipse((x + wx * s, y + 80 * s), 7 * s, w=2.6, seed=seed + 4 + wx)


def figure_front(p, hip, s=1.0, eyes="open", hm=1.0, lm=1.0, tilt=0.0, head_up=0.0,
                 hands=None, w=3.4, amp=None, seed=60, col=INK, extra=0.0,
                 extra_col=RED, head_fill=PAPER, knees=True):
    """Seated figure facing camera. eyes: open|blink|none|side"""
    R = 26 * s
    neck = (hip[0], hip[1] - 88 * s * lm)
    hc = (neck[0] + math.sin(tilt) * (R * hm + 6 * s),
          neck[1] - math.cos(tilt) * (R * hm + 6 * s) + head_up * R * 0.4)
    if knees:
        for i, sx in enumerate((-1, 1)):
            knee = (hip[0] + sx * 30 * s, hip[1] + 22 * s)
            foot = (knee[0] + sx * 6 * s, knee[1] + 82 * s * lm)
            p.line([hip, knee, foot, (foot[0] + sx * 12 * s, foot[1])], w=w, amp=amp, seed=seed + i, col=col)
    hands = hands or [(hip[0] - 36 * s, hip[1] + 18 * s), (hip[0] + 36 * s, hip[1] + 18 * s)]
    sh = add(neck, (0, 8 * s))
    for i, (hd, bend) in enumerate(zip(hands, (-1, 1))):
        e, h = ik(sh, hd, 58 * s * lm, 58 * s * lm, bend=bend)
        p.line([sh, e, h], w=w, amp=amp, seed=seed + 4 + i, col=col)
    p.line([hip, neck], w=w, amp=amp, seed=seed + 8, col=col)
    p.ellipse(hc, R, R * hm, rot=tilt, w=w, amp=amp, seed=seed + 9, col=col, fill=head_fill)
    eo = R * 0.36
    ey = hc[1] - R * 0.02 * hm + head_up * R * -0.25 + 0
    if eyes == "open":
        for sx in (-1, 1):
            p.dot((hc[0] + sx * eo, ey), 3.4 * s, col=col)
    elif eyes == "blink":
        for sx in (-1, 1):
            p.line([(hc[0] + sx * eo - 5 * s, ey), (hc[0] + sx * eo + 5 * s, ey)], w=2.4, amp=0.2,
                   seed=seed + 20 + sx, col=col)
    elif eyes == "side":
        p.dot((hc[0] + R * 0.62, ey), 3.2 * s, col=col)
    elif eyes == "down":
        for sx in (-1, 1):
            p.dot((hc[0] + sx * eo, ey + R * 0.35), 3.0 * s, col=col)
    if extra > 0:
        for sx in (-1, 1):
            c = (hc[0] + sx * eo * 0.8, hc[1] - R * 0.5 * hm)
            p.dot(c, 3.6 * s, ry=max(0.4, 3.6 * extra) * s, col=extra_col)
    return hc


# ----------------------------------------------------------------------------
# Darkness / light helper (computed at 1/4 res, blurred, applied in numpy)
# ----------------------------------------------------------------------------
def light_mask(pen, base, lights, blur=18):
    q = 4
    m = Image.new("L", (W // q, H // q), int(base))
    d = ImageDraw.Draw(m)
    for poly, strength in lights:
        pts = [(pen.tf(pt)[0] / q, pen.tf(pt)[1] / q) for pt in poly]
        d.polygon(pts, fill=int(base * (1 - strength)))
    m = m.filter(ImageFilter.GaussianBlur(blur / q))
    return np.asarray(m.resize((W, H), Image.BILINEAR), dtype=np.float32)[..., None] / 255.0


# ----------------------------------------------------------------------------
# Scene 1/2: cubicle
# ----------------------------------------------------------------------------
DESK_Y, FLOOR_Y = 470, 600


def cubicle(p, t, fig=True, fig_state=None, second_feet=False):
    lt = light(t)
    # floor, partitions
    p.line([(0, FLOOR_Y), (1280, FLOOR_Y + 4)], w=3, seed=1)
    p.line([(140, 270), (140, FLOOR_Y)], w=3.4, seed=2)
    p.line([(112, 276), (112, FLOOR_Y)], w=3.0, seed=3)
    p.line([(112, 276), (126, 262), (140, 270)], w=3.0, seed=4)
    p.line([(140, 280), (1280, 280)], w=3, seed=5)
    p.line([(140, 290), (1280, 290)], w=1.6, seed=6)
    # clock
    cc = (560, 175)
    p.ellipse(cc, 30, w=3, seed=7, fill=PAPER)
    for k in range(12):
        a = k * math.pi / 6
        p.dot((cc[0] + math.cos(a) * 24, cc[1] + math.sin(a) * 24), 1.4)
    sec = math.floor(t) * math.pi / 30 - math.pi / 2
    p.line([cc, (cc[0] + math.cos(-0.9) * 15, cc[1] + math.sin(-0.9) * 15)], w=3, seed=8)
    p.line([cc, (cc[0] + math.cos(1.2) * 21, cc[1] + math.sin(1.2) * 21)], w=2.4, seed=9)
    p.line([cc, (cc[0] + math.cos(sec) * 25, cc[1] + math.sin(sec) * 25)], w=1.3, seed=10, amp=0.3)
    # overhead lamp
    p.line([(720, 0), (720, 62)], w=2, seed=11)
    p.line([(690, 80), (750, 80), (735, 62), (705, 62)], w=3, seed=12, closed=True)
    if lt > 0.5:
        p.line([(700, 84), (740, 84)], w=2, seed=13)
    # desk
    p.line([(760, DESK_Y), (1180, DESK_Y)], w=3.6, seed=14)
    p.line([(760, DESK_Y + 12), (1180, DESK_Y + 12)], w=2, seed=15)
    for x in (780, 1160):
        p.line([(x, DESK_Y + 12), (x, FLOOR_Y)], w=3.4, seed=16 + x)
    # keyboard + mouse
    p.line([(790, DESK_Y - 4), (870, DESK_Y - 7)], w=4, seed=20)
    p.ellipse((895, DESK_Y - 5), 7, 4, w=2.4, seed=21)
    # monitor (3/4 view)
    scr = [(930, 330), (1000, 312), (1000, 440), (930, 446)]
    p.poly(scr, (212, 212, 206) if lt > 0.5 else (175, 175, 170))
    p.line(scr, w=3.6, seed=22, closed=True)
    p.line([(1000, 312), (1012, 318), (1012, 438), (1000, 440)], w=2.6, seed=23)
    p.line([(966, 443), (966, DESK_Y - 2)], w=4, seed=24)
    p.line([(938, DESK_Y - 1), (995, DESK_Y - 1)], w=4, seed=25)
    # papers / mug
    p.line([(1050, DESK_Y - 2), (1110, DESK_Y - 4)], w=2, seed=26)
    p.line([(1125, DESK_Y - 1), (1128, DESK_Y - 30), (1150, DESK_Y - 30), (1150, DESK_Y - 1)], w=2.6, seed=27)
    p.ellipse((1156, DESK_Y - 16), 7, 8, w=2, seed=28)

    if second_feet:
        # thin, utterly still feet: no boil at all
        for i, x in enumerate((566, 606)):
            fy = FLOOR_Y - 3
            p.line([(x - 3, 150), (x, fy - 14), (x + 2, fy), (x + 34, fy + 1), (x + 40, fy - 3)],
                   w=2.4, amp=0.0, seed=90 + i, still=True)
            p.line([(x, fy - 14), (x + 12, fy - 6)], w=2.0, amp=0.0, seed=95 + i, still=True)
    if fig:
        st = fig_state or {}
        hip = st.get("hip", (690, 505))
        chair_profile(p, hip)
        figure_profile(p, hip, lean=st.get("lean", 0.35), tilt=st.get("tilt", 0.0),
                       look=st.get("look", 1), hands=st.get("hands"))
    lights = [
        ([(700, 80), (740, 80), (930, FLOOR_Y + 10), (500, FLOOR_Y + 10)], 0.85 * lt),
        ([(930, 330), (930, 446), (640, 520), (640, 330)], 0.45),
    ]
    return lights


def typing_hands(t, hip):
    p, i = key_pulse(t, TYPING, 0.11)
    a = (812, DESK_Y - 12 - (7 * p if i % 2 == 0 else 0))
    b = (795, DESK_Y - 10 - (7 * p if i % 2 == 1 else 0))
    return [a, b]


def scene1(img, t):
    p = Pen(img, t)
    hip = (690, 505)
    st = {"hip": hip, "hands": typing_hands(t, hip)}
    # pause, rub head, look at partition edge
    if 8.6 <= t < 12.6:
        neck = (hip[0] + math.sin(0.35) * 85, hip[1] - math.cos(0.35) * 85)
        hc = (neck[0] + math.sin(0.35) * 30, neck[1] - math.cos(0.35) * 30)
        rest = [(812, DESK_Y - 12), (795, DESK_Y - 10)]
        f = seg(t, 8.9, 9.3) * (1 - seg(t, 10.0, 10.4))
        rub = (hc[0] - 10 + 6 * math.sin(t * 18), hc[1] - 18 + 3 * math.cos(t * 18))
        st["hands"] = [rest[0], (lerp(rest[1][0], rub[0], f), lerp(rest[1][1], rub[1], f))]
        st["lean"] = lerp(0.35, 0.18, seg(t, 8.7, 9.4))
        if 10.5 <= t < 12.2:
            st["look"] = -1
            st["tilt"] = -0.12 * seg(t, 10.5, 10.9)
    return cubicle(p, t, fig_state=st)


def scene2a(img, t):
    p = Pen(img, t, cam=(690, 540, 3.0))
    hip = (690, 505)
    st = {"hip": hip, "hands": typing_hands(t, hip)}
    return cubicle(p, t, fig_state=st, second_feet=t >= 15.0)


def scene2b(img, t):
    shake = (0, 0)
    if 21.0 <= t < 21.3:
        k = int(t * FPS)
        shake = ((k % 3 - 1) * 7, ((k * 7) % 3 - 1) * 5)
    p = Pen(img, t, cam=(700, 440, 1.7), shake=shake)
    roll = seg(t, 20.1, 21.0) ** 1.6 if t < 21.0 else 1.0
    if t >= 21.0:
        roll = 1.0 + 0.06 * math.exp(-(t - 21.0) * 20) * -1
    hip = (690 - 48 * roll, 505)
    tilt = 0.55 * seg(t, 18.9, 19.6) * (1 - seg(t, 20.0, 20.4))
    lean = lerp(0.35, -0.05, seg(t, 20.0, 20.9))
    hands = [(lerp(812, hip[0] + 55, seg(t, 19.9, 20.5)), lerp(DESK_Y - 12, hip[1] - 6, seg(t, 19.9, 20.5))),
             (lerp(795, hip[0] + 45, seg(t, 19.9, 20.5)), lerp(DESK_Y - 10, hip[1] - 4, seg(t, 19.9, 20.5)))]
    st = {"hip": hip, "tilt": tilt, "lean": lean, "hands": hands}
    if t >= 21.0:
        p.amp = 1.6
    return cubicle(p, t, fig_state=st)


# ----------------------------------------------------------------------------
# Scene 3: over the shoulder, reflection
# ----------------------------------------------------------------------------
SCREEN_BG = (44, 44, 42)


def scene3(img, t):
    frozen = t >= 31.3
    p = Pen(img, 31.3 if frozen else t, amp=0.0 if frozen else 1.0)
    # desk + monitor
    p.line([(0, 600), (1280, 596)], w=3.4, seed=1)
    scr = [(290, 70), (990, 62), (994, 520), (286, 526)]
    p.poly(scr, SCREEN_BG)
    p.line(scr, w=7, seed=2, closed=True)
    p.line([(270, 52), (1010, 44), (1014, 540), (266, 546)], w=3.6, seed=3, closed=True)
    p.line([(600, 546), (590, 598)], w=5, seed=4)
    p.line([(700, 546), (710, 598)], w=5, seed=5)
    p.line([(300, 640), (620, 636)], w=4, seed=6)  # keyboard edge

    # reflection - STICK-1 seen from the front, faintly
    rcol = (118, 118, 114)
    still = t >= 28.4
    figure_front(p, (700, 470), s=1.25, eyes="open", w=2.6, amp=0.0 if still else 0.8,
                 seed=70, col=rcol, head_fill=SCREEN_BG,
                 hands=[(640, 515), (760, 515)], knees=False)
    # the other one, forming behind the shoulder
    f = seg(t, 24.0, 27.2)
    if f > 0:
        col = tuple(int(lerp(c0, c1, f)) for c0, c1 in zip(SCREEN_BG, (150, 150, 146)))
        jag = lerp(6.0, 1.8, f)
        neck = (820, 255)
        hc = (868, 178)
        p.line([(808, 520), (812, 420), neck], w=2.8, amp=jag, seed=301, col=col)
        p.ellipse(hc, 30, 46, rot=0.75, w=2.8, amp=jag, seed=302, col=col, fill=SCREEN_BG)
        p.line([neck, (860, 330), (880, 420), (872, 470)], w=2.6, amp=jag, seed=303, col=col)
        # pointing arm
        r = seg(t, 27.6, 28.6)
        elbow = (lerp(790, 720, r), lerp(330, 250, r))
        hand = (lerp(775, 560, r), lerp(410, 230, r))
        p.line([neck, elbow, hand], w=2.6, amp=jag, seed=304, col=col)
        if r > 0.6:
            p.line([hand, (hand[0] - 18 * r, hand[1] - 6 * r)], w=2.2, amp=jag, seed=305, col=col)
        # empty eye slits
        if f > 0.7:
            p.line([(856, 172), (866, 177)], w=2, amp=0.4, seed=306, col=col)
            p.line([(874, 185), (884, 190)], w=2, amp=0.4, seed=307, col=col)

    # foreground: back of STICK-1's head and shoulder
    turn = seg(t, 29.7, 31.2)
    hc = (lerp(1080, 1030, turn), 560)
    p.line([(1060, 690), (1050, 740)], w=8, seed=8)
    p.line([(760, 740), (900, 700), (1060, 688)], w=8, seed=9)
    p.ellipse(hc, 135, w=8, seed=10, fill=PAPER)
    if turn > 0.15:
        ex = hc[0] - 135 * lerp(0.6, 0.86, turn)
        p.dot((ex, 548), 7, col=INK)
    return [([(1000, 300), (1280, 300), (1280, 720), (900, 720)], 0.5),
            (scr, 0.15)]


# ----------------------------------------------------------------------------
# Scene 4: the empty room (one-point perspective)
# ----------------------------------------------------------------------------
VP = (640, 300)
FOC = 260.0


def proj(x, y, z):
    return (VP[0] + x * FOC / z, VP[1] + y * FOC / z)


def scene4(img, t):
    p = Pen(img, t, amp=0.8)
    # room box lines
    for x, y in ((-6, 1.6), (6, 1.6), (-6, -1.4), (6, -1.4)):
        p.line([proj(x, y, 1.6), proj(x, y, 40)], w=2.4, seed=int(10 + x + y * 3))
    fz = 40
    p.line([proj(-6, 1.6, fz), proj(6, 1.6, fz), proj(6, -1.4, fz), proj(-6, -1.4, fz)],
           w=2, seed=19, closed=True)
    # floor seams
    for z in (3, 5, 8, 13, 21):
        p.line([proj(-6, 1.6, z), proj(6, 1.6, z)], w=1.2, seed=20 + z, amp=0.4)
    # ceiling lights (dead)
    for z in (4, 7, 11, 17, 26):
        for x in (-2.5, 2.5):
            a, b = proj(x - 0.6, -1.4, z), proj(x + 0.6, -1.4, z + 1.0)
            p.line([a, (b[0], a[1]), b, (a[0], b[1])], w=1.6, seed=int(40 + z * 3 + x), closed=True, amp=0.5)
    # rows of desks
    for side in (-1, 1):
        for i, z in enumerate((3.2, 5.0, 7.5, 11, 16, 23, 32)):
            x0, x1 = side * 1.9, side * 4.2
            y = 0.85
            a, b = proj(x0, y, z), proj(x1, y, z)
            c, d = proj(x1, y, z + 1.4), proj(x0, y, z + 1.4)
            w = max(1.0, 3.0 / math.sqrt(z / 3))
            sd = 100 + i * 10 + side
            p.line([a, b, c, d], w=w, seed=sd, closed=True, amp=0.5)
            p.line([a, proj(x0, 1.6, z)], w=w, seed=sd + 2, amp=0.5)
            p.line([b, proj(x1, 1.6, z)], w=w, seed=sd + 3, amp=0.5)
            mx = side * 3.0
            m1, m2 = proj(mx - 0.45, 0.25, z + 0.6), proj(mx + 0.45, 0.82, z + 0.6)
            p.line([m1, (m2[0], m1[1]), m2, (m1[0], m2[1])], w=w, seed=sd + 4, closed=True, amp=0.5)
            # partition
            pp1, pp2 = proj(side * 1.9, 0.0, z + 1.4), proj(side * 4.2, 0.0, z + 1.4)
            p.line([pp1, pp2], w=w * 0.8, seed=sd + 5, amp=0.5)
    # STICK-1, turned around in the chair, close to camera
    hip = (640, 585)
    sc = 1.9
    turned = t >= 37.35
    # their own desk behind them
    p.line([(330, 420), (950, 420)], w=3.6, seed=200)
    p.line([(350, 420), (350, 560)], w=3.2, seed=201)
    p.line([(930, 420), (930, 560)], w=3.2, seed=202)
    p.poly([(560, 290), (720, 290), (720, 395), (560, 395)], (205, 205, 200))
    p.line([(560, 290), (720, 290), (720, 395), (560, 395)], w=3.2, seed=203, closed=True)
    p.line([(640, 395), (640, 420)], w=3.4, seed=204)
    back = [(565, 600), (555, 380), (725, 380), (715, 600)]
    if not turned:
        p.line(back, w=3.4, seed=205)
    eyes = "open"
    for b in (34.0, 34.75):
        if b <= t < b + 0.16:
            eyes = "blink"
    if 37.1 <= t < 37.35:
        eyes = "side"
    if turned:
        eyes = "none"
    hands = None
    if t >= 37.6:
        r = seg(t, 37.6, 38.4)
        hands = [(lerp(572, 590, r), lerp(619, 470, r)), (lerp(708, 700, r), lerp(619, 466, r))]
    figure_front(p, hip, s=sc, eyes=eyes, hands=hands, seed=210, knees=not turned)
    if turned:
        p.poly(back, PAPER)
        p.line(back, w=3.6, seed=206, closed=True)
    p.line([(560, 612), (720, 612)], w=3.6, seed=209)
    p.line([(640, 612), (640, 680)], w=3.4, seed=207)
    p.line([(560, 690), (720, 690)], w=3.4, seed=208)
    for wx in (560, 720):
        p.ellipse((wx, 702), 9, w=2.6, seed=211 + wx)
    lights = [([(560, 0), (720, 0), (840, 720), (440, 720)], 0.55),
              ([(470, 330), (810, 330), (840, 720), (440, 720)], 0.35)]
    return lights


# ----------------------------------------------------------------------------
# Scene 5: the cursor
# ----------------------------------------------------------------------------
_font_cache = {}


def font(path, size):
    k = (path, size)
    if k not in _font_cache:
        _font_cache[k] = ImageFont.truetype(path, size)
    return _font_cache[k]


def scene5(img, t):
    shake = (0, 0)
    pk, i = key_pulse(t, KEYS, 0.08)
    if t >= KEYS[0] and pk > 0:
        shake = ((i % 3 - 1) * 2.5 * pk, ((i * 2) % 3 - 1) * 2.5 * pk)
    p = Pen(img, t, shake=shake, amp=0.8)
    doc = [(70, 50), (1210, 44), (1214, 676), (66, 680)]
    p.poly(doc, (228, 228, 222))
    p.line(doc, w=5, seed=1, closed=True)
    # crude doc chrome
    p.line([(70, 100), (1212, 96)], w=2, seed=2)
    for k, x in enumerate((100, 130, 160)):
        p.ellipse((x, 72), 7, w=2, seed=3 + k)
    n = bisect.bisect_right(KEYS, t)
    text = MSG[:n]
    f = font(FONT_MONO, 64 * S)
    cw = f.getlength("M")
    x0 = (W * S - cw * len(MSG)) / 2 + shake[0] * S
    y0 = 320 * S + shake[1] * S
    d = ImageDraw.Draw(img)
    if text:
        d.text((x0, y0), text, font=f, fill=INK)
    blink = (int(t * 2) % 2 == 0) if t < KEYS[0] or n == len(MSG) else True
    if blink:
        cx = x0 + cw * n + 4 * S
        d.rectangle((cx, y0 + 6 * S, cx + 5 * S, y0 + 78 * S), fill=INK)
    return [(doc, 0.7)]


# ----------------------------------------------------------------------------
# Scene 6: the final frame
# ----------------------------------------------------------------------------
def scene6(img, t):
    t0 = S6[0]
    snap = t0 + 0.9
    morph = seg(t, t0 + 1.25, t0 + 2.9)
    # frame drops during the morph: quantise time
    tq = t
    if t0 + 1.2 <= t < t0 + 3.1:
        tq = math.floor(t * 6) / 6
        morph = seg(tq, t0 + 1.25, t0 + 2.9)
    amp = 1.0 + 2.4 * morph * (1 if t < t0 + 3.1 else 0.35)
    p = Pen(img, tq, amp=amp, cam=(640, 380, 1.12))
    # lamp
    p.line([(640, 0), (640, 40)], w=2, seed=1)
    p.line([(610, 58), (670, 58), (655, 40), (625, 40)], w=3, seed=2, closed=True)
    # desk edge in front of them
    p.line([(250, 560), (1030, 560)], w=3.6, seed=3)
    p.line([(270, 560), (270, 720)], w=3.2, seed=4)
    p.line([(1010, 560), (1010, 720)], w=3.2, seed=5)
    # chair back behind figure
    p.line([(585, 470), (575, 300), (705, 300), (695, 470)], w=3, seed=6)
    up = 1.0 if t >= snap else 0.0
    if snap <= t < snap + 2 / FPS:
        up = 0.6
    hands = [(560, 556), (760, 554)]
    eyes = "open" if up > 0.5 else "down"
    extra = seg(t, t0 + 3.0, t0 + 3.4)
    figure_front(p, (640, 500), s=1.25, eyes=eyes, hm=lerp(1.0, 1.55, morph),
                 lm=lerp(1.0, 1.28, morph), tilt=lerp(0.0, 0.22, morph),
                 head_up=(1 - up) * 1.4, hands=hands, extra=extra, seed=400, knees=False)
    # mouse + monitor back in the foreground
    p.ellipse((775, 551), 12, 7, w=2.6, seed=7)
    p.line([(380, 720), (395, 640), (885, 640), (900, 720)], w=6, seed=8)
    p.poly([(395, 642), (885, 642), (900, 720), (380, 720)], INK)
    return [([(615, 58), (665, 58), (900, 720), (380, 720)], 0.8 * light(t))]


# ----------------------------------------------------------------------------
# Title cards
# ----------------------------------------------------------------------------
def title(img, t, dark=False):
    f = font(FONT_TITLE, 96 * S)
    d = ImageDraw.Draw(img)
    txt = "THE COPY"
    tw = f.getlength(txt)
    x, y = (W * S - tw) / 2, 300 * S
    col = (205, 203, 196) if dark else INK
    layer = Image.new("L", img.size, 0)
    ImageDraw.Draw(layer).text((x, y), txt, font=f, fill=255)
    if not dark:
        reveal = seg(t, 0.35, 2.1)
        mask = Image.new("L", img.size, 0)
        ImageDraw.Draw(mask).rectangle((0, 0, x + tw * reveal, H * S), fill=255)
        layer = Image.fromarray(np.minimum(np.asarray(layer), np.asarray(mask)))
        p = Pen(img, t, amp=1.2)
        if reveal > 0:
            p.line([(x / S, 418), (x / S + tw / S * reveal, 420)], w=2.2, seed=3)
    img.paste(col, mask=layer)
    return []


# ----------------------------------------------------------------------------
# Frame compositing
# ----------------------------------------------------------------------------
def _paper():
    g = np.random.default_rng(3)
    fine = g.normal(0, 1, (H, W)).astype(np.float32)
    blot = Image.fromarray((g.normal(128, 40, (H // 16, W // 16))).clip(0, 255).astype(np.uint8))
    blot = np.asarray(blot.resize((W, H), Image.BICUBIC), dtype=np.float32) / 128 - 1
    tex = 1 + fine * 0.018 + blot * 0.025
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    r = np.sqrt(((xx - W / 2) / (W / 2)) ** 2 + ((yy - H / 2) / (H / 2)) ** 2)
    vig = 1 - 0.22 * np.clip(r - 0.45, 0, None) ** 1.5
    return (tex * vig)[..., None]


PAPER_TEX = None


def render(fi):
    global PAPER_TEX
    if PAPER_TEX is None:
        PAPER_TEX = _paper()
    t = fi / FPS
    # end: black, then a faint title
    if t >= T_SNAP:
        img = Image.new("RGB", (W * S, H * S), (0, 0, 0))
        if t >= T_FADE_TITLE:
            title(img, t, dark=True)
            a = seg(t, T_FADE_TITLE, T_FADE_TITLE + 1.0) * (1 - seg(t, DUR - 1.0, DUR - 0.1))
            arr = np.asarray(img.resize((W, H), Image.LANCZOS), dtype=np.float32) * a * 0.75
            return arr.clip(0, 255).astype(np.uint8).tobytes()
        return bytes(W * H * 3)

    img = Image.new("RGB", (W * S, H * S), PAPER)
    base = 0
    pen_for_mask = Pen(img, t)
    if t < T_TITLE_END:
        lights = title(img, t)
    elif t < S1[1]:
        lights, base = scene1(img, t), 120
    elif t < S2A[1]:
        lights, base = scene2a(img, t), 120
        pen_for_mask = Pen(img, t, cam=(690, 540, 3.0))
    elif t < S2B[1]:
        lights, base = scene2b(img, t), 125
        pen_for_mask = Pen(img, t, cam=(700, 440, 1.7))
    elif t < S3[1]:
        lights, base = scene3(img, t), 130
    elif t < S4[1]:
        lights, base = scene4(img, t), 165
    elif t < S5[1]:
        lights, base = scene5(img, t), 150
    else:
        lights, base = scene6(img, t), 150
        pen_for_mask = Pen(img, t, cam=(640, 380, 1.12))
    arr = np.asarray(img.resize((W, H), Image.LANCZOS), dtype=np.float32)
    if base:
        k = light_mask(pen_for_mask, base, lights) * 0.8
        lt = light(t)
        if lt < 1:
            k = np.clip(k + 0.25, 0, 1)
        arr = arr * (1 - k) + np.array(DARK, np.float32) * k * (arr / 255.0)
    arr = arr * PAPER_TEX
    # title fade in/out
    if t < T_TITLE_END:
        arr *= seg(t, 0.0, 0.3) * (1 - seg(t, T_TITLE_END - 0.5, T_TITLE_END))
    return arr.clip(0, 255).astype(np.uint8).tobytes()


# ----------------------------------------------------------------------------
# Sound design
# ----------------------------------------------------------------------------
def band(x, lo, hi):
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    X[(f < lo) | (f > hi)] = 0
    return np.fft.irfft(X, len(x))


def env_ad(n, a, d):
    t = np.arange(n) / SR
    return np.minimum(1, t / max(a, 1e-4)) * np.exp(-np.maximum(0, t - a) / d)


def place(buf, sig, t, gain=1.0):
    i = int(t * SR)
    if i >= len(buf):
        return
    j = min(len(buf), i + len(sig))
    buf[i:j] += sig[: j - i] * gain


def make_audio():
    g = np.random.default_rng(11)
    N = int(DUR * SR) + SR
    out = np.zeros(N)
    tt = np.arange(N) / SR

    # fluorescent hum (scenes 1-3, and the last scene) with flicker dropouts
    hum = (np.sin(2 * np.pi * 60 * tt) + 0.5 * np.sin(2 * np.pi * 120 * tt)
           + 0.25 * np.sin(2 * np.pi * 180 * tt) + 0.12 * np.sin(2 * np.pi * 240 * tt))
    hum_env = np.zeros(N)
    for a, b, lv in ((T_TITLE_END, S3[1] - 0.6, 0.022), (S6[0], T_SNAP, 0.026)):
        m = (tt >= a) & (tt < b)
        hum_env[m] = lv
    for a, b in FLICKER:
        hum_env[(tt >= a) & (tt < b)] *= 0.2
    hum_env = np.convolve(hum_env, np.ones(400) / 400, mode="same")
    out += hum * hum_env

    # clock
    for s in range(int(T_TITLE_END) + 1, int(S2B[1])):
        n = int(0.03 * SR)
        clk = band(g.normal(0, 1, n), 1800, 6000) * env_ad(n, 0.0005, 0.006)
        clk += np.sin(2 * np.pi * (2400 if s % 2 else 1900) * np.arange(n) / SR) * env_ad(n, 0.0005, 0.004) * 0.5
        gain = 0.18 if s < S1[1] else 0.09
        place(out, clk, s, gain)

    # typing
    for i, k in enumerate(TYPING):
        n = int(0.06 * SR)
        click = band(g.normal(0, 1, n), 900, 7000) * env_ad(n, 0.0008, 0.008)
        thock = np.sin(2 * np.pi * g.uniform(160, 240) * np.arange(n) / SR) * env_ad(n, 0.001, 0.012)
        gain = g.uniform(0.11, 0.18) * (0.7 if k >= S2A[0] else 1.0)
        place(out, click + 0.6 * thock, k, gain)

    # dry scrape when the second feet appear
    n = int(0.8 * SR)
    sc = band(g.normal(0, 1, n), 300, 2500)
    sc *= np.sin(np.linspace(0, np.pi, n)) ** 2 * (0.6 + 0.4 * np.sin(np.linspace(0, 30, n)))
    place(out, sc, 14.85, 0.09)

    # heartbeat
    for i, b in enumerate(HEART):
        n = int(0.35 * SR)
        x = np.arange(n) / SR
        lub = np.sin(2 * np.pi * 52 * x) * env_ad(n, 0.008, 0.07)
        dub = np.sin(2 * np.pi * 64 * x) * env_ad(n, 0.008, 0.06)
        prog = (b - HEART[0]) / (HEART[-1] - HEART[0])
        gain = lerp(0.25, 0.75, prog)
        place(out, lub, b, gain)
        place(out, dub, b + lerp(0.26, 0.18, prog), gain * 0.7)

    # chair roll + bump
    n = int(0.95 * SR)
    roll = band(g.normal(0, 1, n), 60, 500) * np.linspace(0.3, 1, n)
    place(out, roll, 20.1, 0.12)
    n = int(0.5 * SR)
    x = np.arange(n) / SR
    thud = np.sin(2 * np.pi * 75 * x) * env_ad(n, 0.002, 0.09) + band(g.normal(0, 1, n), 80, 900) * env_ad(n, 0.001, 0.03)
    place(out, thud, 21.0, 0.7)

    # sharp inhale, then half a second of nothing
    n = int(0.55 * SR)
    inh = band(g.normal(0, 1, n), 700, 5000) * np.linspace(0, 1, n) ** 2
    place(out, inh, 30.8, 0.22)

    # room tone / wind in the empty office (and under the cursor)
    n = int((S5[1] - S4[0]) * SR)
    wind = band(g.normal(0, 1, n), 40, 420)
    wind /= np.abs(wind).max()
    lfo = 0.55 + 0.45 * np.sin(np.linspace(0, 2 * np.pi * 2.3, n) + 1.0)
    fade = np.minimum(1, np.arange(n) / (0.4 * SR))
    tail = np.ones(n)
    s4n = int((S4[1] - S4[0]) * SR)
    tail[s4n:] = 0.35
    place(out, wind * lfo * fade * tail, S4[0], 0.22)

    # heavy breathing (scenes 4-5)
    bt = S4[0] + 0.6
    while bt < S5[1] - 1.0:
        for k, (dur, lo, hi, gn) in enumerate(((0.9, 300, 2200, 0.07), (1.1, 200, 1500, 0.06))):
            n = int(dur * SR)
            br = band(g.normal(0, 1, n), lo, hi) * np.sin(np.linspace(0, np.pi, n)) ** 1.5
            place(out, br, bt + k * 1.0, gn)
        bt += 2.6

    # loud keystrokes on the screen
    for i, k in enumerate(KEYS):
        n = int(0.25 * SR)
        x = np.arange(n) / SR
        click = band(g.normal(0, 1, n), 1200, 9000) * env_ad(n, 0.0005, 0.01)
        body = np.sin(2 * np.pi * 120 * x) * env_ad(n, 0.001, 0.05)
        verb = band(g.normal(0, 1, n), 300, 4000) * env_ad(n, 0.01, 0.08) * 0.12
        if MSG[i] == " ":
            body *= 1.6
        place(out, click + 0.9 * body + verb, k, 0.5)

    # pencil scratches (title + the line art shifting)
    for a, b, gn in ((0.35, 2.1, 0.12), (S6[0] + 1.25, S6[0] + 3.0, 0.16)):
        n = int((b - a) * SR)
        x = np.arange(n) / SR
        strokes = (np.sin(2 * np.pi * 7.3 * x) > -0.2).astype(float) * (0.6 + 0.4 * np.sin(2 * np.pi * 2.1 * x))
        sc = band(g.normal(0, 1, n), 1500, 7000) * strokes
        sc *= np.minimum(1, x / 0.05) * np.minimum(1, (x[-1] - x) / 0.05)
        place(out, sc, a, gn)

    # head snap whoosh
    n = int(0.12 * SR)
    place(out, band(g.normal(0, 1, n), 400, 3000) * env_ad(n, 0.01, 0.03), S6[0] + 0.9, 0.25)

    # the snap - then absolute silence
    n = int(0.08 * SR)
    x = np.arange(n) / SR
    crack = g.normal(0, 1, n) * env_ad(n, 0.0002, 0.004) + np.sin(2 * np.pi * 3200 * x) * env_ad(n, 0.0002, 0.003)
    crack += np.sin(2 * np.pi * 90 * x) * env_ad(n, 0.001, 0.02) * 0.6
    place(out, crack, T_SNAP, 0.95)
    out[int((T_SNAP + 0.08) * SR):] = 0.0
    out[int((31.35) * SR):int(32.0 * SR)] = 0.0   # the half-second of silence

    out = out[: int(DUR * SR)]
    out = out / max(1e-6, np.abs(out).max()) * 0.92
    # slight stereo widening via tiny delay
    l = out
    r = np.concatenate([np.zeros(12), out[:-12]])
    return np.stack([l, r], 1)


def write_wav(path, a):
    d = (a * 32767).astype(np.int16)
    with wave.open(path, "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(d.tobytes())


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "the_copy.mp4"
    tmp = os.path.splitext(out)[0] + "_audio.wav"
    write_wav(tmp, make_audio())
    nframes = int(DUR * FPS)
    cmd = ["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24",
           "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-i", tmp,
           "-c:v", "libx264", "-preset", "medium", "-crf", "18", "-pix_fmt", "yuv420p",
           "-c:a", "aac", "-b:a", "192k", "-shortest", "-movflags", "+faststart", out]
    proc = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    with Pool(os.cpu_count()) as pool:
        for i, fr in enumerate(pool.imap(render, range(nframes), chunksize=4)):
            proc.stdin.write(fr)
            if i % 120 == 0:
                print(f"frame {i}/{nframes}", flush=True)
    proc.stdin.close()
    proc.wait()
    os.remove(tmp)
    print("wrote", out, f"({DUR:.1f}s)")


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "--stills":
        sd = os.environ.get("STILLS", "stills"); os.makedirs(sd, exist_ok=True)
        for ts in sys.argv[2:]:
            t = float(ts)
            fr = render(int(t * FPS))
            Image.frombytes("RGB", (W, H), fr).save(f"{sd}/t{t:05.2f}.png")
    else:
        main()
