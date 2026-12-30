const fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require('playwright'),assert=require('node:assert/strict');
(async()=>{
 const base=process.env.HEARTH;
 const browser=await chromium.launch({executablePath:'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',headless:true,args:['--disable-background-networking','--no-default-browser-check','--disable-sync']});
 try{
  const p=await browser.newPage({viewport:{width:1360,height:940}}),errors=[];
  p.on('pageerror',e=>errors.push(e.message));p.on('requestfailed',q=>errors.push(q.url()));
  await p.route('**/*',r=>r.request().url().startsWith('file:')?r.continue():r.abort());
  await p.goto(pathToFileURL(path.resolve(__dirname,'../release/Workshops/Journal.html')).href);
  await p.screenshot({path:path.join(base,'journal.png'),fullPage:true});
  const pics=new Set();
  for(let i=0;i<12;i++){
   await p.locator('.pin').nth(i).click({timeout:3000});
   assert.equal(await p.textContent('#counter'),String(i+1).padStart(2,'0')+' / 12');
   const count=await p.locator('#angles [data-view]').count();assert.equal(count,[4,6].includes(i)?4:3);
   for(let j=0;j<count;j++){
    await p.locator('#angles [data-view]').nth(j).click();
    pics.add(await p.evaluate(async()=>{let img=document.getElementById('photo');await img.decode();if(img.naturalWidth!==1500)throw Error('missing');return img.src}));
   }
  }
  assert.equal(pics.size,38);
  const drops=await p.locator('#spoils').isVisible();
  if(drops){
   await p.click('#spoils summary');
   assert.equal(await p.locator('#drop b').count(),2);
   assert.equal(await p.locator('#find option').count(),9);
   for(const id of [1,2,4,8,5,6,7,10]){
    await p.selectOption('#find',String(id));
    const links=p.locator('#matches button');
    assert.equal(await links.count(),3);
    assert.equal(await p.locator('.pin.dim').count(),9);
    const title=(await p.textContent('#find option:checked')).split(' · ')[1];
    for(let n=0;n<3;n++){
     const target=await links.nth(n).getAttribute('title');
     await links.nth(n).click();
     assert.equal(await p.textContent('#title'),target);
     assert((await p.textContent('#drop')).includes(title));
    }
   }
   await p.screenshot({path:path.join(base,'journal-drops.png'),fullPage:true});
   await p.selectOption('#find','');
   assert.equal(await p.locator('.pin.dim').count(),0);
  }
  await p.click('#photo');assert(await p.locator('dialog').isVisible());
  await p.keyboard.press('Escape');
  await p.setViewportSize({width:390,height:844});
  assert(await p.evaluate(()=>document.documentElement.scrollWidth<=390));
  await p.locator('.pin').nth(4).click();
  await p.locator('[data-view="4"]').click();
  assert((await p.textContent('#cmd')).includes('/tp @s'));
  if(drops){
   await p.selectOption('#find','10');
   assert((await p.textContent('#drop')).includes('Погреб'));
   assert(await p.evaluate(()=>document.documentElement.scrollWidth<=390));
  }
  assert.deepEqual(errors,[]);console.log('PASS 12 sites, 38 photographs, fullscreen and mobile',drops?'and 8 loot filters':'');
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
