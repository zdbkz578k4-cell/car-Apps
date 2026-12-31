"""scenes.py : the film, scene by scene. Each gives the picture of light and the words at its f-th picture."""
from take import *
cap=lambda *items:(lambda f:(lambda o:W_.caption(o,f,items)))
def shade(o,m,cx,cy,k):
    """The picture a little darker behind the words, without an edge."""
    if k<=.01: return
    h,w=138//2,1920//8; g=np.zeros((1080//8,1920//8),'f4'); hh,ww=m.shape[0]//8,m.shape[1]//8; y0,x0=int(cy/8-hh/2),int(cx/8-ww/2); ya,xa=max(0,y0),max(0,x0); r=cv2.resize(m,(ww,hh),interpolation=cv2.INTER_AREA); r=r[ya-y0:,xa-x0:]; r=r[:g.shape[0]-ya,:g.shape[1]-xa]; g[ya:ya+r.shape[0],xa:xa+r.shape[1]]=r
    s=max(5,m.shape[0]/30); g=cv2.GaussianBlur(g,(0,0),sigmaX=s*1.6,sigmaY=s); g=np.clip(g/max(g.max(),1e-3)*1.5,0,1); g=cv2.resize(g,(1920,1080),interpolation=cv2.INTER_CUBIC); o*=(1-k*np.clip(g,0,1))[...,None]
def word(f,a,b,text,size,cx=960,cy=540,kind='bold',color=(1,1,1),grow=.05,top=1.0,dark=.0):
    """Big words in the picture itself: they come out of a blur and go on growing a little."""
    if not a<=f<b: return lambda o:None
    i=out((f-a)/18); o_=ease((b-f)/12); m=W_.line(text,size,kind)
    def draw(o): shade(o,m,cx,cy,dark*i*o_); W_.lay(o,m,cx,cy,color,i*o_*top,.97+grow*(f-a)/max(1,b-a),(1-i)*12+(1-o_)*5)
    return draw
def note(f,a,b,text,x=None,y=104,size=25): return lambda o:W_.note(o,text,ease((f-a)/12)*ease((b-f)/9)*(a<=f<b),size,x,y)
def tex(name,i,cut='',lit=True):
    t=ui(name+cut,i); q=touches(name) if lit else []
    if name=='titanium' and 130<=i<136: k=ease((i-129)/6); t=cv2.addWeighted(ui(name+cut,129),1-k,ui(name+cut,max(i,131)),k,0)          # to the day's colours, softly
    if cut: x,y,z=CUT[cut]; return finger(t,q,i,z,x*2,y*2)
    return finger(t,q,i)
