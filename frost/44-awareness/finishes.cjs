// Build-time only. Export individual, transparent UI sprites from Aurora CSS and SVG.
const fs=require('fs'),path=require('path'),sharp=require('sharp');
const root=path.resolve(process.argv[2]),out=__dirname+'/res/assets/frosteye/textures/folio2/';
fs.mkdirSync(out,{recursive:true});
(async()=>{
 const browser=await require('playwright').chromium.launch({channel:'msedge'});
 try{
 const page=await browser.newPage({viewport:{width:1672,height:941}});
 await page.goto(require('url').pathToFileURL(root+'/index.html').href+'?skill=alchemy.identify');
 await page.waitForTimeout(500);
 await page.evaluate(()=>{reduced=true;clearMotion();ranks={'4.7.1':1};pts=136;go(6);});
 await page.addStyleTag({content:'*,*::before,*::after{transition:none!important;animation:none!important} canvas,.oldScene,#exhibit{display:none!important}html,body{background:transparent!important}'});
 const shoot=async()=>{await page.evaluate(async()=>{await document.fonts.ready;await Promise.all([...document.images].map(x=>x.decode().catch(()=>{})))});return page.screenshot({omitBackground:true})};
 const snap=async(name,img,x,y,w,h)=>sharp(img).extract({left:x,top:y,width:w,height:h}).png().toFile(out+name+'.png');
 const sty=async content=>{await page.evaluate(css=>{let e=document.querySelector('#sliceStyle')||document.createElement('style');e.id='sliceStyle';document.head.append(e);e.textContent=css},content)};
 const only=async sel=>sty('body *{visibility:hidden!important}'+sel.split(',').map(s=>s+','+s+' *').join(',')+'{visibility:visible!important}');
 const go=async(br,school)=>page.evaluate(([n,s])=>{go(n,all.find(y=>y.b===n&&(!s||s===y.school)));clearMotion()},[br,school]);

 const meta=[];
 for(let i=0;i<159;i++){const m=await sharp(out+'../skills/a'+i+'.png').metadata();meta.push(m.width/m.height)}
 fs.writeFileSync(out+'aspect.json',JSON.stringify(meta));
 await only('#points b');
 for(let i=0;i<=9;i++){
   const [x,y,w,h]=await page.evaluate(i=>{let b=document.querySelector('#points b');b.textContent=i;let r=b.getBoundingClientRect();return [r.left,r.top,r.width,r.height].map(Math.round)},i);
   console.log(i,x,y,w,h);await snap('num'+i,await shoot(),x-1,y-2,w+2,h+4)
 }
 for(let [key,svg,x,y] of [
 ['star','<path d="M24 0 L28 19 L44 24 L28 29 L24 48 L20 29 L4 24 L20 19Z" fill="#fff"/>' ,48,48],
 ['spark','<circle cx="32" cy="32" r="32" fill="url(#r)"/>',64,64],
 ['beam','<path d="M0 0H4V16H0Z" fill="url(#l)"/>',4,16],
 ['remove','<path d="M14 2H68L80 14V68L68 80H14L2 68V14Z" fill="#341e29" stroke="#f6af75" stroke-width="3"/><path d="M31 31L51 51M31 51L51 31" fill="none" stroke="#ffd19e" stroke-width="6"/>',82,82]]){
  await sharp(Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="'+x+'" height="'+y+'"><defs><radialGradient id="r"><stop stop-color="#fff" stop-opacity="1"/><stop offset="0.35" stop-color="#fff" stop-opacity=".47"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient><linearGradient id="l" x2="0" y2="100%">'+[0,.12,.32,.88,1,.88,.32,.12,0].map((s,i)=>'<stop offset="'+(i/8)+'" stop-color="#fff" stop-opacity="'+s+'"/>').join('')+'</linearGradient></defs>'+svg+'</svg>')).png().toFile(out+key+'.png')
 }
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1})
