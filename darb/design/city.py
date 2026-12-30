"""«المدينة»: a bridge into a town on the water, after sunset (time=day: the same town on a clear morning)."""
from bk import *
A = args(); SPP = int(A.get('spp', 48)); DAY = A.get('time') == 'day'
# How much of the town is in the picture, in the screen's units from the gauge's middle: left, right, up, down.
EL, ER, ET, EB = (float(v) for v in A.get('frame', '486,794,290,430').split(',')); W = int(A.get('w', 960)); H = round(W * (ET + EB) / (EL + ER))
R = random.Random(int(A.get('seed', 7)))
sc = clean(); film(sc, W, H, SPP, A['out'], bounces=4, threshold=0.02)

def hazed(g, shader, far=float(A.get('far', 11000)) if DAY else 2600.0, most=.94):
    """The air between: things fade into the sky's own colour with distance."""
    d = g.node('ShaderNodeCameraData').outputs['View Distance']
    f = g.sub(1, g.m('EXPONENT', g.mul(d, -1 / far))); f = g.mul(f, most)
    z = g.xyz(g.node('ShaderNodeNewGeometry').outputs['Position'])[2]
    col = g.mix(g.smooth(z, 0, 420), (.96, .80, .70, 1), (.50, .66, .90, 1)) if DAY else g.mix(g.smooth(z, 0, 420), (0.27, 0.095, 0.115, 1), (0.055, 0.045, 0.125, 1))
    lp = g.node('ShaderNodeLightPath').outputs['Is Camera Ray']
    return g.mixs(g.mul(f, lp), shader, g.emit(col, 1.0))

# ---- the sky at the end of dusk, or of a clear morning
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; w.node_tree.nodes.clear(); g = G(w.node_tree)
d = g.node('ShaderNodeTexCoord').outputs['Generated']; x, y, z = g.xyz(d)
elev = g.m('MAXIMUM', z, 0)
sky = g.ramp(g.pow(elev, .55), [(0.0, (1.0, .74, .52)), (.12, (.98, .78, .66)), (.27, (.70, .76, .88)), (.45, (.32, .54, .88)), (1, (.07, .24, .62))] if DAY else [(0.0, (.95, .30, .10)), (.10, (.74, .19, .13)), (.20, (.36, .10, .19)), (.36, (.095, .060, .20)), (.58, (.018, .030, .115)), (1, (.003, .008, .036))])
side = g.smooth(x, -.9, .9)                          # the last light is on one side
sky = g.mix(g.mul(g.smooth(elev, .5, 0), g.mul(side, .55)), sky, (1.05, .86, .66, 1) if DAY else (.75, .30, .13, 1))
cv = g.vmul(d, (3.2, 3.2, 26))
n = g.noise(g.vadd(cv, (3.1, 7.7, 2.2)), 1.25, 7, .56, .25)
cl = g.mul(g.smooth(n, .50, .74), g.mul(g.smooth(elev, .0, .05), g.smooth(elev, .62, .14)))
lit = g.mix(g.smooth(elev, .02, .30), (1.05, .90, .82, 1), (.95, .95, .98, 1)) if DAY else g.mix(g.smooth(elev, .02, .30), (.95, .34, .20, 1), (.10, .07, .19, 1))
sky = g.mix(g.mul(cl, .62), sky, lit)
o = g.node('ShaderNodeOutputWorld'); b = g.node('ShaderNodeBackground'); g.put(b.inputs[0], sky); b.inputs[1].default_value = float(A.get('sky', .92 if DAY else .55)); g.l.new(b.outputs[0], o.inputs[0])

if DAY:                                               # a low sun from the right, behind the camera
    q = bpy.data.lights.new('sun', 'SUN'); q.energy = float(A.get('sun', 5.2)); q.color = (1, .74, .48); q.angle = .02; ob = bpy.data.objects.new('sun', q); ob.rotation_euler = Vector((-.80, .34, -.40)).to_track_quat('-Z', 'Y').to_euler(); sc.collection.objects.link(ob)

