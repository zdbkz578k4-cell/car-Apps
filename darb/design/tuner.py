"""The radio's picture: an old receiver's glass scale, lit from behind, seen close with a camera's shallow focus.
   python tuner.py out=x.exr look=city|titan [w=900] [spp=96]      then: python post.py tuner x.exr x.png"""
from bk import *
A = args(); W = int(A.get('w', 900)); H = W * 2 // 3; SPP = int(A.get('spp', 96)); CITY = A.get('look', 'titan') == 'city'
sc = clean(); film(sc, W, H, SPP, A['out'], bounces=6, threshold=.02)
HERE = os.path.dirname(os.path.abspath(__file__)); font = bpy.data.fonts.load(os.path.join(HERE, '../app/src/main/res/font/darb_alexandria_medium.ttf'))
LIT = (1.0, .42, .20) if CITY else (1.0, .50, .13); HOT = (1.0, .10, .08) if CITY else (1.0, .22, .02); BODY = (.030, .016, .040) if CITY else (.014, .015, .017); ROOM = (.55, .40, 1.0) if CITY else (.80, .90, 1.0)
box_ = lambda name, x0, y0, x1, y1, z0, z1, mat: mesh(name, [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], [(0, 3, 2, 1), (4, 5, 6, 7), (0, 1, 5, 4), (1, 2, 6, 5), (2, 3, 7, 6), (3, 0, 4, 7)], [mat])
# the glass: black, with the lamp behind it strongest along the scale
m, g = material('glass'); x, y, z = g.xyz(g.node('ShaderNodeNewGeometry').outputs['Position'])
near = g.smooth(g.m('ABSOLUTE', g.sub(y, -.15)), 2.0, .0); mid = g.smooth(g.m('ABSOLUTE', g.sub(x, 1.2)), 11, 0)
b = g.bsdf(Base_Color=(*BODY, 1), Roughness=.16, Coat_Weight=1, Coat_Roughness=.04); g.put(b.inputs['Emission Color'], (*((.62, .13, .50) if CITY else (LIT[0], LIT[1] * .8, LIT[2] * .8)), 1)); g.put(b.inputs['Emission Strength'], g.mul(g.mul(near, mid), .055)); g.out(b.outputs[0])
box_('glass', -16, -2.1, 16, 2.1, -.3, 0, m)
ink = glow('ink', LIT, 7.5); dim = glow('dim', tuple(c * .8 for c in LIT), 3.4); hot = glow('hot', HOT, 30)
def text(s, x, y, size, mat, z=.012):
    cu = bpy.data.curves.new('t', 'FONT'); cu.body = s; cu.font = font; cu.size = size; cu.align_x = 'CENTER'; cu.align_y = 'CENTER'; cu.extrude = .002; cu.materials.append(mat)
    o = bpy.data.objects.new('t', cu); o.location = (x, y, z); sc.collection.objects.link(o)
STEP = 2.35
for i, n in enumerate(range(80, 117, 4)):
    X = (i - 4.0) * STEP; text(str(n), X, .72, .92, ink)
    for k in range(8):
        big = k == 0; h = .46 if big else (.30 if k == 4 else .19); xx = X + k * STEP / 8; box_('tick', xx - (.030 if big else .018), -.40 - h, xx + (.030 if big else .018), -.40, .004, .012, ink if big else dim)
box_('line', -12, -.405, 14, -.375, .004, .012, dim)
text('FM', -6.6, -1.42, .52, dim); text('MHz', 7.7, -1.42, .44, dim); text('88', -30, 0, .1, dim)
box_('needle', 1.14, -1.75, 1.19, 1.72, .07, .12, hot)
# the frame: two bars of brushed metal, and the tuning knob in front
def metal(name, col, rough, along):
    m, g = material(name); x, y, z = g.xyz(g.node('ShaderNodeNewGeometry').outputs['Position']); br = g.noise(g.vec(g.mul(x, .5 if along else 6), g.mul(y, 30 if along else 6), g.mul(z, 30)), 2.2, 3, .7)
    g.out(g.bsdf(Base_Color=(*col, 1), Metallic=1, Roughness=g.rng(br, .3, .7, rough * .8, rough * 1.3), Normal=g.bump(br, .08, .01)).outputs[0]); return m
bar = metal('bar', (.58, .52, .60) if CITY else (.55, .56, .58), .30, True)
for y0, y1 in ((2.1, 3.1), (-3.1, -2.1)):
    o = box_('bar', -16, y0, 16, y1, -.3, .42, bar); mod = o.modifiers.new('b', 'BEVEL'); mod.width = .10; mod.segments = 4
wood = metal('case', (.10, .07, .12) if CITY else (.07, .072, .078), .42, True); box_('case', -30, -14, 30, -3.1, -.6, .0, wood); box_('case', -30, 3.1, 30, 14, -.6, .0, wood)
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (*ROOM, 1); w.node_tree.nodes['Background'].inputs[1].default_value = .025
area('sky', (-7, 9, 9), (0, 0, 0), 5, 260, ROOM, 1.2); area('rim', (9, -7, 5), (2, 0, 0), 3, 90, (1, .72, .50), .5)
EYE = (-3.1, -6.4, 5.7); camera(EYE, (1.05, .12, 0), lens=66); c = sc.camera.data; c.dof.use_dof = True; c.dof.focus_distance = (Vector((1.1, .3, 0)) - Vector(EYE)).length; c.dof.aperture_fstop = .55
render(sc)
