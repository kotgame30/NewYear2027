// Run from the isolated checkout. Requires Playwright and local Edge.
const fs=require('node:fs');
const {chromium}=require('playwright'),path=require('node:path'),{pathToFileURL}=require('node:url');
const assert=require('node:assert/strict');
(async()=>{
 assert(/^(?:web[0-9]+|Delivery)$/.test(process.argv[2]));
 assert.equal(fs.realpathSync(process.cwd()),fs.realpathSync(path.resolve(__dirname,'../../../..')));
 assert.equal(fs.realpathSync('runs'),path.resolve('runs'));
 const options={executablePath:process.env.MAGPIE_EDGE||'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',headless:true,args:['--disable-gpu','--mute-audio','--disable-background-networking','--no-first-run']};
 const b=await chromium.launch(options);
 try{
 const page=await b.newPage({viewport:{width:1440,height:950},reducedMotion:'reduce'});
 const errors=[];page.on('pageerror',err=>errors.push(String(err)));page.on('requestfailed',q=>{if(q.resourceType()==='media'&&/\/(Theatre|Walk)\.mp4$/.test(q.url())&&q.failure()?.errorText==='net::ERR_ABORTED')return;errors.push(q.url())});
 await page.goto(pathToFileURL(path.resolve('runs',process.argv[2],'index.html')).href);
 assert.deepEqual(errors,[]);
 await page.screenshot({path:'runs/poster-full.png'});
 const v=await page.locator('#views button').count();
 assert.equal(v,await page.locator('#directory option').count());
 const available=new Set(await page.locator('#directory option').evaluateAll(opt=>opt.map(o=>o.value)));
 assert.equal(available.size,v);
 for(const key of ['stage','tallow','box_flame','plate_descent','run_ballet'].filter(k=>available.has(k))){
    await page.selectOption('#directory',key);
    await page.waitForFunction(k=>document.querySelector('#now').src.endsWith('/'+k+'.png'),key);
    assert.equal(await page.locator('#directory').inputValue(),key);
 }
 await page.selectOption('#directory','stage');
 for(let i=0;i<v;i++){await page.click('#next');await page.evaluate(()=>Promise.all([document.querySelector('#now').decode(),document.querySelector('#old').decode()]));}
 await page.locator('#split').press('Home');assert.equal(await page.locator('#split').inputValue(),'0');
 let chambers=0;
 for(let i=0;i<5;i++){
  await page.locator('#acts button').nth(i).click();
  const buttons=page.locator('#rooms button'),g=page.locator('#map g');
  const count=await buttons.count();assert.equal(count,await g.count());
  await page.locator('#atlas').screenshot({path:'runs/poster-map'+i+'.png'});
  assert.equal(await page.locator('#desk').isVisible(),i===3);
  if(i===3){
     assert.match(await page.locator('#desk').innerText(),/-366\s+12\s+-3278/);
     const mark=page.locator('#map .loft');
     assert.equal(await mark.count(),1);
     if(available.has('box_flame')){
         await mark.focus();
         await page.keyboard.press('Enter');
         assert.equal(await page.locator('#directory').inputValue(),'box_flame');
         assert((await page.url()).endsWith('#frame-box_flame'));
     }
  }
  for(let j=0;j<count;j++){
   await g.nth(j).click({timeout:1500});
   assert.equal(await buttons.nth(j).getAttribute('aria-pressed'),'true');
   chambers++;
  }
 }
 assert.equal(chambers,69);
 let compared=0;
 if(await page.locator('#snapshot').isVisible()){
   await page.click('#snapshot');
   const d=page.locator('#roomLightbox');
   assert.equal(await d.isVisible(),true);
   const sets=new Set();
   for(let j=0;j<69;j++){
     await page.click('#seatNext');
     await page.evaluate(()=>Promise.all(['roomNew','roomOld'].map(id=>document.getElementById(id).decode())));
     const mn=await page.locator('#roomNew').getAttribute('src');
     const prev=await page.locator('#roomOld').getAttribute('src');
     assert.match(mn,/^new\/room_[a-z0-9]+\.png$/);
     assert.equal(mn.replace('new/', 'old/'),prev);
     assert.equal(mn, await page.locator('#roomThumb').getAttribute('src'));
     assert.equal(mn, await page.locator('#rawSeatNew').getAttribute('href'));
     assert.equal(prev, await page.locator('#rawSeatOld').getAttribute('href'));
     assert.equal(Number((await page.locator('#xyzSeat').innerText()).split(' ')[0]),j+1);
     if(j===15)await d.screenshot({path:'runs/poster-room.png'});
     sets.add(mn);
   }
   assert.equal(sets.size,69);compared=sets.size;
   await page.click('#seatPrev');const before=await page.locator('#seatTitle').innerText();
   await page.keyboard.press('PageDown');assert.notEqual(before,await page.locator('#seatTitle').innerText());
   await page.keyboard.press('PageUp');assert.equal(before,await page.locator('#seatTitle').innerText());
   await page.locator('#divider').press('Home');assert.equal(await page.locator('#seatLeft').isHidden(),true);
   await page.locator('#divider').press('End');assert.equal(await page.locator('#seatRight').isHidden(),true);
   await page.keyboard.press('Escape');assert.equal(await d.isVisible(),false);
   await page.click('#snapshot');await page.click('#seatClose');assert.equal(await d.isVisible(),false);
 }
 for(let i=1;i<=33;i++){
  await page.selectOption('#stock',''+i);
  if(i<31)assert.equal(await page.locator('#items pre').count(),1);
  if(i===31)assert.match(await page.locator('#items').innerText(),/-3245343126498649826/);
 }
 assert.match(await page.locator('#items').innerText(),/3607001049098313063/);
 await page.selectOption('#stock','15');await page.click('#items button');
 assert.match(await page.locator('#place').innerText(),/15/);
 await page.locator('#place button').filter({hasText:'Контейнер 15'}).first().click();assert.equal(await page.locator('#stock').inputValue(),'15');
 if(await page.locator('#moreLight').count()){
    let seen=new Set();
    const lamps=await page.locator('#views button').filter({hasText:'Свечение'}).count();
    for(let i=0;i<lamps;i++){
      await page.click('#moreLight');
      assert.equal(await page.locator('#leftBadge').innerText(),'Без ореола');
      seen.add(await page.locator('#caption').textContent());
    }
    assert.equal(seen.size,lamps);
    if(await page.locator('#presets button').count()){
      for(const [id,n] of [[0,100],[2,0],[1,36]]) {
        const b=page.locator('#presets button').nth(id);
        await b.click();
        assert.equal(await b.getAttribute('aria-pressed'),'true');
        assert.equal(await page.locator('#split').inputValue(),String(n));
      }
      await page.evaluate(()=>location.hash='frame-tallow');
      await page.waitForFunction(()=>document.getElementById('now').src.endsWith('/tallow.png'));
      await page.locator('#gallery').screenshot({path:'runs/poster-light.png'});
      assert.equal(await page.locator('#proofLight').isVisible(),true);
    }
 }
 if(compared)for(const cases of [['stage','study_grand'],['shutters','study_white','study_cold'],['box_noir','box_flame','box_stars'],['plate_apex','plate_descent','plate_half','plate_below']]){
    if(!available.has(cases[0]))continue;
    assert(cases.every(k=>available.has(k)));
    await page.evaluate(k=>{location.hash='frame-'+k},cases[0]);
    await page.waitForFunction(([n,k])=>document.querySelector('#directory').value===k&&document.querySelectorAll('#showCue button').length===n,[cases.length,cases[0]]);
    for(let i=0;i<cases.length;i++){
       const button=page.locator('#showCue button').nth(i);
       await button.click();
       assert.equal(await button.getAttribute('aria-pressed'),'true');
       await page.evaluate(()=>Promise.all(['old','now'].map(key=>document.getElementById(key).decode())));
       assert((await page.locator('#now').getAttribute('src')).endsWith('/'+cases[i]+'.png'));
    }
 }
 const samples=page.locator('#foley button'),fx=await samples.count();
 if(fx){
   assert.equal(fx,12);await page.locator('#sounds summary').click();
   await page.locator('#sample').evaluate(el=>el.muted=true);
   for(let i=0;i<fx;i++){
      await samples.nth(i).click();
      await page.waitForFunction(()=>{const a=document.querySelector('#sample');return a.error||a.readyState>=2&&a.currentTime>0&&!a.paused},{},{timeout:4200});
      const cue=await page.locator('#sample').evaluate(a=>({error:a.error?.message,src:a.src,duration:a.duration}));
      assert.equal(cue.error,undefined);
      assert(cue.duration>.26&&cue.duration<8);
      assert.equal(await samples.nth(i).locator('i').count(),72);
      assert.equal(cue.src,await page.locator('#rawSound').evaluate(a=>a.href));
   }
   await page.locator('#sounds').screenshot({path:'runs/poster-sfx.png'});
   await page.locator('#sounds summary').click();
   await page.waitForFunction(()=>document.querySelector('#sample').paused);
   assert.equal(await page.locator('#foley button[aria-pressed=true]').count(),0);
 }
 const markers=page.locator('#chapters button');
 if(await markers.count()){
    await page.locator('#film>video').evaluate(v=>{v.muted=true});
    const chapters=await markers.count();
    assert([9,10].includes(chapters));
    if(process.argv[2]==='Delivery')assert.equal(chapters,9);
    for(let idx of [1,3,7,5,8,2,4,6,9,0].filter(i=>i<chapters)){
       await markers.nth(idx).click();
       await page.waitForFunction(()=>{const v=document.querySelector('video');return !v.seeking&&v.readyState>=2});
       await page.locator('#film>video').evaluate(v=>v.pause());
       assert.equal(await markers.nth(idx).getAttribute('aria-pressed'),'true');
    }
    await page.locator('#film').screenshot({path:'runs/poster-film.png'});
 }
 let bookmarks=0;
 if(await page.locator('#screening').isVisible()){
   const walk=page.locator('#walkFilm');
   await walk.evaluate(v=>{v.muted=true});
   const desk=await page.locator('#visit option[value="seat"]').count();
   assert.equal(await page.locator('#visit option').count(),72+desk);
   if(process.argv[2]==='Delivery')assert.equal(desk,0);
   await page.click('#watchHere');
   async function preview() {
     await page.waitForFunction(()=>{const v=document.querySelector('#walkFilm');
        return v.error||!v.seeking&&v.readyState>=2&&v.currentTime>0});
     const result=await walk.evaluate(v=>{v.pause();return [v.error?.message,v.currentTime,v.duration]});
     assert.equal(result[0],undefined);assert(result[1]>0&&result[1]<=result[2]);
     bookmarks++
   }
   await preview();
   for(const k of ['jump','guard','light1','fake',...(desk?['seat']:[]),'stage','phase2','out']){
      await page.selectOption('#visit',k);
      await preview();
      assert.equal(await page.locator('#visit').inputValue(),k);
      assert((await page.url()).endsWith('#walk-'+k));
      if(k==='phase2')await page.locator('#screening').screenshot({path:'runs/poster-film-walk.png'});
   }
   await page.click('#prevVisit'); await preview();
   await page.click('#nextVisit'); await preview();
   if(compared){
     await page.click('#snapshot');await page.click('#watchSeat');await preview();
     assert.equal(await page.locator('#roomLightbox').isVisible(),false)
   }
   await page.click('#screening summary');
 }
 const takes=page.locator('#takes button'),rc=await takes.count();
 if(rc>0){
   for(let i=0;i<rc;i++){
     await takes.nth(i).click();
     assert.equal(await takes.nth(i).getAttribute('aria-pressed'),'true');
     assert.equal(await page.locator('#pace .pacebar').count(),10);
     const losses=await page.locator('#numbers').evaluate(root=>Number([...root.children].find(el=>el.textContent.startsWith('Попаданий по')).nextElementSibling.textContent));
     assert.equal(await page.locator('#impacts').isVisible(),losses>0);
     if(losses){
       await page.locator('#impacts summary').click();
       const hits=await page.locator('#hits dd').allTextContents();
       assert.equal(hits.reduce((a,b)=>a+Number(b),0),losses);
       assert((await page.locator('#hits dt').allTextContents()).every(x=>x&&x!=='undefined'));
       await page.locator('#impacts summary').click();
     }
     assert.equal(await page.locator('#clock').innerText().then(x=>x.startsWith(' ')),false);
   }
   await takes.nth(1).click();
   await page.locator('#trials').screenshot({path:'runs/poster-time.png'});
 }
 await page.setViewportSize({width:390,height:844});await page.evaluate(()=>window.scrollTo(0,0));
 await page.screenshot({path:'runs/poster-phone.png'});
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth),390);
 await page.locator('#acts button').nth(3).click();
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth),390);
 await page.locator('#atlas').screenshot({path:'runs/poster-loft-phone.png'});
 if(rc)await page.locator('#trials').screenshot({path:'runs/poster-time-phone.png'});
 if(fx){
   await page.locator('#sounds summary').click();
   await page.locator('#sounds').screenshot({path:'runs/poster-sfx-phone.png'});
   assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth),390);
   await page.locator('#sounds summary').click();
 }
 if(compared){
    await page.click('#snapshot');await page.click('#seatNext');
    await page.evaluate(()=>Promise.all(['roomNew','roomOld'].map(id=>document.getElementById(id).decode())));
    const fits=await page.locator('#roomLightbox').evaluate(el=>el.clientWidth>=el.scrollWidth);
    await page.locator('#roomLightbox').screenshot({path:'runs/poster-room-phone.png'});
    assert(fits);
    await page.click('#seatClose');
 }
 if(bookmarks){
    await page.click('#screening summary');await page.click('#nextVisit');
    assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth),390);
    await page.locator('#screening').screenshot({path:'runs/poster-walk-phone.png'});
    await page.click('#screening summary')
 }
 const hrefs=await page.locator(process.argv[2]==='Delivery'?'a[href]':'a[href]:visible').evaluateAll(a=>a.map(l=>l.href));
 for(let src of hrefs)if(src.startsWith('file:///')&&!src.includes('#'))assert(require('node:fs').existsSync(new URL(src)),src);
 const video=await page.evaluate(()=>{let v=document.querySelector('video');return {src:v.src,duration:v.duration,error:v.error?.message}});
 if(video.src){assert.equal(video.error,undefined);assert(video.duration>0)}
 assert.deepEqual(errors,[]);
 console.log({chambers,compared,ledger:33,v,rc,fx,bookmarks,video});
 }finally{await b.close()}
})();