# ---- faces of the towers: windows on a grid, lit floor by floor
def facade(name, warm, cool, strength, base, wu, wv, density, vertical=False, rough=.18):
    m, g = material(name)
    uv = g.xyz(g.node('ShaderNodeUVMap').outputs[0]); oi = g.node('ShaderNodeObjectInfo').outputs['Random']
    u, v = g.div(uv[0], wu), g.div(uv[1], wv); cu, cvv = g.floor(u), g.floor(v); fu, fv = g.fract(u), g.fract(v)
    seed = g.mul(oi, 931.7)
    r = g.white(g.vec(cu, cvv, seed)); r1 = r[0]; r2 = g.xyz(r[1])
    fl = g.white(g.vec(17.3, cvv, seed))[0]          # some floors work late
    clump = g.noise(g.vec(g.mul(cu, .23), g.mul(cvv, .16), seed), 1.0, 2, .5)
    p = g.add(g.mul(density, .55), g.add(g.mul(g.gt(fl, .86), .45), g.mul(g.smooth(clump, .45, .7), density)))
    on = g.lt(r1, p)
    if vertical: win = g.mul(g.gt(fu, .16), g.lt(fu, .84))
    else: win = g.mul(g.mul(g.gt(fu, .10), g.lt(fu, .90)), g.mul(g.gt(fv, .24), g.lt(fv, .82)))
    pane = g.gt(g.m('ABSOLUTE', g.sub(fu, .5)), .035); blind = g.mix(g.gt(r2[0], .62), (1, 1, 1, 1), g.mix(g.gt(fv, g.rng(r2[1], 0, 1, .45, .75)), (1, 1, 1, 1), (.22, .22, .22, 1)))
    win = g.mul(g.mul(win, pane), g.mul(g.rng(fv, .24, .82, .45, 1.15), g.xyz(blind)[0]))
    col = g.mix(g.smooth(g.add(g.mul(oi, .8), g.mul(r2[1], .35)), .42, .72), (*warm, 1), (*cool, 1))
    e = g.mul(g.mul(on, win), g.mul(strength, g.add(.16, g.mul(g.pow(r2[2], 2.6), 1.5))))
    if DAY:                                           # the same windows as glass in a pale front
        tint = g.mix(oi, (.03, .10, .20, 1), (.07, .20, .30, 1)); front = g.mix(g.fract(g.mul(oi, 7.31)), (.78, .72, .66, 1), (.26, .36, .48, 1)); hole = g.mul(win, g.rng(r2[2], 0, 1, .75, 1.0))
        s = g.bsdf(Base_Color=g.mix(hole, front, tint), Metallic=g.mul(hole, .55), Roughness=g.rng(hole, 0, 1, .55, .12))
    else: s = g.bsdf(Base_Color=(*base, 1), Metallic=.55, Roughness=rough, Emission_Color=col, Emission_Strength=e)
    g.out(hazed(g, s.outputs[0])); return m
WARM, COOL = (1.0, .56, .24), (.52, .74, 1.0)
glassA = facade('glassA', WARM, COOL, 3.4, (.016, .022, .042), 3.1, 3.7, .34)
glassB = facade('glassB', (1.0, .66, .36), (.62, .80, 1.0), 2.6, (.012, .018, .036), 1.7, 3.6, .40, vertical=True)
glassC = facade('glassC', (1.0, .46, .17), (.85, .88, 1.0), 3.6, (.026, .024, .032), 3.4, 3.4, .26, rough=.45)
roof, g = material('roof'); g.out(hazed(g, g.bsdf(Base_Color=(.62, .62, .64, 1) if DAY else (.012, .013, .02, 1), Roughness=.8).outputs[0]))
def lit(name, col, s, haze=True, cast=1.0):
    m, g = material(name)
    if DAY and not name.startswith('t'): g.out(hazed(g, g.bsdf(Base_Color=(.85, .85, .86, 1), Roughness=.4).outputs[0])); return m
    if DAY: s *= .16
    if cast != 1.0: s = g.mul(s, g.add(cast, g.mul(g.node('ShaderNodeLightPath').outputs['Is Camera Ray'], 1 - cast)))
    e = g.emit((*col, 1), s); g.out(hazed(g, e, most=.6) if haze else e); return m
