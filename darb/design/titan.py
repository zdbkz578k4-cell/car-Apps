"""«تيتانيوم»: an instrument let into brushed metal, like a good watch; amber light runs under its rim.
part=panel draws the metal alone, for behind everything; part=dial the instrument from close by; tone=silver is the day's."""
from bk import *
A = args(); SPP = int(A.get('spp', 32)); ON = A.get('state', 'off') == 'on'; PART = A.get('part', 'all'); DAY = A.get('tone') == 'silver'
# The picture's edges, in the screen's units from the instrument's middle: left, right, up, down.
EL, ER, ET, EB = (float(v) for v in A.get('frame', '260,260,260,260' if PART == 'dial' else '486,794,290,430').split(',')); W = int(A.get('w', 960)); H = round(W * (ET + EB) / (EL + ER))
sc = clean(); film(sc, W, H, SPP, A['out'], bounces=6, threshold=.02)
CX, CY = (486 - 640) / 100, (360 - 290) / 100; P = 2 * math.pi
def at(r, t, z=0.): return (CX + r * math.cos(t), CY + r * math.sin(t), z)
def lathe(profile, mat, seg=400, smooth=True, name='lathe'):
    """A turned part: the outline (radius, height) carried round the middle."""
    n = len(profile); vs = [at(r, P * i / seg, z) for i in range(seg) for r, z in profile]; fs = [(i * n + k, ((i + 1) % seg) * n + k, ((i + 1) % seg) * n + k + 1, i * n + k + 1) for i in range(seg) for k in range(n - 1)]
    o = mesh(name, vs, [tuple(reversed(f)) for f in fs], [mat], smooth=smooth)
    return o
def polar(g):
    u = g.node('ShaderNodeNewGeometry').outputs['Position']; x, y, z = g.xyz(g.vadd(u, (-CX, -CY, 0))); return g.m('SQRT', g.add(g.mul(x, x), g.mul(y, y))), g.m('ARCTAN2', y, x), u
def steel(name, col, rough, aniso=0., kind=None, scratch=.0):
    m, g = material(name); rad, an, pos = polar(g); kw = dict(Base_Color=(*col, 1), Metallic=1, Roughness=rough, Anisotropic=aniso)
    if kind == 'turned':      # fine rings, as from a lathe
        n = g.noise(g.vec(g.mul(rad, 90), 0, 0), 1, 2, .6); kw['Roughness'] = g.rng(n, .3, .7, rough * .7, rough * 1.4); kw['Normal'] = g.bump(n, .10, .003)
        t = g.node('ShaderNodeTangent', direction_type='RADIAL', axis='Z')
    elif kind == 'sun':       # brushed from the middle outwards: the light turns with the eye
        n = g.noise(g.vec(g.mul(g.m('COSINE', an), 60), g.mul(g.m('SINE', an), 60), 0), 3.2, 3, .7); kw['Roughness'] = g.rng(n, .3, .7, rough * .7, rough * 1.4); kw['Normal'] = g.bump(n, .06, .003); t = g.node('ShaderNodeTangent', direction_type='RADIAL', axis='Z'); kw['Anisotropic'] = .88
    elif kind == 'line':      # brushed along the dashboard
        x, y, z = g.xyz(pos); n = g.noise(g.vec(g.mul(x, .55), g.mul(y, 75), 0), 1.6, 5, .72); n2 = g.noise(g.vec(g.mul(x, 2.2), g.mul(y, 260), 0), 1, 2, .6)
        k = g.add(g.mul(n, .65), g.mul(n2, .35)); kw['Roughness'] = g.rng(k, .3, .7, rough * .78, rough * 1.25); kw['Normal'] = g.bump(k, .16, .004); kw['Base_Color'] = g.mix(g.rng(k, .35, .65), tuple(c * .78 for c in col) + (1,), tuple(c * 1.2 for c in col) + (1,))
    elif scratch: n = g.noise(pos, 30, 4); kw['Roughness'] = g.rng(n, .3, .7, rough * .8, rough * 1.25)
    b = g.bsdf(**kw)
    if kind in ('turned', 'sun'): g.l.new(t.outputs[0], b.inputs['Tangent'])
    if kind == 'sun': b.inputs['Anisotropic Rotation'].default_value = .25
    if kind == 'line': t = g.node('ShaderNodeTangent', direction_type='UV_MAP'); g.l.new(t.outputs[0], b.inputs['Tangent'])
    g.out(b.outputs[0]); return m
