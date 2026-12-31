"""sound.py <cues.json> <out.wav> : the film's sound, made here from nothing: voices, a frame drum, the road. No instrument, no recitation."""
import sys, json, numpy as np, wave
from timeline import *
SR=48000; rng=np.random.default_rng(7); N=int((TOTAL/FPS+1.0)*SR); out=np.zeros((N,2),'f4'); wet=np.zeros((N,2),'f4')
cues=json.load(open(sys.argv[1])); sec=lambda name,fr=0:(START[name]+fr)/FPS
db=lambda x:10**(x/20)
def put(bus,x,t,g=1.0,pan=0.0):
    i=int(round(t*SR)); x=np.asarray(x,'f4')
    if x.ndim==1: a=(pan+1)*np.pi/4; x=np.stack([x*np.cos(a)*1.414,x*np.sin(a)*1.414],1)
    if i<0: x=x[-i:]; i=0
    n=min(len(x),N-i)
    if n>0: bus[i:i+n]+=x[:n]*g
def curve(points,n=N):
    """A value over the film from (second, value) points, smooth between them."""
    t=np.arange(0,n,480)/SR; p=np.array(points,'f8'); v=np.interp(t,p[:,0],p[:,1]); k=np.hanning(25); k/=k.sum(); v=np.convolve(np.pad(v,12,'edge'),k,'valid'); return np.interp(np.arange(n)/SR,t,v).astype('f4')
def band(x,lo,hi,soft=.35):
    """What's between two pitches, with soft edges."""
    X=np.fft.rfft(x,axis=0); f=np.fft.rfftfreq(len(x),1/SR); f[0]=1e-3; l=np.log2(f); s=lambda v:1/(1+np.exp(-v/soft*4)); m=s(l-np.log2(lo))*s(np.log2(hi)-l); return np.fft.irfft(X*(m if x.ndim==1 else m[:,None]),len(x),axis=0).astype('f4')
noise=lambda n,c=1:rng.standard_normal((n,c) if c>1 else n).astype('f4')
# ---- a hall to stand in
L=int(3.8*SR); ir=noise(L,2)*np.exp(-np.arange(L)/SR*1.75)[:,None].astype('f4'); ir=band(ir,170,5200); ir[:int(.018*SR)]=0; ir/=np.sqrt((ir**2).sum(0))
def hall(x):
    n=1<<int(np.ceil(np.log2(len(x)+L))); return np.fft.irfft(np.fft.rfft(x,n,axis=0)*np.fft.rfft(ir,n,axis=0),n,axis=0)[:len(x)].astype('f4')
