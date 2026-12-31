"""The film's stage: a drawn cabin whose lights and camera move, with the filmed screens on its display."""
import os; os.environ.setdefault('OMP_NUM_THREADS','1')
import json, math, functools, numpy as np, cv2
from where import folder
cv2.setNumThreads(1)
F=folder(); W,H=1920,804; FPS=30
lerp=lambda a,b,t:a+(b-a)*t
def ease(t): t=min(1,max(0,t)); return t*t*(3-2*t)
def ease5(t): t=min(1,max(0,t)); return t*t*t*(t*(6*t-15)+10)
def out(t): t=min(1,max(0,t)); return 1-(1-t)**3
def span(f,a,b): return min(1,max(0,(f-a)/(b-a)))
def srgb(h): h=h.lstrip('#'); c=np.array([int(h[i:i+2],16)/255 for i in(0,2,4)],'f4'); return np.where(c<=.04045,c/12.92,((c+.055)/1.055)**2.4).astype('f4')
LIN=np.array([(v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4) for v in np.arange(256)/255],'f4')
def linear(u8): return LIN[u8]
# ---------------------------------------------------------------- the display's own shape, with its dark rim
WIDE,HIGH=.452,.452*1196/3072; RIM=.0050
TW,TH=3072,1196; PAD=round(RIM/WIDE*TW)
def _bez(p,n=40): return [tuple(sum(c*q[i] for c,q in zip(((1-t)**3,3*(1-t)**2*t,3*(1-t)*t*t,t**3),p)) for i in(0,1)) for t in(j/n for j in range(n))]
def outline(w,h):
    r=.035*h; p=_bez(((0,r),(0,r*.4),(r*.4,0),(r,0)))+[(w*.62,0)]
    p+=_bez(((w*.62,0),(w*.80,0),(w*.90,h*.028),(w*.955,h*.062)))+_bez(((w*.955,h*.062),(w*.985,h*.085),(w*.999,h*.15),(w*.9995,h*.30)))
    p+=_bez(((w*.9995,h*.30),(w,h*.60),(w*.993,h*.80),(w*.985,h*.90)))+_bez(((w*.985,h*.90),(w*.978,h*.965),(w*.968,h),(w*.950,h)))
    return p+[(r,h)]+_bez(((r,h),(r*.4,h),(0,h-r*.4),(0,h-r)))
@functools.lru_cache(None)
def screen_masks():
    """Where the glass is lit and where its rim is, in the canvas of the picture with the rim around it."""
    w,h=TW+2*PAD,TH+2*PAD; m=np.zeros((h,w),'u1'); cv2.fillPoly(m,[np.round((np.array(outline(TW,TH))+PAD)*16).astype('i4')],255,cv2.LINE_AA,4)
    k=cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*(PAD-3)+1,)*2); rim=cv2.GaussianBlur(cv2.dilate(m,k),(0,0),1.0); edge=cv2.GaussianBlur(cv2.subtract(cv2.dilate(m,k),cv2.erode(cv2.dilate(m,k),np.ones((5,5),'u1'))),(0,0),1.2); return m,rim,edge
# ---------------------------------------------------------------- cameras
def look_at(p,q,roll=0):
    p,q=np.array(p,'f8'),np.array(q,'f8'); z=p-q; z/=np.linalg.norm(z); x=np.cross((0,0,1),z); x/=np.linalg.norm(x); y=np.cross(z,x); a=math.radians(roll); x,y=x*math.cos(a)+y*math.sin(a),y*math.cos(a)-x*math.sin(a); R=np.stack([x,y,z]); return np.vstack([np.hstack([R,(-R@p)[:,None]]),[0,0,0,1]])
class Cam:
    """[p] looks at [q] through a lens of [lens] mm; [shift] moves the picture by parts of its width."""
    def __init__(s,p,q,lens,roll=0,focus=None,stop=2.0,shift=(0,0)): s.view=look_at(p,q,roll); s.f=lens/36*W; s.c=(W/2+shift[0]*W,H/2+shift[1]*W); s.lens=lens; s.focus=focus; s.stop=stop; s.pos=np.array(p,'f8')
    def project(s,P):
        v=(s.view[:3,:3]@np.asarray(P,'f8').T).T+s.view[:3,3]; d=-v[:,2]; return np.stack([s.c[0]+s.f*v[:,0]/d,s.c[1]-s.f*v[:,1]/d],1),d
