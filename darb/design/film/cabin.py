"""cabin.py <place> 0 1 1 <scale%> <samples> <folder> : the car's cabin at night, drawn; nobody's real car.
Each of its lights is drawn by itself, and what stands before the dashboard is a layer of its own (see places.py).
Metres; x to the right, y ahead, z up. The driver sits on the left."""
import bpy, math, sys, random, os
import numpy as np
from mathutils import Vector, Matrix, Euler
shot,f0,f1,step,scale,spp,out=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),int(sys.argv[4]),int(sys.argv[5]),int(sys.argv[6]),sys.argv[7]
os.makedirs(out,exist_ok=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene; FPS=30
def col(h,k=1.0):
    h=h.lstrip('#'); c=[int(h[i:i+2],16)/255 for i in (0,2,4)]
    return [((v/12.92) if v<=.04045 else ((v+.055)/1.055)**2.4)*k for v in c]
def setin(n,name,v):
    if name in n.inputs: n.inputs[name].default_value=v
def principled(name,base,rough=.5,metal=0,spec=.5,bump=0,bscale=600,coat=0,emit=None,power=0,aniso=0,sheen=0):
    m=bpy.data.materials.new(name); m.use_nodes=True; nt=m.node_tree; b=nt.nodes['Principled BSDF']
    setin(b,'Base Color',(*base,1)); setin(b,'Roughness',rough); setin(b,'Metallic',metal); setin(b,'Specular IOR Level',spec); setin(b,'Coat Weight',coat); setin(b,'Coat Roughness',.08); setin(b,'Anisotropic',aniso); setin(b,'Sheen Weight',sheen)
    if emit: setin(b,'Emission Color',(*emit,1)); setin(b,'Emission Strength',power)
    if bump:
        t=nt.nodes.new('ShaderNodeTexCoord'); v=nt.nodes.new('ShaderNodeTexVoronoi'); v.inputs['Scale'].default_value=bscale; n=nt.nodes.new('ShaderNodeBump'); n.inputs['Strength'].default_value=bump; n.inputs['Distance'].default_value=.0004
        nt.links.new(t.outputs['Object'],v.inputs['Vector']); nt.links.new(v.outputs['Distance'],n.inputs['Height']); nt.links.new(n.outputs['Normal'],b.inputs['Normal'])
    return m
def emitter(name,c,power):
    m=bpy.data.materials.new(name); m.use_nodes=True; nt=m.node_tree; nt.nodes.clear(); e=nt.nodes.new('ShaderNodeEmission'); e.inputs[0].default_value=(*c,1); e.inputs[1].default_value=power; o=nt.nodes.new('ShaderNodeOutputMaterial'); nt.links.new(e.outputs[0],o.inputs[0]); return m
def add(name,verts,faces,mat,smooth=True,uv=None):
    me=bpy.data.meshes.new(name); me.from_pydata([tuple(v) for v in verts],[],faces); me.update()
    if smooth: me.polygons.foreach_set('use_smooth',[True]*len(me.polygons))
    if uv:
        l=me.uv_layers.new(name='UV')
        for p in me.polygons:
            for li in p.loop_indices: l.data[li].uv=uv[me.loops[li].vertex_index]
    o=bpy.data.objects.new(name,me); sc.collection.objects.link(o); me.materials.append(mat); return o
def bevelled(o,w,seg=4):
    b=o.modifiers.new('b','BEVEL'); b.width=w; b.segments=seg; b.limit_method='ANGLE'; b.angle_limit=math.radians(35); o.data.polygons.foreach_set('use_smooth',[True]*len(o.data.polygons)); return o
def box(name,c,s,mat,rot=(0,0,0),bev=.006):
    v=[(x*s[0]/2,y*s[1]/2,z*s[2]/2) for x in(-1,1) for y in(-1,1) for z in(-1,1)]; f=[(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]
    o=add(name,v,f,mat,False); o.location=c; o.rotation_euler=rot
    return bevelled(o,bev) if bev else o
def spline(p,n):
    q=[]
    for i in range(len(p)-1):
        a,b,c,d=p[max(i-1,0)],p[i],p[i+1],p[min(i+2,len(p)-1)]
        for j in range(n):
            t=j/n; q.append(tuple(.5*((2*b[k])+(-a[k]+c[k])*t+(2*a[k]-5*b[k]+4*c[k]-d[k])*t*t+(-a[k]+3*b[k]-3*c[k]+d[k])*t**3) for k in range(len(b))))
    q.append(tuple(p[-1])); return q
def sweep(name,prof,mat,x0,x1,nx=140,wrap=.11,dz=0,inside=None):
    v=[];f=[];n=len(prof)
    for i in range(nx+1):
        x=x0+(x1-x0)*i/nx; k=abs(x/.8)**2.3
        for(y,z) in prof: v.append((x*(1+.0*k),y-wrap*k,z+dz-.012*k))
    for i in range(nx):
        for j in range(n-1): a=i*n+j; f.append((a,a+1,a+n+1,a+n))
    return add(name,v,f,mat)
# ---------------------------------------------------------------- what it's made of
leather=principled('leather',(.020,.019,.022),.52,bump=.55,bscale=900,spec=.35,sheen=.12)
soft=principled('soft',(.012,.012,.014),.62,bump=.45,bscale=1100,spec=.3)
trim=principled('trim',(.20,.195,.20),.24,metal=1,aniso=.7)
gloss=principled('gloss',(.006,.006,.008),.09,coat=.6)
chrome=principled('chrome',(.55,.55,.57),.16,metal=1)
black=principled('black',(.004,.004,.005),.35)
stitch=principled('stitch',col('#c4553a',.5),.6)
strip=emitter('strip',col('#ff6238'),0)
# ---------------------------------------------------------------- the dashboard
top=spline([(1.25,.955),(1.02,.985),(.82,.985),(.66,.972),(.585,.955),(.560,.930),(.572,.905)],10)
sweep('dash top',top,leather,-.86,.86)
sweep('strip',[(.571,.9045),(.5695,.9010)],strip,-.80,.80)
sweep('under lip',spline([(.572,.9010),(.590,.893),(.594,.882),(.578,.872)],6),soft,-.86,.86)
sweep('trim',spline([(.578,.872),(.560,.866),(.553,.845),(.556,.822),(.572,.815)],8),trim,-.86,.86)
sweep('vents',spline([(.572,.815),(.600,.808),(.604,.785),(.600,.768),(.570,.760)],6),black,-.86,.86)
sweep('low dash',spline([(.570,.760),(.548,.750),(.540,.715),(.565,.640),(.640,.54),(.74,.42)],10),leather,-.86,.86)
for x in(-.70,-.10,.17,.70):      # the vents' blades and their little handles
    for j in range(4):
        k=abs(x/.8)**2.3; box(f'blade{x}{j}',(x,.583-.11*k,.777+.011*j),(.20,.030,.0022),gloss,(math.radians(-14),0,0),.0008)
    box(f'tab{x}',(x+.02,.566-.11*abs(x/.8)**2.3,.794),(.010,.010,.012),chrome,bev=.003)
for i in range(150):              # the seam along the top
    x=-.80+1.6*i/149; k=abs(x/.8)**2.3; o=box(f's{i}',(x,.640-.11*k,.9725-.012*k),(.0062,.0012,.0012),stitch,(0,0,0),0)
# ---------------------------------------------------------------- the wide screen
def bez(p,n=26): return [tuple(sum(c*q[i] for c,q in zip(((1-t)**3,3*(1-t)**2*t,3*(1-t)*t*t,t**3),p)) for i in(0,1)) for t in(j/n for j in range(n))]
def outline(w,h):
    r=.035*h; p=[]
    p+=bez(((0,r),(0,r*.4),(r*.4,0),(r,0)),8); p+=[(w*.62*i/12,0) for i in range(1,12)]
    p+=bez(((w*.62,0),(w*.80,0),(w*.90,h*.028),(w*.955,h*.062))); p+=bez(((w*.955,h*.062),(w*.985,h*.085),(w*.999,h*.15),(w*.9995,h*.30)))
    p+=bez(((w*.9995,h*.30),(w,h*.60),(w*.993,h*.80),(w*.985,h*.90))); p+=bez(((w*.985,h*.90),(w*.978,h*.965),(w*.968,h),(w*.950,h)))
    p+=[(w*.95-(w*.95-r)*i/14,h) for i in range(14)]; p+=bez(((r,h),(r*.4,h),(0,h-r*.4),(0,h-r)),8); return p
WIDE,HIGH=.452,.452*1196/3072
def grown(p,by):
    n=len(p); q=[]
    for i in range(n):
        a,b=p[i-1],p[(i+1)%n]; dx,dy=b[0]-a[0],b[1]-a[1]; l=math.hypot(dx,dy) or 1; q.append((p[i][0]+dy/l*by,p[i][1]-dx/l*by))
    return q
line=outline(WIDE,HIGH)
ui=bpy.data.materials.new('ui'); ui.use_nodes=True; nt=ui.node_tree; b=nt.nodes['Principled BSDF']
setin(b,'Base Color',(.002,.002,.003,1)); setin(b,'Roughness',.045); setin(b,'Specular IOR Level',.5)
tex=nt.nodes.new('ShaderNodeTexImage'); tex.interpolation='Linear'; tex.extension='EXTEND'; nt.links.new(tex.outputs['Color'],b.inputs['Emission Color']); glow=b.inputs['Emission Strength']; glow.default_value=0
hold=bpy.data.objects.new('screen',None); sc.collection.objects.link(hold)
def plate(name,pts,y,mat,uv=False):
    n=len(pts); cx,cz=sum(p[0] for p in pts)/n,sum(p[1] for p in pts)/n
    v=[(p[0]-WIDE/2,y,HIGH/2-p[1]) for p in pts]+[(cx-WIDE/2,y,HIGH/2-cz)]; f=[(i,n,(i+1)%n) for i in range(n)]
    o=add(name,v,f,mat,False,[(p[0]/WIDE,1-p[1]/HIGH) for p in pts]+[(cx/WIDE,1-cz/HIGH)]); o.parent=hold; return o
plate('glass',line,0,ui)
rim=grown(line,.0052); back=grown(line,-.010)
plate('bezel',rim,.0006,gloss)
n=len(rim); v=[(p[0]-WIDE/2,.0006,HIGH/2-p[1]) for p in rim]+[(p[0]-WIDE/2,.0075,HIGH/2-p[1]) for p in rim]+[(p[0]-WIDE/2,.019,HIGH/2-p[1]) for p in back]
edge=add('edge',v,[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)]+[(n+i,n+(i+1)%n,2*n+(i+1)%n,2*n+i) for i in range(n)],chrome); edge.parent=hold; plate('back',back,.019,black)
hold.location=(.075,.500,1.012); hold.rotation_euler=(math.radians(-9),0,math.radians(4))
foot=box('foot',(.075,.56,.955),(.20,.09,.05),soft,(math.radians(-8),0,0),.012)
# the driver's own dials: a dark glass, with two faint rings
dial=box('dials',(-.355,.548,.990),(.262,.010,.086),gloss,(math.radians(-10),0,math.radians(-2)),.0045)
ring=emitter('ring',col('#ffb79a'),.10)
for x in(-.075,.075):
    bpy.ops.mesh.primitive_torus_add(major_radius=.030,minor_radius=.0006,major_segments=64,minor_segments=8,location=(-.355+x,.5415,.991),rotation=(math.radians(80),0,math.radians(-2))); bpy.context.object.data.materials.append(ring)
sweep('dials hood',spline([(.64,.985),(.63,1.030),(.585,1.046),(.545,1.046),(.533,1.041),(.533,1.036),(.560,1.034)],6),leather,-.505,-.205,nx=40,wrap=.02)
# ---------------------------------------------------------------- the wheel
wheel=bpy.data.objects.new('wheel',None); sc.collection.objects.link(wheel)
def torus(R,r,mat,a=1.0):
    v=[];f=[];N,M=128,20
    for i in range(N):
        t=2*math.pi*i/N; k=1+.16*max(0,math.cos(2*(t-math.radians(35))))**6+.16*max(0,math.cos(2*(t-math.radians(145))))**6
        for j in range(M): p=2*math.pi*j/M; rr=r*k; v.append(((R+rr*math.cos(p))*math.cos(t),(R+rr*math.cos(p))*math.sin(t)*a,rr*math.sin(p)))
    for i in range(N):
        for j in range(M): f.append((i*M+j,((i+1)%N)*M+j,((i+1)%N)*M+(j+1)%M,i*M+(j+1)%M))
    o=add('rim',v,f,mat); o.parent=wheel; return o
torus(.186,.0158,leather,.965)
def cushion(name,rx,ry,z0,z1,mat,p=3.2,n=64,rings=9):
    """A soft pad with a rounded square's outline, higher in the middle."""
    v=[];f=[]
    for j in range(rings):
        t=j/(rings-1); k=1-.985*t**1.0 if j else 1; z=z0+(z1-z0)*(1-(1-t)**2.6) if j else z0-.02
        for i in range(n):
            a=2*math.pi*i/n; c,q=math.cos(a),math.sin(a); r=(abs(c)**p+abs(q)**p)**(-1/p); v.append((rx*k*r*c,ry*k*r*q,z))
    for j in range(rings-1):
        for i in range(n): f.append((j*n+i,j*n+(i+1)%n,(j+1)*n+(i+1)%n,(j+1)*n+i))
    o=add(name,v,f,mat); o.parent=wheel; return o
cushion('hub',.078,.060,.022,.040,leather); cushion('hub ring',.0815,.0635,.016,.019,trim)
for s_ in(-1,1):
    o=box('spoke',(s_*.120,.004,.006),(.120,.050,.016),leather,(0,0,math.radians(-4*s_)),.0075); o.parent=wheel
    o=box('spoke trim',(s_*.124,.006,.0150),(.076,.030,.004),gloss,(0,0,math.radians(-4*s_)),.0018); o.parent=wheel
    o=box('spoke edge',(s_*.124,-.0105,.0150),(.078,.0022,.005),chrome,(0,0,math.radians(-4*s_)),.0008); o.parent=wheel
    for q in(-1,0,1): o=box('key',(s_*(.124+q*.022),.007,.0175),(.016,.016,.003),black,(0,0,0),.0016); o.parent=wheel
for x_ in(-.026,.026): o=box('low spoke',(x_,-.115,.004),(.016,.125,.012),trim,(0,0,math.radians(-7 if x_>0 else 7)),.005); o.parent=wheel
wheel.location=(-.365,.265,.880); wheel.rotation_euler=(math.radians(64),0,0)
column=box('column',(-.365,.42,.84),(.10,.26,.09),soft,(math.radians(-24),0,0),.03)
# ---------------------------------------------------------------- pillars, roof, mirror, doors
for s in(-1,1):
    a,bq=Vector((s*.90,1.12,.93)),Vector((s*.66,.28,1.50)); d=bq-a; o=box('pillar',(a+bq)/2,(.085,.075,d.length*1.05),soft,(0,0,0),.03); o.rotation_mode='QUATERNION'; o.rotation_quaternion=d.to_track_quat('Z','Y')
    box('door',(s*.93,.35,.80),(.14,1.3,.34),leather,bev=.05); sweep('door strip',[(.0,.0),(.001,.004)],strip,0,.001)
box('header',(0,.30,1.515),(1.5,.20,.05),soft,bev=.02)
mirror=box('mirror',(.02,.50,1.405),(.235,.030,.066),gloss,(math.radians(8),0,math.radians(-6)),.014); box('mirror stem',(.02,.53,1.46),(.022,.022,.08),soft,(math.radians(-20),0,0),.006)
# ---------------------------------------------------------------- the console, the phone and its cable
box('console',(.06,.30,.52),(.30,.62,.34),leather,bev=.05)
box('tray',(.075,.405,.697),(.165,.21,.016),soft,(math.radians(17),0,0),.012)
phone=bpy.data.objects.new('phone',None); sc.collection.objects.link(phone)
def rounded(w,h,r,n=10): return [(cx+r*math.cos(a),cy+r*math.sin(a)) for cx,cy,a0 in((w/2-r,h/2-r,0),(-w/2+r,h/2-r,90),(-w/2+r,-h/2+r,180),(w/2-r,-h/2+r,270)) for a in(math.radians(a0+90*i/n) for i in range(n+1))]
def slab(pts,z0,z1,mat,uv=None):
    n=len(pts); v=[(*p,z0) for p in pts]+[(*p,z1) for p in pts]+[(0,0,z1),(0,0,z0)]
    o=add('slab',v,[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)]+[(n+i,n+(i+1)%n,2*n) for i in range(n)]+[((i+1)%n,i,2*n+1) for i in range(n)],mat,False,uv and [uv(*p) for p in pts]*2+[uv(0,0)]*2); o.parent=phone; return o
