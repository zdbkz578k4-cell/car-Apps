"""Shared helpers for the renders: a clean scene, node graphs written as expressions, film settings."""
import bpy, sys, math, random, time, os
from mathutils import Vector, Matrix

def args():
    a = dict(x.split('=', 1) for x in sys.argv[1:] if '=' in x)
    return a

def clean():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    return bpy.context.scene

def film(scene, w, h, spp, out, transparent=False, threshold=0.015, bounces=6, denoise=True):
    r = scene.render
    r.engine = 'CYCLES'
    c = scene.cycles
    c.device = 'CPU'; c.samples = spp; c.use_adaptive_sampling = True; c.adaptive_threshold = threshold
    c.max_bounces = bounces; c.diffuse_bounces = min(3, bounces); c.glossy_bounces = min(5, bounces); c.transmission_bounces = bounces
    c.caustics_reflective = False; c.caustics_refractive = False; c.sample_clamp_indirect = 8
    c.use_denoising = denoise
    if denoise:
        try: c.denoiser = 'OPENIMAGEDENOISE'
        except Exception as e: print('denoiser', e)
        c.denoising_input_passes = 'RGB_ALBEDO_NORMAL'
    r.threads_mode = 'FIXED'; r.threads = 4
    r.resolution_x = w; r.resolution_y = h; r.resolution_percentage = 100
    r.film_transparent = transparent
    r.use_persistent_data = False
    r.image_settings.file_format = 'OPEN_EXR'; r.image_settings.color_mode = 'RGBA'; r.image_settings.color_depth = '16'
    r.filepath = out
    scene.view_settings.view_transform = 'Standard'

def render(scene):
    t = time.time()
    bpy.ops.render.render(write_still=True)
    import numpy as np
    im = bpy.data.images.load(scene.render.filepath, check_existing=False); im.colorspace_settings.name = 'Non-Color'
    a = np.empty(len(im.pixels), np.float32); im.pixels.foreach_get(a); a = a.reshape(im.size[1], im.size[0], -1)[::-1]
    np.save(scene.render.filepath.replace('.exr', '.npy'), a.astype(np.float16)); bpy.data.images.remove(im)
    print('rendered', scene.render.filepath, scene.render.resolution_x, scene.render.resolution_y, round(time.time() - t, 1), 's', flush=True)

class G:
    """A material's node tree, written like arithmetic."""
    def __init__(self, tree):
        self.t = tree; self.n = tree.nodes; self.l = tree.links
    def node(self, kind, **kw):
        x = self.n.new(kind)
        for k, v in kw.items(): setattr(x, k, v)
        return x
    def put(self, sock, v):
        if isinstance(v, bpy.types.NodeSocket): self.l.new(v, sock)
        elif v is not None:
            try: sock.default_value = v
            except Exception:
                sock.default_value = (*v, 1) if len(v) == 3 else v[:3]
    def m(self, op, a, b=None, c=None, clamp=False):
        x = self.node('ShaderNodeMath', operation=op, use_clamp=clamp)
        for s, v in zip(x.inputs, (a, b, c)): self.put(s, v)
        return x.outputs[0]
    def add(self, a, b): return self.m('ADD', a, b)
    def sub(self, a, b): return self.m('SUBTRACT', a, b)
    def mul(self, a, b): return self.m('MULTIPLY', a, b)
    def div(self, a, b): return self.m('DIVIDE', a, b)
    def gt(self, a, b): return self.m('GREATER_THAN', a, b)
    def lt(self, a, b): return self.m('LESS_THAN', a, b)
    def floor(self, a): return self.m('FLOOR', a)
    def fract(self, a): return self.m('FRACT', a)
    def pow(self, a, b): return self.m('POWER', a, b)
    def smooth(self, a, lo, hi, tlo=0.0, thi=1.0):
        x = self.node('ShaderNodeMapRange', interpolation_type='SMOOTHSTEP')
        for i, v in enumerate((a, lo, hi, tlo, thi)): self.put(x.inputs[i], v)
        return x.outputs[0]
    def rng(self, a, lo, hi, tlo=0.0, thi=1.0):
        x = self.node('ShaderNodeMapRange')
        for i, v in enumerate((a, lo, hi, tlo, thi)): self.put(x.inputs[i], v)
        return x.outputs[0]
    def vec(self, x=0, y=0, z=0):
        n = self.node('ShaderNodeCombineXYZ')
        for s, v in zip(n.inputs, (x, y, z)): self.put(s, v)
        return n.outputs[0]
    def xyz(self, v):
        n = self.node('ShaderNodeSeparateXYZ'); self.put(n.inputs[0], v); return n.outputs
    def white(self, v):
        n = self.node('ShaderNodeTexWhiteNoise', noise_dimensions='3D'); self.put(n.inputs[0], v); return n.outputs
    def noise(self, v, scale=1.0, detail=4.0, rough=0.5, dist=0.0, dims='3D'):
        n = self.node('ShaderNodeTexNoise', noise_dimensions=dims)
        self.put(n.inputs['Vector'], v); self.put(n.inputs['Scale'], scale); self.put(n.inputs['Detail'], detail)
        self.put(n.inputs['Roughness'], rough); self.put(n.inputs['Distortion'], dist)
        return n.outputs[0]
    def mix(self, f, a, b):
        n = self.node('ShaderNodeMix', data_type='RGBA', clamp_factor=True)
        self.put(n.inputs[0], f); self.put(n.inputs[6], a); self.put(n.inputs[7], b)
        return n.outputs[2]
    def scale(self, col, f):
        n = self.node('ShaderNodeVectorMath', operation='SCALE'); self.put(n.inputs[0], col); self.put(n.inputs['Scale'], f); return n.outputs[0]
    def vadd(self, a, b):
        n = self.node('ShaderNodeVectorMath', operation='ADD'); self.put(n.inputs[0], a); self.put(n.inputs[1], b); return n.outputs[0]
    def vmul(self, a, b):
        n = self.node('ShaderNodeVectorMath', operation='MULTIPLY'); self.put(n.inputs[0], a); self.put(n.inputs[1], b); return n.outputs[0]
    def ramp(self, f, stops, interp='LINEAR'):
        n = self.node('ShaderNodeValToRGB'); r = n.color_ramp; r.interpolation = interp
        while len(r.elements) < len(stops): r.elements.new(0.5)
        for e, (p, c) in zip(r.elements, stops): e.position = p; e.color = (*c, 1) if len(c) == 3 else c
        self.put(n.inputs[0], f); return n.outputs[0]
    def bsdf(self, **kw):
        n = self.node('ShaderNodeBsdfPrincipled')
        for k, v in kw.items(): self.put(n.inputs[k.replace('_', ' ')], v)
        return n
    def emit(self, col, strength=1.0):
        n = self.node('ShaderNodeEmission'); self.put(n.inputs[0], col); self.put(n.inputs[1], strength); return n.outputs[0]
    def mixs(self, f, a, b):
        n = self.node('ShaderNodeMixShader'); self.put(n.inputs[0], f); self.l.new(a, n.inputs[1]); self.l.new(b, n.inputs[2]); return n.outputs[0]
    def adds(self, a, b):
        n = self.node('ShaderNodeAddShader'); self.l.new(a, n.inputs[0]); self.l.new(b, n.inputs[1]); return n.outputs[0]
    def bump(self, h, strength=0.2, distance=0.1, normal=None):
        n = self.node('ShaderNodeBump'); self.put(n.inputs['Height'], h); self.put(n.inputs['Strength'], strength); self.put(n.inputs['Distance'], distance)
        if normal is not None: self.l.new(normal, n.inputs['Normal'])
        return n.outputs[0]
    def out(self, shader, displacement=None):
        n = self.node('ShaderNodeOutputMaterial'); self.l.new(shader, n.inputs[0])
        if displacement is not None: self.l.new(displacement, n.inputs[2])
        return n

