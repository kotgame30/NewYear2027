// Exercise only local, prepared game evidence. No connections or user profile.
const {chromium}=require('playwright');
const {join,resolve}=require('node:path');
const {pathToFileURL,fileURLToPath}=require('node:url');
const assert=require('node:assert/strict');
const fs=require('node:fs');
(async()=>{
 const [base,dest,browserPath]=process.argv.slice(2);
 const sketch=process.argv.includes('--preview');
 const browser=await chromium.launch({executablePath:browserPath, headless:true, args:['--disable-gpu','--mute-audio']});
 try{
  const page=await browser.newPage({viewport:{width:1440,height:960}});
  const bad=[],labels=new Set();let count=0;
  await page.route(/https?:.*/,r=>{bad.push(r.request().url());r.abort()});
  page.on('pageerror',err=>{bad.push(err.message);console.error(err.message)});
  const file=pathToFileURL(resolve(base,'MAP.html')).href;
  await page.goto(file);
  const id=k=>page.locator('#'+k);
  const check=async w=>{
   const layout=await page.evaluate(()=>{
    const rects=[...document.querySelectorAll('#dots button')].map(b=>b.getBoundingClientRect());
    const container=document.querySelector('#frame').getBoundingClientRect();
    let errors=[];
    for(const [i,a] of rects.entries()){
      if(a.left<container.left||a.right>container.right||a.top<container.top||a.bottom>container.bottom)errors.push('edge '+i);
      for(const b of rects.slice(i+1))if(Math.min(a.right,b.right)-Math.max(a.left,b.left)>.2&&Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top)>.2)errors.push('collision '+i)
    }
    return {overflow:document.documentElement.scrollWidth>innerWidth,errors,title:document.querySelector('#title').textContent}
   });
   assert(!layout.overflow,'width '+w+' '+layout.title);
   assert.deepEqual(layout.errors,[],layout.title+' '+w+' '+layout.errors);
   assert.equal(await page.locator('#dots button[aria-pressed=true]').count(),1);
   assert.equal(await page.locator('#steps button[aria-pressed=true]').count(),1);
   if(!sketch){
    await id('shot').evaluate(e=>e.decode());
    for(const a of await page.locator('a').evaluateAll(arr=>arr.map(a=>a.href))){
     const u=new URL(a);assert(u.protocol==='file:'&&fs.existsSync(fileURLToPath(u)),a)
    }
   }
   count++;labels.add(layout.title);
  };
  for(let w of [1440,996,768,390,320]){
   await page.setViewportSize({width:w,height:w<600?840:975});
   for(let j=0;j<4;j++){
    await page.locator('#floors button').nth(j).click();
    await check(w);
    const step=page.locator('#steps button');
    for(let i=1;i<await step.count();i++){
      await step.nth(i).click();await check(w)
    }
    await page.locator('#dots button').last().click();await check(w);
    if(w===1440||w===390){
     await page.evaluate(()=>window.scrollTo(0,0));
     await page.screenshot({path:join(dest,(sketch?'draft-':'')+'map-'+j+'-'+w+'.png'),fullPage:true})
    }
    if(j===1){
     await id('bins').check();await check(w);
     assert.equal(await step.count(),11);
     for(let i=1;i<11;i++){await step.nth(i).click();await check(w)}
     if(w===1440){
      await page.evaluate(()=>window.scrollTo(0,0));
      await page.screenshot({path:join(dest,(sketch?'draft-':'')+'map-bins.png'),fullPage:true})
     }
     await id('bins').uncheck();await check(w)
    }
   }
  }
  await page.goto(file+'#wheel');await page.reload();
  assert.equal(await id('title').textContent(),'Вентиляция');
  await id('next').click();await id('next').click();
  assert.equal(await id('title').textContent(),'Нижняя остановка');
  await id('back').click();
  assert.equal(await id('title').textContent(),'Клеть лифта');
  await page.goto(file+'#box11');await page.reload();
  assert(await id('bins').isChecked());await check(320);
  if(!sketch){
    await id('link').click();await page.waitForSelector('details#box11[open]');
    assert.equal(await page.locator('details.bin[open]').count(),1)
  }
  await page.goto(file+'#portal');await page.reload();
  const movie=id('film'),targets=page.locator('#chapters button');
  for(const w of [1440,390,320]){
   await page.setViewportSize({width:w,height:w<600?840:975});
   await id('follow').click();await page.waitForFunction(()=>document.querySelector('video').currentTime>0,{},{timeout:8000});
   await movie.evaluate(m=>m.pause());
   assert.equal(await targets.count(),21);
   for(const i of w===1440?Array.from({length:21},(_,i)=>i):[0,4,6,9,13,16,18,20]){
    const b=targets.nth(i),name=await b.getAttribute('data-at');
    await b.click();
    await page.waitForFunction(()=>{const v=document.querySelector('video');return !v.seeking&&v.readyState>1},{},{timeout:9000});
    assert.equal(await b.getAttribute('aria-pressed'),'true',name+' '+w+' '+bad.join(' '));
    assert.equal(await page.locator('#chapters [aria-pressed=true]').count(),1);
    const snap=await page.evaluate(()=>{
     const overlay=document.querySelector('#progress');
     const [w,h]=[overlay.width,overlay.height];
     const {data}=overlay.getContext('2d').getImageData(0,0,w,h);
     return {title:document.querySelector('#spot').textContent,area:document.querySelector('#chart').getAttribute('aria-label'),
       pixels:data.filter((v,j)=>j%4===3&&v>=180).length,scroll:document.documentElement.scrollWidth>innerWidth,
       label:document.querySelector('#place').textContent,xyz:document.querySelector('#live').textContent,duration:document.querySelector('video').duration}
    });
    assert(snap.pixels>135&&!snap.scroll&&snap.title.length>3&&snap.label.length>12&&/^X .+Y .+Z .+♥ /.test(snap.xyz),JSON.stringify(snap));
    if(i===6)assert.match(snap.xyz,/Y 103\.0/);
    if(i===20)assert.match(snap.xyz,/Y 141\.0/);
    if(i===0)assert.match(snap.xyz,/Y 69\.0/);
    if(i===18)assert.match(snap.xyz,/Y 65\.0/);
    assert(Math.abs(snap.duration-297.3)<.055);
    if(w===1440&&[0,4,6,13,18].includes(i)||w===390&&i===9){
       await page.evaluate(()=>window.scrollTo(0,0));
       await page.screenshot({path:join(dest,(sketch?'draft-':'')+'follow-'+name+'-'+w+'.png'),fullPage:true})
    }
   }
   await targets.first().click();
   await page.waitForFunction(()=>!document.querySelector('video').seeking);
   const p=await id('progress').boundingBox();
   await id('progress').click({position:{x:p.width-23,y:44}});
   await page.waitForFunction(()=>document.querySelector('video').currentTime>23,{},{timeout:3000});
   await movie.evaluate(m=>m.play());
   await page.waitForFunction(()=>document.querySelector('#spot').textContent.includes('Вход под'),{},{timeout:4000});
   await id('follow').click();assert(await movie.evaluate(m=>m.paused));await check(w)
  }
  await page.goto(file+'#film-elm');await page.reload();
  await page.waitForFunction(()=>document.querySelector('video').currentTime>266&&document.querySelector('video').readyState>1);
  assert.equal(await id('spot').textContent(),'Стекольщик');
  console.log('PASS 21 chapters, distinct layers at descent, escape, keyboard-accessible seek and click, 3 widths');
  assert.equal(labels.size,31);assert.deepEqual(bad,[]);
  console.log('PASS',count,'selections on 4 plans, 20 stops, 11 containers, 5 widths');
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exit(1)});
