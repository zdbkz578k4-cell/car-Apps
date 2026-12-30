"""The light of the city's gauge, unrolled: along the picture from standing still to the speed now, across it from inside to outside.
The app bends it round the dial as far as the speed.   python trail.py night.webp day.webp"""
import sys, cv2, numpy as np
N, HALF, K = 1024, 48, 2                       # pixels along, units to each side, pixels to a unit
def rnd(seed):                                 # the drawings' own (map.js), so the strands are the same
    a = [seed & 0xffffffff]
    def f():
        a[0] = (a[0] + 0x6D2B79F5) & 0xffffffff; t = ((a[0] ^ a[0] >> 15) * (1 | a[0])) & 0xffffffff
        t = ((t + ((t ^ t >> 7) * (61 | t) & 0xffffffff)) & 0xffffffff) ^ t; return ((t ^ t >> 14) & 0xffffffff) / 4294967296
    return f
def stops(st, t):
    x = np.array([s[0] for s in st]); return np.stack([np.interp(t, x, [s[1][i] for s in st]) for i in range(3)], -1)
R = rnd(4); strands = []
for _ in range(13): strands.append(dict(a=(R() - .5) * 22, p=R() * 6.3, w=1.3 + R() * 2.6, h=.7 + R() * 1.7, b=.35 + R() * .65, s=R() * .12, q=R() * 6.3))
t = (np.arange(N) + .5) / N; y = (np.arange(2 * HALF * K) + .5) / K - HALF
def light(widths):
    """How much light each strand leaves at every point."""
    out = np.zeros((len(y), N)); env = np.sin(np.pi * np.minimum(1, .10 + t * .90)) ** .55
    for s in strands:
        at = s['a'] * env * (.72 + .28 * np.sin(s['p'] + s['w'] * t * 3)) + 1.6 * np.sin(s['q'] + t * 9); on = np.clip((t - s['s'] * .8) * 9, 0, 1) * (.35 + .65 * t) * s['b']
        for w, al in widths:
            w = w * (s['h'] if w < 3 else 1); out += al * on * np.clip((w / 2 + .5 - np.abs(y[:, None] - at)) / (1 if w < 3 else w * .35), 0, 1)
    return out
WIDTHS = [(30, .016), (13, .032), (5, .068), (1.7, .95)]
NIGHT = [(0, (210, 228, 255)), (.28, (255, 240, 214)), (.55, (255, 196, 120)), (.8, (255, 96, 52)), (1, (255, 40, 28))]
GLOW = [(0, (190, 215, 255)), (.22, (255, 236, 190)), (.42, (255, 214, 40)), (.62, (255, 150, 8)), (.8, (255, 50, 6)), (1, (255, 16, 6))]   # what burns round them
DAY = [(0, (84, 150, 236)), (.30, (128, 120, 226)), (.55, (224, 92, 140)), (.8, (244, 84, 50)), (1, (222, 30, 26))]
def paint(colours, widths): return stops(colours, t)[None] * light(widths)[..., None]
night = np.clip(paint(NIGHT, [(4, .10), (2.6, .95)]) * 1.6 + paint(GLOW, [(26, .04), (17, .10), (11, .20)]) * 2.4, 0, 255)
cv2.imwrite(sys.argv[1], night[..., ::-1].round().astype(np.uint8), [cv2.IMWRITE_WEBP_QUALITY, 92])
a = 1 - np.exp(-1.15 * light(WIDTHS)[..., None]); day = np.concatenate([np.broadcast_to(stops(DAY, t)[None], a.shape[:2] + (3,))[..., ::-1], a * 255], -1)
cv2.imwrite(sys.argv[2], day.round().astype(np.uint8), [cv2.IMWRITE_WEBP_QUALITY, 90])
