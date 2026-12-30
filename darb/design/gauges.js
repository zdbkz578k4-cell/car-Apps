const A0=(G,v)=>(-(G.from-G.sweep*v/G.max))*Math.PI/180; // canvas angle for a speed
function layer(draw,z=''){const id='cv'+(uid++);setTimeout(()=>{const c=document.getElementById(id),g=c.getContext('2d');g.scale(2,2);draw(g)},0);return `<canvas id="${id}" class="a" width="2560" height="1440" style="left:0;top:0;width:1280px;height:720px;${z}"></canvas>`}
const mixc=(a,b,t)=>a.map((x,i)=>x+(b[i]-x)*t);
function stopsAt(st,t){for(let i=1;i<st.length;i++)if(t<=st[i][0]){const[p,a]=st[i-1],[q,b]=st[i];return mixc(a,b,(t-p)/(q-p||1))}return st[st.length-1][1]}
const rgba=(c,a)=>`rgba(${c.map(v=>Math.round(v)).join(',')},${a})`;
// The speed as the light a long exposure leaves: strands that part and meet again, white where the road comes, red where it goes.
function trailGauge(o={}){return G=>layer(g=>{
  const st=o.stops||[[0,[210,228,255]],[.28,[255,240,214]],[.55,[255,196,120]],[.8,[255,96,52]],[1,[255,40,28]]],f=G.v/G.max,N=260,R=rnd(o.seed??4);
  const dg=g.createRadialGradient(G.x,G.y,20,G.x,G.y,G.r*1.30);dg.addColorStop(0,o.dial||'rgba(6,6,18,.60)');dg.addColorStop(.62,o.dial2||'rgba(6,6,18,.40)');dg.addColorStop(1,'rgba(6,6,18,0)');g.fillStyle=dg;g.beginPath();g.arc(G.x,G.y,G.r*1.30,0,7);g.fill();
  g.lineCap='round';g.strokeStyle=o.track||'rgba(255,255,255,.17)';g.lineWidth=2;g.beginPath();g.arc(G.x,G.y,G.r,A0(G,0),A0(G,G.max));g.stroke();g.lineWidth=1;g.strokeStyle='rgba(255,255,255,.10)';for(const d of[-9,9]){g.beginPath();g.arc(G.x,G.y,G.r+d,A0(G,0),A0(G,G.max));g.stroke()}
  for(let v=0;v<=G.max;v+=10){const a=A0(G,v),big=v%20==0,on=v<=G.v,r0=G.r+19,r1=r0+(big?11:6);g.strokeStyle=on?rgba(stopsAt(st,Math.min(1,v/G.v)),.95):'rgba(255,255,255,.30)';g.lineWidth=big?2.4:1.6;g.beginPath();g.moveTo(G.x+r0*Math.cos(a),G.y+r0*Math.sin(a));g.lineTo(G.x+r1*Math.cos(a),G.y+r1*Math.sin(a));g.stroke()}
  g.globalCompositeOperation='lighter';
  const strands=[...Array(13)].map((_,k)=>({a:(R()-.5)*22,p:R()*6.3,w:1.3+R()*2.6,h:.7+R()*1.7,b:.35+R()*.65,s:R()*.12,q:R()*6.3}));
  for(const[lw,al]of[[24,.010],[11,.020],[4.5,.042],[1.7,.62]])for(const s of strands){for(let i=0;i<N;i++){const t=i/N,t2=(i+1.6)/N;if(t<s.s*.8)continue;const env=Math.sin(Math.PI*Math.min(1,.10+t*.90))**.55;const rr=t=>G.r+(s.a*env)*(.72+.28*Math.sin(s.p+s.w*t*3))+1.6*Math.sin(s.q+t*9);
    const a=A0(G,G.v*t),b=A0(G,G.v*Math.min(1,t2)),c=stopsAt(st,t),fi=Math.min(1,(t-s.s*.8)*9)*(.35+.65*t);g.strokeStyle=rgba(c,al*s.b*fi);g.lineWidth=lw*(lw<3?s.h:1);g.beginPath();g.moveTo(G.x+rr(t)*Math.cos(a),G.y+rr(t)*Math.sin(a));g.lineTo(G.x+rr(t2)*Math.cos(b),G.y+rr(t2)*Math.sin(b));g.stroke()}}
  const a=A0(G,G.v),hx=G.x+G.r*Math.cos(a),hy=G.y+G.r*Math.sin(a),hc=stopsAt(st,1);
  for(const[r,al]of[[70,.30],[34,.45],[15,.9]]){const q=g.createRadialGradient(hx,hy,0,hx,hy,r);q.addColorStop(0,rgba(mixc(hc,[255,255,255],r<20?.85:.15),al));q.addColorStop(1,rgba(hc,0));g.fillStyle=q;g.beginPath();g.arc(hx,hy,r,0,7);g.fill()}
  g.save();g.translate(hx,hy);g.rotate(a);const q=g.createLinearGradient(-34,0,34,0);q.addColorStop(0,'rgba(255,255,255,0)');q.addColorStop(.5,'rgba(255,245,235,.95)');q.addColorStop(1,'rgba(255,255,255,0)');g.fillStyle=q;g.beginPath();g.ellipse(0,0,30,2.1,0,0,7);g.fill();g.restore();
 })}
// Two renders of the same thing, dark and lit: the lit one shows as far as the speed.
function litGauge(on,o={}){return G=>{const N=48,a=v=>`${(50+0).toFixed(0)}`;const pts=[[G.x,G.y]];const R=o.reach||330;for(let i=0;i<=N;i++){const t=A0(G,-(o.lead??26)+(G.v+(o.lead??26))*i/N);pts.push([G.x+R*Math.cos(t),G.y+R*Math.sin(t)])}
  const deg=(A0(G,G.v)*180/Math.PI+90+360)%360,start=(A0(G,-(o.lead??26))*180/Math.PI+90+360)%360,sw=(deg-start+360)%360,e=o.soft??3;
  const m=`conic-gradient(from ${start}deg at ${G.x}px ${G.y}px,transparent 0,#000 ${o.fadeIn??14}deg,#000 ${sw-e}deg,transparent ${sw+e}deg),radial-gradient(circle at ${G.x}px ${G.y}px,#000 ${o.in??205}px,transparent ${o.outR??262}px)`;
  return `<div class="a" style="inset:0;background:url(${on}) center/cover;-webkit-mask-image:${m};mask-image:${m};mask-composite:intersect;-webkit-mask-composite:source-in"></div>${o.extra?o.extra(G):''}`}}
