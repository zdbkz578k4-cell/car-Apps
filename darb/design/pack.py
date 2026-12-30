"""Packs the drawn pictures into the app's resources:   python pack.py [plates/app] [../app/src/main/res/drawable-nodpi]
What lies behind frosted glass is blurred here once, so the car's screen only has to stretch it."""
import os, sys, cv2, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__))
SRC = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, 'plates/app')
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(HERE, '../app/src/main/res/drawable-nodpi')
os.makedirs(OUT, exist_ok=True); total = 0
def load(name): return cv2.imread(os.path.join(SRC, name + '.png'), cv2.IMREAD_COLOR).astype(np.float32) / 255
def save(name, img, quality):
    global total
    img = np.clip(img, 0, 1) * 255; img = (img + np.random.default_rng(3).random(img.shape) - .5).round().clip(0, 255).astype(np.uint8); p = os.path.join(OUT, 'darb_' + name + '.webp')
    cv2.imwrite(p, img, [cv2.IMWRITE_WEBP_QUALITY, quality]); total += os.path.getsize(p); print('%-26s %4d x %-4d %6.0f KB' % (name, img.shape[1], img.shape[0], os.path.getsize(p) / 1024))
def satin(a, most=.955):
    """Metal's brightest reflections, brought down a little so that a white card still stands out on them."""
    k = .70; return np.where(a < k, a, k + (1 - np.exp(-(a - k) / (most - k) * 1.25)) * (most - k) / (1 - np.exp(-1.25 * (1 - k) / (most - k))))
K = 1.25                                                     # pixels to a unit in the plates
def soft(a, sigma, sat, bright):
    """As a browser's backdrop-filter does: blurred, then its colours and light changed; a sixth of the size."""
    pad = int(3 * sigma * K); b = cv2.GaussianBlur(cv2.copyMakeBorder(a, pad, pad, pad, pad, cv2.BORDER_REFLECT_101), (0, 0), sigma * K)[pad:-pad, pad:-pad]
    b = cv2.resize(b, (round(a.shape[1] / 6), round(a.shape[0] / 6)), interpolation=cv2.INTER_AREA)
    l = (b * np.array([.0722, .7152, .2126], np.float32)).sum(-1, keepdims=True); return np.clip(l + (b - l) * sat, 0, 1) * bright
for look, sigma, sat, bright in (('city_night', 22, 1.5, .86), ('city_day', 22, 1.35, 1.04), ('titan_night', 26, 1.0, .9), ('titan_day', 26, 1.0, 1.0)):
    for shape in ('wide', 'tall'):
        a = load(f'{look}_{shape}'); a = satin(a) if look == 'titan_day' else a
        save(f'{look}_{shape}', a, 86); save(f'{look}_{shape}_soft', soft(a, sigma, sat, bright), 96)
# The instrument: solid as far as its bezel, then melting into the metal it stands on. Lit, the same with its lamp on: the app shows that as far as the speed.
n = load('dial_night_off').shape[0]; D = n / 520                # its picture reaches 260 units to each side, as Gauge.kt lays it
y, x = np.mgrid[0:n, 0:n].astype(np.float32); r = np.hypot(x - (n - 1) / 2, y - (n - 1) / 2) / D; t = np.clip((r - 218) / (252 - 218), 0, 1); melt = (1 - t * t * (3 - 2 * t))[..., None]
for day in ('night', 'day'):
    for on, name in (('off', f'dial_{day}'), ('on', f'dial_{day}_lit')):
        a = load(f'dial_{day}_{on}'); save(name, np.concatenate([satin(a) if day == 'day' else a, melt], -1), 90)
# The road's light, unrolled (trail.py). At night it's light: its brightness becomes its cover, so that it adds up the same on any layer.
for day in ('night', 'day'):
    a = cv2.imread(os.path.join(SRC, f'trail_{day}.webp'), cv2.IMREAD_UNCHANGED).astype(np.float32) / 255
    if day == 'night': c = a[..., :3].max(-1, keepdims=True); a = np.concatenate([np.where(c > 0, a[..., :3] / np.maximum(c, 1e-4), 0), c], -1)
    save(f'trail_{day}', a, 95)
for look in ('city_night', 'city_day', 'titan_night', 'titan_day'): save(f'town_{look}', load(f'town_{look}'), 84)
print('%.1f MB' % (total / 2 ** 20))
