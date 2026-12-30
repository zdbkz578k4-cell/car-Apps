"""Film finishing: light that spills around bright spots, a film curve, colour, corners, grain."""
import os; os.environ['OPENCV_IO_ENABLE_OPENEXR'] = '1'
import cv2, numpy as np
def load(p):
    return np.nan_to_num(np.load(p.replace('.exr', '.npy')).astype(np.float32), posinf=1000)
def bloom(rgb, amount=.12, threshold=.0, sizes=(2, 5, 12, 28, 64), weights=(.30, .26, .20, .14, .10), clip=60, tint=(1, 1, 1)):
    h, w = rgb.shape[:2]; k = w / 1280; src = np.minimum(np.maximum(rgb - threshold, 0), clip); acc = np.zeros_like(rgb)
    for s, wt in zip(sizes, weights):
        f = max(1, int(s * k / 6)); small = cv2.resize(src, (max(1, w // f), max(1, h // f)), interpolation=cv2.INTER_AREA) if f > 1 else src
        b = cv2.GaussianBlur(small, (0, 0), s * k / f, borderType=cv2.BORDER_REPLICATE)
        acc += wt * (cv2.resize(b, (w, h), interpolation=cv2.INTER_CUBIC) if f > 1 else b)
    return rgb + np.maximum(acc, 0) * np.array(tint, np.float32) * amount
_in = np.array([[.842479062253094, .0423282422610123, .0423756549057051], [.0784335999999992, .878468636469772, .0784336], [.0792237451477643, .0791661274605434, .879142973793104]], np.float32)
_out = np.array([[1.19687900512017, -.0528968517574562, -.0529716355144438], [-.0980208811401368, 1.15190312990417, -.0980434501171241], [-.0990297440797205, -.0989611768448433, 1.15107367264116]], np.float32)
def agx(rgb, exposure=0., contrast=1.25, sat=1.25, gamma=1.0):
    """The curve of a modern film stock (AgX, after Troy Sobotka): highlights lose colour instead of clipping."""
    x = np.maximum(rgb, 0) * 2 ** exposure; x = np.maximum(x @ _in, 1e-10); x = (np.clip(np.log2(x), -12.47393, 4.026069) + 12.47393) / (4.026069 + 12.47393)
    x2 = x * x; x4 = x2 * x2
    y = 15.5 * x4 * x2 - 40.14 * x4 * x + 31.96 * x4 - 6.868 * x2 * x + .4298 * x2 + .1191 * x - .00232
    y = np.maximum(y, 0) ** contrast
    lum = (y * np.array([.2126, .7152, .0722], np.float32)).sum(-1, keepdims=True); y = lum + (y - lum) * sat
    y = np.clip(y @ _out, 0, 1) ** gamma
    return y
def vignette(img, amount=.35, power=2.2, center=(.5, .5)):
    h, w = img.shape[:2]; y, x = np.mgrid[0:h, 0:w].astype(np.float32); d = np.sqrt(((x / w - center[0]) * 1.15) ** 2 + ((y / h - center[1]) * 1.0) ** 2) / .75
    return img * (1 - amount * np.clip(d, 0, 1.2) ** power)[..., None]
def grain(img, amount=.006, seed=1):
    r = np.random.default_rng(seed); return img + r.normal(0, amount, img.shape[:2] + (1,)).astype(np.float32)
def save(img, p, quality=92):
    a = np.clip(img, 0, 1); a = (a * 255 + np.random.default_rng(2).random(a.shape) - .5).round().clip(0, 255).astype(np.uint8)
    o = {'webp': [cv2.IMWRITE_WEBP_QUALITY, quality], 'jpg': [cv2.IMWRITE_JPEG_QUALITY, quality]}.get(p.rsplit('.', 1)[-1], [])
    cv2.imwrite(p, a[..., ::-1] if a.shape[2] == 3 else a[..., [2, 1, 0, 3]], o)


# How each picture is finished: python post.py <kind> <in.exr> <out.png>   (reads the .npy written beside the .exr)
def city(a):
    a = bloom(a, .26, clip=30, sizes=(1.5, 4, 10, 26, 70), weights=(.36, .26, .18, .12, .08))
    return grain(vignette(agx(a, exposure=.12, contrast=1.42, sat=1.45), .45, 2.0, (.40, .40)), .004)

def city_day(a):
    """Bright and clean, like a photograph of the morning: straight up to the lights, then a soft shoulder."""
    e = lambda k, v: float(os.environ.get(k, v))
    a = bloom(a * e('EX', 1.25), .07, clip=5, sizes=(1.5, 4, 10, 26, 60), weights=(.36, .26, .18, .12, .08)); l = (a * np.array([.2126, .7152, .0722], np.float32)).sum(-1, keepdims=True)
    a = np.maximum(l + (a - l) * e('SA', 1.25), 0); k = e('KN', .55); a = np.where(a < k, a, k + (1 - np.exp(-(a - k) / (1.02 - k))) * (1.02 - k)); a = np.clip(a, 0, 1)
    y = np.where(a <= .0031308, 12.92 * a, 1.055 * np.maximum(a, 1e-6) ** (1 / 2.4) - .055); y = y + e('CO', .10) * np.sin(2 * np.pi * (y - .5)) / (2 * np.pi) * 2
    return grain(vignette(y, .08, 2.0, (.40, .40)), .003)

def plate(a, ex=0., con=1.35, sat=1.35, vig=.35, at=(.38, .40), glow=.16):
    a = bloom(a, glow, clip=14, sizes=(1.2, 3, 8, 22, 60), weights=(.36, .26, .18, .12, .08))
    return grain(vignette(agx(a, exposure=ex, contrast=con, sat=sat), vig, 2.0, at), .004)

def white(a):
    a = bloom(a * 1.75, .05, clip=4, sizes=(1.5, 4, 10, 26, 60), weights=(.36, .26, .18, .12, .08))
    y = np.where(a < .62, a, .62 + (1 - np.exp(-(a - .62) / .40)) * .40)     # straight up to the lights, then a soft shoulder
    y = np.clip(y, 0, 1); y = np.where(y <= .0031308, 12.92 * y, 1.055 * np.maximum(y, 1e-6) ** (1 / 2.4) - .055)
    l = y.mean(-1, keepdims=True); return grain(vignette(l + (y - l) * 1.12, .07, 2.0, (.40, .40)), .003)

def silver(a):
    """The metal of the day: light, neutral, with its brushing still seen."""
    e = lambda k, v: float(os.environ.get(k, v))
    a = bloom(a * e('EX', 1.45), .05, clip=4, sizes=(1.5, 4, 10, 26, 60), weights=(.36, .26, .18, .12, .08)); k = .60; a = np.where(a < k, a, k + (1 - np.exp(-(a - k) / (1.0 - k))) * (1.0 - k)); a = np.clip(a, 0, 1)
    y = np.where(a <= .0031308, 12.92 * a, 1.055 * np.maximum(a, 1e-6) ** (1 / 2.4) - .055); return grain(y, .003)

KINDS = {'city': city, 'city_day': city_day, 'silver': silver, 'titan_flat': lambda a: plate(a, con=1.25, sat=1.15, vig=0), 'tuner': lambda a: plate(a, ex=.5, con=1.3, sat=1.15, vig=.25, at=(.5, .5), glow=.30),
         'shamsa': lambda a: plate(a, ex=.15, vig=.28), 'titan': lambda a: plate(a, con=1.25, sat=1.15), 'silk': lambda a: plate(a, vig=.30),
         'pearl': white, 'cover': lambda a: plate(a, ex=.55, vig=.30, at=(.5, .5), glow=.10)}
if __name__ == '__main__':
    import sys
    kind, i, o = sys.argv[1:4]; save(KINDS[kind](load(i)[..., :3]), o)