PW,PH=.0745,.158
slab(rounded(PW,PH,.011),0,.0078,chrome); slab(rounded(PW-.0016,PH-.0016,.0105),.0078,.0083,gloss)
pui=bpy.data.materials.new('phone ui'); pui.use_nodes=True; nt=pui.node_tree; b2=nt.nodes['Principled BSDF']; setin(b2,'Base Color',(.002,.002,.003,1)); setin(b2,'Roughness',.06)
ptex=nt.nodes.new('ShaderNodeTexImage'); ptex.extension='EXTEND'; nt.links.new(ptex.outputs['Color'],b2.inputs['Emission Color']); pglow=b2.inputs['Emission Strength']; pglow.default_value=0
slab(rounded(PW-.0052,PH-.0052,.0085),.0083,.00835,pui,lambda x,y:(x/(PW-.0052)+.5,y/(PH-.0052)+.5))
phone.location=(.075,.395,.7085); phone.rotation_euler=(math.radians(17),0,math.radians(-7))
# ---------------------------------------------------------------- the lights, each by itself
def area(name,at,to,size,power,c,sy=None):
    d=bpy.data.lights.new(name,'AREA'); d.energy=power; d.size=size; d.color=c
    if sy: d.shape='RECTANGLE'; d.size_y=sy
    o=bpy.data.objects.new(name,d); o.location=at; o.rotation_mode='QUATERNION'; o.rotation_quaternion=(Vector(to)-Vector(at)).to_track_quat('-Z','Y'); sc.collection.objects.link(o); return o
