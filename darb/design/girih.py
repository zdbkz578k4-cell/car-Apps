"""Star patterns by Hankin's method: from the middle of every side of a tiling, two lines leave at an angle and
stop where they meet their neighbours'. Our own drawings: the method is centuries old."""
import math
from shapely.geometry import LineString, Polygon, Point, MultiLineString
from shapely.ops import unary_union, polygonize
def ngon(cx, cy, n, r, rot): return [(cx + r * math.cos(rot + 2 * math.pi * i / n), cy + r * math.sin(rot + 2 * math.pi * i / n)) for i in range(n)]
def hankin(poly, deg, delta=0.0):
    """The lines inside one tile; [delta]: how far from the middle of a side, as a part of it, they leave."""
    n = len(poly); th = math.radians(deg); E = []
    for i in range(n):
        p, q = poly[i], poly[(i + 1) % n]; L = math.dist(p, q); d = ((q[0] - p[0]) / L, (q[1] - p[1]) / L); E.append((((p[0] + q[0]) / 2, (p[1] + q[1]) / 2), d, L))
    rot = lambda d, t: (d[0] * math.cos(t) - d[1] * math.sin(t), d[0] * math.sin(t) + d[1] * math.cos(t)); out = []
    for i in range(n):
        (m1, d1, L1), (m2, d2, L2) = E[i], E[(i + 1) % n]
        a = (m1[0] - d1[0] * delta * L1, m1[1] - d1[1] * delta * L1); b = (m2[0] + d2[0] * delta * L2, m2[1] + d2[1] * delta * L2)
        u = rot(d1, th); w = rot((-d2[0], -d2[1]), -th); det = -u[0] * w[1] + u[1] * w[0]
        if abs(det) < 1e-9: continue
        dx, dy = b[0] - a[0], b[1] - a[1]; t = (-dx * w[1] + dy * w[0]) / det; out.append([a, (a[0] + u[0] * t, a[1] + u[1] * t), b])
    return out
def tiling488(W, H, a, cx=0, cy=0):
    R = a / 2 / math.sin(math.pi / 8); D = a * (1 + math.sqrt(2)); T = []; n = int(max(W, H) / D) + 2
    for i in range(-n, n + 1):
        for j in range(-n, n + 1):
            x, y = cx + i * D, cy + j * D
            if abs(x) < W / 2 + D and abs(y) < H / 2 + D: T.append(ngon(x, y, 8, R, math.pi / 8)); T.append(ngon(x + D / 2, y + D / 2, 4, a / math.sqrt(2), 0))
    return T
def tiling4612(W, H, a, cx=0, cy=0):
    """Dodecagons, hexagons and squares."""
    ap12 = a / 2 / math.tan(math.pi / 12); D = 2 * ap12 + a; R12 = a / 2 / math.sin(math.pi / 12); T = []; n = int(max(W, H) / D) + 3
    e1, e2 = (D, 0), (D / 2, D * math.sqrt(3) / 2)
    for i in range(-2 * n, 2 * n + 1):
        for j in range(-2 * n, 2 * n + 1):
            x, y = cx + i * e1[0] + j * e2[0], cy + j * e2[1]
            if abs(x) > W / 2 + 1.5 * D or abs(y) > H / 2 + 1.5 * D: continue
            T.append(ngon(x, y, 12, R12, math.pi / 12))
            for k in range(3): t = k * math.pi / 3; T.append(ngon(x + math.cos(t) * D / 2, y + math.sin(t) * D / 2, 4, a / math.sqrt(2), t + math.pi / 4))
            h = D / math.sqrt(3)
            for k in (0, 1): t = math.pi / 6 + k * math.pi / 3; T.append(ngon(x + math.cos(t) * h, y + math.sin(t) * h, 6, a, t))
    return T
def pattern(kind, W, H, a, deg, cx=0, cy=0, delta=0.0):
    """(lines, cells): the drawing's lines, and every closed shape between them."""
    T = (tiling488 if kind == '488' else tiling4612)(W, H, a, cx, cy); L = [s for p in T for s in hankin(p, deg, delta)]
    u = unary_union([LineString(s) for s in L]).buffer(0) if False else unary_union([LineString([(round(x, 6), round(y, 6)) for x, y in s]) for s in L])
    return L, [p for p in polygonize(u) if p.area > 1e-5]
def rosette(n, r0, r1, rings, deg, cx=0, cy=0):
    """A ring of stars around the middle: [rings] rows of [n] kites between two circles, crossed at an angle."""
    out = []
    for k in range(rings):
        a, b = r0 + (r1 - r0) * k / rings, r0 + (r1 - r0) * (k + 1) / rings; m = (a + b) / 2
        for i in range(n):
            t0, t1, t2 = [2 * math.pi * (i + f) / n for f in (0, .5, 1)]
            P = lambda r, t: (cx + r * math.cos(t), cy + r * math.sin(t))
            out += [[P(a, t0), P(m, t1), P(a, t2)], [P(b, t0), P(m, t1), P(b, t2)]]
    return out