# ---- voices
F={'ah':((740,90,1),(1180,110,.55),(2650,170,.22),(3400,220,.12)),'oo':((330,70,1),(780,90,.24),(2300,170,.03),(3200,220,.015))}
midi=lambda m:440*2**((m-69)/12)
def cycle(f0,v):
    n=2048; X=np.zeros(n//2+1,'c16')
    for h in range(1,min(n//2,int(7000/f0))):
        f=h*f0; a=sum(g/(1+((f-c)/b)**2) for c,b,g in F[v]); X[h]=(a+.004)*h**-.55*np.exp(1j*rng.uniform(0,2*np.pi))
    w=np.fft.irfft(X,n); return (w/np.sqrt((w**2).mean())).astype('f4')
def sing(notes,long,v='ah',v2=None,voices=6):
    """[notes] held for [long] seconds by some voices each; they go over to the vowel [v2]."""
    n=int((long+2.2)*SR); t=np.arange(n)/SR; o=np.zeros((n,2),'f4'); env=np.clip(t/1.1,0,1)**1.4*np.clip((long+2.1-t)/2.1,0,1)**1.5
    for m in notes:
        f=midi(m); a=cycle(f,v); b=cycle(f,v2) if v2 else None
        for k in range(voices):
            slow=np.interp(t,np.arange(0,long+4,.45),rng.normal(0,.0016,len(np.arange(0,long+4,.45)))); vib=.0030*np.clip((t-.8)/1.5,0,1)*np.sin(2*np.pi*(rng.uniform(4.6,5.6)*t+rng.uniform()))
            ph=np.cumsum(f*(1+rng.normal(0,.0022)+slow+vib))/SR+rng.uniform(); q=(ph%1)*2048; i=q.astype('i4'); r=(q-i).astype('f4'); j=(i+1)&2047
            s=a[i]*(1-r)+a[j]*r
            if b is not None: x=np.clip(t/long,0,1).astype('f4'); s=s*(1-x)+(b[i]*(1-r)+b[j]*r)*x
            p=rng.uniform(-.85,.85); g=(p+1)*np.pi/4; amp=(env*(1+.16*np.interp(t,np.arange(0,long+4,.7),rng.normal(0,1,len(np.arange(0,long+4,.7)))))).astype('f4')
            o[:,0]+=s*amp*np.cos(g); o[:,1]+=s*amp*np.sin(g)
    return o/np.sqrt(len(notes)*voices)*.12
CH={'Dm':(50,57,62,65,69),'Bb':(46,53,58,62,65),'F':(53,57,60,65,69),'C':(48,55,60,64,67),'Gm':(43,55,58,62,67),'A':(45,52,57,61,64),'D5':(38,50,57,62,69)}
# ---- the drum, the hit, the air
def env(n,d): return np.exp(-np.arange(n)/SR*d).astype('f4')
def dum(v=1.0):
    n=int(.55*SR); t=np.arange(n)/SR; f=64+34*np.exp(-t*38); p=2*np.pi*np.cumsum(f)/SR; x=np.sin(p)*env(n,8.5)+.42*np.sin(1.59*p+.3)*env(n,17)+.22*np.sin(2.14*p)*env(n,26)+band(noise(n),500,2600)*env(n,120)*.10
    return np.tanh(x*2.0)*np.clip(t/.0015,0,1)*.84*v
def tak(v=1.0,k=1.0):
    n=int(.20*SR); t=np.arange(n)/SR; x=sum(a*np.sin(2*np.pi*f*k*t+q)*env(n,d) for f,a,d,q in((338,.55,42,0),(541,.40,55,.6),(812,.26,70,1.4),(1190,.16,90,.2)))+band(noise(n),1800,6400)*env(n,85)*.21
    return x*np.clip(t/.0016,0,1)**1.5*v*.86
def shake(v=1.0):
    n=int(.09*SR); t=np.arange(n)/SR; return band(noise(n),5200,12500)*np.clip(t/.012,0,1)*env(n,48)*v*.45
def boom(v=1.0,low=33,long=2.8):
    n=int(long*SR); t=np.arange(n)/SR; p=2*np.pi*np.cumsum(low+62*np.exp(-t*11))/SR; x=np.sin(p)*env(n,1.9)+.30*np.sin(2*p)*env(n,4.2)+band(noise(n),40,420)*env(n,11)*.55+band(noise(n),900,4200)*env(n,34)*.10
    return np.tanh(x*2.3)*np.clip(t/.002,0,1)*.66*v
def swell(long=1.0,lo=350,hi=3600,v=1.0,back=.35):
    """Air that rises to its end and goes by."""
    n=int((long+back)*SR); m=int(long*SR); x=noise(n,2); o=np.zeros_like(x); K=9
    for k in range(K):
        c=lo*(hi/lo)**(k/(K-1)); w=np.exp(-((np.arange(n)/m)-(k+1)/K)**2/.028).astype('f4'); o+=band(x,c*.75,c*1.4)*w[:,None]
    e=np.where(np.arange(n)<m,(np.arange(n)/m)**2.6,np.exp(-(np.arange(n)-m)/SR*13)).astype('f4'); return o*e[:,None]*v*.55
def tick(v=1.0):
    n=int(.11*SR); t=np.arange(n)/SR; return (np.sin(2*np.pi*1480*t)*env(n,95)*.5+np.sin(2*np.pi*2230*t)*env(n,130)*.22+np.sin(2*np.pi*205*t)*env(n,52)*.75+band(noise(n),3000,9000)*env(n,260)*.25)*v*.5
def buzz(long=.42):
    n=int(long*SR); t=np.arange(n)/SR; x=np.sin(2*np.pi*158*t)+.55*np.sin(2*np.pi*316*t+.4)+.28*np.sin(2*np.pi*474*t+1); return np.tanh(x*1.4)*np.clip(t/.02,0,1)*np.clip((long-t)/.05,0,1)*(.82+.18*np.sin(2*np.pi*27*t))*.30
def passing(long=2.6,v=1.0,way=1):
    n=int(long*SR); t=np.linspace(-1,1,n); x=band(noise(n),110,1500)+.7*band(noise(n),60,300); near=1/(1+(t*3.4)**2)**1.2; lo=band(x,90,650); g=(np.clip(t*2.2*way,-.9,.9)+1)*np.pi/4; y=(lo*(t>0)*1.0+x*(t<=0)); m=np.clip(t*6+.5,0,1); y=x*(1-m)+lo*m*1.15; y=(y*near).astype('f4'); return np.stack([y*np.cos(g),y*np.sin(g)],1).astype('f4')*v
# ---------------------------------------------------------------- the road, all along
T=lambda name,fr=0:sec(name,fr); END=TOTAL/FPS
road=band(noise(N,2),45,420,.6)*.55+band(noise(N,2),400,2400,.6)*.10; breath=curve([(0,.8)]+[(t,.75+.35*rng.random()) for t in np.arange(1.5,END,1.7)]+[(END+1,.8)])
level=curve([(0,.0),(.8,.16),(T('open',200),.20),(T('title'),.12),(T('home',30),.34),(T('home',120),.42),(T('rail'),.30),(T('map',50),.40),(T('trip'),.34),(T('prayer'),.36),(T('prayer',60),.55),(T('quran',300),.50),(T('library'),.26),(T('steps'),.12),(T('end',0),.18),(T('end',120),.40),(END-1.2,.32),(END+.2,0),(END+1,0)])
out+=road*(level*breath)[:,None]*.30
for t,v,w in((.9,.55,1),(3.2,.42,-1),(5.0,.6,1),(7.1,.32,-1)): put(out,passing(3.0,v,w),t-1.5,.55)
for t,v,w in((T('end',60),.30,-1),(T('end',170),.34,1),(T('end',285),.22,-1)): put(out,passing(3.2,v,w),t-1.5,.5)
# ---------------------------------------------------------------- the voices
def chord(name,t,long,g=1.0,v='ah',v2=None,up=0,voices=6):
    x=sing([m+up for m in CH[name]],long,v,v2,voices); put(out,x,t,g*.42); put(wet,x,t,g*.62)
bar=BAR/FPS; o,t1,h,r_,m_,c_,tr,li,he,ti,st,en=(T(k) for k in('open','title','home','rail','map','call','trip','library','heart','titan','steps','end'))
chord('D5',o+1.6,3.4,.40,'oo'); chord('Bb',o+5.1,3.9,.62,'oo','ah')
chord('Dm',t1,2*bar-.2,1.15,'ah','oo')
for k,(c,g) in enumerate((('Bb',.62),('F',.66),('C',.70))): chord(c,h+k*bar,bar-.1,g,'oo','ah')
chord('Dm',h+3*bar,bar*.5+.1,.7,'oo'); chord('Bb',r_,bar,.62,'oo','ah'); chord('C',r_+bar,bar,.66,'oo','ah')
for k,(c,g) in enumerate((('Dm',.85),('Bb',.86),('F',.9))): chord(c,m_+k*bar,bar-.05,g,'ah')
chord('C',m_+3*bar,bar*.5,.7,'ah','oo'); chord('Dm',c_,bar,.30,'oo'); chord('Bb',c_+bar,bar,.52,'oo','ah')
chord('F',tr,bar,.62,'oo','ah'); chord('C',tr+bar,bar*.8,.50,'ah','oo')
chord('Bb',li,bar,.6,'oo','ah'); chord('F',li+bar,bar,.7,'oo','ah'); chord('C',he,bar,.76,'oo','ah'); chord('Dm',he+bar,bar-.3,.62,'ah','oo')
chord('Bb',ti,bar,1.05,'ah'); chord('F',ti+bar,bar,1.0,'ah'); chord('C',ti+2*bar,bar-.1,.95,'ah','oo')
for k,c in enumerate(('Dm','Bb','F','C','Dm','Bb','C')): chord(c,st+k*bar,bar-.1,.40+.02*k,'oo',voices=4)
chord('Bb',en,bar,.72,'oo','ah'); chord('C',en+bar,bar,.70,'ah','oo'); chord('D5',en+2*bar,2.1*bar,.80,'oo')
# ---------------------------------------------------------------- the drum: maqsum, eight steps a bar
step=bar/8
def beat(t,steps,g=1.0,shaker=0.0,full=True,till=None):
    for k in range(steps):
        x=t+k*step; s=k%8; hum=rng.normal(0,.004)
        if till is not None and x>till: break
        a='DT.TD.T.'[s] if full else 'D...D.T.'[s]
        if a=='D': put(out,dum(),x+hum*.5,g*(.62 if s==0 else .50)); put(wet,dum(),x,g*.055)
        if a=='T': y=tak(1,1+rng.normal(0,.012)); put(out,y,x+hum,g*(.30 if s in(1,3) else .36),.22); put(wet,y,x,g*.075,.2)
        if full and s==7: put(out,tak(.5,1.18),x+hum,g*.20,.3)
        if shaker:
            for q in(0,.5): put(out,shake(),x+q*step+rng.normal(0,.002),shaker*(.30 if q else .52)*(1.25 if s%2 else .9),-.35)
beat(h+bar,8*2+4,.60,.0,False); beat(r_,16,.85,.55); beat(m_,28,1.0,.7); beat(c_+bar*1.0,8,.62,.4); beat(tr,14,.8,.5)
beat(li,16,.85,.55); beat(he,16,.9,.6); beat(ti,24,1.12,.8); beat(st,56,.46,.42,False)
# ---------------------------------------------------------------- the hits and the air before them
for t,g in((t1,1.0),(h,.55),(m_,.62),(li,.40),(ti,.95),(en,.62),(en+2*bar,.40)): put(out,boom(),t,g*.62); put(wet,boom(),t,g*.12)
for t,l,g in((t1,1.9,1.0),(h,.9,.5),(r_,.7,.45),(m_,1.0,.6),(tr,.7,.42),(li,.9,.45),(he,.6,.35),(ti,1.5,.85),(st,.8,.42),(en,1.2,.5)): x=swell(l,v=g); put(out,x,t-l,.75); put(wet,x,t-l,.25)
# ---------------------------------------------------------------- what the pictures ask for
for c in cues:
    t=c['frame']/FPS; k=c['kind']; g=c.get('gain',1.0)
    if k=='tap': put(out,tick(),t,.42*g); put(wet,tick(),t,.05*g)
    elif k=='wake':
        n=int(2.4*SR); x=np.arange(n)/SR; p=2*np.pi*np.cumsum(55+38*np.clip(x/2,0,1)**1.5)/SR; y=(np.sin(p)+.5*np.sin(2*p)+.24*np.sin(3*p))*np.clip(x/1.6,0,1)**2*np.clip((2.4-x)/.4,0,1); put(out,y.astype('f4'),t,.17*g)
        z=band(noise(n,2),3800,9000)*(np.clip(x/1.4,0,1)**2*np.clip((2.4-x)/.9,0,1)*(.7+.3*np.sin(2*np.pi*7*x)))[:,None].astype('f4'); put(wet,z,t,.10*g)
    elif k=='glow': x=swell(.5,700,5200,.5,.5); put(out,x,t-.5,.30*g); put(wet,x,t-.5,.3*g)
    elif k=='buzz': put(out,buzz(),t,.55*g); put(out,buzz(),t+.58,.55*g)
    elif k=='whoosh': x=swell(c.get('long',.6),v=.6); put(out,x,t-c.get('long',.6),.6*g)
    elif k=='hit': put(out,boom(.8,40,1.6),t,.40*g); put(wet,boom(.8,40,1.6),t,.08*g)
    elif k=='turn': put(out,tak(.7,1.5),t,.20*g)
mix=out+hall(wet)*.55
quiet=curve([(0,1),(T('prayer')-.5,1),(T('prayer',30),.0),(T('library')-.6,.0),(T('library')-.1,1),(END+1,1)]); ring=curve([(0,1),(T('call',2),1),(T('call',16),.42),(T('call',86),.42),(T('call',110),.9),(T('call',150),1),(END+1,1)])
keep=out*0; keep+=road*(level*breath)[:,None]*.30          # the road alone goes on at the prayer's times and the recitation
for c in cues:
    if c['kind']=='tap' and T('prayer')<=c['frame']/FPS<T('library'): put(keep,tick(),c['frame']/FPS,.10)
mix=(mix*quiet[:,None]*ring[:,None])+keep*(1-quiet[:,None])*2.3
for c in cues:
    if c['kind']=='buzz': put(mix,buzz(),c['frame']/FPS,.28); put(mix,buzz(),c['frame']/FPS+.58,.28)
def tilt(x):
    """A little less of the deepest, a little more of what a phone's small speaker can say."""
    X=np.fft.rfft(x,axis=0); f=np.fft.rfftfreq(len(x),1/SR); l=np.log2(np.maximum(f,1)); g=-3.2/(1+np.exp((l-np.log2(125))*5))+2.4*np.exp(-((l-np.log2(1500))/1.3)**2); return np.fft.irfft(X*(10**(g/20))[:,None],len(x),axis=0).astype('f4')
mix=tilt(band(mix,30,17000,.2)); fade=curve([(0,0),(.35,1),(END-1.6,1),(END,0),(END+1,0)]); mix*=fade[:,None]
# ---- even it out a little, and never too loud
def glue(x,th=.22,ratio=2.4):
    e=np.sqrt(band((x**2).mean(1),.01,6,.3).clip(1e-9)); g=np.where(e>th,(e/th)**(1/ratio-1),1).astype('f4'); return x*g[:,None]
mix=glue(mix/np.sqrt((mix**2).mean())*.12); mix=np.tanh(mix*1.05)/1.05; mix*=.89/np.abs(mix).max()
with wave.open(sys.argv[2],'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((mix[:int(END*SR)]*32767+rng.uniform(-.5,.5,(int(END*SR),2))).astype('<i2').tobytes())
print('sound',END,'s','peak',float(np.abs(mix).max()),'rms',float(np.sqrt((mix**2).mean())))
