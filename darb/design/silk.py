"""«حرير»: folds of iridescent silk under three coloured lights."""
from bk import *
import numpy as np
A = args(); W, H, SPP = int(A.get('w', 960)), int(A.get('h', 540)), int(A.get('spp', 24)); V = A.get('v', 'a')
sc = clean(); film(sc, W, H, SPP, A['out'], bounces=4, threshold=.03)
NX, NY = int(A.get('n', 900)), int(int(A.get('n', 900)) * .62); X, Y = np.meshgrid(np.linspace(-8.4, 8.4, NX), np.linspace(-5.2, 5.2, NY))
def soft(x, y, s):  # slow bends that carry the folds
    r = np.random.default_rng(s); o = np.zeros_like(x)
    for f, a in ((.16, 1.0), (.31, .46), (.62, .17), (1.15, .055)):
        for _ in range(3): t, p = r.uniform(0, 2 * np.pi, 2); o += a * np.sin(2 * np.pi * f * (x * np.cos(t) + y * np.sin(t)) * .5 + p)
    return o / 2.2
seed = int(A.get('seed', 11)); w1, w2 = soft(X, Y, seed), soft(X, Y, seed + 1)
th = math.radians(float(A.get('ang', 32))); u = X * math.cos(th) + Y * math.sin(th); v = -X * math.sin(th) + Y * math.cos(th)
p = 2.05 * (v + 1.05 * w1 + .10 * u); q = 5.3 * (v + .95 * w1 + .16 * w2) + 1.1 * w2; s = 11.5 * (v + .92 * w1 + .20 * w2) + 2 * w2
fold = lambda z, k: (np.abs(np.cos(z / 2)) ** k)            # round tops, narrow valleys
amp = .55 + .45 * np.tanh(1.3 * w2)
Z = 1.05 * fold(p, 1.15) + .34 * amp * fold(q, 1.3) + .060 * amp ** 2 * fold(s, 1.4)
Z *= .92
vs = np.stack([X, Y, Z], -1).reshape(-1, 3); i = np.arange(NX * NY).reshape(NY, NX); f = np.stack([i[:-1, :-1], i[:-1, 1:], i[1:, 1:], i[1:, :-1]], -1).reshape(-1, 4)
me = bpy.data.meshes.new('silk'); me.vertices.add(len(vs)); me.vertices.foreach_set('co', vs.ravel()); me.loops.add(f.size); me.loops.foreach_set('vertex_index', f.ravel()); me.polygons.add(len(f)); me.polygons.foreach_set('loop_start', np.arange(0, f.size, 4)); me.polygons.foreach_set('use_smooth', np.ones(len(f), bool)); me.update(); me.validate()
o = bpy.data.objects.new('silk', me); sc.collection.objects.link(o)
m, g = material('silk'); pos = g.node('ShaderNodeNewGeometry').outputs['Position']; x, y, z = g.xyz(pos)
C = {'a': [(0, (.010, .020, .16)), (.30, (.075, .018, .30)), (.55, (.36, .020, .26)), (.78, (.60, .09, .10)), (1, (.70, .27, .06))],
     'b': [(0, (.004, .05, .12)), (.35, (.01, .13, .20)), (.62, (.02, .24, .22)), (1, (.18, .42, .26))]}[V]
grad = g.ramp(g.add(g.rng(g.add(x, g.mul(y, -.35)), -8.5, 8.5), g.mul(g.sub(g.noise(pos, .22, 2), .5), .55)), C)
weave = g.noise(g.vec(g.mul(x, 120), g.mul(y, 9), 0), 1, 2, .6)
b = g.bsdf(Base_Color=grad, Metallic=.55, Roughness=g.rng(weave, .3, .7, .27, .37), Specular_IOR_Level=.7, Sheen_Weight=.35, Sheen_Roughness=.35, Sheen_Tint=(1, .72, .85, 1), Coat_Weight=.12, Coat_Roughness=.28)
if 'Thin Film Thickness' in b.inputs: b.inputs['Thin Film Thickness'].default_value = 380; b.inputs['Thin Film IOR'].default_value = 1.25
g.out(b.outputs[0]); me.materials.append(m)
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.05, .035, .12, 1); w.node_tree.nodes['Background'].inputs[1].default_value = .55
if V == 'a':
    area('k', (-3.0, 7.5, 6.5), (0, .5, 0), 7, 900, (.52, .62, 1.0), 2.2); area('m', (8.5, 3.5, 4.5), (1, 0, .5), 4, 620, (1.0, .50, .62), 2.0); area('o', (3.0, -8, 4.5), (0, -1, .5), 6, 260, (1.0, .56, .26), 1.4); area('b', (-9, -2.5, 3.6), (-2, 0, .5), 3, 260, (.30, .42, 1.0), 2.4)
else:
    area('k', (-3.0, 7.5, 6.5), (0, .5, 0), 7, 900, (.62, .95, 1.0), 2.2); area('m', (8.5, 3.5, 4.5), (1, 0, .5), 4, 520, (1.0, .82, .50), 2.0); area('o', (3.0, -8, 4.5), (0, -1, .5), 6, 200, (.5, 1, .8), 1.4); area('b', (-9, -2.5, 3.6), (-2, 0, .5), 3, 200, (.30, .72, 1.0), 2.4)
camera((0, 0, 22), lens=22 / 13.2 * 36, rot=(0, 0, 0)); render(sc)