LIT={
 'fill':[area('fill',(.2,-.5,1.75),(0,.6,.9),1.3,1.0,(.50,.60,1)),area('fill2',(0,1.9,1.75),(0,.5,.95),2.4,5,(.42,.40,1),.5)],
 'left':[area('left',(-2.9,3.4,3.3),(-.1,.55,.95),.75,330,(1,.60,.30))],
 'right':[area('right',(3.2,2.6,3.1),(.1,.5,.95),.75,300,(1,.60,.30))],
 'cars':[area('cars',(-1.7,5.2,1.15),(0,.5,1.0),.35,130,(.86,.92,1))],
 'near':[area('near',(-.37,.17,1.00),(-.222,.36,.905),.10,.16,(1,.93,.86)),area('near2',(-.07,.24,.95),(-.222,.36,.905),.06,.10,(.62,.72,1))],
 'screen':[area('spill',(.075,.522,.985),(.075,.95,.80),.40,1.6,(1,1,1),.12)],
 'day':[area('day',(0,3.6,3.3),(0,.4,.9),4.6,300,(.80,.90,1),2.2),area('day2',(-3.2,.4,1.7),(0,.4,.95),1.4,55,(1,.93,.84))],
}
w=bpy.data.worlds.new('w'); sc.world=w; w.use_nodes=True; w.node_tree.nodes['Background'].inputs[1].default_value=0
# ---------------------------------------------------------------- the camera
cam=bpy.data.cameras.new('cam'); co=bpy.data.objects.new('cam',cam); sc.collection.objects.link(co); sc.camera=co; cam.sensor_width=36; cam.dof.use_dof=True; cam.dof.aperture_blades=0; cam.clip_start=.02; cam.clip_end=900
ease=lambda t:(lambda t:t*t*t*(t*(6*t-15)+10))(max(0,min(1,t)))
mix=lambda a,b,t:a+(b-a)*t
from places import SHOTS
SH=SHOTS[shot]
def still(im):
    im=bpy.data.images.load(im,check_existing=True); return im
