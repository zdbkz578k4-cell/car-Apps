"""The covers of the library's sections: real photographs, cut and graded so that each looks taken in its look's own light.
   python photos.py [folder of the originals, plates/photos] [where to, ../app/src/main/res/drawable-nodpi]
The photographs are fetched once from images.unsplash.com and are used under the Unsplash License (https://unsplash.com/license),
not under this project's; the radio's scale is our own (tuner.py), and has to lie among them as tuner_city.png and tuner_titan.png."""
import os, sys, urllib.request, cv2, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__))
SRC = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, 'plates/photos')
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(HERE, '../app/src/main/res/drawable-nodpi')
BIG, WIDE = 560, (400, 250)
LUM = np.array([.2126, .7152, .0722], np.float32)

# name: photograph, the square's middle and side, the wide cut's middle and width, how much lighter; places are shares of the photograph's width (x) and height (y), sizes of its width.
# Which one a surah has goes by its number (see Finish.kt): the Cave has the fourth.
PICTURES = {
    'city_quran0':  ('1527838832700-5059252407fa', (.640, .400, .720), (0.580, 0.420, 0.840), 0),
    'city_quran1':  ('1512632578888-169bbbc64f33', (.500, .490, .640), (0.500, 0.460, 0.853), 0),
    'city_quran2':  ('1542816417-0983c9c9ad53', (.660, .470, .420), (0.660, 0.505, 0.500), .2),
    'city_quran3':  ('1591604129939-f1efa4d9f7fa', (.625, .570, .400), (0.580, 0.655, 0.587), 0),
    'city_quran4':  ('1537181534458-45dcee76ae90', (.590, .400, .820), (0.560, 0.467, 0.950), .35),
    'city_podcast0': ('1485579149621-3123dd979885', (.735, .440, .480), (0.715, 0.470, 0.540), 0),
    'city_adab0':   ('1481627834876-b7833e8f5570', (.560, .420, .760), (0.550, 0.355, 0.900), 0),
    'city_adab1':   ('1455390582262-044cdead277a', (.440, .420, .620), (0.440, 0.560, 0.780), 0),
    'city_adab2':   ('1532012197267-da84d127e765', (.500, .545, .480), (0.500, 0.537, 0.780), .15),
    'city_adab3':   ('1507842217343-583bb7270b66', (.500, .440, .560), (0.500, 0.420, 0.700), 0),
    'city_adab4':   ('1524995997946-a1c2e315a42f', (.620, .460, .600), (0.560, 0.460, 0.860), -.15),
    'city_radio0':  ('tuner_city.png', (.515, .500, .667), (0.540, 0.500, 0.980), 0),
    'titan_quran0': ('1584551246679-0daf3d275d0f', (.500, .500, .840), (0.500, 0.510, 1.000), 0),
    'titan_quran1': ('1564769625905-50e93615e769', (.675, .303, .650), (0.675, 0.225, 0.650), .35),
    'titan_quran2': ('1513072064285-240f87fa81e8', (.500, .528, .620), (0.500, 0.582, 0.620), -.35),
    'titan_quran3': ('1609599006353-e629aaabfeae', (.500, .460, .620), (0.500, 0.540, 0.900), -.1),
    'titan_quran4': ('1585036156171-384164a8c675', (.480, .500, .620), (0.480, 0.440, 0.800), -.2),
    'titan_podcast0': ('1478737270239-2f02b77fc618', (.700, .600, .480), (0.700, 0.570, 0.600), .45),
    'titan_adab0':  ('1521587760476-6c12a4b040da', (.365, .610, .300), (0.400, 0.600, 0.360), .1),
    'titan_adab1':  ('1505664194779-8beaceb93744', (.760, .500, .300), (0.745, 0.420, 0.300), .2),
    'titan_adab2':  ('1491841573634-28140fc7ced7', (.500, .540, .640), (0.500, 0.540, 0.880), -.25),
    'titan_adab3':  ('1532012197267-da84d127e765', (.500, .545, .480), (0.500, 0.537, 0.780), .3),
    'titan_adab4':  ('1457369804613-52c61a468e7d', (.480, .500, .560), (0.480, 0.440, 0.720), -.45),
    'titan_radio0': ('tuner_titan.png', (.515, .500, .667), (0.540, 0.500, 0.980), 0),
}

def original(i):
    p = os.path.join(SRC, i if '.' in i else i + '.jpg')
    if not os.path.exists(p):
        os.makedirs(SRC, exist_ok=True); r = urllib.request.Request(f'https://images.unsplash.com/photo-{i}?w=1800&q=90&fm=jpg', headers={'User-Agent': 'Mozilla/5.0'})
        open(p, 'wb').write(urllib.request.urlopen(r, timeout=60).read())
    return cv2.imread(p, cv2.IMREAD_COLOR)[..., ::-1].astype(np.float32) / 255

