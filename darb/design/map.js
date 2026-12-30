// A made-up town seen from behind the car, tilted: streets, blocks, a park, water and the way to go. Only a drawing.
function rnd(s){let a=s;return()=>{a|=0;a=a+0x6D2B79F5|0;let t=Math.imul(a^a>>>15,1|a);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296}}
function townMap(w,h,c,o={}){
  const cv=document.createElement('canvas'),k=2;cv.width=w*k;cv.height=h*k;cv.style.width=w+'px';cv.style.height=h+'px';const g=cv.getContext('2d');g.scale(k,k);
  const pitch=(o.pitch??52)*Math.PI/180,cam=o.cam??330,f=o.f??h*1.45,hx=w*(o.hx??.5),hy=h*(o.hy??.70),head=(o.head??18)*Math.PI/180;
  const P=(x,y,z=0)=>{const X=x*Math.cos(head)-y*Math.sin(head),Y=x*Math.sin(head)+y*Math.cos(head);const d=cam+Y*Math.sin(pitch)-z*Math.cos(pitch),u=Y*Math.cos(pitch)+z*Math.sin(pitch);return[hx+f*X/d,hy-f*u/d,d]};
  g.fillStyle=c.ground;g.fillRect(0,0,w,h);
  const poly=(pts,fill)=>{const q=pts.map(p=>P(...p));if(q.some(p=>p[2]<40))return;g.beginPath();q.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.closePath();g.fillStyle=fill;g.fill()};
  const road=(pts,wd,col)=>{g.strokeStyle=col;g.lineCap='round';g.lineJoin='round';for(let i=1;i<pts.length;i++){const N=6;for(let j=0;j<N;j++){const a=[0,1].map(t=>{const s=(j+t)/N;return P(pts[i-1][0]+(pts[i][0]-pts[i-1][0])*s,pts[i-1][1]+(pts[i][1]-pts[i-1][1])*s)});if(a[0][2]<50||a[1][2]<50)continue;g.lineWidth=wd*f/((a[0][2]+a[1][2])/2);g.beginPath();g.moveTo(a[0][0],a[0][1]);g.lineTo(a[1][0],a[1][1]);g.stroke()}}};
  const R=rnd(o.seed??5),B=92,G=16,xs=i=>i*B+Math.sin(i*2.1)*10,ys=j=>j*B+Math.cos(j*1.7)*12;
  const curve=[];for(let i=-30;i<=40;i++)curve.push([i*30,330+Math.sin(i*.16)*70+i*5]);
  poly([[-1500,560],[1700,900],[1700,2400],[-1500,2400]],c.water);
  const X0=xs(0),Y2=ys(2),X3=xs(3);const cells=[];for(let i=-13;i<=13;i++)for(let j=-6;j<=11;j++)cells.push([i,j]);
  const onCurve=(x,y)=>curve.some(p=>Math.hypot(p[0]-x,p[1]-y)<46);
  const shore=x=>560+(x+1500)*340/3200-46;
  const blocks=[];for(const[i,j]of cells){const x0=xs(i)+G/2,x1=xs(i+1)-G/2,y0=ys(j)+G/2,y1=ys(j+1)-G/2,mx=(x0+x1)/2,my=(y0+y1)/2;if(my>shore(mx))continue;const park=(i===2&&(j===1||j===2))||(i===-4&&j===3);
    poly([[x0,y0],[x1,y0],[x1,y1],[x0,y1]],park?c.park:c.block);if(park||onCurve(mx,my))continue;
    const n=2;for(let a=0;a<n;a++)for(let b=0;b<n;b++){if(R()<.16)continue;const p=3,ww=(x1-x0)/n,hh=(y1-y0)/n,bx0=x0+a*ww+p,by0=y0+b*hh+p;const cx=(bx0+bx0+ww)/2,cy=(by0+by0+hh)/2,near=Math.min(Math.abs(cx-X0)+(cy>Y2+40?200:0),Math.abs(cy-Y2)+(cx<X0-40||cx>X3+40?200:0),Math.abs(cx-X3)+(cy<Y2-40?200:0));blocks.push([bx0,by0,bx0+ww-2*p,by0+hh-2*p,(near<70?4+R()*7:9+R()*R()*(o.tall??52))])}}
  for(let i=-13;i<=14;i++)road([[xs(i),ys(-6)],[xs(i),Math.min(ys(12),shore(xs(i))+30)]],i%3===0?17:11,i%3===0?c.major:c.minor);
  for(let j=-6;j<=12;j++){const y=ys(j);road([[xs(-13),y],[xs(14),y]].map(p=>[p[0],p[1]]),j%3===0?17:11,j%3===0?c.major:c.minor)}
  road(curve,30,c.case);road(curve,24,c.high);
  const way=[[X0,-400],[X0,Y2-14],[X0+3,Y2-6],[X0+13,Y2],[X3-12,Y2],[X3-3,Y2+7],[X3,Y2+16],[X3,ys(5)],[X3+60,ys(6)]];
  if(!o.bare){for(const[wd,a]of[[44,.10],[30,.18],[20,.35]]){g.globalAlpha=a;road(way,wd,c.way);g.globalAlpha=1}
  road(way,12.5,c.way);if(c.wayCore)road(way,4.5,c.wayCore)}
  const q=blocks.map(b=>{const m=P((b[0]+b[2])/2,(b[1]+b[3])/2);return[m[2],b]}).sort((a,b)=>b[0]-a[0]);
  for(const[d,b]of q){if(d<140||d>1500)continue;const[x0,y0,x1,y1,z]=b,fade=Math.max(0,Math.min(1,(1300-d)/500));g.globalAlpha=fade*(c.alpha??.92);
    const face=(p,col)=>poly(p,col);const cs=[[x0,y0],[x1,y0],[x1,y1],[x0,y1]];
    const mx=(x0+x1)/2,my=(y0+y1)/2,sx=Math.sin(head),cx=Math.cos(head);// faces turned to the camera
    face([[x0,y0,0],[x1,y0,0],[x1,y0,z],[x0,y0,z]],c.wallA);const X=mx*Math.cos(head)-my*Math.sin(head);
    if(X<0)face([[x1,y0,0],[x1,y1,0],[x1,y1,z],[x1,y0,z]],c.wallB);else face([[x0,y0,0],[x0,y1,0],[x0,y1,z],[x0,y0,z]],c.wallB);
    const rf=cs.map(p=>[...p,z]);face(rf,c.roof);if(d<900){const q=rf.map(p=>P(...p));g.beginPath();q.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.closePath();g.strokeStyle=c.line||'rgba(255,255,255,.10)';g.lineWidth=.7;g.stroke()}}
  g.globalAlpha=1;
  // the way again, faintly, where buildings hide it
  if(!o.bare){g.globalAlpha=.55;road(way,9.5,c.way);g.globalAlpha=1;if(c.wayCore){g.globalAlpha=.75;road(way,3.2,c.wayCore);g.globalAlpha=1}}
  const fog=g.createLinearGradient(0,0,0,h*.55);fog.addColorStop(0,c.fog);fog.addColorStop(1,c.fog0);g.fillStyle=fog;g.fillRect(0,0,w,h*.55);
  if(o.bare)return cv;
  // the car
  const p=P(X0,0);const s=o.arrow??17;g.save();g.translate(p[0],p[1]);g.rotate(-head*.55);const gl=g.createRadialGradient(0,0,2,0,0,s*2.5);gl.addColorStop(0,c.carGlow);gl.addColorStop(1,'rgba(0,0,0,0)');g.fillStyle=gl;g.fillRect(-60,-60,120,120);
  g.beginPath();g.moveTo(0,-s);g.lineTo(s*.80,s*.78);g.lineTo(0,s*.38);g.lineTo(-s*.80,s*.78);g.closePath();g.fillStyle=c.car;g.shadowColor='rgba(0,0,0,.5)';g.shadowBlur=10;g.fill();g.restore();
  return cv}
