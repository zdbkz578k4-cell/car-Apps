// Shared pieces of the drawings: faces, symbols, the Quran's cover, the row of places.
const F=[['Alexandria',[300,400,500,600,700]],['ReemKufi',[500,700]]];
document.head.insertAdjacentHTML('beforeend','<style>'+F.map(([n,w])=>w.map(x=>`@font-face{font-family:${n};font-weight:${x};src:url(fonts/${n}-${x}.ttf)}`).join('')).join('')+`
*{box-sizing:border-box;margin:0;padding:0}html,body{width:1280px;height:720px;overflow:hidden;background:#050607}
body{font-family:Alexandria;color:#fff;direction:rtl;position:relative;-webkit-font-smoothing:antialiased}
.a{position:absolute}.ltr{direction:ltr}svg{display:block;overflow:visible}</style>`);
const P={Quran:"M12 6.5C10 5 7 4.5 3 5v13c4-.5 7 0 9 1.5M12 6.5C14 5 17 4.5 21 5v13c-4-.5-7 0-9 1.5M12 6.5V19.5",
Podcast:"M12 3a3.5 3.5 0 0 1 3.5 3.5v5a3.5 3.5 0 0 1-7 0v-5A3.5 3.5 0 0 1 12 3zM5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3M8.5 21h7",
Adab:"M20 4C12 4 7 8.5 6 16l-2 4M6 16c7 .5 12-3.5 14-12M9 13h6",Radio:"M4 9h16v11H4zM7 9l11-5M8.5 14.5a.01.01 0 1 0 .01 0M13 13h4M13 16.5h4",
Maps:"M12 21s7-6.2 7-11.5a7 7 0 1 0-14 0C5 14.8 12 21 12 21zM12 12a2.5 2.5 0 1 0 0-5a2.5 2.5 0 0 0 0 5z",
Call:"M6 3h3.5l1.5 5-2.3 1.6a12 12 0 0 0 5.7 5.7L16 13l5 1.5V18a3 3 0 0 1-3 3A15 15 0 0 1 3 6a3 3 0 0 1 3-3z",
Apps:"M5 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM15 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM5 14h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1zM15 14h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z",
Voice:"M4 10v4M8 6.5v11M12 3.5v17M16 7.5v9M20 10v4",Bell:"M6 16V11a6 6 0 1 1 12 0v5l1.5 2h-15zM10 21h4",Sun:"M12 8a4 4 0 1 0 0 8a4 4 0 0 0 0-8zM12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.4 1.4M17.6 17.6L19 19M19 5l-1.4 1.4M6.4 17.6L5 19",
Turn:"M8 21v-8a4 4 0 0 1 4-4h8M15 4l5 5-5 5"};
const S={Play:"M8.2 4.6c0-1 1.1-1.6 2-1.1l10.6 6.9c.8.5.8 1.7 0 2.2L10.200 19.500c-.9.6-2 0-2-1.100z",Pause:"M7 4h3a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM14 4h3a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-3a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
Prev:"M5.500 5a1 1 0 0 1 2 0v14a1 1 0 0 1-2 0zM19 5.900v12.200c0 .9-1 1.400-1.700.9L9 12.900a1.100 1.100 0 0 1 0-1.800L17.300 5c.7-.5 1.700 0 1.700.9z",Next:"M18.500 5a1 1 0 0 0-2 0v14a1 1 0 0 0 2 0zM5 5.900v12.200c0 .9 1 1.400 1.700.9L15 12.900a1.100 1.100 0 0 0 0-1.800L6.700 5C6 4.500 5 5 5 5.900z"};
const line=(n,s,c='#fff',w=1.9)=>`<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"><path d="${P[n]}"/></svg>`;
const solid=(n,s,c='#fff')=>`<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="${c}"><path d="${S[n]}"/></svg>`;
// Stars in an octagon-and-square tiling, by Hankin's method: from the middle of each side, two lines at an angle, each up to its neighbour's.
function stars(W,H,a,deg,ox=0,oy=0){
  const th=deg*Math.PI/180,seg=[],R=a/2/Math.sin(Math.PI/8),D=a*(1+Math.SQRT2);
  function poly(cx,cy,n,rad,rot){const v=[...Array(n)].map((_,i)=>[cx+rad*Math.cos(rot+i*2*Math.PI/n),cy+rad*Math.sin(rot+i*2*Math.PI/n)]);
    const e=v.map((p,i)=>{const q=v[(i+1)%n];const m=[(p[0]+q[0])/2,(p[1]+q[1])/2],l=Math.hypot(q[0]-p[0],q[1]-p[1]);return{m,d:[(q[0]-p[0])/l,(q[1]-p[1])/l]}});
    const turn=(d,t)=>[d[0]*Math.cos(t)-d[1]*Math.sin(t),d[0]*Math.sin(t)+d[1]*Math.cos(t)];
    e.forEach((x,i)=>{const y=e[(i+1)%n];const u=turn(x.d,th),w=turn([-y.d[0],-y.d[1]],-th);const det=u[0]*-w[1]+u[1]*w[0];if(Math.abs(det)<1e-6)return;
      const dx=y.m[0]-x.m[0],dy=y.m[1]-x.m[1],t=(dx*-w[1]+dy*w[0])/det;const p=[x.m[0]+u[0]*t,x.m[1]+u[1]*t];seg.push([x.m,p,y.m])})}
  for(let i=-1;i*D<W+2*D;i++)for(let j=-1;j*D<H+2*D;j++){const x=ox+i*D,y=oy+j*D;poly(x,y,8,R,Math.PI/8);poly(x+D/2,y+D/2,4,a/Math.SQRT2,Math.PI/4+Math.PI/4)}
  return seg.map(s=>'M'+s.map(p=>p.map(v=>v.toFixed(2)).join(' ')).join('L')).join('')}