panel = steel('panel', (.74, .75, .77) if DAY else (.335, .345, .365), .36 if DAY else .34, .92, 'line')
bright, satin, black = steel('bright', (.80, .82, .86), .10, scratch=1), steel('satin', (.70, .72, .75) if DAY else (.46, .48, .52), .26, .8, 'turned'), steel('black', (.020, .021, .024), .30, scratch=1)
sun = steel('sun', (.80, .81, .83) if DAY else (.075, .080, .092), .34 if DAY else .30, .88, 'sun')
index = steel('index', (.92, .93, .95), .16, scratch=1)

# the dashboard, with a round opening
seg = 400; vs, fs = [], []; X, Y = 24., 18.
def edge(t):
    c, s = math.cos(t), math.sin(t); k = min((X - CX) / c if c > 0 else (-X - CX) / c if c < 0 else 1e9, (Y - CY) / s if s > 0 else (-Y - CY) / s if s < 0 else 1e9); return (CX + c * k, CY + s * k, 0)
if PART == 'panel': vs, fs = [(-X, -Y, 0), (X, -Y, 0), (X, Y, 0), (-X, Y, 0)], [(0, 1, 2, 3)]
else:
    for i in range(seg): t = P * i / seg; vs += [at(2.14, t, 0), edge(t)]
    for i in range(seg): a, b = 2 * i, (2 * i + 2) % (2 * seg); fs.append((a, a + 1, b + 1, b))
mesh('panel', vs, fs, [panel], [(vs[k][0] * .1, vs[k][1] * .1) for f in fs for k in f])
def instrument():
    # the case: a bright chamfer, a satin ring, a notched inner ring, the dial's well
    lathe([(2.16, -.01), (2.145, .020), (2.125, .050), (2.100, .062)], bright)
    lathe([(2.100, .062), (1.985, .064)], satin)
    lathe([(1.985, .064), (1.960, .052), (1.945, .020), (1.940, -.05)], bright)
    lathe([(1.940, -.05), (1.80, -.062)], black)
    lathe([(1.80, -.062), (1.79, -.045), (1.775, -.040), (1.765, -.050)], bright)
    # notches cut in the satin ring, one every six degrees
    for i in range(120):
        t = P * i / 120; big = i % 10 == 0; r0, r1, w = (2.005, 2.080, .0070) if big else (2.030, 2.066, .0040)
        c, s = math.cos(t), math.sin(t); q = [(r0, -w), (r1, -w), (r1, w), (r0, w)]; mesh('notch', [(CX + r * c - k * s, CY + r * s + k * c, .0655) for r, k in q], [(0, 1, 2, 3)], [black])
    # the ring of light under the rim: a groove from 200 degrees over the top to -20
    T0, T1 = math.radians(200), math.radians(-20); RL = 1.870
    def arc(r0, r1, z, mat, t0, t1, n=300):
        vs = []; fs = []
        for i in range(n + 1): t = t0 + (t1 - t0) * i / n; vs += [at(r0, t, z), at(r1, t, z)]
        for i in range(n): fs.append((2 * i, 2 * i + 1, 2 * i + 3, 2 * i + 2))
        return mesh('arc', vs, fs, [mat])
    m, g = material('light'); rad, an, pos = polar(g); prof = g.m('EXPONENT', g.mul(-1, g.pow(g.div(g.sub(rad, RL), .022), 2)))
    if ON: g.out(g.emit(g.mix(prof, (1.0, .20, .015, 1), (1.0, .52, .12, 1)), g.add(.8, g.mul(prof, 6.0))))
    else: g.out(g.bsdf(Base_Color=(.012, .012, .014, 1), Roughness=.18, Coat_Weight=1).outputs[0])
    arc(RL - .040, RL + .040, -.045, m, T1, T0)
    if ON: arc(RL - .03, RL + .03, .0, m, T1, T0).visible_camera = False
    # the dial: brushed from its middle, applied marks, a printed scale
    lathe([(1.765, -.060), (.002, -.060)], sun)
    white, g = material('white'); g.out(g.bsdf(Base_Color=(.035, .037, .042, 1) if DAY else (.80, .80, .78, 1), Roughness=.5, Emission_Color=(1, .92, .8, 1), Emission_Strength=0 if DAY else .34).outputs[0])
    amber, g = material('amber'); g.out(g.bsdf(Base_Color=(.80, .16, .01, 1) if DAY else (.95, .30, .03, 1), Roughness=.4, Emission_Color=(1, .32, .03, 1), Emission_Strength=0 if DAY else .55).outputs[0])
    bpy.ops.mesh.primitive_cube_add(); cube = bpy.context.object.data; cube.materials.append(index); bpy.data.objects.remove(bpy.context.object)
    for v in range(0, 221, 2):
        t = math.radians(200 - v)
        L, w = (.155, .0150) if v % 20 == 0 else (.095, .0080) if v % 10 == 0 else (.046, .0046); c, s = math.cos(t), math.sin(t); r1 = 1.730; q = [(r1 - L, -w), (r1, -w), (r1, w), (r1 - L, w)]
        mesh('mark', [(CX + r * c - k * s, CY + r * s + k * c, -.0585) for r, k in q], [(0, 1, 2, 3)], [white if v < 180 else amber])
        if v % 20 == 0:           # a bright metal frame around the long ones
            q = [(r1 - L - .010, -w - .010), (r1 + .004, -w - .010), (r1 + .004, w + .010), (r1 - L - .010, w + .010)]; curve('frame', [(CX + r * c - k * s, CY + r * s + k * c, -.056) for r, k in q], .0045, index, cyclic=True, res=2)