def material(name):
    m = bpy.data.materials.new(name); m.use_nodes = True; m.node_tree.nodes.clear(); return m, G(m.node_tree)

def simple(name, **kw):
    m, g = material(name); g.out(g.bsdf(**kw).outputs[0]); return m

def glow(name, col, strength):
    m, g = material(name); g.out(g.emit((*col, 1), strength)); return m

def mesh(name, verts, faces, mats=(), uvs=None, mat_index=None, smooth=False):
    me = bpy.data.meshes.new(name); me.from_pydata(verts, [], faces); 
    if uvs is not None:
        l = me.uv_layers.new(name='UVMap')
        for i, uv in enumerate(uvs): l.data[i].uv = uv
    for m in mats: me.materials.append(m)
    if mat_index is not None:
        for p, i in zip(me.polygons, mat_index): p.material_index = i
    if smooth:
        for p in me.polygons: p.use_smooth = True
    me.update()
    o = bpy.data.objects.new(name, me); bpy.context.scene.collection.objects.link(o); return o

def curve(name, pts, radius, mat, cyclic=False, res=2):
    cu = bpy.data.curves.new(name, 'CURVE'); cu.dimensions = '3D'; cu.bevel_depth = radius; cu.bevel_resolution = res; cu.use_fill_caps = True
    for p in (pts if isinstance(pts[0][0], (tuple, list, Vector)) else [pts]):
        s = cu.splines.new('POLY'); s.points.add(len(p) - 1)
        for q, v in zip(s.points, p): q.co = (*v, 1)
        s.use_cyclic_u = cyclic
    cu.materials.append(mat)
    o = bpy.data.objects.new(name, cu); bpy.context.scene.collection.objects.link(o); return o

def area(name, loc, target, size, power, col=(1, 1, 1), size_y=None, spread=None):
    l = bpy.data.lights.new(name, 'AREA'); l.energy = power; l.color = col; l.size = size
    if size_y: l.shape = 'RECTANGLE'; l.size_y = size_y
    if spread: l.spread = spread
    o = bpy.data.objects.new(name, l); o.location = loc
    o.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.scene.collection.objects.link(o); return o

def camera(loc, target=None, lens=35, ortho=None, shift=(0, 0), rot=None):
    c = bpy.data.cameras.new('cam'); c.lens = lens; c.sensor_width = 36; c.shift_x, c.shift_y = shift; c.clip_end = 20000
    if ortho: c.type = 'ORTHO'; c.ortho_scale = ortho
    o = bpy.data.objects.new('cam', c); o.location = loc
    o.rotation_euler = rot if rot is not None else (Vector(target) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.scene.collection.objects.link(o); bpy.context.scene.camera = o; return o
