"""The film's words, set in the app's own letters."""
import functools, os, numpy as np, cv2
from PIL import Image, ImageDraw, ImageFont
P=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../app/src/main/res/font/darb_alexandria_%s.ttf')
@functools.lru_cache(None)
def font(kind,size): return ImageFont.truetype(P%kind,size,layout_engine=ImageFont.Layout.RAQM)
@functools.lru_cache(400)
def line(text,size,kind='semibold',track=0):
    """One line as a mask, with room around it."""
    f=font(kind,size); b=f.getbbox(text,direction='rtl',language='ar',anchor='ls'); pad=int(size*.6); w,h=b[2]-b[0]+2*pad,int(size*2.1); i=Image.new('L',(w,h),0); ImageDraw.Draw(i).text((pad-b[0],int(size*1.38)),text,font=f,fill=255,anchor='ls',direction='rtl',language='ar'); return np.asarray(i,'f4')/255
def lay(img,mask,cx,cy,color=(1,1,1),a=1.0,scale=1.0,blur=0.0):
    """Puts [mask] with its middle at [cx], [cy] on a finished picture (values 0..1)."""
    if a<=.003: return
    m=mask
    if blur>.3: m=cv2.GaussianBlur(m,(0,0),blur)
    h,w=m.shape; M=np.array([[scale,0,cx-w*scale/2],[0,scale,cy-h*scale/2]],'f4'); x0,y0=int(max(0,np.floor(cx-w*scale/2))),int(max(0,np.floor(cy-h*scale/2))); x1,y1=int(min(img.shape[1],np.ceil(cx+w*scale/2)+1)),int(min(img.shape[0],np.ceil(cy+h*scale/2)+1))
    if x1<=x0 or y1<=y0: return
    M[0,2]-=x0; M[1,2]-=y0; g=cv2.warpAffine(m,M,(x1-x0,y1-y0),flags=cv2.INTER_LINEAR)[...,None]*a; r=img[y0:y1,x0:x1]; r[:]=r*(1-g)+np.array(color,'f4')*g
def ease(t): t=min(1,max(0,t)); return t*t*(3-2*t)
def out(t): t=min(1,max(0,t)); return 1-(1-t)**3
def caption(img,f,items):
    """What stands under the picture. [items]: (from, to, words, size), in frames of the scene."""
    for it in items:
        a,b,text=it[:3]; size=it[3] if len(it)>3 else 50
        if not a<=f<b: continue
        i=out((f-a)/13); o=ease((b-f)/9); m=line(text,size)
        while m.shape[1]>1880: size-=2; m=line(text,size)
        lay(img,m,960,1011+(1-i)*14,(1,1,1),i*o,1.0,(1-i)*5)
def note(img,text,a=1.0,size=24,x=None,y=1052):
    m=line(text,size,'regular'); lay(img,m,(x if x is not None else 960),y,(.62,.64,.70),a)
