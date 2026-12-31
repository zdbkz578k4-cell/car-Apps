"""steady.py <from> <to> [threshold] : jumps between successive finished pictures (mean of the difference against its neighbours)"""
import sys,cv2,numpy as np,os
from where import folder
a,b=int(sys.argv[1]),int(sys.argv[2]); th=float(sys.argv[3]) if len(sys.argv)>3 else 2.2
p=None; D=[]; M=[]
for n in range(a,b):
    f=folder()+f'out/{n:04d}.jpg'
    if not os.path.exists(f): break
    i=cv2.imread(f,cv2.IMREAD_REDUCED_COLOR_4).astype('f4'); M.append(i.mean())
    if p is not None: D.append(np.abs(i-p).mean())
    p=i
D=np.array(D); m=np.array([np.median(D[max(0,k-6):k+7]) for k in range(len(D))]); bad=[(a+k+1,round(float(D[k]),2),round(float(m[k]),2)) for k in range(len(D)) if D[k]>th*m[k]+.35]; same=[a+k+1 for k in range(len(D)) if D[k]<.02]
print(a,a+len(M)-1,'median step',round(float(np.median(D)),2),'max',round(float(D.max()),2),'\njumps',bad,'\nidentical',same[:20])
