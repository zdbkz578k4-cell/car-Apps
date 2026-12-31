// node map.cjs <look> <wide|card> <from> <to> <step>
const {chromium}=require('playwright'),fs=require('fs'),F=process.env.DARB_FILM||__dirname+'/out';
(async()=>{
 const [,,look,kind,from,to,step]=process.argv,D=JSON.parse(fs.readFileSync(F+'/drive.json')),b=await chromium.launch(),p=await b.newPage({viewport:{width:800,height:600}});
 p.on('pageerror',e=>console.log('page error',e.message));
 await p.goto('file://'+__dirname+'/map.html');
 const {straight,arc,r}=D,f0=D.frames[0],X0=f0.x,Y=f0.y+straight+r;
 const at=s=>s<straight?[X0,f0.y+s]:s<straight+arc?[X0+r-r*Math.cos((s-straight)/r),Y-r+r*Math.sin((s-straight)/r)]:[X0+r+s-straight-arc,Y];
 const K={wide:[1536,598,{cam:300,hx:.375,hy:.70,f:1010,seed:9,arrow:21}],card:[376,490,{cam:300,hx:.5,hy:.74,f:760,seed:9,arrow:17}]}[kind];
 for(let i=+from;i<Math.min(+to,D.frames.length);i+=+step){const f=D.frames[i],way=[];
  for(let s=f.s;s<f.s+900;s+=(s>straight-4&&s<straight+arc+4)?2:(s<straight?Math.min(40,Math.max(2,straight-s)):40))way.push(at(s));
  const j=await p.evaluate(([l,f,w,k])=>frame(l,f,w,k[0],k[1],k[2]),[look,f,way,[K[0],K[1],{...K[2],t:i/30}]]);
  fs.writeFileSync(`${F}/map/${look}_${kind}_${String(i).padStart(4,'0')}.jpg`,Buffer.from(j,'base64'))}
 await b.close()})();