crownW, crownC, crownG, red = lit('cw', (1, .66, .34), 5), lit('cc', (.25, .60, 1), 5), lit('cg', (1, .34, .55), 4), lit('red', (1, .05, .03), 40)

def tower(x, y, parts, mat, crown=None, spire=0, rot=0., z0=0.):
    """Stacked prisms, each (height, half-width x, half-width y, sides); windows are drawn in metres along the faces."""
    vs, fs, uv, mi = [], [], [], []; z = z0; ca, sa = math.cos(rot), math.sin(rot)
    def ring(hx, hy, n):
        if n == 4: p = [(-hx, -hy), (hx, -hy), (hx, hy), (-hx, hy)]
        else: p = [(hx * math.cos(2 * math.pi * (i + .5) / n), hy * math.sin(2 * math.pi * (i + .5) / n)) for i in range(n)]
        return p
    for k, part in enumerate(parts):
        h, hx, hy, n = part[:4]; tx, ty = part[4:6] if len(part) > 4 else (hx, hy)
        a, b = ring(hx, hy, n), ring(tx, ty, n); i0 = len(vs)
        vs += [(px, py, z) for px, py in a] + [(px, py, z + h) for px, py in b]
        run = R.randint(0, 40) * 1.0
        for i in range(n):
            j = (i + 1) % n; L = math.dist(a[i], a[j]); fs.append((i0 + i, i0 + j, i0 + n + j, i0 + n + i)); mi.append(0)
            c = L / 2; uv += [(run - c, z), (run + c, z), (run + c, z + h), (run - c, z + h)]; run += math.ceil(L) + 7
        fs.append(tuple(i0 + n + i for i in range(n))); mi.append(1); uv += [(0, 0)] * n
        if crown is not None and k == len(parts) - 1:   # a lit band around the top
            i1 = len(vs); t = max(2.0, h * .012)
            q = [(px * 1.012, py * 1.012) for px, py in b]
            vs += [(px, py, z + h - t) for px, py in q] + [(px, py, z + h + t * .4) for px, py in q]
            for i in range(n): j = (i + 1) % n; fs.append((i1 + i, i1 + j, i1 + n + j, i1 + n + i)); mi.append(2); uv += [(0, 0)] * 4
        z += h
    if spire:
        i1 = len(vs); t = 1.1; vs += [(-t, -t, z), (t, -t, z), (t, t, z), (-t, t, z), (0, 0, z + spire)]
        for i in range(4): fs.append((i1 + i, i1 + (i + 1) % 4, i1 + 4)); mi.append(1); uv += [(0, 0)] * 3
    vs = [(x + px * ca - py * sa, y + px * sa + py * ca, pz) for px, py, pz in vs]
    ob = mesh('tower', vs, fs, [mat, roof, crown or roof], uv, mi)
    if spire or z > 260:
        bpy.ops.mesh.primitive_uv_sphere_add(segments=8, ring_count=6, radius=1.6, location=(x, y, z + spire)); bpy.context.object.data.materials.append(red)
    return ob

# ---- the road: straight, then a long bend towards the towers
def axis(s):
    """The road's middle at s metres ahead, and its direction."""
    b = max(0., s - 190); x = 0.00052 * b ** 2 if b < 420 else 0.00052 * 420 ** 2 + 2 * .00052 * 420 * (b - 420)
    k = 2 * .00052 * min(b, 420); n = math.hypot(1, k); return x, s, k / n, 1 / n
def off(s, lateral, z=0.):
    x, y, dx, dy = axis(s); return (x + dy * lateral, y - dx * lateral, z)
