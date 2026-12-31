// A made-up town seen from behind the car, tilted: streets, blocks, a park, water and the way to go. Only a drawing.
function rnd(s){let a=s;return()=>{a|=0;a=a+0x6D2B79F5|0;let t=Math.imul(a^a>>>15,1|a);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296}}
function townMap(w,h,c,o={},cv){
  cv=cv||document.createElement('canvas');const k=o.k||2;cv.width=w*k;cv.height=h*k;cv.style.width=w+'px';cv.style.height=h+'px';const g=cv.getContext('2d');g.setTransform(k,0,0,k,0,0);
  const pitch=(o.pitch??52)*Math.PI/180,cam=o.cam??330,f=o.f??h*1.45,hx=w*(o.hx??.5),hy=h*(o.hy??.70),head=o.head;
  const P=(x,y,z=0)=>{x-=o.x;y-=o.y;const X=x*Math.cos(head)-y*Math.sin(head),Y=x*Math.sin(head)+y*Math.cos(head);const d=cam+Y*Math.sin(pitch)-z*Math.cos(pitch),u=Y*Math.cos(pitch)+z*Math.sin(pitch);return[hx+f*X/d,hy-f*u/d,d]};
  g.fillStyle=c.ground;g.fillRect(0,0,w,h);
  const poly=(pts,fill)=>{const q=pts.map(p=>P(...p));if(q.some(p=>p[2]<40))return;g.beginPath();q.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.closePath();g.fillStyle=fill;g.fill()};
  const road=(pts,wd,col)=>{g.strokeStyle=col;g.lineCap='round';g.lineJoin='round';for(let i=1;i<pts.length;i++){const N=6;for(let j=0;j<N;j++){const a=[0,1].map(t=>{const s=(j+t)/N;return P(pts[i-1][0]+(pts[i][0]-pts[i-1][0])*s,pts[i-1][1]+(pts[i][1]-pts[i-1][1])*s)});if(a[0][2]<50||a[1][2]<50)continue;g.lineWidth=wd*f/((a[0][2]+a[1][2])/2);g.beginPath();g.moveTo(a[0][0],a[0][1]);g.lineTo(a[1][0],a[1][1]);g.stroke()}}};
  const ribbon=(pts,wd,col)=>{const L=[],Q=[];for(let i=0;i<pts.length;i++){const a=pts[Math.max(0,i-1)],b=pts[Math.min(pts.length-1,i+1)];let dx=b[0]-a[0],dy=b[1]-a[1];const n=Math.hypot(dx,dy)||1;dx/=n;dy/=n;const p=P(pts[i][0]-dy*wd/2,pts[i][1]+dx*wd/2),q=P(pts[i][0]+dy*wd/2,pts[i][1]-dx*wd/2);if(p[2]<50||q[2]<50)continue;L.push(p);Q.push(q)}
    g.beginPath();[...L,...Q.reverse()].forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.closePath();g.fillStyle=col;g.fill()};
  const R=rnd(o.seed??5),B=92,G=16,xs=i=>i*B+Math.sin(i*2.1)*10,ys=j=>j*B+Math.cos(j*1.7)*12;
  const curve=[];for(let i=-30;i<=40;i++)curve.push([i*30,330+Math.sin(i*.16)*70+i*5]);
  poly([[-1500,560],[1700,900],[1700,2400],[-1500,2400]],c.water);
  const X0=xs(0),Y2=ys(2),X3=xs(3);const cells=[];for(let i=-10;i<=16;i++)for(let j=-8;j<=11;j++)cells.push([i,j]);
  const onCurve=(x,y)=>curve.some(p=>Math.hypot(p[0]-x,p[1]-y)<46);
  const shore=x=>560+(x+1500)*340/3200-46;
  const blocks=[];for(const[i,j]of cells){const x0=xs(i)+G/2,x1=xs(i+1)-G/2,y0=ys(j)+G/2,y1=ys(j+1)-G/2,mx=(x0+x1)/2,my=(y0+y1)/2;if(my>shore(mx))continue;const park=(i===2&&(j===1||j===2))||(i===-4&&j===3);
    poly([[x0,y0],[x1,y0],[x1,y1],[x0,y1]],park?c.park:c.block);if(park||onCurve(mx,my))continue;
    const n=2;for(let a=0;a<n;a++)for(let b=0;b<n;b++){if(R()<.16)continue;const p=3,ww=(x1-x0)/n,hh=(y1-y0)/n,bx0=x0+a*ww+p,by0=y0+b*hh+p;const cx=(bx0+bx0+ww)/2,cy=(by0+by0+hh)/2,near=Math.min(Math.abs(cx-X0)+(cy>Y2+40?200:0),Math.abs(cy-Y2)+(cx<X0-40||cx>X3+40?200:0),Math.abs(cx-X3)+(cy<Y2-40?200:0));blocks.push([bx0,by0,bx0+ww-2*p,by0+hh-2*p,(near<70?4+R()*7:9+R()*R()*(o.tall??52))])}}
  for(let i=-10;i<=17;i++)road([[xs(i),ys(-8)],[xs(i),Math.min(ys(12),shore(xs(i))+30)]],i%3===0?17:11,i%3===0?c.major:c.minor);
  for(let j=-8;j<=12;j++){const y=ys(j);road([[xs(-10),y],[xs(17),y]].map(p=>[p[0],p[1]]),j%3===0?17:11,j%3===0?c.major:c.minor)}
  road(curve,30,c.case);road(curve,24,c.high);
  const way=o.way;
  if(c.lamp){const dot=(x,y,r,col,al)=>{const p=P(x,y);if(p[2]<60||p[2]>1500)return;const q=r*f/p[2],m=Math.max(0,Math.min(1,(1500-p[2])/700))*al;const gr=g.createRadialGradient(p[0],p[1],0,p[0],p[1],q);gr.addColorStop(0,col.replace('A',m));gr.addColorStop(.35,col.replace('A',m*.45));gr.addColorStop(1,col.replace('A',0));g.fillStyle=gr;g.fillRect(p[0]-q,p[1]-q,2*q,2*q)};
    const T=o.t??0;g.globalCompositeOperation='lighter';
    for(let i=-9;i<=15;i+=3)for(let y=ys(-8);y<Math.min(ys(11),shore(xs(i)));y+=46){dot(xs(i)-9.5,y,11,c.lamp,.36);dot(xs(i)+9.5,y+23,11,c.lamp,.36)}
    for(let j=-6;j<=10;j+=3)for(let x=xs(-10);x<xs(16);x+=46){if(ys(j)>shore(x))continue;dot(x,ys(j)-9.5,11,c.lamp,.36);dot(x+23,ys(j)+9.5,11,c.lamp,.36)}
    const car=(x,y,dx,dy)=>{dot(x+dx*3.4,y+dy*3.4,4.6,c.front,1);dot(x-dx*3.4,y-dy*3.4,4.8,c.back,.95)};
    for(let i=-9;i<=15;i++){if(Math.abs(xs(i)-X0)<4)continue;for(let q=0;q<5;q++){const v=(9+((i*7+q*5)%7+7)%7),L=1700,h=((q*347+i*131)%L+L)%L;let y=ys(-8)+((h+v*T)%L+L)%L;if(y<shore(xs(i)))car(xs(i)-2.6,y,0,1);y=ys(-8)+((h*1.7-v*T)%L+L)%L;if(y<shore(xs(i)))car(xs(i)+2.6,y,0,-1)}}
    for(let j=-6;j<=10;j++)for(let q=0;q<5;q++){const v=(9+((j*5+q*3)%7+7)%7),L=2300,h=((q*431+j*197)%L+L)%L;let x=xs(-10)+((h+v*T)%L+L)%L;if(ys(j)<shore(x))car(x,ys(j)+2.6,1,0);x=xs(-10)+((h*1.3-v*T)%L+L)%L;if(ys(j)<shore(x)&&!(j===2))car(x,ys(j)-2.6,-1,0)}
    for(let q=0;q<26;q++){const N=curve.length-1,u=((q*2.77+T*.62)%N+N)%N,i=Math.floor(u),a=curve[i],b=curve[i+1],t=u-i,n=Math.hypot(b[0]-a[0],b[1]-a[1]),dx=(b[0]-a[0])/n,dy=(b[1]-a[1])/n;car(a[0]+(b[0]-a[0])*t+dy*4,a[1]+(b[1]-a[1])*t-dx*4,dx,dy);const u2=((q*2.61-T*.58)%N+N)%N,i2=Math.floor(u2),a2=curve[i2],b2=curve[i2+1],t2=u2-i2;car(a2[0]+(b2[0]-a2[0])*t2-dy*4,a2[1]+(b2[1]-a2[1])*t2+dx*4,-dx,-dy)}
    g.globalCompositeOperation='source-over'}
  g.save();g.shadowColor=c.way;g.shadowBlur=30*k;ribbon(way,13,c.way);g.shadowBlur=12*k;ribbon(way,13,c.way);g.restore();ribbon(way,4.6,c.wayCore);
  const q=blocks.map(b=>{const m=P((b[0]+b[2])/2,(b[1]+b[3])/2);return[m[2],b]}).sort((a,b)=>b[0]-a[0]);
  for(const[d,b]of q){if(d<140||d>1500)continue;const[x0,y0,x1,y1,z]=b,fade=Math.max(0,Math.min(1,(1300-d)/500));g.globalAlpha=fade*(c.alpha??.92);
    const face=(p,col)=>poly(p,col);const cs=[[x0,y0],[x1,y0],[x1,y1],[x0,y1]];
    const mx=(x0+x1)/2,my=(y0+y1)/2,sx=Math.sin(head),cx=Math.cos(head);// faces turned to the camera
    const D=(mx-o.x)*Math.sin(head)+(my-o.y)*Math.cos(head);const eye=[-Math.sin(head)*o.cam*.79+o.x,-Math.cos(head)*o.cam*.79+o.y];const hs=Math.abs(Math.sin(x0*12.9898+y0*78.233)*43758.5453)%1;const wall=(seen,q,col)=>{if(!seen)return;face(q,col);if(!c.win||d>1050)return;
      const[a,b]=q,L=Math.hypot(b[0]-a[0],b[1]-a[1]),nu=Math.max(2,Math.round(L/4.6)),nz=Math.max(1,Math.floor((z-2)/4.4));const base=g.globalAlpha,far=Math.max(0,Math.min(1,(1050-d)/420));
      for(let i=0;i<nu;i++)for(let k2=0;k2<nz;k2++){const h=Math.abs(Math.sin((i+1)*127.1+(k2+1)*311.7+hs*917.3+(a[0]===b[0]?53:0))*43758.5453)%1;if(h>.40)continue;
        const u0=(i+.24)/nu,u1=(i+.76)/nu,z0=2+k2*4.4,z1=z0+2.2,at=(u,zz)=>P(a[0]+(b[0]-a[0])*u,a[1]+(b[1]-a[1])*u,zz);const w=[at(u0,z0),at(u1,z0),at(u1,z1),at(u0,z1)];
        if(w.some(p=>p[2]<40))continue;g.globalAlpha=base*far*(.35+h*1.5);g.beginPath();w.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.closePath();g.fillStyle=h<.09?c.win2:c.win;g.fill()}
      g.globalAlpha=base};wall(eye[1]<y0,[[x0,y0,0],[x1,y0,0],[x1,y0,z],[x0,y0,z]],c.wallA);wall(eye[1]>y1,[[x0,y1,0],[x1,y1,0],[x1,y1,z],[x0,y1,z]],c.wallA);wall(eye[0]<x0,[[x0,y0,0],[x0,y1,0],[x0,y1,z],[x0,y0,z]],c.wallB);wall(eye[0]>x1,[[x1,y0,0],[x1,y1,0],[x1,y1,z],[x1,y0,z]],c.wallB);const X=(mx-o.x)*Math.cos(head)-(my-o.y)*Math.sin(head);
    
    const rf=cs.map(p=>[...p,z]);face(rf,c.roof);if(d<900){const q=rf.map(p=>P(...p));g.beginPath();q.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.closePath();g.strokeStyle=c.line||'rgba(255,255,255,.10)';g.lineWidth=.7;g.stroke()}}
  g.globalAlpha=1;
  // the way again, faintly, where buildings hide it
  g.globalAlpha=.5;ribbon(way,11,c.way);g.globalAlpha=.7;ribbon(way,3.6,c.wayCore);g.globalAlpha=1;
  const fog=g.createLinearGradient(0,0,0,h*.55);fog.addColorStop(0,c.fog);fog.addColorStop(1,c.fog0);g.fillStyle=fog;g.fillRect(0,0,w,h*.55);
  if(o.bare)return cv;
  // the car
  const p=P(o.x,o.y);const s=o.arrow??17;g.save();g.translate(p[0],p[1]);const gl=g.createRadialGradient(0,0,2,0,0,s*2.5);gl.addColorStop(0,c.carGlow);gl.addColorStop(1,'rgba(0,0,0,0)');g.fillStyle=gl;g.fillRect(-60,-60,120,120);g.scale(1,.86);g.rotate(o.phi-head);
  g.beginPath();g.moveTo(0,-s);g.lineTo(s*.80,s*.78);g.lineTo(0,s*.38);g.lineTo(-s*.80,s*.78);g.closePath();g.fillStyle=c.car;g.shadowColor='rgba(0,0,0,.5)';g.shadowBlur=10;g.fill();g.restore();
  return cv}
