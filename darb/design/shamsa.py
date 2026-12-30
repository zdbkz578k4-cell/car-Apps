"""«شمسة»: the sunburst that opens an illuminated book, in enamel and gold; the speed lights its ring."""
from bk import *
import girih
A = args(); W, H, SPP = int(A.get('w', 960)), int(A.get('h', 540)), int(A.get('spp', 32)); ON = A.get('state', 'off') == 'on'
sc = clean(); film(sc, W, H, SPP, A['out'], bounces=5, threshold=.02)
CX, CY = (486 - 640) / 100, (360 - 290) / 100            # the speed's place on the screen; 1 unit = 100 pixels of 1280
def at(r, t, z=0.): return (CX + r * math.cos(t), CY + r * math.sin(t), z)
P = 2 * math.pi

def enamel(name, col, rough=.22, bump=.05, coat=1.0, var=.0):
    m, g = material(name); pos = g.node('ShaderNodeNewGeometry').outputs['Position']
    n = g.noise(pos, 5, 4, .55); c = g.mix(n, tuple(x * .72 for x in col) + (1,), tuple(min(1, x * 1.3) for x in col) + (1,))
    if var: r = g.node('ShaderNodeObjectInfo').outputs['Random']; c = g.scale(c, g.rng(r, 0, 1, 1 - var, 1 + var))
    g.out(g.bsdf(Base_Color=c, Roughness=rough, Coat_Weight=coat, Coat_Roughness=.06, Specular_IOR_Level=.6, Normal=g.bump(g.noise(pos, 9, 3), bump, .02)).outputs[0]); return m
def metal(name, col, rough, bump=.06):
    m, g = material(name); pos = g.node('ShaderNodeNewGeometry').outputs['Position']
    g.out(g.bsdf(Base_Color=(*col, 1), Metallic=1, Roughness=g.rng(g.noise(pos, 14, 4), .3, .7, rough * .75, rough * 1.35), Normal=g.bump(g.noise(pos, 60, 3), bump, .004)).outputs[0]); return m
gold, goldS, goldD = metal('gold', (1.0, .66, .27), .20), metal('goldS', (1.0, .70, .32), .12, .02), metal('goldD', (.86, .52, .20), .34)
deep, green, teal, night = enamel('deep', (.002, .030, .021)), enamel('green', (.004, .085, .052), var=.3), enamel('teal', (.004, .13, .10)), enamel('night', (.0015, .010, .010), .30)
ivory = enamel('ivory', (.66, .58, .42)); lapis = enamel('lapis', (.006, .030, .20), var=.2)

# the ground, with the star pattern laid in it, its middle under the medallion's
m, g = material('ground'); pos = g.node('ShaderNodeNewGeometry').outputs['Position']; n = g.noise(pos, .9, 5, .55); fine = g.noise(pos, 55, 4, .6)
g.out(g.bsdf(Base_Color=g.mix(n, (.0016, .024, .018, 1), (.0030, .050, .036, 1)), Roughness=g.rng(fine, .3, .7, .46, .62), Specular_IOR_Level=.35, Sheen_Weight=.25, Sheen_Tint=(.10, .55, .38, 1), Normal=g.bump(fine, .10, .006)).outputs[0])
mesh('ground', [(-9, -6, 0), (9, -6, 0), (9, 6, 0), (-9, 6, 0)], [(0, 1, 2, 3)], [m])
L, cells = girih.pattern('4612', 17, 11.5, .455, 67.5, CX, CY)
lines = [[(x, y, .004) for x, y in s] for s in L if max(math.dist(q, (CX, CY)) for q in s) > 2.0]
curve('field', lines, .0095, goldD, res=2)

def ring(r, t, mat, z=0., seg=360, mseg=20):
    bpy.ops.mesh.primitive_torus_add(major_radius=r, minor_radius=t, major_segments=seg, minor_segments=mseg, location=(CX, CY, z)); o = bpy.context.object
    o.data.materials.append(mat); [setattr(p, 'use_smooth', True) for p in o.data.polygons]; return o
def band(r0, r1, z0, z1, mat, seg=360, t0=0., t1=P):
    n = seg; closed = abs(t1 - t0 - P) < 1e-6; vs, fs = [], []
    for i in range(n + (0 if closed else 1)): t = t0 + (t1 - t0) * i / n; vs += [at(r0, t, z0), at(r1, t, z1)]
    k = len(vs)
    for i in range(n): a = 2 * i; b = (2 * i + 2) % k; fs.append((a, a + 1, b + 1, b))
    return mesh('band', vs, fs, [mat], smooth=True)

N = 36
# petals, two rows, each with its vein
def petals(n, r0, h, mat, z, lw, phase=0., power=.58):
    vs, fs, line = [], [], []
    for i in range(n):
        K = 28
        for k in range(K):
            f = k / K; t = P * (i + phase + f) / n; r = r0 + h * max(0, 1 - abs(2 * f - 1)) ** power; line.append(at(r, t, z + .014)); vs += [at(r0 - .16, t, z), at(r, t, z)]
    k = len(vs)
    for i in range(0, k, 2): fs.append((i, i + 1, (i + 3) % k, (i + 2) % k))
    mesh('petals', vs, fs, [mat]); curve('pline', line, lw, gold, cyclic=True, res=3)
    curve('vein', [[at(r0 - .02, P * (i + phase + .5) / n, z + .012), at(r0 + h * .62, P * (i + phase + .5) / n, z + .012)] for i in range(n)], lw * .55, goldS, res=2)