def look(co,p,q,roll=0):
    d=Vector(q)-Vector(p); co.location=p; co.rotation_mode='QUATERNION'; co.rotation_quaternion=d.to_track_quat('-Z','Y')@Euler((0,0,math.radians(roll))).to_quaternion()
def at(fr):
    s=SH(fr); look(co,s['from'],s['to'],s.get('roll',0)); cam.lens=s.get('lens',32); cam.dof.focus_distance=s.get('focus') or (Vector(s['from'])-hold.location).length; cam.dof.aperture_fstop=s.get('stop',1.8)
    return s
sc.render.engine='CYCLES'; c=sc.cycles; c.device='CPU'; c.samples=spp; c.use_adaptive_sampling=True; c.adaptive_threshold=.015; c.use_denoising=True; c.denoiser='OPENIMAGEDENOISE'; c.max_bounces=5; c.diffuse_bounces=3; c.glossy_bounces=4; c.transmission_bounces=2; c.caustics_reflective=False; c.caustics_refractive=False; c.sample_clamp_indirect=6; c.use_light_tree=True
sc.render.resolution_x,sc.render.resolution_y,sc.render.resolution_percentage=2400,1005,scale; sc.render.use_persistent_data=True; sc.render.film_transparent=True; c.film_transparent_glass=False
sc.view_settings.view_transform='Raw' if 'Raw' in [i.identifier for i in sc.view_settings.bl_rna.properties['view_transform'].enum_items] else 'Standard'
sc.render.image_settings.file_format='OPEN_EXR'; sc.render.image_settings.color_mode='RGBA'; sc.render.image_settings.color_depth='32'; sc.render.image_settings.exr_codec='ZIP'
import time,json
s_=at(0); tex.image=still(s_['ui']); ptex.image=still(s_['phone']) if s_.get('phone') else None
if s_.get('phone_at'):
    phone.location,phone.rotation_euler=s_['phone_at'][0],[math.radians(v) for v in s_['phone_at'][1]]; bpy.context.view_layer.update()
    foot_=phone.matrix_world@Vector((0,-PH/2-.004,.004)); cu=bpy.data.curves.new('cable','CURVE'); cu.dimensions='3D'; cu.bevel_depth=.0017; cu.bevel_resolution=6; sp=cu.splines.new('BEZIER'); pts=[(foot_+(phone.matrix_world.to_3x3()@Vector((0,-1,0))).normalized()*.021,(0,-.004,-.045)),(Vector((-.10,.33,.80)),(.05,.02,-.03)),(Vector((.03,.40,.70)),(.04,.03,-.02))]; sp.bezier_points.add(2)
    for b_,(p_,t_) in zip(sp.bezier_points,pts): b_.co=p_; b_.handle_right=Vector(p_)+Vector(t_); b_.handle_left=Vector(p_)-Vector(t_)
    ca=bpy.data.objects.new('cable',cu); sc.collection.objects.link(ca); cu.materials.append(principled('cable',(.34,.34,.37),.42)); q_=phone.matrix_world.to_euler(); down_=(phone.matrix_world.to_3x3()@Vector((0,-1,0))).normalized(); shell_=principled('plug shell',(.42,.42,.45),.32)
    box('plug shell',foot_+down_*.0085,(.0118,.0170,.0062),shell_,q_,.0026); box('plug tongue',foot_-down_*.0030,(.0083,.0070,.0025),chrome,q_,.0011); box('plug neck',foot_+down_*.0195,(.0062,.0060,.0046),shell_,q_,.0019)
    def bez_(a,b,t): p,q=Vector(a[0]),Vector(b[0]); u,v=p+Vector(a[1]),q-Vector(b[1]); return list(p*(1-t)**3+u*3*(1-t)**2*t+v*3*(1-t)*t*t+q*t**3)
    CABLE=[bez_(pts[0],pts[1],i/24) for i in range(24)]+[bez_(pts[1],pts[2],i/24) for i in range(25)]
