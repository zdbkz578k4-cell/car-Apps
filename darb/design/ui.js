// The structure: StradaOS's (a strip of places at the side, the time above, the speed in the middle with two cards and the player under it, a column of cards), filled with Darb's things. LOOK says how it's dressed.
const L=LOOK,$=h=>{const t=document.createElement('template');t.innerHTML=h.trim();return t.content.firstChild};
const box=(x,y,w,h,cls,inner,st='')=>`<div class="a ${cls}" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px;${st}">${inner}</div>`;
const NOW=Object.assign({clock:'6:12',icon:0,temp:19,sky:'صافٍ',greet:'مساء الخير',next:4,name:'العشاء',at:'6:47',left:'بعد 35 دقيقة',part:.61,eta:'6:34'},L.now||{});
const G0={x:486,y:290,r:172,from:200,sweep:220,max:220,v:L.speed??96};
document.head.insertAdjacentHTML('beforeend',`<style>
body{font-family:${L.font||'Alexandria'};color:${L.ink};background:${L.bg||'#000'}}
.card{border-radius:${L.r??26}px;background:${L.card};box-shadow:${L.shadow};${L.blur?`backdrop-filter:${L.blur};`:''}}
.card:after{content:'';position:absolute;inset:0;border-radius:inherit;padding:${L.edgeW??1}px;background:${L.edge};-webkit-mask:linear-gradient(#000 0 0) content-box exclude,linear-gradient(#000 0 0);mask:linear-gradient(#000 0 0) content-box exclude,linear-gradient(#000 0 0);pointer-events:none}
.num{font-family:${L.num||L.font||'Alexandria'};direction:ltr;font-variant-numeric:tabular-nums lining-nums}.dim{color:${L.dim}}.acc{color:${L.acc}}
.t1{white-space:nowrap;overflow:hidden;text-overflow:ellipsis;padding-bottom:5px;margin-bottom:-5px}.n{direction:ltr;unicode-bidi:isolate}.row{display:flex;align-items:center}
.btn{display:grid;place-items:center;border-radius:50%}
</style>`);
let H='';
if(L.plate)H+=`<div class="a" style="inset:0;background:url(${L.plate}) center/cover"></div>`;
if(L.under)H+=L.under;
if(L.gauge)H+=L.gauge(G0);
// --- above
H+=box(24,10,640,66,'row ltr',`<div class="num" style="font-size:47px;font-weight:${L.clockW??600};letter-spacing:-1px;color:${L.clock||L.acc};line-height:1">${NOW.clock}</div>
 <i style="width:1px;height:34px;background:${L.line};margin:0 18px"></i><div style="direction:rtl;font-size:17px;line-height:1.35"><b style="font-weight:600">الأربعاء</b><br><span class="dim" style="font-size:16px">21 رجب 1448</span></div>
 <i style="width:1px;height:34px;background:${L.line};margin:0 18px"></i>${NOW.icon?sunIcon(36):moonIcon(34)}<div class="num" style="font-size:27px;font-weight:500;margin-left:10px">${NOW.temp}°</div><div class="dim" style="direction:rtl;font-size:16px;margin-left:12px;line-height:1.35">${NOW.sky}<br><span class="num" style="font-size:15px;display:inline-block">24° / 13°</span></div>`);
H+=box(866,10,396,66,'row ltr',`<div style="flex:1"></div><div class="dim" style="font-size:17px;margin-right:16px;direction:rtl">${NOW.greet}</div>${line('Bell',25,L.ink,1.8)}<i style="width:16px"></i>
 <div class="btn" style="width:52px;height:52px;background:${L.mic||L.chip};box-shadow:${L.micSh||'none'}">${line('Voice',27,L.micInk||L.ink,2)}</div>`);