S0 = [i * 4. for i in range(-6, 30)] + [120 + i * 9. for i in range(0, 190)]
def ribbon(name, l0, l1, z, mat, s_list=S0, h=None):
    vs, fs, uv = [], [], []
    for s in s_list:
        a, b = off(s, l0, z), off(s, l1, z if h is None else z + h); vs += [a, b]
    for i in range(len(s_list) - 1): fs.append((2 * i, 2 * i + 1, 2 * i + 3, 2 * i + 2)); uv += [(l0, s_list[i]), (l1, s_list[i]), (l1, s_list[i + 1]), (l0, s_list[i + 1])]
    return mesh(name, vs, fs, [mat], uv)
asphalt, g = material('asphalt'); pos = g.node('ShaderNodeNewGeometry').outputs['Position']
n1 = g.noise(pos, .055, 5, .6, .3); n2 = g.noise(pos, 26, 3, .6); wet = g.smooth(n1, .40, .62)
rough = g.rng(wet, 0, 1, .235, .13); h = g.add(g.mul(n2, .6), g.mul(g.noise(pos, 1.3, 3, .5), .8))
s = g.bsdf(Base_Color=g.mix(wet, (.30, .295, .30, 1), (.24, .24, .25, 1)) if DAY else g.mix(wet, (.018, .019, .023, 1), (.011, .012, .015, 1)), Roughness=g.add(rough, .22) if DAY else rough, Specular_IOR_Level=.75, Normal=g.bump(h, .16, .02))
g.out(hazed(g, s.outputs[0]))
water, g = material('water'); pos = g.node('ShaderNodeNewGeometry').outputs['Position']
n1 = g.noise(g.vmul(pos, (1, .55, 1)), .32, 3, .55, .4); n2 = g.noise(pos, 1.9, 3, .6)
g.out(hazed(g, g.bsdf(Base_Color=(.012, .10, .17, 1) if DAY else (.003, .006, .012, 1), Roughness=.045, Specular_IOR_Level=.9, Normal=g.bump(g.add(g.mul(n1, 1.0), g.mul(n2, .22)), .55, .32)).outputs[0]))
bpy.ops.mesh.primitive_plane_add(size=16000, location=(0, 4000, -6.)); bpy.context.object.data.materials.append(water)
land, g = material('land'); g.out(hazed(g, g.bsdf(Base_Color=(.40, .42, .40, 1) if DAY else (.010, .011, .016, 1), Roughness=.6).outputs[0]))
SHORE = 760.
mesh('land', [(-5000, SHORE, -2), (5000, SHORE, -2), (5000, 6000, -2), (-5000, 6000, -2), (-5000, SHORE, -9), (5000, SHORE, -9)], [(0, 1, 2, 3), (4, 5, 1, 0)], [land])
HALF = 17.5
ribbon('road', -HALF, HALF, 0, asphalt); ribbon('deckL', -HALF - .9, -HALF - .9, -2.2, land, h=3.1); ribbon('deckR', HALF + .9, HALF + .9, -2.2, land, h=3.1)
paint, g = material('paint'); g.out(hazed(g, g.bsdf(Base_Color=(.75, .75, .72, 1), Roughness=.45).outputs[0]))
for l in (-HALF + .8, -2.1, 2.1, HALF - .8): ribbon('edge', l - .09, l + .09, .012, paint)
LANES = [2.1 + 3.65 * (i + .5) for i in range(4)]
for side in (-1, 1):
    for i in range(1, 4):
        l = side * (2.1 + 3.65 * i)
        for k in range(0, 75): s = -10 + k * 12.; ribbon('dash', l - .08, l + .08, .012, paint, [s, s + 2.5, s + 5])
