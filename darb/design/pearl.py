"""«لؤلؤ»: white plaster carved with a star pattern, morning light across it, a porcelain dial with a ring of turquoise."""
from bk import *
import girih
A = args(); W, H, SPP = int(A.get('w', 960)), int(A.get('h', 540)), int(A.get('spp', 24)); ON = A.get('state', 'off') == 'on'
sc = clean(); film(sc, W, H, SPP, A['out'], bounces=5, threshold=.02)
CX, CY = (486 - 640) / 100, (360 - 290) / 100; P = 2 * math.pi
def at(r, t, z=0.): return (CX + r * math.cos(t), CY + r * math.sin(t), z)
def lathe(profile, mat, seg=360):
    n = len(profile); vs = [at(r, P * i / seg, z) for i in range(seg) for r, z in profile]; fs = [(i * n + k + 1, ((i + 1) % seg) * n + k + 1, ((i + 1) % seg) * n + k, i * n + k) for i in range(seg) for k in range(n - 1)]
    return mesh('lathe', vs, fs, [mat], smooth=True)
def stone(name, col, rough=.55, bump=.05, coat=0.):
    m, g = material(name); pos = g.node('ShaderNodeNewGeometry').outputs['Position']; n = g.noise(pos, 26, 5, .6)
    g.out(g.bsdf(Base_Color=(*col, 1), Roughness=rough, Coat_Weight=coat, Coat_Roughness=.05, Subsurface_Weight=.0, Normal=g.bump(n, bump, .004)).outputs[0]); return m
plaster, porcelain = stone('plaster', (.80, .775, .735), .62, .10), stone('porcelain', (.88, .865, .84), .22, .0, 1.)
m, g = material('gold'); g.out(g.bsdf(Base_Color=(.95, .62, .27, 1), Metallic=1, Roughness=.24).outputs[0]); gold = m
mesh('ground', [(-9, -6, 0), (9, -6, 0), (9, 6, 0), (-9, 6, 0)], [(0, 1, 2, 3)], [plaster])
# every cell of the pattern a low cushion, so the lines between are grooves
L, cells = girih.pattern('4612', 17, 11.5, .455, 67.5, CX, CY)
R = random.Random(3); vs, fs = [], []
for c in cells:
    if min(math.dist(q, (CX, CY)) for q in c.exterior.coords) < 1.9: continue
    a = c.buffer(-.016, join_style=2); b = c.buffer(-.046, join_style=2)
    if a.is_empty or b.is_empty or a.geom_type != 'Polygon' or b.geom_type != 'Polygon': continue
    pa, pb = [list(k.exterior.coords)[:-1] for k in (a.simplify(1e-4), b.simplify(1e-4))]
    if len(pa) != len(pb): continue
    j = min(range(len(pb)), key=lambda k: math.dist(pb[k], pa[0])); pb = pb[j:] + pb[:j]; i0 = len(vs); n = len(pa); h = .034 + .010 * (c.area > .5)
    ccw = sum((pa[(k + 1) % n][0] - pa[k][0]) * (pa[(k + 1) % n][1] + pa[k][1]) for k in range(n)) < 0
    vs += [(x, y, .0) for x, y in pa] + [(x, y, h) for x, y in pb]
    for k in range(n): q = (k + 1) % n; f = (i0 + k, i0 + q, i0 + n + q, i0 + n + k); fs.append(f if ccw else tuple(reversed(f)))
    t = tuple(i0 + n + k for k in range(n)); fs.append(t if ccw else tuple(reversed(t)))
mesh('relief', vs, fs, [plaster])
curve('inlay', [[(x, y, .006) for x, y in s] for s in L if max(math.dist(q, (CX, CY)) for q in s) > 2.0], .0068, gold, res=1)
T0, T1 = math.radians(200), math.radians(-20); RL = 1.72
lathe([(2.16, 0), (2.145, .055), (2.10, .10), (2.02, .118), (1.93, .110), (1.86, .070), (1.845, .045)], porcelain)
lathe([(1.845, .045), (1.60, .045)], stone('groove', (.70, .69, .67), .5))
lathe([(1.60, .045), (1.585, .075), (1.55, .088), (1.50, .080), (1.42, .060), (1.0, .045), (.001, .040)], porcelain)
def arc(r0, r1, z, mat, t0, t1, n=300):
    vs = [q for i in range(n + 1) for q in (at(r0, t0 + (t1 - t0) * i / n, z), at(r1, t0 + (t1 - t0) * i / n, z))]; return mesh('arc', vs, [(2 * i, 2 * i + 1, 2 * i + 3, 2 * i + 2) for i in range(n)], [mat])
m, g = material('light'); u = g.node('ShaderNodeNewGeometry').outputs['Position']; x, y, z = g.xyz(g.vadd(u, (-CX, -CY, 0))); an = g.m('ARCTAN2', y, x); an = g.add(an, g.mul(g.lt(an, -1.6), 2 * math.pi))
if ON: g.out(g.emit(g.mix(g.smooth(an, math.radians(200), math.radians(-20)), (.0, .16, .30, 1), (.0, .36, .30, 1)), .92))
else: g.out(g.bsdf(Base_Color=(.60, .595, .58, 1), Roughness=.45).outputs[0])
arc(RL - .075, RL + .075, .052, m, T1, T0)
if ON: arc(RL - .05, RL + .05, .10, m, T1, T0).visible_camera = False
curve('rim', [[at(RL + .086, T1 + (T0 - T1) * i / 240, .053) for i in range(241)], [at(RL - .086, T1 + (T0 - T1) * i / 240, .053) for i in range(241)]], .0075, gold, res=3)
for v in range(0, 221, 10):
    t = math.radians(200 - v); big = v % 20 == 0; curve('tick', [at(1.975 - (.040 if big else .022), t, .117), at(1.975 + (.040 if big else .022), t, .117)], .0085 if big else .0055, gold, res=2)
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.70, .80, .95, 1); w.node_tree.nodes['Background'].inputs[1].default_value = .42
area('sun', (-9.5, 7.2, 3.4), (0, 0, 0), 1.6, 1500, (1, .86, .70), 1.6); area('fill', (5, 6, 8), (0, 0, 0), 6, 220, (.86, .93, 1))
camera((0, 0, 20), lens=20 / 12.8 * 36, rot=(0, 0, 0)); print('cells', len(cells), flush=True); render(sc)