em=strip.node_tree.nodes['Emission'].inputs[1]; ringe=ring.node_tree.nodes['Emission'].inputs[1]
def only(which):
    glow.default_value=1.0 if which=='screen' else 0
    pglow.default_value=1.0 if which=='phone' else 0
    em.default_value=2.2 if which=='strip' else 0; ringe.default_value=.10 if which=='strip' else 0
    for k,ls in LIT.items():
        for l in ls: l.hide_render=k!=which
def draw(name,n=3):
    t0=time.time(); p_=f'{out}/{shot}_{name}.exr'; sc.render.filepath=p_; bpy.ops.render.render(write_still=True)
    im=bpy.data.images.load(p_); w_,h_=im.size; a_=np.empty(w_*h_*im.channels,'f4'); im.pixels.foreach_get(a_); a_=a_.reshape(h_,w_,-1)[::-1]; bpy.data.images.remove(im); os.remove(p_)
    print(f'{shot} {name} {time.time()-t0:.1f}s mean {a_[...,:3].mean():.4f} max {a_[...,:3].max():.1f}',flush=True); return a_
# the screen and the phone light the cabin, but they're put in afterwards; the wheel, or the phone's cable, is a layer of its own
never=[o for o in sc.objects if o.parent in(hold,phone)]; steer=[o for o in sc.objects if o.parent==wheel or o.name.startswith('column')]; lead=[o for o in sc.objects if o.name.startswith(('cable','plug'))]
front_=steer if shot=='drive' else lead
if shot!='drive': never+=steer
for o in never: o.visible_camera=False
rest=[o for o in sc.objects if o.type in('MESH','CURVE') and o not in never and o not in front_]
def layer(which):
    for o in front_: o.visible_camera=which!='dash'
    for o in rest: o.visible_camera=which!='wheel'