def between(a,b,t):
    """The camera's way from [a] to [b], each (from, to, lens, focus, stop, roll)."""
    m=lambda i,d=0:lerp(np.array(a.get(i,d),'f8'),np.array(b.get(i,d),'f8'),t); return Cam(m('from'),m('to'),float(m('lens')),float(m('roll')),None if a.get('focus') is None else float(m('focus')),float(m('stop',2.0)),tuple(m('shift',(0,0))))
# ---------------------------------------------------------------- the cabin
class Plate:
    """The cabin from one place, each light by itself. Seen from elsewhere, each of its layers stands on an upright plane [AWAY] metres ahead."""
    AWAY={'dash':.60,'wheel':.265}
    def __init__(s,name,folder='plate'):
        s.dir=f'{F}{folder}/{name}'; s.j=json.load(open(s.dir+'.json')); s.layers=[l for l in('dash','wheel') if os.path.exists(f'{s.dir}_{l}_alpha.npy')]; s.kept={}; a=np.load(f'{s.dir}_dash_alpha.npy',mmap_mode='r'); s.h,s.w=a.shape; s.view=np.array(s.j['view']); s.f=s.j['f']*s.w/s.j['w']; s.phone=np.array(s.j['phone']); s.away=dict(s.AWAY)
        if name=='both': s.away['wheel']=.372
        if name=='plug': s.away['wheel']=.358
    def get(s,l,k):
        if (l,k) not in s.kept: p=f'{s.dir}_{l}_{k}.npy'; s.kept[l,k]=np.load(p).astype('f4') if os.path.exists(p) else None
        return s.kept[l,k]
    def seen(s,l,cam,off=None):
        """From the picture's spots to the plate's."""
        y=s.away[l]; P=np.array([(x,y,z) for x,z in((-.5,.7),(.5,.7),(.5,1.3),(-.5,1.3))]); q,_=cam.project(P if off is None else P+off); v=(s.view[:3,:3]@P.T).T+s.view[:3,3]; d=-v[:,2]; r=np.stack([s.w/2+s.f*v[:,0]/d-.5,s.h/2-s.f*v[:,1]/d-.5],1); return cv2.getPerspectiveTransform(q.astype('f4'),r.astype('f4'))
# ---------------------------------------------------------------- a picture on a flat thing in the cabin
def warp(tex,mask,corners,cam,pad,grow=2):
    """[tex] on the spots [corners] of the cabin; the canvas has [pad] around the picture itself. Twice as fine, then made smaller."""
    p,d=cam.project(corners); h,w=tex.shape[:2]; q=np.array([(pad,pad),(w-pad,pad),(w-pad,h-pad),(pad,h-pad)],'f4'); M=cv2.getPerspectiveTransform(q,(p*grow).astype('f4')); size=(W*grow,H*grow)
    ground=np.linalg.norm(p[1]-p[0])*grow/(w-2*pad); src=tex
    if ground<.62: k=max(ground/.8,.25); src=cv2.resize(tex,None,fx=k,fy=k,interpolation=cv2.INTER_AREA); m2=cv2.resize(mask,(src.shape[1],src.shape[0]),interpolation=cv2.INTER_AREA); M=M@np.diag([w/src.shape[1],h/src.shape[0],1.0])
    else: m2=mask
    a=cv2.warpPerspective(src,M,size,flags=cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE); b=cv2.warpPerspective(m2,M,size,flags=cv2.INTER_LINEAR,borderValue=0)
    return cv2.resize(a,(W,H),interpolation=cv2.INTER_AREA),cv2.resize(b,(W,H),interpolation=cv2.INTER_AREA)
def depth_on(corners,cam):
    """How far each spot of the picture is on the plane of [corners]."""
    P=np.asarray(corners,'f8'); n=np.cross(P[1]-P[0],P[3]-P[0]); n/=np.linalg.norm(n); R=cam.view[:3,:3]; nc=R@n; p0=(R@P[0])+cam.view[:3,3]; x,y=np.meshgrid((np.arange(0,W,8)-cam.c[0])/cam.f,-(np.arange(0,H,8)-cam.c[1])/cam.f); den=nc[0]*x+nc[1]*y-nc[2]; t=(nc@p0)/np.where(abs(den)<1e-6,1e-6,den); return cv2.resize(np.clip(t,.02,9).astype('f4'),(W,H),interpolation=cv2.INTER_LINEAR)
def coc(d,cam): f=cam.lens/1000; s=cam.focus; return np.abs(d-s)/d*f*f/(cam.stop*(s-f))/.036*W/2      # the blur's radius, in pixels
def disc(r):
    n=int(math.ceil(r))*2+1; y,x=np.mgrid[:n,:n]-n//2; k=np.clip(r+.5-np.hypot(x,y),0,1).astype('f4'); return k/k.sum()