if PART != 'panel': instrument()
# the numbers aren't part of the picture: the screen writes them as text (titan.html)

# glass over the dial would hide the numbers' edges: only its reflection of the window is kept, very faint
w = bpy.data.worlds.new('w'); sc.world = w; w.use_nodes = True; g = G(w.node_tree); w.node_tree.nodes.clear()
d = g.node('ShaderNodeTexCoord').outputs['Generated']; x, y, z = g.xyz(d); e = g.ramp(g.rng(y, -1, 1), [(0, (.010, .011, .014)), (.45, (.030, .034, .042)), (.62, (.16, .18, .22)), (.75, (.05, .055, .07)), (1, (.02, .022, .03))])
b = g.node('ShaderNodeBackground'); g.put(b.inputs[0], e); b.inputs[1].default_value = 3.2 if DAY else .8; o = g.node('ShaderNodeOutputWorld'); g.l.new(b.outputs[0], o.inputs[0])
area('win', (CX - 1.5, CY + 7.0, 6.2), (CX, CY + .5, 0), 13.0, 900, (.92, .96, 1), 1.5)
area('win2', (CX + 8.5, CY + 2.0, 4.8), (CX + 1, CY, 0), 1.4, 170, (1, .92, .82), 6.0)
area('win3', (CX - 6.5, CY - .6, 4.0), (CX, CY, 0), 1.0, 110, (.80, .90, 1), 4.0)
area('low', (CX + 1.0, CY - 5.8, 3.6), (CX, CY, 0), 8.0, 60, (.8, .88, 1), .5)
FW, FH = EL + ER, ET + EB; big = max(FW, FH)            # seen from where the whole screen is seen, whatever part is drawn
camera((0, 0, 20), lens=20 / (big / 100) * 36, rot=(0, 0, 0), shift=((CX + (ER - EL) / 200) / (big / 100), (CY + (ET - EB) / 200) / (big / 100))); print('objects', len(bpy.data.objects), flush=True); render(sc)