def cut(a, spot, w, h):
    H, W = a.shape[:2]; cx, cy, side = spot; sw = side * W; sh = sw * h / w
    if sh > H: sw, sh = sw * H / sh, H
    x0 = min(max(cx * W - sw / 2, 0), W - sw); y0 = min(max(cy * H - sh / 2, 0), H - sh)
    return cv2.resize(a[round(y0):round(y0 + sh), round(x0):round(x0 + sw)], (w, h), interpolation=cv2.INTER_AREA)

def curve(y, contrast, lift):
    """A gentle S round the middle, and [lift] in stops."""
    y = np.clip(y, 0, 1) ** (2 ** -lift); return np.clip(y + contrast * np.sin(2 * np.pi * (y - .5)) / (2 * np.pi), 0, 1)

def city(a, lift=0.):
    """The hour after sunset: plum in the shadows, the last warm light in the bright parts."""
    a = curve(a, .45, lift - .12); l = (a * LUM).sum(-1, keepdims=True)
    dark, light = np.array([.105, .045, .190], np.float32), np.array([1.03, .90, .82], np.float32)
    a = a + (dark * (1 - a) - .0) * (1 - l) ** 2 * .42; a = a * (1 + (light - 1) * l * .8)
    l = (a * LUM).sum(-1, keepdims=True); return np.clip(l + (a - l) * 1.12, 0, 1)

def titan(a, lift=0.):
    """Metal and one amber lamp: every colour gives way to grey but the warm ones."""
    lab = cv2.cvtColor(np.clip(a, 0, 1), cv2.COLOR_RGB2LAB); L, A, B = lab[..., 0], lab[..., 1], lab[..., 2]
    c = np.hypot(A, B); h = np.degrees(np.arctan2(B, A)); d = np.abs((h - 66 + 180) % 360 - 180); warm = np.exp(-(d / 34) ** 2) * np.clip(c / 14, 0, 1)
    keep = .10 + 1.05 * warm; turn = np.radians(np.where(warm > .02, h + (64 - h) * .55 * warm, h))
    L = curve(L / 100, .55, lift - .28) * 100
    out = cv2.cvtColor(np.stack([L, np.cos(turn) * c * keep + .1, np.sin(turn) * c * keep - .9 + 2.4 * (L / 100) ** 2], -1).astype(np.float32), cv2.COLOR_LAB2RGB)
    return np.clip(out, 0, 1)

def corners(a, amount):
    h, w = a.shape[:2]; y, x = np.mgrid[0:h, 0:w].astype(np.float32); d = np.hypot((x / w - .5) * 1.1, (y / h - .5) * 1.1) / .78
    return a * (1 - amount * np.clip(d, 0, 1.2) ** 2.4)[..., None]

def melted(a):
    """The lower part of a wide cut goes out of focus, more and more: that's where a tile has its name."""
    h, w = a.shape[:2]; y = np.linspace(0, 1, h, dtype=np.float32)[:, None, None]; out = a
    for k, sigma in enumerate((1.2, 2.4, 4.5, 8)):           # each a little lower than the one before
        t = np.clip((y - (.50 + .07 * k)) / .12, 0, 1); out = out * (1 - t) + cv2.GaussianBlur(a, (0, 0), sigma * w / 400, borderType=cv2.BORDER_REFLECT_101) * t
    return out

def finished(name):
    i, big, wide, lift = PICTURES[name]; a = original(i); grade = city if name.startswith('city') else titan
    if i.startswith('tuner'): grade = lambda x, _: x         # drawn in its look's light already
    return corners(grade(cut(a, big, BIG, BIG), lift), .30), melted(corners(grade(cut(a, wide, *WIDE), lift), .22))

if __name__ == '__main__':
    total = 0
    for name in PICTURES:
        for end, img, q in zip(('', '_wide'), finished(name), (80, 82)):
            p = os.path.join(OUT, f'darb_photo_{name}{end}.webp'); img = (np.clip(img, 0, 1) * 255).round().astype(np.uint8)
            cv2.imwrite(p, img[..., ::-1], [cv2.IMWRITE_WEBP_QUALITY, q]); total += os.path.getsize(p); print('%-24s %4d x %-4d %5.0f KB' % (name + end, img.shape[1], img.shape[0], os.path.getsize(p) / 1024))
    print('%.2f MB' % (total / 2 ** 20))