rail, g = material('rail'); g.out(hazed(g, g.bsdf(Base_Color=(.70, .71, .73, 1) if DAY else (.35, .36, .38, 1), Metallic=.2 if DAY else .6, Roughness=.4).outputs[0]))
for l in (-.35, .35): ribbon('median', l, l * .55, 0, rail, h=.95)
ribbon('mediantop', -.2, .2, .95, rail)
for l in (-HALF - .5, HALF + .5): ribbon('guard', l, l, .45, rail, h=.38)

# ---- lights left by the cars: white coming, red going
def trail(l, z, r, col, power, s0=-20., s1=1500., wob=.10):
    ph, f = R.random() * 9, R.uniform(.006, .014); pts = []
    s = s0
    while s < s1: pts.append(off(s, l + wob * math.sin(ph + s * f) , z)); s += 5 if s < 300 else 14
    key = (tuple(round(c, 2) for c in col), round(power))
    if key not in MATS: MATS[key] = lit('t%d' % len(MATS), col, power, cast=.30)
    curve('trail', pts, r, MATS[key], res=1)
MATS = {}
for side in (-1, 1):
    for i, lane in enumerate(LANES):
        for c in range((2, 2, 2, 1)[i]):
            j = R.uniform(-.55, .55); heavy = R.random(); s0 = R.choice([-20, -20, -20, 30, 70]); s1 = R.choice([1500, 1500, 1500, 700])
            for e in (-.72, .72):
                if side < 0:
                    col = R.choice([(1, .80, .56), (1, .90, .76), (.86, .92, 1)])
                    trail(-lane + j + e, .66, .030 + .022 * heavy, col, R.choice([7, 11, 18]), s0, s1)
                else:
                    trail(lane + j + e, .88, .028 + .020 * heavy, (1, .045, .022), R.choice([10, 16, 26]), s0, s1)
            if side > 0 and R.random() < .5: trail(lane + j, 1.35, .014, (1, .06, .03), 16, s0, s1)
            if R.random() < .3: trail(side * lane + j + side * .9, .75, .012, (1, .42, .05), 18, s0, s1)

# ---- lamps along both sides
pole = rail; lampm = lit('lamp', (1, .72, .42), 120)
for k in range(0, 26):
    s = 24 + k * 38.
    for side in (-1, 1):
        l = side * (HALF + 1.6); a = off(s, l, 0); b = off(s, l, 10.6); c = off(s, l - side * 3.2, 11.4)
        curve('pole', [a, b, c], .09, pole, res=1)
        e0, e1 = off(s, l - side * 2.5, 11.28), off(s, l - side * 3.7, 11.42)
        curve('lamp', [e0, e1], .13, lampm, res=1)
        if k < 13 and not DAY:
            q = bpy.data.lights.new('sp', 'SPOT'); q.energy = 2600; q.color = (1, .70, .40); q.spot_size = 2.3; q.spot_blend = .9; q.shadow_soft_size = .3
            ob = bpy.data.objects.new('sp', q); ob.location = off(s, l - side * 3.1, 11.2); ob.visible_glossy = False; sc.collection.objects.link(ob)

# ---- the town: rows beside the road, then the tall ones where the road leads
def clear_of_road(x, y, r):
    for s in range(0, 1900, 20):
        ax, ay, *_ = axis(s)
        if abs(ay - y) < r + 26 and abs(ax - x) < r + HALF + 13: return False
    return True
placed = []
def free(x, y, r):
    return clear_of_road(x, y, r) and all(math.hypot(x - a, y - b) > (r + c) * .92 for a, b, c in placed)
mats = [glassA, glassB, glassC]
def block(x, y, h, w1, w2, rot=0., crown=None):
    m = R.choice(mats); k = R.random()
    if k < .45 or h < 45: parts = [(h, w1, w2, 4)]
    elif k < .75: parts = [(h * .62, w1, w2, 4), (h * .38, w1 * .74, w2 * .74, 4)]
    elif k < .9: parts = [(h * .5, w1, w2, 4), (h * .3, w1 * .8, w2 * .8, 4), (h * .2, w1 * .55, w2 * .55, 4)]
    else: parts = [(h, w1, w1, 14)]
    tower(x, y, parts, m, crown, 0, rot)