SETS=os.environ['SETS'].split(',') if 'SETS' in os.environ else s_.get('sets',('fill','strip','screen','phone','left','right','cars','day'))
for l in (os.environ['LAYERS'].split(',') if 'LAYERS' in os.environ else s_.get('layers',('dash','wheel'))):
    layer(l)
    for q in SETS:
        only(q); a_=draw(f'{l}_{q}'); np.save(f'{out}/{shot}_{l}_{q}.npy',a_[...,:3].astype('f2'))
        if q==SETS[0]: np.save(f'{out}/{shot}_{l}_alpha.npy',a_[...,3].astype('f2'))
bpy.context.view_layer.update()
M=co.matrix_world.inverted(); W_,H_=2400,1005; fpx=cam.lens/36*W_
corners=lambda o,ps:[list(o.matrix_world@Vector(p)) for p in ps]
json.dump(dict(cable=globals().get('CABLE',[]),down=list(globals().get('down_',(0,0,-1))),w=W_,h=H_,f=fpx,view=[list(r) for r in M],cam=list(co.location),stop=cam.dof.aperture_fstop,lens=cam.lens,focus=cam.dof.focus_distance,
    screen=corners(hold,[(-WIDE/2,0,HIGH/2),(WIDE/2,0,HIGH/2),(WIDE/2,0,-HIGH/2),(-WIDE/2,0,-HIGH/2)]),
    phone=corners(phone,[(x*(PW-.0052)/2,y*(PH-.0052)/2,.00835) for x,y in((-1,1),(1,1),(1,-1),(-1,-1))])),open(f'{out}/{shot}.json','w'))