// --- the places
const PL=[['Quran','القرآن'],['Podcast','بودكاست'],['Adab','أدب'],['Radio','الراديو'],['Maps','الخرائط'],['Call','الهاتف'],['Apps','التطبيقات']];
H+=box(18,84,90,620,'card rail',PL.map((p,i)=>`<div class="a" style="left:0;right:0;top:${9+i*86}px;height:86px;display:grid;place-items:center"><div style="width:78px;height:82px;border-radius:${L.selR??30}px;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px;${i==0?L.sel:''}">${line(p[0],30,i==0?(L.selInk||L.ink):(L.railInk||L.ink),1.8)}<div style="font-size:15.5px;line-height:1.3;white-space:nowrap;font-weight:${i==0?600:500};color:${i==0?(L.selInk||L.ink):L.railDim||L.dim}">${p[1]}</div></div></div>`).join(''),`border-radius:${L.railR??45}px;${L.railCss||''}`);
// --- the speed
H+=box(G0.x-200,G0.y-78,400,130,'num',`${G0.v}`,`text-align:center;font-size:${L.speedSize??122}px;line-height:130px;font-weight:${L.speedW??600};letter-spacing:${L.speedLs??-5}px;${L.speedCss||''}`);
H+=box(G0.x-100,G0.y+46,200,30,'',`كم/س`,`text-align:center;font-size:21px;color:${L.unit||L.dim};line-height:30px;font-weight:500`);
const chev=(x,d)=>box(x,G0.y-24,48,48,'btn',`<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="${L.dim}" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="${d}"/></svg>`);
H+=chev(134,'M15 5l-7 7 7 7')+chev(792,'M9 5l7 7-7 7');
// --- go on with
H+=box(126,390,722,24,'',`<span class="dim" style="font-size:16.5px;font-weight:500">تابع من حيث وقفت</span>`,'line-height:24px;padding:0 14px;text-align:right');
const go=(x,w,ic,a,b,f,left)=>box(x,418,w,94,'card',`<div class="row" style="height:72px;padding:6px 14px 0;gap:13px"><div class="btn" style="width:46px;height:46px;border-radius:${L.icR??15}px;background:${L.tile};flex:none">${line(ic,25,L.tileInk||L.acc,1.9)}</div><div style="min-width:0;flex:1"><div class="t1" style="font-size:19.5px;font-weight:600;line-height:1.32">${a}</div><div class="t1 dim" style="font-size:16px;line-height:1.38">${b}</div></div><div class="num dim" style="font-size:16px;font-weight:500">${left}</div></div>
 <div class="a" style="left:16px;right:16px;bottom:14px;height:4px;border-radius:2px;background:${L.track}"><div style="position:absolute;right:0;top:0;bottom:0;width:${f*100}%;border-radius:2px;background:${L.fill||L.acc}"></div></div>`,L.goCss||'');
H+=go(491,357,'Adab','قول على قول','حسن الكرمي · الحلقة 12',.62,'17:40')+go(126,353,'Podcast','بودكاست أسمار','الحلقة 108',.28,'41:05');
// --- the player
const PY=526,PH=178;
H+=box(126,PY,722,PH,'card player',`
 <div class="a" style="right:18px;top:18px;width:142px;height:142px;border-radius:${L.coverR??20}px;overflow:hidden;box-shadow:${L.coverSh||'0 10px 26px rgba(0,0,0,.45)'}">${L.cover}</div>
 <div class="a" style="right:180px;top:18px;width:300px"><div style="font-size:16.5px;font-weight:600;color:${L.acc}">القرآن الكريم</div><div class="t1" style="font-size:${L.titleS??31}px;font-weight:700;line-height:1.4;font-family:${L.display||'inherit'}">سورة الكهف</div><div class="t1 dim" style="font-size:18px;line-height:1.45">محمود خليل الحصري</div></div>
 <div class="a row ltr" style="left:22px;top:20px;gap:14px"><div class="btn" style="width:56px;height:56px;background:${L.chip}">${solid('Prev',27,L.ink)}</div><div class="btn" style="width:78px;height:78px;background:${L.play};box-shadow:${L.playSh||'none'}">${solid('Pause',36,L.playInk||'#fff')}</div><div class="btn" style="width:56px;height:56px;background:${L.chip}">${solid('Next',27,L.ink)}</div></div>
 <div class="a ltr" style="left:22px;right:180px;bottom:20px;height:34px">${(L.progress||bar)(520,34,.34)}</div>`);
function bar(w,h,f){return `<div class="row" style="height:${h}px;gap:14px"><span class="num" style="font-size:16px;font-weight:500">14:22</span><div style="flex:1;height:6px;border-radius:3px;background:${L.track};position:relative"><div style="position:absolute;left:0;top:0;bottom:0;width:${f*100}%;border-radius:3px;background:${L.fill||L.acc};box-shadow:${L.fillSh||'none'}"></div><div style="position:absolute;left:${f*100}%;top:50%;width:18px;height:18px;margin:-9px;border-radius:50%;background:${L.knob||'#fff'};box-shadow:${L.knobSh||'0 2px 8px rgba(0,0,0,.4)'}"></div></div><span class="num dim" style="font-size:16px;font-weight:500">42:10</span></div>`}
// --- the prayers
const T=[['الفجر','5:13'],['الظهر','11:56'],['العصر','2:57'],['المغرب','5:17'],['العشاء','6:47']];
H+=box(866,84,396,226,'card',`<div class="a" style="right:22px;top:16px"><div class="dim" style="font-size:16.5px;font-weight:500">الصلاة القادمة</div><div style="font-size:35px;font-weight:700;line-height:1.35;font-family:${L.display||'inherit'}">${NOW.name}</div><div class="acc" style="font-size:18.5px;font-weight:600">${NOW.left}</div></div>
 <div class="a num" style="left:24px;top:32px;font-size:62px;font-weight:${L.prayW??300};letter-spacing:-2px;line-height:1">${NOW.at}</div>
 <div class="a" style="left:14px;right:14px;bottom:12px;height:88px">${(L.day||day)(368,88)}</div>`,L.prayCss||'');
