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

 if(!process.argv.includes('--icons')){
 const layout=JSON.parse(fs.readFileSync(out+'layout.json','utf8')),links=[];
 for(let a of layout)if(a)for(let link of a.links)links.push({...link,extra:false});
 for(let branch of await page.evaluate(()=>catalog.branchIds.slice(0,-1))){
  for(let school of branch==3?['frost','rune','spirit','fire','dark','heal']:[null]){
   await go(branch,school);
   const more=await page.evaluate(()=>{
    let paths=[];
    for(const n of [...document.querySelectorAll('.node')]){
     let a=by(n.dataset.skill);
     sel=a;draw();
     for(const path of document.querySelectorAll('path[data-to="'+a.ref+'"]')){
      let p=path.getAttribute('d').match(/-?[.0-9]+/g).map(Number),xy=[];
      for(let j=0;j<p.length;j+=2){
       let pt=new DOMPoint(p[j],p[j+1]).matrixTransform(path.getScreenCTM());xy.push(Math.round(pt.x),Math.round(pt.y))
      }
      paths.push({from:by(path.dataset.from).nativeIndex,to:a.nativeIndex,xy,extra:true})
     }
    }
    return paths
   });
   for(let p of more)if(!links.some(l=>l.from==p.from&&l.to==p.to))links.push(p)
  }
 }
 console.log('connections',links.length,'hidden',links.filter(e=>e.extra).length)
 const firearms=process.argv.includes('--firearms');
 if(firearms||process.argv.includes('--defense')){
   const old=require(out+'links.json'),isD=q=>firearms?q.to>=28&&q.to<=39:q.to>=106&&q.to<=116||q.to===144;
   const result=old.filter(q=>!isD(q)).concat(links.filter(isD));
   fs.writeFileSync(out+'links.json',JSON.stringify(result)+'\n');return;
 }
 fs.writeFileSync(out+'links.json',JSON.stringify(links));
 await go(6)
 await sty('body *{visibility:hidden!important}.node[data-skill="4.7.1"],.node[data-skill="4.7.1"] *{visibility:visible!important}.node[data-skill="4.7.1"] img{visibility:hidden!important}');
 for(let name of ['entry','needed','optional']){
  await page.evaluate(k=>{
    const n=document.querySelector('[data-skill="4.7.1"]');
    if(!window.proto)window.proto=n.innerHTML
    n.className='node '+k+(k=='entry'?' affordable':' locked')
    n.innerHTML=window.proto+(k=='entry'?document.querySelector('[data-skill="4.7.2"] .rise').outerHTML:'<b></b>');
  },name)
  await snap('node'+name,await shoot(),layout[91].x-85,layout[91].y-85,170,170)
 }
 await go(10);await only('aside .action');
 await page.evaluate(()=>{let b=document.querySelector('.action');b.textContent='Чтение…';b.style.setProperty('background','#434561','important')})
 await snap('reading',await shoot(),1161,858,490,70)
 }
 await sty('body *{visibility:hidden!important} #sigils,#sigils *{visibility:visible!important}')
 for(let slice=0;slice<2;slice++){
  await page.evaluate(slice=>{
    document.querySelector('#sigils')?.remove()
    let wrap=document.createElement('div');wrap.id='sigils';document.body.append(wrap)
    wrap.style.cssText='position:fixed;inset:0;z-index:190;display:grid;grid-template-columns:repeat(16,100px);grid-auto-rows:100px'
    for(const skill of all.filter(x=>!x.book)){
     let img=document.createElement('img');img.src=skill.icon;img.style.cssText='width:78px;height:78px;object-fit:contain;image-rendering:pixelated;margin:11px;filter:'+(slice?'saturate(.64) brightness(.92) drop-shadow(0 2px 1px #121325)':'drop-shadow(0 3px 1px #080b1caa)')
     wrap.append(img)
    }
  },slice)
  await snap('sigils'+slice,await shoot(),0,0,1600,900);
 }
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1})