def close(name,i,cut='_gauge'): return ((tex(name,i,cut),CUT[cut]),)
AT={'home':60,'rail':4,'map':14,'call':350,'trip':10,'quran':0,'library':2,'heart':12,'titan':6}      # which filmed picture is a scene's first
note_map='الخريطة هنا مرسومة للتوضيح'
# ---------------------------------------------------------------- 1. the same road, the same phone, another screen
pose=lambda p,q,lens,focus,stop=2.0,roll=0:{'from':p,'to':q,'lens':lens,'focus':focus,'stop':stop,'roll':roll}
PASS=((27,.9),(96,.62),(150,.9),(213,.45))       # those who come by, and how near
def by(f): return sum(g*(math.exp(-((f-c)/9.0)**2) if f<c else math.exp(-((f-c)/5.0)**2)) for c,g in PASS)
def s_open(f):
    glance=by(f)
    if f<118:
        c=path(f,[(-20,pose((-.012,-.622,1.250),(.004,.55,1.071),30.4,1.13)),(150,pose((.03,-.50,1.205),(.035,.52,1.045),31,1.02))],lambda t:t)
        L=Look(plate='drive',tex=None,fill=.55,strip=0,left=.10,right=.20,cars=1.9*glance,gone=6.0,t=f/30+3,phone=0,city=1.0,dim=ease((f+4)/26)); L.day=0
        return shoot(c,L),[word(f,30,108,'الطريق هو الطريق',92,cy=430,dark=.45)]
    if f<196:
        g=f-118; on_=out(span(g,20,34)); c=path(g,[(-6,pcam(1450,1040,.400,16,5,38,2.4,1.5,focus=.40)),(90,pcam(1420,1000,.345,9,3,38,2.4,0,focus=.345))],lambda t:t)
        t=paper(ui('phone',max(0,g-20)))
        L=Look(plate='near',tex=None,fill=.7,strip=0,left=.16+.5*glance,right=.22,phone=1.15*on_,gone=6.0,t=f/30+3); L.over=lambda pic,cm:handset(pic,cm,t,on_)
        return shoot(c,L),[word(f,140,194,'والهاتف هو هاتفك',92,cx=1330,cy=520,dark=.35)]
    g=f-196; i=max(0,g-14); wake=ease(span(g,12,26)); c=path(g,[(-6,pose((.03,-.40,1.150),(.055,.50,1.028),35,.92)),(100,pose((.06,-.235,1.100),(.075,.50,1.018),37,.745))],ease5)
    L=Look(plate='drive',tex=ui('start',i) if g>=12 else None,power=wake*(1+.25*math.exp(-((g-40)/14)**2)),fill=.6,strip=1.1*out(span(g,22,52)),left=.16,right=.22,cars=1.2*glance,gone=6.0,t=f/30+3,city=1-.62*ease(span(f,216,240)))
    return shoot(c,L),[word(f,226,277,'والشاشة شيء آخر',92,cy=262,dark=.40)]