for _ in range(4000):
    y = R.uniform(SHORE + 14, 1330); x = R.uniform(-1150, 1150) * y / 1000
    r = R.uniform(10, 21); h = R.uniform(9, 34) + (y - SHORE) / 570 * R.uniform(0, 52)
    if free(x, y, r): placed.append((x, y, r)); block(x, y, h, r * R.uniform(.7, 1), r * R.uniform(.7, 1), crown=R.choice([None] * 7 + [crownW, crownC]))
    if len(placed) > 330: break
prom = lit('prom', (1, .60, .28), 60)                     # lamps along the shore
for i in range(-150, 150):
    x = i * 11. + R.uniform(-1, 1)
    if abs(x - axis(SHORE)[0]) > HALF + 6: mesh('p', [(x - .35, SHORE - 1, 3), (x + .35, SHORE - 1, 3), (x + .35, SHORE - 1, 3.9), (x - .35, SHORE - 1, 3.9)], [(0, 1, 2, 3)], [prom])
ex, ey, dx, dy = axis(1500)
# The tall ones: placed by where they stand on the picture (angle from the camera's axis) and how far.
def tall(px, dist, h, w0, kind, mat, crown, spire=0, rot=0.):
    k = .70; h *= k; spire *= k; w0 *= .86; px = VP + (px - VP) * .92
    x = dist * (px - VP) / FOC; y = dist; placed.append((x, y, w0))
    if kind == 'taper': parts = [(h * .72, w0, w0, 4, w0 * .82, w0 * .82), (h * .20, w0 * .78, w0 * .78, 4, w0 * .6, w0 * .6), (h * .08, w0 * .5, w0 * .5, 4)]
    elif kind == 'steps': parts = [(h * .45, w0, w0 * .9, 4), (h * .25, w0 * .8, w0 * .74, 4), (h * .18, w0 * .62, w0 * .56, 4), (h * .12, w0 * .42, w0 * .38, 4)]
    elif kind == 'round': parts = [(h * .93, w0, w0, 22, w0 * .93, w0 * .93), (h * .07, w0 * .8, w0 * .8, 22, w0 * .5, w0 * .5)]
    elif kind == 'slim': parts = [(h, w0 * .72, w0, 4)]
    else: parts = [(h * .86, w0, w0, 8, w0 * .88, w0 * .88), (h * .14, w0 * .7, w0 * .7, 8, w0 * .3, w0 * .3)]
    tower(x, y, parts, mat, crown, spire, rot)
LENS = 25.; FOC = LENS / 36 * 1280; VP = 486
for t in [(300, 1500, 250, 26, 'steps', glassC, crownW), (338, 1750, 330, 28, 'taper', glassA, crownC, 30), (372, 1350, 215, 24, 'slim', glassB, None), (404, 2000, 470, 32, 'taper', glassB, crownW, 60, .5),
          (436, 1600, 290, 25, 'round', glassA, crownC), (462, 2300, 560, 36, 'oct', glassA, crownC, 80), (494, 1900, 390, 27, 'steps', glassB, crownW, 30), (520, 1500, 260, 24, 'slim', glassC, crownG),
          (548, 2100, 505, 32, 'round', glassB, crownC, 0), (584, 1700, 345, 27, 'taper', glassA, crownW, 36), (616, 1400, 225, 24, 'steps', glassA, None), (650, 1900, 360, 28, 'oct', glassC, crownC, 40),
          (690, 1500, 235, 25, 'slim', glassB, crownW), (240, 1800, 280, 26, 'round', glassB, None), (196, 1500, 205, 25, 'steps', glassA, crownC), (742, 1750, 290, 26, 'taper', glassA, crownG, 26),
          (800, 1500, 210, 25, 'slim', glassC, None), (860, 1800, 275, 27, 'steps', glassB, crownW), (130, 1650, 235, 25, 'taper', glassC, crownW), (930, 1600, 220, 25, 'round', glassA, crownC), (1010, 1700, 260, 26, 'steps', glassB, None), (1100, 1500, 205, 25, 'taper', glassA, crownW), (1190, 1650, 230, 25, 'slim', glassC, crownC)]:
    tall(*t)
