const fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require('playwright'),assert=require('node:assert/strict');
const out=path.resolve(process.env.WAND_WORK,'proof');
fs.mkdirSync(out,{recursive:true});
const home=path.resolve(__dirname,'../../release/LongNight');
const fast=process.argv.includes('--fast');
(async()=>{
 const browser=await chromium.launch({executablePath:'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',headless:true,
   args:['--disable-background-networking','--no-default-browser-check','--disable-sync','--mute-audio']});
 try{
  const p=await browser.newPage({viewport:{width:1440,height:990},reducedMotion:'reduce'}),errors=[];
  p.setDefaultTimeout(7500);
  p.on('pageerror',e=>{errors.push(e.message);console.log(String(e))});
  p.on('console',s=>{if(s.type()==='error'||s.text().includes('3D preview'))console.log(s.text().slice(-270))});
  p.on('requestfailed',q=>{if(!q.url().endsWith('.mp4'))errors.push(q.url())});
  await p.route('**/*',r=>r.request().url().startsWith('file:')?r.continue():r.abort());
  await p.goto(pathToFileURL(path.resolve(home,'index.html')).href);
  await p.waitForFunction(()=>[...document.querySelectorAll('.entry img')].every(i=>i.complete&&i.naturalWidth===1472));
  await p.evaluate(async()=>{await Promise.all([...document.querySelectorAll('.entry img')].map(i=>i.decode()));await new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))});
  await p.screenshot({path:path.join(out,'gallery.png'),fullPage:true});
  assert.equal(await p.locator('.entry').count(),8);
  const screens=[];
  for(let i=0;i<(fast?1:8);i++){
   await p.locator('.entry').nth(i).click();
   await p.waitForFunction(()=>document.querySelectorAll('#clips button').length===4&&document.querySelector('#load').hidden);
   assert.equal(await p.locator('#counter').innerText(),'0'+(i+1)+' / 08');
   const model=await p.evaluate(()=>({
     n:document.querySelector('#name').textContent,w:document.querySelector('#model').width,code:document.querySelector('#cmd').textContent,
     active:document.querySelector('#model').getContext('webgl2').getError(),width:document.querySelector('#card').clientWidth,overflow:document.querySelector('#card').scrollWidth
   }));
   console.log(i,JSON.stringify(model));assert(model.w>230&&model.active===0);assert(model.overflow<=model.width+1);
   assert(model.code.startsWith('/summon frostwanderers:'));
   await p.screenshot({path:path.join(out,'card'+i+'.png')});
   const box=await p.locator('#model').boundingBox();
   let distinct=new Set();
   for(let c=0;c<4;c++){
    await p.locator('#clips button').nth(c).click();
    const pix=await p.evaluate(()=>{
      const view=document.querySelector('#model');
      const gl=view.getContext('webgl2'),w=view.width,h=view.height;
      const rgba=new Uint8Array(w*h*4);
      gl.readPixels(0,0,w,h,gl.RGBA,gl.UNSIGNED_BYTE,rgba);
      let count=0,x0=w,x1=0,y0=h,y1=0,value=0;
      for(let j=0;j<w*h;j++)if(rgba[j*4+3]>64){
        count++;x0=Math.min(x0,j%w);x1=Math.max(x1,j%w);y0=Math.min(y0,Math.floor(j/w));y1=Math.max(y1,Math.floor(j/w));
        value+=rgba[j*4];
      }
      return {rate:count/(w*h),padding:[x0,w-1-x1,y0,h-1-y1],signature:value};
    });
    if(!pix.padding.every(v=>v>0))console.log('EDGE',model.n,c,pix);
    assert(pix.rate>.02&&pix.rate<.82,JSON.stringify(pix));distinct.add(pix.signature);screens.push(pix);
   }
   assert(distinct.size>=3);
   await p.mouse.move(box.x+80,box.y+55);await p.mouse.down();await p.mouse.move(box.x+198,box.y+92,{steps:5});await p.mouse.up();
   await p.locator('#more').click();await p.locator('#resetModel').click();
   await p.locator('#playing').click();
   await p.waitForTimeout(125);
   await p.locator('#playing').click();
   for(let mode of ['photo','attack','compare']){
     await p.locator('[data-kind="'+mode+'"]').click();
     await p.waitForFunction(()=>Array.from(document.querySelectorAll('#frame img')).filter(x=>x.offsetHeight).every(x=>x.naturalWidth>700));
     if(i===0&&mode==='compare')await p.screenshot({path:path.join(out,'match.png')});
   }
   await p.keyboard.press('Escape');
   await p.waitForFunction(()=>!document.querySelector('#card').open);
  }
  if(!fast){
    await p.locator('#watch').click();
    await p.waitForFunction(()=>document.querySelector('video').readyState>=2);
    const len=await p.evaluate(()=>document.querySelector('video').duration);
    assert(Math.abs(len-47.75)<.15,len);
    await p.locator('#chapters button').nth(6).click();
    await p.waitForFunction(()=>{const v=document.querySelector('video');return !v.seeking&&v.readyState>=2&&v.currentTime>35.05});
    await p.evaluate(()=>new Promise(r=>document.querySelector('video').requestVideoFrameCallback(r)));
    await p.screenshot({path:path.join(out,'video.png')});
    await p.locator('#stop').click();await p.waitForFunction(()=>document.querySelector('video').paused);
    await p.locator('.entry').first().click();await p.locator('#prev').click();assert.equal(await p.innerText('#counter'),'08 / 08');
    await p.locator('#next').click();assert.equal(await p.innerText('#counter'),'01 / 08');await p.locator('#close').click();
  }
  for(const [w,h]of [[390,844],[768,1000],[1280,720]]){
    await p.setViewportSize({width:w,height:h});
    await p.screenshot({path:path.join(out,'roster'+w+'.png'),fullPage:true});
    await p.locator('.entry').nth(7).click();await p.waitForFunction(()=>document.querySelectorAll('#clips button').length===4);
    await p.screenshot({path:path.join(out,'phone'+w+'.png')});
    let sz=await p.evaluate(()=>[document.documentElement.scrollWidth,innerWidth,document.querySelector('#card').scrollWidth,document.querySelector('#card').clientWidth]);
    console.log('screen',w,sz);assert(sz[0]<=sz[1]+1&&sz[2]<=sz[3]+1);
    await p.keyboard.press('Escape');
  }
  await p.setViewportSize({width:1420,height:875});
  await p.locator('#rules summary').click();await p.locator('footer').scrollIntoViewIfNeeded();
  await p.waitForFunction(()=>[...document.querySelectorAll('.field img')].length===10&&[...document.querySelectorAll('.field img')].every(i=>i.complete&&i.naturalWidth===1520));
  await p.evaluate(()=>Promise.all([...document.querySelectorAll('.field img')].map(i=>i.decode())));
  await p.screenshot({path:path.join(out,'field.png')});
  assert.deepEqual(errors,[]);
  if(!fast) fs.writeFileSync(path.join(out,'checks.json'),JSON.stringify(screens,null,2));
  console.log('PASS',screens.length,'poses, widths, navigation');
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