# ---------------------------------------------------------------- a phone standing in the cabin
PH_W,PH_H=1079,2258
@functools.lru_cache(1)
def handset_masks():
    m=18; w,h=PH_W+2*m,PH_H+2*m; body=np.zeros((h,w),'u1'); r=132
    def rounded(img,x0,y0,x1,y1,r,v): cv2.rectangle(img,(x0+r,y0),(x1-r,y1),v,-1); cv2.rectangle(img,(x0,y0+r),(x1,y1-r),v,-1); [cv2.circle(img,p,r,v,-1,cv2.LINE_AA) for p in((x0+r,y0+r),(x1-r,y0+r),(x0+r,y1-r),(x1-r,y1-r))]
    rounded(body,2,2,w-3,h-3,r,255); glass=np.zeros_like(body); rounded(glass,m,m,w-m-1,h-m-1,r-14,255); rim=cv2.subtract(body,cv2.erode(body,np.ones((9,9),'u1'))); cv2.circle(glass,(w//2,m+52),19,0,-1,cv2.LINE_AA); return m,glass,body,rim
def handset(pic,cm,t,power=1.0,plate_='both'):
    """The phone's own page on the phone that stands there."""
    m,glass,body,rim=handset_masks(); q=plate(plate_).phone; big=cv2.copyMakeBorder(t,m,m,m,m,cv2.BORDER_REPLICATE); a,k=warp(big,np.dstack([glass,body,rim]),q,cm,m); k=k.astype('f4')/255
    light=GLOW[a]*k[...,:1]*power*.92+k[...,2:3]*np.array([.12,.125,.14],'f4')*(.5+.5*power)+.002; r=coc(depth_on(q,cm),cm); e,al=defocus(light,k[...,1],r); return pic*(1-al[...,None])+e+0
def pcam(x,y,dist,az=0,el=0,lens=36,stop=9.0,roll=0,focus=None):
    """Like cam, before the phone's own page (its top line is the first 100)."""
    q=plate('both').phone; X,Y=unit(q[1]-q[0]),unit(q[0]-q[3]); N=np.cross(X,Y); t=q[0]+(q[1]-q[0])*(x/PH_W)+(q[3]-q[0])*(y/PH_H); a,e=math.radians(az),math.radians(el); d=N*math.cos(a)*math.cos(e)+X*math.sin(a)*math.cos(e)+Y*math.sin(e); return {'from':t+d*dist,'to':t,'lens':lens,'focus':focus or dist,'stop':stop,'roll':roll}
def paper(t,clock='6:12'):
    """The page under the phone's own top line."""
    o=np.empty((PH_H,PH_W,3),'u1'); o[:]=t[4,6]; h=min(PH_H-100,t.shape[0]); o[100:100+h]=t[:h]; z=o.astype('f4')/255; ink=(1,1,1) if t[4,6].mean()<128 else (.1,.1,.12); W_.lay(z,W_.line(clock,40,'medium'),130,58,ink,.92); cv2.rectangle(z,(PH_W-150,40),(PH_W-96,68),ink,3); cv2.rectangle(z,(PH_W-144,46),(PH_W-112,62),ink,-1); cv2.rectangle(z,(PH_W-94,48),(PH_W-90,60),ink,-1); return (z*255).astype('u1')
# ---------------------------------------------------------------- 2. its name
def s_title(f):
    gone=6+V*70*ease(span(f,0,160))*1.4; l,r=lamps(gone,.6); c=path(f,[(-10,cam(768,262,.62,0,-5,34,1.4,focus=.24)),(170,cam(768,266,.52,-3,-5,34,1.4,focus=.24))],lambda t:t)
    L=Look(tex=ui('start',94+f//2),fill=.8,left=l,right=r,gone=gone,t=f/30,soft=46,most=22,dim=.42*(.35+.65*ease(span(f,0,26))))
    line_=out(span(f,14,58))*ease((154-f)/14)
    def rule(o):
        if line_<=.01: return
        w=int(620*line_); x=np.linspace(-1,1,2*w,dtype='f4'); g=np.exp(-(x*2.0)**2)[None,:,None]*np.array([[[.0]],[[.5]],[[1]],[[.5]],[[.0]]],'f4').reshape(5,1,1); o[646:651,960-w:960+w]+=g*np.array([1.0,.50,.30],'f4')*line_
    return shoot(c,L),[word(f,8,156,'دروب',250,cy=470,grow=.07),rule,word(f,44,156,'واجهة كاملة لشاشة سيارتك، من هاتفك',56,cy=722,kind='medium',grow=.02)]
# ---------------------------------------------------------------- 3. home
def s_home(f):
    i=AT['home']+f; v=ease(span(f,30,150)); gone=8+V*(max(0,f-20)*v*.95); l,r=lamps(gone,.4+.6*v)
    c=path(f,[(-12,cam(470,262,.150,-26,9,34,2.4,-2)),(96,cam(440,250,.172,-12,5,34,2.4)),(196,cam(752,234,.545,-5,-5,35,2.8)),(300,cam(790,237,.515,5,-6,35,2.8))])
    L=Look(plate='front',tex=tex('start',i,lit=False),parts=((ui('start_gauge',i),CUT['_gauge']),) if f<176 else (),left=l,right=r,gone=gone,t=f/30)
    return shoot(c,L),[cap((22,122,'السرعة في الوسط'),(140,270,'وكل ما تحتاجه حولها'))(f)]
# ---------------------------------------------------------------- 4. the rail
def s_rail(f):
    i=AT['rail']+f; gone=80+V*f; l,r=lamps(gone); c=path(f,[(-10,cam(330,290,.505,-46,-2,34,3.2,focus=.420)),(172,cam(400,290,.505,-36,-2,34,3.2,focus=.435))],lambda t:t)
    return shoot(c,Look(plate='rail',tex=tex('rail',i),left=l,right=r,gone=gone,t=f/30)),[cap((8,78,'سبعة أزرار كبيرة'),(84,156,'في المكان نفسه دائمًا'))(f)]
# ---------------------------------------------------------------- 5. the map
def s_map(f):
    i=AT['map']+f; gone=160+V*f; l,r=lamps(gone); c=path(f,[(-10,cam(1170,310,.350,17,5,35,2.4,1.2)),(18,cam(1165,310,.335,15,5,35,2.4,1)),(74,cam(760,237,.535,3,-5,35,2.8)),(172,cam(730,245,.495,-7,-5,35,2.6)),(292,cam(775,239,.520,6,-6,35,2.6))])
    return shoot(c,Look(tex=tex('map',i),left=l,right=r,gone=gone,t=f/30)),[cap((6,64,'المس الخريطة…'),(68,156,'فتملأ الشاشة'),(162,274,'ويبقى العدّاد والمشغّل فوقها'))(f),note(f,40,400,note_map)]
# ---------------------------------------------------------------- 6. a call
def s_call(f):
    i=AT['call']+f; gone=250+V*f; l,r=lamps(gone); c=path(f,[(-10,cam(770,239,.518,6,-6,35,2.6)),(34,cam(735,205,.300,-8,4,35,2.2,-1)),(84,cam(720,205,.290,-11,4,35,2.2,-1)),(172,cam(760,237,.50,-4,-5,35,2.4))])
    return shoot(c,Look(tex=tex('map',i),left=l,right=r,gone=gone,t=f/30)),[cap((14,80,'المكالمة تظهر فوق كل صفحة'),(86,156,'ردّ أو رفض بلمسة'))(f),note(f,-60,158,note_map)]
# ---------------------------------------------------------------- 7. the trip
def s_trip(f):
    i=AT['trip']+f; gone=330+V*f; l,r=lamps(gone); c=path(f,[(-10,cam(490,262,.200,-22,6,35,3.4,-1.5)),(172,cam(450,262,.165,-13,7,35,3.4))],lambda t:t)
    return shoot(c,Look(plate='low',tex=tex('trip',i),parts=close('trip',i),left=l,right=r,gone=gone,t=f/30)),[cap((4,64,'اسحب العدّاد، فترى رحلتك'),(70,156,'المسافة، والمدة، ومتوسط السرعة'))(f)]
# ---------------------------------------------------------------- 8. from noon to night
SET=.805
def s_prayer(f):
    i=f; q=ease(min(1,i/239)); k=ease(span(q,.775,.835)); day=1-ease(span(q,.62,.80)); dusk=ease(span(q,.58,.76))*(1-ease(span(q,.82,.93))); gone=400+V*.6*f
    mixd=lambda a,b:a if k<=0 else b if k>=1 else cv2.addWeighted(a,1-k,b,k,0)
    t=mixd(ui('day',min(i,199)),ui('dusk',max(i,130)) if k>0 else None) if k>0 else ui('day',i); p=mixd(ui('day_prayer',min(i,199)),ui('dusk_prayer',max(i,130))) if k>0 else ui('day_prayer',i)
    c=path(f,[(-12,cam(800,214,.620,17,-6,35,2.8)),(18,cam(805,217,.590,16,-5,35,2.8)),(64,cam(905,180,.158,19,7,36,2.2,1.2)),(116,cam(905,186,.166,14,6,36,2.2,.5)),(158,cam(790,224,.560,12,-5,35,2.8)),(256,cam(790,231,.525,8,-5,35,2.8))])
    l,r=lamps(gone,1-day); L=Look(plate='seat',tex=t,parts=((p,CUT['_prayer']),) if f<158 else (),left=l*.8,right=r*.8,day=day*.85,dusk=dusk,gone=gone,t=f/30,fill=1.0,strip=.35+.65*(1-day),power=1.0-.10*day,traffic=.5+.5*(1-day))
    return shoot(c,L),[cap((10,112,'مواقيت الصلاة بحسب بلدك'),(120,232,'وتنتقل الألوان مع السيارة من النهار إلى الليل'))(f)]
# ---------------------------------------------------------------- 9. the recitations
def s_quran(f):
    i=AT['quran']+f; gone=520+V*.75*f; l,r=lamps(gone,.7); c=path(f,[(-10,cam(330,290,.29,-14,3,35,2.4)),(18,cam(340,290,.285,-13,3,35,2.4)),(58,cam(1090,300,.345,9,3,35,2.6)),(176,cam(1100,300,.325,14,3,35,2.6)),(236,cam(815,243,.500,5,-5,35,2.8)),(330,cam(770,239,.515,-3,-5,35,2.8))])
    return shoot(c,Look(tex=tex('quran',i),left=l,right=r,gone=gone,t=f/30)),[cap((8,92,'248 قارئًا'),(98,190,'وأئمة الحرمين في مجموعة وحدهم'),(202,312,'ويُكمل السورة من حيث وقفت'))(f)]
# ---------------------------------------------------------------- 10. the library's other parts
def s_library(f):
    i=AT['library']+f; gone=700+V*f; l,r=lamps(gone); c=path(f,[(-10,cam(500,300,.33,-14,3,35,2.4,-1)),(52,cam(760,245,.495,-4,-5,35,2.6)),(100,cam(840,240,.475,3,-5,35,2.6)),(172,cam(1030,262,.410,12,-4,35,2.6))])
    return shoot(c,Look(tex=tex('library',i),left=l,right=r,gone=gone,t=f/30)),[cap((8,156,'أدب، وبودكاست، وإذاعات عربية'))(f)]
# ---------------------------------------------------------------- 11. the heart
def s_heart(f):
    i=AT['heart']+f; gone=790+V*f; l,r=lamps(gone); c=path(f,[(-10,cam(905,400,.205,20,5,36,2.2,1)),(70,cam(905,410,.185,15,5,36,2.2,.5)),(172,cam(800,246,.470,6,-4,35,2.6))])
    return shoot(c,Look(plate='seat',tex=tex('heart',i),left=l,right=r,gone=gone,t=f/30)),[cap((4,68,'المس «أضف ما تسمعه»'),(74,156,'فيبقى أمامك على الشاشة الرئيسة'))(f)]
# ---------------------------------------------------------------- 12. titanium
def s_titan(f):
    i=AT['titan']+f; gone=880+V*f; l,r=lamps(gone,1.15); c=path(f,[(-10,cam(470,262,.165,-30,8,35,2.0,-2)),(104,cam(430,262,.185,-14,6,35,2.0)),(168,cam(752,235,.545,-4,-5,35,2.8)),(252,cam(800,237,.518,6,-6,35,2.8))])
    return shoot(c,Look(plate='low' if False else 'front',tex=tex('titanium',i),parts=close('titanium',i) if f<150 else (),left=l,right=r,gone=gone,t=f/30)),[cap((8,112,'ولك شكل ثانٍ: تيتانيوم'),(120,232,'والمس القمر، فتصير الشاشة نهارية'))(f)]
# ---------------------------------------------------------------- 13. how to begin
STEP_CUES=((202,'tap',1.0),(239,'tap',1.0),(294,'tap',1.2),(294,'hit',.5),(304,'glow',.8),(352+44,'tap',1.0),(352+72,'tap',1.0),(502,'tap',1.0),(520,'wake',.8))
STEPS=((66,160,'1','ثبّت «دروب» على هاتفك، وافتحه'),(160,262,'2','عند «شهادة السيارات»: «إعداد»، ثم «تنزيل الشهادة»'),(262,352,'3','أوقف السيارة، وصِل الهاتف بكابل البيانات'),(352,450,'4','اختر «دروب»، ثم «دائمًا»'),(450,560,'5','اضغط «الوثوق بهذه السيارة»، ثم أعد الوصل'))
@functools.lru_cache(None)
def icon(n): return cv2.resize(cv2.cvtColor(cv2.imread(F+'ui/rail/0108.jpg')[354:518,2200:2364],cv2.COLOR_BGR2RGB),(n,n),interpolation=cv2.INTER_AREA).astype('f4')/255
def round_box(o,x0,y0,x1,y1,r,v):
    k=4; w,h=x1-x0,y1-y0; m=np.zeros((h*2,w*2),'u1'); R=r*2; cv2.rectangle(m,(R,0),(w*2-R,h*2),255,-1); cv2.rectangle(m,(0,R),(w*2,h*2-R),255,-1); [cv2.circle(m,c,R,255,-1) for c in((R,R),(w*2-R-1,R),(R,h*2-R-1),(w*2-R-1,h*2-R-1))]; m=cv2.resize(m,(w,h),interpolation=cv2.INTER_AREA).astype('f4')/255
    y1=min(y1,o.shape[0]); q=o[y0:y1,x0:x1]; m=m[:q.shape[0]]
    if o.ndim==2: q[:]=q*(1-m)+v*m
    else: q[:]=q*(1-m[...,None])+np.asarray(v,'f4')*m[...,None]
def chooser(f):
    """What Android itself asks when the car is joined, drawn: the choice of the app."""
    o=np.full((PH_H,PH_W,3),.055,'f4'); base=ui('phone',0).astype('f4')/255*.28; h=min(PH_H-100,base.shape[0]); o[100:100+h]=base[:h]; up=out(span(f,4,20)); y=int(PH_H-1130*up); r=70; m=np.zeros((PH_H+200,PH_W),'u1'); cv2.rectangle(m,(0,y+r),(PH_W,PH_H+199),255,-1); cv2.rectangle(m,(r,y),(PH_W-r,y+2*r),255,-1); cv2.circle(m,(r,y+r),r,255,-1,cv2.LINE_AA); cv2.circle(m,(PH_W-r,y+r),r,255,-1,cv2.LINE_AA); k=(m[:PH_H].astype('f4')/255)[...,None]; o=o*(1-k)+np.array([.125,.13,.155],'f4')*k
    if up<.98: return (np.clip(o,0,1)*255).astype('u1')
    a=ease(span(f,18,28)); W_.lay(o,W_.line('افتح السيارة بواسطة',52,'medium'),PH_W-330,y+120,(1,1,1),a)
    sel=ease(span(f,44,50)); press=ease(span(f,72,76))*(1-ease(span(f,80,88))); base=np.array([.125,.13,.155],'f4'); hot=np.array([.93,.29,.18],'f4')
    round_box(o,50,y+210,PH_W-50,y+430,56,lerp(base*1.35,hot*.62,sel)); round_box(o,50,y+450,PH_W-50,y+670,56,base*1.35)
    W_.lay(o,W_.line('دروب',58,'semibold'),PH_W-400,y+318,(1,1,1),a); W_.lay(o,W_.line('تطبيق آخر',54,'medium'),PH_W-450,y+558,(.86,.87,.90),a)
    c=icon(136); m=np.zeros((136,136),'f4'); round_box(m[...,None].repeat(3,2) if False else m,0,0,136,136,40,1.0); q=o[y+252:y+388,PH_W-246:PH_W-110]; q[:]=q*(1-m[...,None]*a)+c*m[...,None]*a; cv2.circle(o,(PH_W-178,y+560),64,(.34,.36,.42),-1,cv2.LINE_AA)
    for x,name,p in((790,'مرة واحدة فقط',0),(290,'دائمًا',1)): round_box(o,x-235,y+770,x+235,y+905,66,hot*(1+.35*press) if p else base*1.7); W_.lay(o,W_.line(name,50,'semibold'),x,y+836,(1,1,1),a)
    t=(np.clip(o,0,1)*255).astype('u1'); return finger(t,[{'frame':44,'x':470,'y':y+320},{'frame':72,'x':290,'y':y+838}],f,1.0)
IN=-.0038      # how far the plug goes past where the cabin's own drawing left it: all of its metal is in the phone
def s_steps(f):
    gone=900.0; both=[(-10,pose((-.02,-.10,1.060),(-.06,.45,1.004),31,.52,3.0)),(74,pcam(600,720,.225,14,4,36,7.0,focus=.225)),(160,pcam(590,740,.212,10,3,36,7.0,focus=.212)),(190,pcam(545,1190,.134,7,2)),(210,pcam(545,1185,.132,6,2)),(234,pcam(560,930,.134,4,2)),(262,pcam(560,930,.130,3,2))]
    if 262<=f<312:         # the plug goes in, from near
        t=paper(ui('phone',86)); g=f-262; c=path(g,[(-4,pose((-.157,.160,.962),(-.2155,.358,.9145),39,.213,2.6)),(56,pose((-.147,.176,.955),(-.2165,.358,.9165),39,.199,2.6))],lambda t:t); d=(.034-IN)*(1-ease5(span(g,3,31)))+IN-.0005*math.sin(math.pi*span(g,31,37))
        L=Look(plate='plug',tex=None,fill=2.0,strip=.8+.35*ease(span(g,32,40)),left=.3,right=.3,near=.62,phone=1.0,gone=gone,t=f/30,traffic=.6,slide=np.array(plate('plug').j['down'])*d,pulse=(g-33)/16*.42 if g>=33 else None,back=0); L.over=lambda pic,cm:handset(pic,cm,t,1.0,'plug'); page=None
    elif 312<=f<352:       # and joins the two
        t=paper(ui('phone',86)); g=f-312; c=path(g,[(-6,pose((-.030,-.185,1.055),(-.030,.50,.995),30,.60,4.0)),(46,pose((-.012,-.150,1.062),(-.020,.50,.998),30,.57,4.0))],lambda t:t)
        L=Look(plate='both',tex=None,fill=.9,strip=.75+.6*ease(span(g,14,26))*(1-.5*ease(span(g,28,40))),left=.22,right=.28,near=.35,phone=1.0,gone=gone,t=f/30,traffic=.6,slide=np.array(plate('both').j['down'])*IN,pulse=-.10+g/44); L.over=lambda pic,cm:handset(pic,cm,t)
    else:
        if f<262: c=path(f,both); t=paper(ui('phone',max(0,min(48,f-70)))) if f<160 else paper(finger(ui('phone',46+f-160),touches('phone'),46+f-160))
        elif f<450: c=path(f,[(352,pcam(560,1640,.165,9,3)),(450,pcam(545,1650,.146,3,2))],lambda t:t); t=chooser(f-352)
        else: c=path(f,[(450,pcam(560,1300,.150,-6,2)),(508,pcam(545,1330,.140,-3,2)),(556,pose((.040,-.125,1.075),(.030,.50,1.010),31,.60,3.6))]); t=paper(finger(ui('trust',f-450+8),touches('trust'),f-450+8))
        g=f-520; near=1-ease(span(f,508,540)) if f>=508 else 1.0 if f>=190 else ease(span(f,20,74))
        L=Look(plate='near' if 54<=f<450 else 'both',bare=f<262,slide=np.array(plate('both').j['down'])*IN,tex=ui('start',g) if g>=0 else None,power=ease(span(g,0,14)),fill=.85,strip=.65+.5*ease(span(g,8,34)),left=.20,right=.26,phone=1.0,gone=gone,t=f/30,traffic=.6,back=15*near,near=.3,pulse=(f-508)/14 if f>=508 else None); L.over=lambda pic,cm:handset(pic,cm,t)
    w=[]
    if f<70: w.append(cap((-2,66,'كيف تبدأ؟ خمس خطوات، مرة واحدة'))(f))
    for a,b,n_,text in STEPS:
        if a<=f<b:
            i=out((f-a)/14); o_=ease((b-f)/9); mt=W_.line(text,50)
            def draw(o,n_=n_,i=i,o_=o_,mt=mt,f=f,a=a):
                W_.lay(o,mt,935,1005+(1-i)*14,(1,1,1),i*o_,1,(1-i)*5); x=int(935+mt.shape[1]/2+24); cv2.circle(o,(x,1003),36,(.95*i*o_,.30*i*o_,.19*i*o_),-1,cv2.LINE_AA); W_.lay(o,W_.line(n_,46,'bold'),x,1001,(1,1,1),i*o_)
                for k in range(5): cv2.circle(o,(960+(2-k)*34,1062),6 if k+1==int(n_) else 4,(.95,.42,.28) if k+1<=int(n_) else (.30,.31,.35),-1,cv2.LINE_AA)
            w.append(draw)
    pic=shoot(c,L)
    if 36<f<54: L.plate='near'; k=ease(span(f,36,54)); pic=pic*(1-k)+shoot(c,L)*k          # what's behind the phone, from the place that shows more of it
    return pic,w
# ---------------------------------------------------------------- 14. the end
def s_end(f):
    i=240+min(100,f//3); gone=1000+V*f; l,r=lamps(gone,.9); c=path(f,[(-10,pose((.06,-.20,1.098),(.075,.50,1.016),36,.71)),(210,pose((.02,-.565,1.224),(.015,.55,1.052),30.4,1.09)),(372,pose((.012,-.602,1.234),(.012,.55,1.058),30.4,1.12))],lambda t:ease(t)*.55+t*.45)
    dark=ease(span(f,136,162)); L=Look(plate='drive',tex=ui('start',i),left=l,right=r,gone=gone,t=f/30,fill=.8,dim=(1-.72*dark)*ease((352-f)/22),soft=14*dark,city=1-.60*ease(span(f,8,36))); a=150; b=350
    w=[word(f,24,136,'دروب',140,cy=250,grow=.04,dark=.40),word(f,34,136,'القرآن، والخرائط، والصلاة، وكل ما تسمعه… على شاشة واحدة',46,cy=1011,kind='semibold',grow=0)]
    w+=[word(f,a,b,'نسخة تجريبية 0.2.2',60,cy=330,kind='bold',grow=0),word(f,a+10,b,'جُرّبت على هاتف افتراضي وشاشة سيارة على الحاسوب،',46,cy=462,kind='medium',grow=0),word(f,a+14,b,'ولم تُجرَّب في سيارة بعد.',46,cy=534,kind='medium',grow=0),word(f,a+24,b,'جرّبها أول مرة والسيارة واقفة.',46,cy=640,kind='semibold',color=(1,.62,.42),grow=0),
        word(f,a+30,b,'صور الشاشات من كود «دروب» نفسه. المقصورة والمدينة والخريطة ورسالة أندرويد مرسومة للفيديو.',29,cy=1010,kind='regular',color=(.70,.72,.78),grow=0)]
    return shoot(c,L),w
SCENE=dict(open=s_open,title=s_title,home=s_home,rail=s_rail,map=s_map,call=s_call,trip=s_trip,prayer=s_prayer,quran=s_quran,library=s_library,heart=s_heart,titan=s_titan,steps=s_steps,end=s_end)
SOFT={'title':7,'home':9,'rail':4,'map':4,'call':5,'trip':5,'prayer':11,'quran':11,'library':10,'heart':5,'titan':3,'steps':9,'end':11}      # half of how long one goes over into the next
def picture(n):
    """The n-th picture of the film."""
    name,f=scene(n); k=ORDER.index(name); pic,w=SCENE[name](f); nxt=ORDER[k+1] if k+1<len(ORDER) else None
    if k>0 and f<SOFT[name]: h=SOFT[name]; prev=ORDER[k-1]; p,q=SCENE[prev](LONG[prev]+f); t=ease((f+h)/(2*h)); pic=softly((p*(1-t)+pic*t)*(1+.30*math.sin(math.pi*t)),2.6*h*math.sin(math.pi*t)); w=w if f>h//2 else w
    elif nxt and f>=LONG[name]-SOFT[nxt]: h=SOFT[nxt]; g=f-LONG[name]; p,q=SCENE[nxt](g); t=ease((g+h)/(2*h)); pic=softly((pic*(1-t)+p*t)*(1+.30*math.sin(math.pi*t)),2.6*h*math.sin(math.pi*t))
    return finish(pic,n,w)
if __name__=='__main__':
    # scenes.py <out folder> <picture>... : some of its pictures, to look at
    import time; o=sys.argv[1]; os.makedirs(o,exist_ok=True)
    for a in sys.argv[2:]:
        n=START[a.split(':')[0]]+int(a.split(':')[1]) if ':' in a else int(a); t0=time.time(); cv2.imwrite(f'{o}/{n:04d}.jpg',picture(n)[...,::-1],[1,92]); print(n,scene(n),f'{time.time()-t0:.2f}s',flush=True)