petals(N, 2.075, .205, green, .004, .0085, .5)
petals(N, 2.035, .185, lapis, .014, .0110, .0)
petals(N, 2.005, .120, teal, .026, .0105, .5)
# the band of stars between two gold rings
band(1.775, 2.035, .038, .038, night); ring(2.035, .019, goldS, .038); ring(1.780, .019, goldS, .038)
def star(cx, cy, r, k, n, rot): return [(cx + (r if q % 2 == 0 else r * k) * math.cos(rot + q * math.pi / n), cy + (r if q % 2 == 0 else r * k) * math.sin(rot + q * math.pi / n)) for q in range(2 * n)]
M = 28; RB = 1.908
for i in range(M):
    t = P * i / M; x, y, _ = at(RB, t); pts = star(x, y, .108, .74, 8, t)
    mesh('st', [(a, b, .046) for a, b in pts], [tuple(range(16))], [ivory if i % 2 == 0 else teal]); curve('sl', [(a, b, .048) for a, b in pts], .0070, goldS, cyclic=True, res=2)
    q = star(x, y, .050, .72, 8, t); mesh('st2', [(a, b, .050) for a, b in q], [tuple(range(16))], [lapis if i % 2 == 0 else ivory]); curve('sl2', [(a, b, .051) for a, b in q], .0040, goldS, cyclic=True, res=2)
    t2 = P * (i + .5) / M; w = .040; c4 = [at(RB - .100, t2, .046), at(RB, t2 + w, .046), at(RB + .100, t2, .046), at(RB, t2 - w, .046)]; mesh('dm', c4, [(0, 1, 2, 3)], [green]); curve('dia', c4, .0060, gold, cyclic=True, res=2)
# the ring of light: a channel under glass, from 200 degrees over the top to -20
T0, T1 = math.radians(200), math.radians(-20)
band(1.49, 1.77, .030, .030, goldD)
band(1.555, 1.735, .034, .034, night)
RL = 1.645
m, g = material('light'); u = g.node('ShaderNodeNewGeometry').outputs['Position']; x, y, z = g.xyz(g.vadd(u, (-CX, -CY, 0)))
rad = g.m('SQRT', g.add(g.mul(x, x), g.mul(y, y))); prof = g.m('EXPONENT', g.mul(-1, g.pow(g.div(g.sub(rad, RL), .034), 2)))
if ON: g.out(g.emit(g.mix(prof, (1.0, .24, .03, 1), (1.0, .56, .15, 1)), g.add(.55, g.mul(prof, 3.4))))
else: g.out(g.bsdf(Base_Color=(.004, .016, .013, 1), Roughness=.14, Coat_Weight=1).outputs[0])
band(RL - .058, RL + .058, .040, .040, m, 300, T1, T0)
if ON: band(RL - .03, RL + .03, .11, .11, m, 300, T1, T0).visible_camera = False
curve('rimA', [[at(RL + .066, T1 + (T0 - T1) * i / 240, .040) for i in range(241)], [at(RL - .066, T1 + (T0 - T1) * i / 240, .040) for i in range(241)]], .0095, goldS, res=3)
for t in (T0, T1): curve('cap', [at(RL - .066, t, .040), at(RL + .066, t, .040)], .0095, goldS, res=3)
for v in range(0, 221, 10):
    t = math.radians(200 - v); big = v % 20 == 0; curve('tick', [at(1.470, t, .044), at(1.470 - (.085 if big else .045), t, .044)], .0115 if big else .0075, goldS, res=2)
# the middle: a shallow bowl of dark enamel with a fine engraving that fades inwards
ring(1.505, .014, goldS, .036)
m, g = material('bowl'); u = g.node('ShaderNodeNewGeometry').outputs['Position']; x, y, z = g.xyz(g.vadd(u, (-CX, -CY, 0))); an = g.m('ARCTAN2', y, x); rad = g.m('SQRT', g.add(g.mul(x, x), g.mul(y, y)))
wv = g.m('SINE', g.add(g.mul(an, 96), g.mul(g.m('SINE', g.mul(rad, 21)), 1.6))); fade = g.smooth(rad, .95, 1.44)
g.out(g.bsdf(Base_Color=g.mix(g.smooth(rad, 0, 1.6), (.0012, .020, .015, 1), (.0016, .036, .026, 1)), Roughness=.42, Specular_IOR_Level=.4, Normal=g.bump(wv, g.mul(fade, .12), .02)).outputs[0])
band(.001, 1.495, .030, .030, m)

# light: a soft window above, a low warm one across the gold, a cool edge from below
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.010, .020, .020, 1); w.node_tree.nodes['Background'].inputs[1].default_value = .7
area('key', (CX - 1.6, CY + 4.4, 4.6), (CX, CY + .8, 0), 2.2, 420, (1, .88, .70), 1.2)
area('strip', (CX + 4.2, CY + 2.6, 1.7), (CX + .4, CY + .8, 0), 3.0, 120, (1, .76, .46), .35)
area('rim', (CX - 4.8, CY + .8, 1.5), (CX, CY + .5, 0), 2.6, 70, (.55, 1, .86), .4)
for k in range(5): area('glint', (CX + 3.4 * math.cos(.5 + k * .55), CY + 3.4 * math.sin(.5 + k * .55), .9), (CX, CY, 0), .5, 12, (1, .82, .55), .12)
camera((0, 0, 20), lens=20 / 12.8 * 36, rot=(0, 0, 0))
print('objects', len(bpy.data.objects), flush=True); render(sc)