function day(w,h){const n=T.length,xs=T.map((_,i)=>w-34-(w-68)*i/(n-1)),y=i=>31-26*Math.sin(Math.PI*i/(n-1)),N=60;let d='';for(let i=0;i<=N;i++){const t=(n-1)*i/N;d+=(i?'L':'M')+(w-34-(w-68)*i/N).toFixed(1)+' '+y(t).toFixed(1)}
 return `<svg width="${w}" height="${h}" class="a" style="overflow:visible;left:0;top:0"><path d="${d}" fill="none" stroke="${L.track}" stroke-width="3"/><path d="${d}" fill="none" stroke="${L.fillS||L.acc}" stroke-width="3" stroke-linecap="round" pathLength="100" stroke-dasharray="${(NOW.next-1+NOW.part)/4*100} 200"/>${T.map((_,i)=>i==NOW.next?`<circle cx="${xs[i]}" cy="${y(i)}" r="13" fill="${L.acc}" opacity=".25"/><circle cx="${xs[i]}" cy="${y(i)}" r="7" fill="${L.acc}"/>`:`<circle cx="${xs[i]}" cy="${y(i)}" r="5" fill="${i<NOW.next?(L.fillS||L.acc):L.trackDot||L.track}"/>`).join('')}</svg>
 ${T.map((p,i)=>`<div class="a" style="left:${xs[i]-36}px;width:72px;top:46px;text-align:center;line-height:1.28"><div style="font-size:15.5px;font-weight:${i==NOW.next?700:500};color:${i==NOW.next?L.ink:L.dimS||L.dim}">${p[0]}</div><div class="num" style="font-size:15.5px;font-weight:${i==NOW.next?700:500};color:${i==NOW.next?L.ink:L.dimS||L.dim}">${p[1]}</div></div>`).join('')}`}
// --- kept at hand
H+=box(866,324,396,88,'card',`<div class="row" style="height:88px;padding:0 20px;gap:14px;justify-content:space-between"><div style="font-size:19px;font-weight:600;line-height:1.35">مفضّلتك<br><span class="dim" style="font-size:16px;font-weight:500">بلمسة واحدة</span></div><div class="row" style="gap:12px">${(L.fav||[]).map(c=>`<div style="width:58px;height:58px;border-radius:${L.favR??29}px;overflow:hidden;box-shadow:${L.favSh||'0 4px 12px rgba(0,0,0,.35)'}">${c}</div>`).join('')}</div></div>`);
// --- the map
H+=box(866,426,396,278,'card',`<div class="a" id="map" style="inset:${L.mapInset??0}px;border-radius:${(L.r??26)-(L.mapInset??0)}px;overflow:hidden"></div>
 <div class="a row" style="left:14px;right:14px;top:12px;height:78px;border-radius:${Math.min(22,(L.r??26)-4)}px;background:${L.turn};padding:0 16px;gap:14px;${L.turnCss||''}">${line('Turn',42,L.turnInk||'#fff',2.6)}<div style="flex:1;min-width:0;color:${L.turnInk||'#fff'}"><div style="font-size:26px;font-weight:700;line-height:1.25"><span class="n">300</span> م</div><div class="t1" style="font-size:17px;opacity:.88;line-height:1.3;margin-top:3px">يمينًا إلى طريق البحر</div></div></div>
 <div class="a row" style="right:14px;bottom:14px;height:38px;border-radius:19px;background:${L.eta||L.turn};padding:0 16px;font-size:17px;font-weight:600;gap:7px;color:${L.etaInk||L.turnInk||'#fff'}"><span class="n">${NOW.eta}</span><span style="opacity:.5">·</span><span><span class="n">14.2</span> كم</span></div>`);
document.body.innerHTML=H;
document.getElementById('map').appendChild(townMap(396-2*(L.mapInset??0),278-2*(L.mapInset??0),L.map,Object.assign({hy:.78,cam:300,seed:9},L.mapO||{})));
if(L.after)L.after(G0);
function moonIcon(s){return `<svg width="${s}" height="${s}" viewBox="0 0 24 24"><path d="M20 14.5A8.500 8.500 0 1 1 9.500 4a7 7 0 0 0 10.500 10.500z" fill="${L.moonC||L.ink}"/></svg>`}

function sunIcon(s){const c=L.moonC||L.ink;return `<svg width="${s}" height="${s}" viewBox="0 0 24 24"><circle cx="12" cy="12" r="4.700" fill="${c}"/>${[...Array(8)].map((_,i)=>{const a=i*Math.PI/4;return `<path d="M${12+7.300*Math.cos(a)} ${12+7.300*Math.sin(a)}L${12+10*Math.cos(a)} ${12+10*Math.sin(a)}" stroke="${c}" stroke-width="2" stroke-linecap="round"/>`}).join('')}</svg>`}
