"""A cover for the Quran: gold laid in green enamel, a cusped medallion left empty for the name of the surah."""
from bk import *
import girih
from shapely.geometry import Point
A = args(); W = int(A.get('w', 600)); SPP = int(A.get('spp', 40)); C = A.get('c', 'green')
sc = clean(); film(sc, W, W, SPP, A['out'], bounces=5, threshold=.02); P = 2 * math.pi
pal = {'green': [(.003, .070, .044), (.002, .034, .024), (.006, .135, .095), (.010, .040, .22)], 'blue': [(.006, .040, .24), (.003, .016, .10), (.010, .085, .36), (.004, .15, .11)], 'red': [(.24, .022, .014), (.095, .010, .008), (.40, .070, .022), (.010, .045, .22)], 'night': [(.012, .016, .045), (.005, .007, .020), (.025, .030, .085), (.20, .12, .03)]}[C]
def enamel(name, col, rough=.24):
    m, g = material(name); pos = g.node('ShaderNodeNewGeometry').outputs['Position']; r = g.node('ShaderNodeObjectInfo').outputs['Random']
    g.out(g.bsdf(Base_Color=g.scale(g.mix(g.noise(pos, 4, 4), tuple(x * .75 for x in col) + (1,), tuple(x * 1.3 for x in col) + (1,)), 1.0), Roughness=rough, Coat_Weight=1, Coat_Roughness=.07, Normal=g.bump(g.noise(pos, 11, 3), .05, .02)).outputs[0]); return m
E = [enamel('e%d' % i, c) for i, c in enumerate(pal)]
def metal(name, col, rough):
    m, g = material(name); pos = g.node('ShaderNodeNewGeometry').outputs['Position']; g.out(g.bsdf(Base_Color=(*col, 1), Metallic=1, Roughness=g.rng(g.noise(pos, 14, 4), .3, .7, rough * .75, rough * 1.35)).outputs[0]); return m
gold, goldS = metal('gold', (1.0, .66, .27), .20), metal('goldS', (1.0, .71, .33), .12)
mesh('base', [(-6, -6, 0), (6, -6, 0), (6, 6, 0), (-6, 6, 0)], [(0, 1, 2, 3)], [E[2]])
S = float(A.get('a', .62)); L, cells = girih.pattern(A.get('k', '4612'), 8, 8, S, float(A.get('deg', 67.5)))
for c in cells:                                     # each shape its own low cushion of enamel
    a, b = c.buffer(-.012, join_style=2), c.buffer(-.060, join_style=2)
    if a.is_empty or a.geom_type != 'Polygon': continue
    k = 0 if c.area > 1.1 * S * S * 4 else (1 if c.area > .5 * S * S * 4 else (2 if len(c.exterior.coords) > 7 else 3)); pa = list(a.exterior.coords)[:-1]
    mesh('cell', [(x, y, .02 + .012 * (k % 2)) for x, y in pa], [tuple(range(len(pa)))], [E[k]])
curve('lines', [[(x, y, .032) for x, y in s] for s in L], .0155, gold, res=3)
def ring(r, t, m, z): bpy.ops.mesh.primitive_torus_add(major_radius=r, minor_radius=t, major_segments=300, minor_segments=20, location=(0, 0, z)); o = bpy.context.object; o.data.materials.append(m); [setattr(p, 'use_smooth', True) for p in o.data.polygons]
def petals(n, r0, h, m, z, lw, phase=0., power=.58):
    pts = [];
    for i in range(n):
        for k in range(28): f = k / 28; t = P * (i + phase + f) / n + P / 4; r = r0 + h * max(0, 1 - abs(2 * f - 1)) ** power; pts.append((r * math.cos(t), r * math.sin(t), z))
    vs = [(0, 0, z)] + pts; mesh('pet', vs, [(0, 1 + i, 1 + (i + 1) % len(pts)) for i in range(len(pts))], [m]); curve('pl', [(x, y, z + .012) for x, y, _ in pts], lw, goldS, cyclic=True, res=3)
R = 1.62
petals(16, R + .02, .30, E[1], .060, .020); petals(16, R - .02, .19, E[3], .085, .016, .5); 
m = enamel('bowl', tuple(x * .62 for x in pal[0]), .34); vs = [(0, 0, .10)] + [(R * math.cos(P * i / 300), R * math.sin(P * i / 300), .10) for i in range(300)]; mesh('bowl', vs, [(0, 1 + i, 1 + (i + 1) % 300) for i in range(300)], [m]); ring(R, .030, goldS, .10); ring(R - .10, .009, goldS, .104)
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.03, .04, .045, 1)
area('key', (-2.2, 4.0, 3.6), (0, .3, 0), 2.0, 330, (1, .90, .76), 1.0); area('strip', (4.4, 1.6, 2.2), (0, 0, 0), 3.0, 130, (1, .80, .55), .4); area('rim', (-4.4, -1.8, 1.8), (0, 0, 0), 2.6, 60, (.7, 1, .92), .4); area('low', (1, -4.6, 3), (0, 0, 0), 3, 40, (1, .9, .8), .5)
camera((0, 0, 18), lens=18 / 5.2 * 36, rot=(0, 0, 0)); render(sc)