for _ in range(900):                                    # between them, lower ones
    px, dist = R.uniform(-60, 1340), R.uniform(1250, 2600); r = R.uniform(14, 26); x = dist * (px - VP) / FOC
    if all(math.hypot(x - a, dist - b) > (r + c) * .9 for a, b, c in placed):
        placed.append((x, dist, r)); block(x, dist, R.uniform(34, 122), r, r * R.uniform(.7, 1), R.uniform(-.2, .2), R.choice([None, None, crownW, crownC]))
    if len(placed) > 700: break

HOR = 268.
if ER > 860 or EL > 500:                                # more town at both ends, for wider screens; the rest stays as it is
    for t in [(1275, 1500, 225, 25, 'round', glassC, None), (1335, 1750, 300, 27, 'taper', glassB, crownC, 30), (1395, 1500, 215, 24, 'slim', glassA, crownW), (1450, 1950, 380, 29, 'steps', glassA, crownC, 30), (1510, 1600, 240, 25, 'round', glassB, None),
              (1575, 1750, 330, 28, 'oct', glassC, crownW, 30), (1640, 1500, 220, 25, 'taper', glassA, None), (1700, 1850, 290, 26, 'slim', glassB, crownC), (1765, 1550, 215, 25, 'steps', glassC, crownW), (1830, 1700, 270, 26, 'round', glassA, crownG), (1895, 1550, 205, 24, 'taper', glassB, None), (1960, 1750, 280, 27, 'steps', glassA, crownC), (2040, 1550, 215, 25, 'slim', glassC, crownW),
              (70, 1600, 220, 25, 'slim', glassA, crownC), (10, 1500, 205, 25, 'round', glassB, None), (-50, 1750, 270, 26, 'steps', glassA, crownW), (-110, 1550, 210, 25, 'taper', glassC, None), (-170, 1700, 250, 26, 'oct', glassB, crownC), (-240, 1550, 205, 24, 'slim', glassA, crownW)]: tall(*t)
    n = len(placed)
    for _ in range(900):
        px, dist = R.choice([R.uniform(1340, 2080), R.uniform(1340, 2080), R.uniform(-260, -60)]), R.uniform(1250, 2600); r = R.uniform(14, 26); x = dist * (px - VP) / FOC
        if all(math.hypot(x - a, dist - b) > (r + c) * .9 for a, b, c in placed): placed.append((x, dist, r)); block(x, dist, R.uniform(34, 122), r, r * R.uniform(.7, 1), R.uniform(-.2, .2), R.choice([None, None, crownW, crownC]))
        if len(placed) > n + 190: break
    n = len(placed)
    for _ in range(2500):
        y = R.uniform(SHORE + 14, 1330); x = R.choice([1, 1, -1]) * R.uniform(1.10, 1.80) * y; r = R.uniform(10, 21); h = R.uniform(9, 34) + (y - SHORE) / 570 * R.uniform(0, 52)
        if free(x, y, r): placed.append((x, y, r)); block(x, y, h, r * R.uniform(.7, 1), r * R.uniform(.7, 1), crown=R.choice([None] * 7 + [crownW, crownC]))
        if len(placed) > n + 170: break
FW, FH = EL + ER, ET + EB; big = max(FW, FH)
camera((float(A.get('cx', 0.)), 0, float(A.get('cz', 11.5))), lens=LENS * 1280 / big, rot=(math.pi / 2, 0, 0), shift=((FW / 2 - EL) / big, (ET - (290 - HOR) - FH / 2) / big))
print('objects', len(bpy.data.objects), 'polys', sum(len(m.polygons) for m in bpy.data.meshes), flush=True)
render(sc)
