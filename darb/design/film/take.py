"""take.py : every scene of the film. picture(n) is the n-th picture, 1920x1080."""
from stage import *
from timeline import *
import words as W_, functools, glob, sys
C=np.array(json.load(open(F+'plate/front.json'))['screen']); unit=lambda v:v/np.linalg.norm(v); NX,NY=unit(C[1]-C[0]),unit(C[0]-C[3]); NN=np.cross(NX,NY)
def on(x,y): return C[0]+(C[1]-C[0])*(x/1536)+(C[3]-C[0])*(y/598)
def cam(x,y,dist,az=0,el=0,lens=36,stop=2.4,roll=0,focus=None,shift=(0,0)):
    """The camera [dist] m before the screen's spot [x], [y] (in the screen's own units), [az] degrees to its right and [el] above."""
    t=on(x,y); a,e=math.radians(az),math.radians(el); d=NN*math.cos(a)*math.cos(e)+NX*math.sin(a)*math.cos(e)+NY*math.sin(e); return {'from':t+d*dist,'to':t,'lens':lens,'focus':focus or dist,'stop':stop,'roll':roll,'shift':shift}
def path(f,keys,e=ease5):
    """The camera at [f] on its way through [(frame, camera)...]."""
    if f<=keys[0][0]: return between(keys[0][1],keys[0][1],0)
    for (a,p),(b,q) in zip(keys,keys[1:]):
        if f<b: return between(p,q,e((f-a)/(b-a)))
    return between(keys[-1][1],keys[-1][1],0)
plate=functools.lru_cache(5)(Plate); CITY=City(); K=1.42
# ---------------------------------------------------------------- the filmed screens
@functools.lru_cache(6)
def ui(name,i):
    n=len(glob.glob(f'{F}ui/{name}/*.jpg')); first=int(os.path.basename(min(glob.glob(f'{F}ui/{name}/*.jpg')))[:4]); return cv2.cvtColor(cv2.imread(f'{F}ui/{name}/{min(max(i,first),first+n-1):04d}.jpg'),cv2.COLOR_BGR2RGB)
@functools.lru_cache(None)
def touches(name): return json.load(open(f'{F}ui/{name}/touches.json'))
USUAL=0.08648128062486649          # how bright the home page is by night, as the display's plates were drawn with it
def shine(tex): return linear(cv2.resize(tex,(96,37),interpolation=cv2.INTER_AREA)).reshape(-1,3).mean(0)/USUAL
def finger(tex,items,i,scale=1.0,ox=0.0,oy=0.0):
    """The rings where a finger touches: it comes down, and what it touched rings out. In the picture's own pixels."""
    live=[t for t in items if t['frame']-9<=i<=t['frame']+t.get('long',0)+20]
    if not live: return tex
    tex=tex.copy()
    for t in live:
        d=i-t['frame']; g=t.get('long',0); x,y=t['x'],t['y']
        if g: k=ease(max(0,min(1,d/g))); x,y=lerp(x,t['tox'],k),lerp(y,t['toy'],k)
        x,y=(x-ox)*scale,(y-oy)*scale; R=46*scale; hold=d<=g+2; a=out(span(d,-9,0)) if d<=g else 1-ease((d-g)/9); r=R*(1.55-.55*out(span(d,-9,0))) if d<0 else R*(.90 if hold else 1+.2*(d-g)/9); ring=out((d-g)/18) if d>=g else -1; m=int(R*4.6); x0,y0=max(0,int(x-m)),max(0,int(y-m)); x1,y1=min(tex.shape[1],int(x+m)),min(tex.shape[0],int(y+m))
        if x1<=x0 or y1<=y0: continue
        yy_,xx_=np.mgrid[y0:y1,x0:x1].astype('f4'); q=np.hypot(xx_-x,yy_-y); mask=(np.clip(r-q,0,1)*.34+np.exp(-((q-r)/(3.0*scale))**2)*.92+np.exp(-np.clip(q-r,0,None)/(15*scale))*.30*(q>r))*a
        if ring>=0: rr=R*(1+3.1*ring); mask=np.maximum(mask,np.exp(-((q-rr)/((5.5-2.5*ring)*scale))**2)*(1-ring)*.85)
        if g and 0<=d<=g+4:   # the way the finger came
            sx,sy=(t['x']-ox)*scale,(t['y']-oy)*scale; L=math.hypot(x-sx,y-sy)
            if L>4: u=((xx_-sx)*(x-sx)+(yy_-sy)*(y-sy))/L; v=np.abs((xx_-sx)*(y-sy)-(yy_-sy)*(x-sx))/L; mask=np.maximum(mask,np.exp(-(v/(9*scale))**2)*np.clip(u/L,0,1)*(u<=L)*.6*a)
        mask=np.clip(mask,0,1)[...,None]; p=tex[y0:y1,x0:x1].astype('f4'); tex[y0:y1,x0:x1]=np.clip(p*(1-mask)+np.array([255,250,240],'f4')*mask,0,255).astype('u1')
    return tex