function khatam(cx,cy,r,n=8,k=.765,rot=0){let d='';for(let i=0;i<2*n;i++){const q=i%2?r*k:r,t=rot+i*Math.PI/n;d+=(i?'L':'M')+(cx+q*Math.cos(t)).toFixed(2)+' '+(cy+q*Math.sin(t)).toFixed(2)}return d+'Z'}
let uid=0;
function cover(w,h,o={}){const id='c'+(uid++),cx=o.cx??w/2,cy=o.cy??h/2,r=o.r??Math.min(w,h)*.33,c=Object.assign({hi:'#12805f',mid:'#0a4a38',lo:'#04211a',gold:'#f3d489',gold2:'#a77d34',ink:'#fff7e2'},o.colors||{});
  const pat=stars(w,h,o.cell??Math.min(w,h)*.135,o.deg??67.5,cx,cy);
  return `<svg width="${w}" height="${h}" viewBox="0 0 ${w} ${h}"><defs>
  <radialGradient id="${id}b" gradientUnits="userSpaceOnUse" cx="${cx}" cy="${cy}" r="${Math.max(w,h)*.78}"><stop offset="0" stop-color="${c.hi}"/><stop offset=".5" stop-color="${c.mid}"/><stop offset="1" stop-color="${c.lo}"/></radialGradient>
  <linearGradient id="${id}g" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="${w}" y2="${h}"><stop offset="0" stop-color="${c.gold}"/><stop offset=".55" stop-color="${c.gold2}"/><stop offset="1" stop-color="${c.gold}"/></linearGradient>
  <radialGradient id="${id}m" gradientUnits="userSpaceOnUse" cx="${cx}" cy="${cy}" r="${Math.max(w,h)*.72}"><stop offset="${r/(Math.max(w,h)*.72)*.9}" stop-color="#fff" stop-opacity=".95"/><stop offset="1" stop-color="#fff" stop-opacity=".18"/></radialGradient>
  <mask id="${id}k"><rect width="${w}" height="${h}" fill="url(#${id}m)"/></mask><clipPath id="${id}c"><rect width="${w}" height="${h}"/></clipPath></defs>
  <g clip-path="url(#${id}c)"><rect width="${w}" height="${h}" fill="url(#${id}b)"/>
  <g mask="url(#${id}k)" fill="none" stroke-linejoin="round"><path d="${pat}" stroke="#000" stroke-opacity=".35" stroke-width="${o.sw?o.sw*2.2:9}"/><path d="${pat}" stroke="url(#${id}g)" stroke-width="${o.sw??4.4}"/><path d="${pat}" stroke="${c.mid}" stroke-width="${(o.sw??4.4)*.42}"/></g>
  ${o.plain?'':`<path d="${khatam(cx,cy,r*1.12,16,.93)}" fill="${c.lo}" stroke="url(#${id}g)" stroke-width="2.5"/><circle cx="${cx}" cy="${cy}" r="${r*.93}" fill="url(#${id}b)" stroke="url(#${id}g)" stroke-width="1.6"/><circle cx="${cx}" cy="${cy}" r="${r*.87}" fill="none" stroke="${c.gold}" stroke-opacity=".5" stroke-width="1"/>
  ${o.top?`<text x="${cx}" y="${cy-r*.42}" text-anchor="middle" font-family="ReemKufi" font-weight="500" font-size="${r*.25}" fill="${c.gold}">${o.top}</text>`:''}
  <text x="${cx}" y="${cy+r*(o.dy??.2)}" text-anchor="middle" font-family="ReemKufi" font-weight="700" font-size="${r*(o.fs??.62)}" fill="${c.ink}">${o.text||''}</text>
  ${o.bottom?`<text x="${cx}" y="${cy+r*.68}" text-anchor="middle" font-family="Alexandria" font-weight="500" font-size="${r*.2}" fill="${c.gold}">${o.bottom}</text>`:''}`}</g></svg>`}
const PLACES=[['Quran','القرآن','#25c08a'],['Podcast','بودكاست','#6d8cff'],['Adab','أدب','#e08a5b'],['Radio','الراديو','#ffb238'],['Maps','الخرائط','#fff'],['Call','اتصال','#fff'],['Apps','التطبيقات','#fff'],['Voice','المساعد','#fff']];

// The rendered cover with the surah's name written in its medallion.
function relief(w,img,name,no,ink='#fff3d2',gold='#f6d58c'){return `<div style="position:relative;width:${w}px;height:${w}px;background:url(${img}) center/cover;text-align:center;direction:rtl"><div class="a" style="left:0;right:0;top:${w*.265}px;font:500 ${w*.092}px/1.2 ReemKufi;color:${gold}">سورة</div><div class="a" style="left:0;right:0;top:${w*.352}px;font:700 ${w*(name.length>4?.178:.24)}px/1.3 ReemKufi;color:${ink};text-shadow:0 ${w*.012}px ${w*.03}px rgba(0,0,0,.45)">${name}</div><div class="a" style="left:0;right:0;top:${w*.645}px;font:500 ${w*.075}px/1.2 Alexandria;color:${gold}">${no}</div></div>`}