@functools.lru_cache(None)
def _disc(r): return disc(r)
def defocus(img,alpha,r,most=22):
    """[img] (light, not yet times [alpha]) out of focus by the radius [r] at each spot."""
    top=float(r[alpha>.02].max()) if (alpha>.02).any() else 0
    if top<.7: return img*alpha[...,None],alpha
    levels=[0,1.2,2.4,4.2,7,11,16,most]; levels=[l for l in levels if l<=top*1.05]+[min(top*1.05,most)]; pm=np.dstack([img*alpha[...,None],alpha]); outp=np.zeros_like(pm); r=np.minimum(r,levels[-1]-1e-3); weight=0
    for i,l in enumerate(levels):
        lo=levels[i-1] if i else -1; hi=levels[i+1] if i+1<len(levels) else 1e9; w=np.where(r<l,(r-lo)/max(l-lo,1e-3),(hi-r)/max(hi-l,1e-3)); w=np.clip(w,0,1).astype('f4')
        if w.max()<=0: continue
        if l<=.01: b=pm
        elif l<9: b=cv2.filter2D(pm,-1,_disc(round(l,2)),borderType=cv2.BORDER_REPLICATE)
        else: s=cv2.resize(pm,(W//2,H//2),interpolation=cv2.INTER_AREA); b=cv2.resize(cv2.filter2D(s,-1,_disc(round(l/2,2)),borderType=cv2.BORDER_REPLICATE),(W,H),interpolation=cv2.INTER_LINEAR)
        outp+=b*w[...,None]; weight=weight+w
    outp/=np.maximum(weight,1e-3)[...,None]; return outp[...,:3],outp[...,3]
# ---------------------------------------------------------------- the city outside, all out of focus
@functools.lru_cache(None)
def spot(r,sx,sy):
    """A light out of focus: a disc a little brighter at its rim, [sx], [sy] quarters of a pixel aside."""
    n=int(math.ceil(r))+2; y,x=np.mgrid[-n:n+1,-n:n+1].astype('f4'); d=np.hypot(x-sx/4,y-sy/4); a=np.clip(r+.8-d,0,1.6)/1.6; return (a*(.80+.42*np.clip(d/r,0,1)**4)).astype('f4')
class City:
    """Lamps, windows and cars along a road at night; [s] metres of it are behind us."""
    def __init__(s,seed=3):
        R=np.random.default_rng(seed); s.win=[]
        for k in range(150):
            side=R.choice((-1,1)); y=R.uniform(70,620); x=side*(17+R.random()**1.4*150); hh=R.uniform(10,70)*(1 if y>150 else .55); ww=R.uniform(8,22)
            for q in range(int(ww*hh/62)+1): s.win.append((x+R.uniform(0,ww),y,R.uniform(2.5,hh),R.random(),R.uniform(.25,1.0)))
        s.win=np.array(s.win); s.cars=[(R.choice((-5.4,-8.9)),R.uniform(20,900),R.uniform(.8,1.25)) for _ in range(26)]; s.ahead=[(R.choice((.1,3.7,7.2)),R.uniform(22,120),R.uniform(-.8,.8)) for _ in range(7)]
    WARM,COLD,LAMP,HEAD,TAIL=srgb('#ffcf96'),srgb('#a9c8ff'),srgb('#ffa552'),srgb('#fff0da'),srgb('#ff2a1c')
    def sky(s,cam,day=0.0,dusk=0.0):
        """The sky's light from the horizon up."""
        p,_=cam.project(np.array([cam.pos+cam.view[2,:3]*-1e4*np.array([1,1,0])+np.array([0,0,-cam.pos[2]])])); hz=p[0][1]; t=((hz-np.arange(H))/H).astype('f4')[:,None]
        up=np.clip(t/.9,0,1); g=lambda a,b,c,k=.16:(srgb(a)*np.exp(-np.clip(t,0,9)/k)+srgb(b)*(1-np.exp(-np.clip(t,0,9)/k)))*(1-up)+srgb(c)*up
        n=g('#8a3b45','#38204a','#0c0c22',.13)*.62; dd=g('#dfe7f0','#a9c6e8','#5e93d2',.22)*1.15; ds=g('#ff9a52','#b9566a','#3a2a66',.14)*1.05
        v=n*(1-day)*(1-dusk)+dd*day*(1-dusk)+ds*dusk; below=np.clip(-t*9,0,1); ground=(np.array([.014,.012,.016],'f4')*(1-day)+np.array([.20,.20,.21],'f4')*day)*(1-dusk)+np.array([.07,.045,.045],'f4')*dusk; glow=np.exp(np.clip(t,-9,0)/.05)*.35
        v=np.where(t<0,v*0+ground+v[0:1]*0,v); line=int(np.clip(hz,1,H-1)); v[line:]+= (v[line-1]*glow[line:]); f=cam.lens/1000; foc=cam.focus or 1.0; r=max(2.0,f*f/(cam.stop*(foc-f))/.036*W/2); v=cv2.GaussianBlur(v.astype('f4')[:,None,:],(1,0) if False else (1,2*int(r*2)+1),0.1,sigmaY=r*.75,borderType=cv2.BORDER_REPLICATE).reshape(H,3); s.horizon=hz; return np.repeat(v[:,None,:],W,1).astype('f4')
    def draw(s,cam,gone=0.0,t=0.0,day=0.0,dusk=0.0,power=1.0,traffic=1.0,focus=None):
        pic=s.sky(cam,day,dusk); f=cam.lens/1000; foc=focus or cam.focus or 1.0; r=max(2.0,f*f/(cam.stop*(foc-f))/.036*W/2); area=r*r; night=(1-day)*power
        if day+dusk>0: pic=s.blocks(pic,cam,gone,day,dusk)
        back=np.zeros((H//4,W//4,3),'f4'); hz=s.horizon
        def mirror(P,c,p,k):
            P=np.array(P,'f8')*np.array([1,1,-1]); xy,d=cam.project(P)
            for (x,y),dd,cc,pp in zip(xy,d,c,p):
                if dd<2 or not(-40<x<W+40 and hz-4<y<H+80) or pp<.02: continue
                w=max(1,int(r/4)); X,Y=int(math.floor(x/4)),int(math.floor(min(y,H-1)/4))
                if X+w+1<=0 or Y+2<=0: continue          # a slice that ends below nought would be the whole row
                back[max(0,Y-1):Y+2,max(0,X-w):X+w+1]+=cc*(pp*k)
        def put(P,c,p,k=1.0,minr=None,wet=.0):
            if wet: mirror(P,c,p,k*wet)
            xy,d=cam.project(P); rr=r if minr is None else max(r,minr)
            for (x,y),dd,cc,pp in zip(xy,d,c,p):
                if dd<1.5 or x<-60 or x>W+60 or y<-60 or y>H+60 or pp<.004: continue
                ix,iy=int(math.floor(x)),int(math.floor(y)); g=spot(round(rr*2)/2,int((x-ix)*4),int((y-iy)*4)); n=g.shape[0]//2; x0,y0=ix-n,iy-n; a,b=max(0,-x0),max(0,-y0); e,q=min(g.shape[1],W-x0),min(g.shape[0],H-y0)
                if e>a and q>b: pic[y0+b:y0+q,x0+a:x0+e]+=g[b:q,a:e,None]*cc*(pp*k)
        z=0.0; k=300/area
        if night>.01:
            w=s.win.copy(); y=(w[:,1]-gone*.55-60)%560+60; P=np.stack([w[:,0],y,w[:,2]],1); tw=.86+.14*np.sin(t*1.7*(.5+w[:,3])+w[:,3]*40); fade=np.clip((y-60)/40,0,1)*np.clip((620-y)/90,0,1); col=np.where(w[:,3:4]<.74,s.WARM,s.COLD); put(P,col,w[:,4]*tw*fade*.30*night,min(k,1.6)*.9)
            gap=17.8; L=[];C=[];B=[]          # a lamp for each beat, left and right in turn, each side's own ones two beats apart
            for i in range(13):
                for side in(-1,1):
                    y=(i*2*gap+(gap if side>0 else 0)-gone)%(26*gap); L.append((side*(7.6+.6*(side>0)),y+1.2,7.6)); C.append(s.LAMP); B.append(3.0*np.clip((26*gap-y)/80,0,1)*min(1.0,(34/max(y,9))**1.15))
            put(np.array(L),C,np.array(B)*night,min(k,1.6),wet=.5*max(0,1-day)**2)
        P=[];C=[];B=[]
        for x,y,v in s.cars:
            q=(y-gone-t*16*v)%900+3
            if q<240:
                for dx in(-.72,.72): P.append((x+dx,q,.72)); C.append(s.HEAD); B.append(min(4.5,150/max(q,14))*traffic*(night+.18*day)*np.clip((240-q)/60,0,1))
        for x,y,v in s.ahead:
            q=y+v*t+4*math.sin(t*.3+y)
            for dx in(-.72,.72): P.append((x+dx,q,.86)); C.append(s.TAIL); B.append(min(1.5,34/q)*traffic*(night+.25*day))
        if P: put(np.array(P),C,np.array(B),min(k,1.6),wet=.42*max(0,1-day)**2)
        if back.max()>0:
            b=cv2.GaussianBlur(back,(0,0),sigmaX=max(1.2,r/7),sigmaY=16); b=.55*b*6+.45*cv2.GaussianBlur(back,(0,0),sigmaX=max(1.6,r/5),sigmaY=5)*3; b=cv2.resize(b,(W,H),interpolation=cv2.INTER_LINEAR); fall=np.clip((np.arange(H)-hz)/max(8,r*2),0,1)[:,None,None]; pic=pic+b*fall.astype('f4')
        return pic
    def blocks(s,pic,cam,gone,day,dusk):
        """By day the houses themselves, soft."""
        g=cv2.resize(pic,(W//4,H//4),interpolation=cv2.INTER_AREA); R=np.random.default_rng(11); it=[]
        for k in range(70): side=R.choice((-1,1)); it.append(((R.uniform(60,600)-60-gone*.55)%540+60,side*(16+R.random()**1.3*120),R.uniform(9,60),R.uniform(10,26),R.uniform(.55,1.1),R.random()))
        for y,x,hh,ww,b,q in sorted(it,reverse=True):
            xy,_=cam.project(np.array([(x,y,0),(x+ww,y,hh if y>150 else hh*.5)])); (x0,y0),(x1,y1)=xy/4
            if x1<-20 or x0>W/4+20: continue
            c=(np.array([.42,.40,.38] if q<.5 else [.34,.39,.46],'f4')*b*day+np.array([.10,.055,.075],'f4')*b*dusk)*1.0; haze=np.clip((y-60)/620,0,.85); c=c*(1-haze)+np.array([.62,.68,.76],'f4')*haze*day+np.array([.55,.22,.15],'f4')*haze*dusk
            cv2.rectangle(g,(int(x0),int(y1)),(int(x1),int(y0)),tuple(float(v) for v in c),-1)
        g=cv2.GaussianBlur(g,(0,0),5.0); g=cv2.resize(g,(W,H),interpolation=cv2.INTER_CUBIC); m=min(1.0,day+dusk); return pic*(1-m)+g*m
# ---------------------------------------------------------------- from light to a picture
def tone(x):
    x=np.maximum(0,x); y=(x*(2.51*x+.03))/(x*(2.43*x+.59)+.14); return np.clip(y,0,1)
def _untone():
    """The light that a screen's colour needs to look like itself in the finished picture."""
    x=np.concatenate([np.linspace(0,1,4000),np.linspace(1,12,4000)[1:]]); return np.interp(LIN*.955,tone(x*1.02),x).astype('f4')
GLOW=_untone()
yy,xx=np.mgrid[:H,:W].astype('f4'); VIGN=(1-.34*np.clip(((xx-W/2)/(W*.60))**2+((yy-H/2)/(H*.78))**2,0,1.5)**1.5)[...,None]; _g=np.random.default_rng(5); GRAIN=[cv2.GaussianBlur(_g.standard_normal((H+64,W+64)).astype('f4'),(0,0),.75) for _ in range(5)]
def bloom(x,k=.10,knee=.95):
    s=cv2.resize(x,(W//4,H//4),interpolation=cv2.INTER_AREA); l=s.max(2,keepdims=True); k=k/(1+7*float(np.clip((l-knee)*2,0,1).mean())); s=s*np.clip((l-knee)/np.maximum(l,1e-3),0,1); b=sum(g*cv2.GaussianBlur(s,(0,0),r) for r,g in((3,.5),(9,.32),(26,.22))); st=cv2.GaussianBlur(s,(0,0),sigmaX=42,sigmaY=.9)*.30; return x+cv2.resize(b+st*np.array([.8,.9,1.2],'f4'),(W,H),interpolation=cv2.INTER_LINEAR)*k*3.2
def grade(x,n,warm=0.0):
    """Light to a finished picture, 8 bits."""
    y=tone(x*VIGN*1.02)**(1/2.2); y=y+ (np.array([.006,.0,.012],'f4'))*(1-y)**3; g=GRAIN[n%5]; a,b=(n*37)%64,(n*53)%64; l=y.mean(2,keepdims=True); y=y+g[a:a+H,b:b+W,None]*.0125*(1.25-l); return (np.clip(y,0,1)*255+.5).astype('u1')
