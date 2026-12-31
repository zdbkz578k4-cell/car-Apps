# The drive for the film: where the car is, which way it looks and how fast it goes at each frame.
import json, math
from where import folder
B=92
xs=lambda i:i*B+math.sin(i*2.1)*10
ys=lambda j:j*B+math.cos(j*1.7)*12
X0,Y2,X3=xs(0),ys(2),xs(3)
FPS=30; N=600
r=15.0
start=Y2-r-152
def speed(t):
    e=lambda a:(max(0,min(1,a))**2)*(3-2*max(0,min(1,a)))
    if t<5.4: return 72
    if t<8.0: return 72-(72-44)*e((t-5.4)/2.6)
    if t<9.9: return 44
    return 44+(76-44)*e((t-9.9)/2.6)
s=0; out=[]
straight=Y2-r-start; arc=math.pi/2*r
head=0.0
for n in range(N):
    t=n/FPS; v=speed(t)
    if s<straight: x,y,phi=X0,start+s,0.0
    elif s<straight+arc:
        a=(s-straight)/r; x,y,phi=X0+r-r*math.cos(a),Y2-r+r*math.sin(a),a
    else: x,y,phi=X0+r+(s-straight-arc),Y2,math.pi/2
    # The view follows the car's nose a little late, as a map does.
    head+=(phi-head)*0.10
    out.append(dict(x=round(x,3),y=round(y,3),phi=round(phi,4),head=round(head,4),v=round(v,2),s=round(s,2),left=round(straight+arc/2-s,1)))
    s+=v/3.6/FPS
json.dump(dict(frames=out,straight=straight,arc=arc,r=r),open(folder()+'drive.json','w'))
print(N, out[0], out[-1])
print([ (i/FPS, f['left']) for i,f in enumerate(out) if i%30==0])