CUT={'_gauge':(60,40,2.0),'_prayer':(650,80,3.0)}
@functools.lru_cache(2)
def canvas_mask(): lit,rim,edge=screen_masks(); return np.dstack([lit,rim,edge])
def sheen(cam_,L):
    """What the dark glass gives back of the lamps that go by, and of the day."""
    p,_=cam_.project(C); M=cv2.getPerspectiveTransform((p/8).astype('f4'),np.array([(0,0),(1,0),(1,1),(0,1)],'f4')); x,y=np.meshgrid(np.arange(W//8)+.5,np.arange(H//8)+.5); d=M[2,0]*x+M[2,1]*y+M[2,2]; u=(M[0,0]*x+M[0,1]*y+M[0,2])/d; v=(M[1,0]*x+M[1,1]*y+M[1,2])/d; q=(L.gone/35.6)%1; g=0
    for ph,k,w in(((q+.25)%1,L.left,.16),((q+.75)%1,L.right,.11)):
        ph=(ph-.25)*2+.0
        if 0<ph<1: c=1.35-1.7*ph; g=g+np.exp(-((u-c+.32*(v-.5))/w)**2)*k*math.sin(math.pi*ph)
    g=(g*.050)[...,None]*np.array([1.0,.66,.40])+(np.clip(1-v,0,1)**2)[...,None]*np.array([.80,.88,1.0])*(.004+.020*L.day)+(np.exp(-((u-.2)/.3)**2)*L.cars*.02)[...,None]*np.array([.9,.95,1.0]); return cv2.resize(g.astype('f4')*L.glass,(W,H),interpolation=cv2.INTER_LINEAR)
def display(cam_,tex,parts=(),power=1.0,most=22):
    """The display's own light at each spot, and how much of the picture it is. [parts]: closer pictures of parts of it."""
    lit,rim,edge=screen_masks(); tex=np.zeros((TH,TW,3),'u1') if tex is None else tex; big=cv2.copyMakeBorder(tex,PAD,PAD,PAD,PAD,cv2.BORDER_REPLICATE); a,m=warp(big,canvas_mask(),C,cam_,PAD); light=GLOW[a]
    for t,(x0,y0,z) in parts:
        w,h=1536/z,598/z; q=np.stack([on(x0,y0),on(x0+w,y0),on(x0+w,y0+h),on(x0,y0+h)]); soft=np.zeros(t.shape[:2],'u1'); cv2.rectangle(soft,(70,70),(t.shape[1]-70,t.shape[0]-70),255,-1); soft=cv2.blur(soft,(121,121)); b,s=warp(t,soft,q,cam_,0); s=(s.astype('f4')/255)[...,None]; light=light*(1-s)+GLOW[b]*s
    on_=(m[...,0].astype('f4')/255)[...,None]; al=m[...,1].astype('f4')/255; ln=(m[...,2].astype('f4')/255)[...,None]; light=light*on_*power+.0035*(1-on_)+ln*np.array([.050,.052,.060],'f4'); r=coc(depth_on(C,cam_),cam_); return defocus(light,al,r,most)
class Look:
    """What a scene's picture is made of at one moment."""
    def __init__(s,**k): s.plate='front'; s.tex=None; s.parts=(); s.power=1.0; s.fill=1.0; s.strip=1.0; s.left=.3; s.right=.3; s.cars=0.0; s.day=0.0; s.dusk=0.0; s.phone=0.0; s.gone=0.0; s.t=0.0; s.city=1.0; s.traffic=1.0; s.soft=0.0; s.dim=1.0; s.over=None; s.most=22; s.glass=1.0; s.tint=None; s.off=True; s.back=0.0; s.slide=None; s.near=0.0; s.pulse=None; s.bare=False; s.__dict__.update(k)
def softly(pic,r):
    """All of it out of focus by the radius [r]."""
    if r<=.05: return pic
    h=cv2.resize(pic,(W//4,H//4),interpolation=cv2.INTER_AREA); b=cv2.filter2D(h,-1,_disc(round(max(.6,r/4),1)),borderType=cv2.BORDER_REFLECT); b=cv2.resize(cv2.GaussianBlur(b,(0,0),1.1),(W,H),interpolation=cv2.INTER_CUBIC); w=min(1.0,r/5); return pic*(1-w)+np.maximum(b,0)*w
def pulse(pic,cam_,pl,at,off=None,power=2.6):
    """Light that runs along the phone's cable; [at]: how far it has come, 0..1."""
    c=np.array(pl.j.get('cable') or [])
    if len(c)<2 or not -.1<at<1.25: return pic
    u=np.linspace(0,1,len(c)); U=np.linspace(0,1,500); c=np.stack([np.interp(U,u,c[:,k]) for k in range(3)],1); c=c if off is None else c+off; q,d=cam_.project(c); g=np.zeros((H//2,W//2),'f4')
    for k in range(499):
        a=math.exp(-((U[k]-at)/.10)**2) if U[k]<at else math.exp(-((U[k]-at)/.012)**2)
        if a>.01 and d[k]>.02 and -400<q[k][0]<W+400 and -400<q[k][1]<H+400: cv2.line(g,tuple(int(v) for v in q[k]/2),tuple(int(v) for v in q[k+1]/2),a,max(1,int(round(.0030*cam_.f/d[k]/2))),cv2.LINE_AA)
    b=cv2.GaussianBlur(g,(0,0),1.6)*1.0+cv2.GaussianBlur(g,(0,0),12)*.9+cv2.GaussianBlur(g,(0,0),40)*.7; return pic+cv2.resize(b,(W,H),interpolation=cv2.INTER_LINEAR)[...,None]*np.array([1.0,.40,.20],'f4')*power
def shoot(cam_,L):
    """From light and things to a picture of light."""
    p=plate(L.plate); sky=CITY.draw(cam_,L.gone,L.t,L.day,L.dusk,L.city,L.traffic); lights={'fill':L.fill*(.8+.2*L.city),'strip':L.strip*np.array([1.0,.92,.86]),'left':L.left,'right':L.right,'cars':L.cars,'day':L.day*np.array([1,1,1.0])+L.dusk*np.array([1.0,.42,.26])*.55,'phone':L.phone,'near':L.near}
    have=None; tint=None
    if L.tex is not None: have=display(cam_,L.tex,L.parts,L.power,L.most); tint=shine(L.tex)*L.power*K if L.tint is None else np.asarray(L.tint)*L.power*K
    pic=sky
    for l in p.layers:
        if l=='wheel' and L.bare: continue          # the phone before its cable is there
        M=p.seen(l,cam_,L.slide if l=='wheel' else None); mix=0
        for k,v in lights.items():
            g=p.get(l,k)
            if g is not None and np.max(v)>1e-4: mix=mix+g*np.asarray(v,'f4')
        g=p.get(l,'screen')
        if tint is not None and g is not None: mix=mix+g*tint.astype('f4')
        look=lambda im:cv2.warpPerspective(im,M,(W,H),flags=cv2.INTER_LINEAR|cv2.WARP_INVERSE_MAP,borderMode=cv2.BORDER_REPLICATE); a=look(p.get(l,'alpha'))[...,None]; pic=pic*(1-a)+look(mix.astype('f4'))
        if l=='dash':
            if have is not None or L.off:
                if have is None: have=display(cam_,None,(),0,L.most)
                e,m=have; pic=pic*(1-m[...,None])+e+sheen(cam_,L)*m[...,None]
            pic=softly(pic,L.back)
    if L.pulse is not None: pic=pulse(pic,cam_,p,L.pulse,L.slide)
    if L.over: pic=L.over(pic,cam_)
    pic=softly(pic,L.soft)
    return pic*L.dim
from stage import _disc
def lamps(gone,k=1.0):
    """The street lamps' light as it goes by: left and right in turn, one for each beat."""
    q=(gone/35.6)%1; b=lambda x:math.exp(-((((x+.5)%1)-.5)/.105)**2); return (.16+.66*b(q-.02))*k,(.14+.60*b(q-.52))*k
V=26.7/FPS      # metres in a picture's time: a lamp for each beat
def finish(pic,n,words=()):
    x=bloom(pic); g=grade(x,n); o=np.zeros((1080,1920,3),'f4'); o[138:942]=g.astype('f4')/255
    for w in words: w(o)
    return (np.clip(o,0,1)*255+.5).astype('u1')
