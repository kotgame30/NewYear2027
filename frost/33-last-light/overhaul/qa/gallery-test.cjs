// Validate the local gallery. Chromium uses a fresh temporary profile, with GPU off.
const {chromium}=require("playwright");
const {join,resolve}=require("node:path");
const {pathToFileURL,fileURLToPath}=require("node:url");
const assert=require("node:assert/strict");
const fs=require("node:fs");
(async()=>{
  const [base,dest,browserPath]=process.argv.slice(2);
  const file=pathToFileURL(resolve(base,'index.html'));
  const browser=await chromium.launch({executablePath:browserPath, headless:true, args:['--disable-gpu']});
  try {
    let bad=[];
    let page=await browser.newPage({viewport:{width:1440,height:960}});
    await page.route(/https?:.*/,route=>{bad.push(route.request().url());route.abort()});
    page.on('pageerror',err=>bad.push(err.message));
    page.on('requestfailed',req=>bad.push(req.url()));
    await page.goto(file.href+'#lampTrue');
    await page.waitForSelector("#now:visible");
    const id=s=>page.locator('#'+s);
    const complete=()=>page.waitForFunction(()=>['now','then'].every(id=>{const im=document.getElementById(id);const area=!!data[index].wideAfter;return im.complete&&im.naturalWidth===(area?757:1280)&&im.naturalHeight===(area?505:720)}));
    await complete();
    assert.equal(await id('title').textContent(),'Фонарь у воды');
    for(let [target,value] of [['new',0],['orig',100],['split',50]]){
      await id(target).click();
      assert.equal(await id('range').inputValue(),String(value));
      const link=await id('full').getAttribute('href');
      assert(link.includes(value===100?'/W11/':'/D03/'));
    }
    await id('range').focus();await page.keyboard.press('ArrowLeft');
    assert.equal(await id('range').inputValue(),'49');
    const box=await id('range').boundingBox();
    await page.mouse.click(box.x+box.width*.34,box.y+box.height*.5);
    assert(Math.abs(Number(await id('range').inputValue())-34)<=1);
    await page.evaluate(()=>window.scrollTo(0,0));
    fs.mkdirSync(dest,{recursive:true});
    await page.screenshot({path:join(dest,'gallery-desktop.png')});
    const items=await page.evaluate(()=>data);
    if(await id('pairMode').isVisible()){
      await id('pairMode').click();
      const together=async (w)=> {
        await page.waitForFunction(()=>['concept','render'].every(id=>{const im=document.getElementById(id);return im.complete&&im.naturalWidth>0}));
        assert(await id('pair').isVisible());
        assert(!(await id('scene').isVisible()));
        assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'concept '+w);
        await page.evaluate(()=>window.scrollTo(0,0));
        await page.screenshot({path:join(dest,'gallery-'+w+'.png')});
      };
      await together('reference');
      await page.setViewportSize({width:390,height:844});await together('narrow');
      await page.setViewportSize({width:1440,height:960});
      await page.evaluate(()=>show(data.findIndex(v=>v.id==='model-glazier')));
      await together('glazier');
      await page.evaluate(()=>show(data.findIndex(v=>v.id==='lampTrue')));
      await page.keyboard.press('Escape');
      assert(await id('scene').isVisible());
    }
    assert.equal(new Set(items.map(x=>x.id)).size,items.length);
    for(let s of items){
      if(s.ref)assert(fs.existsSync(fileURLToPath(new URL(s.ref,file))),s.ref);
      for(let link of [s.before,s.after,s.wideBefore,s.wideAfter].filter(Boolean))assert(fs.existsSync(join(base,link)),link);
    }
    await id('next').click();await complete();
    await page.keyboard.press("ArrowLeft");
    assert.equal(await id('title').textContent(),'Фонарь у воды');
    for(let i=0;i<items.length;i++){
      await page.evaluate(k=>show(k),i);
      await complete();
      assert.equal(await id('title').textContent(),items[i].title);
      assert.equal(await id('range').isVisible(),Boolean(items[i].before));
      assert.equal(await id('moment').isVisible(),Boolean(items[i].video));
      if(items[i].video){
        const link=await id('moment').getAttribute('href');
        assert.equal(link,items[i].video);
        assert.equal(await id('toMovie').getAttribute('href'),link.split('#')[0]);
        assert(fs.existsSync(join(base,link.split('#')[0])));
      }
    }
    const area=items.findIndex(v=>v.wideAfter);
    if(area>=0){
      await page.evaluate(k=>show(k),area);await complete();await id('split').click();
      assert(await id('wide').isVisible());
      assert.equal(await id('wide').getAttribute('href'),items[area].wideAfter);
      await id('orig').click();assert.equal(await id('wide').getAttribute('href'),items[area].wideBefore);
      await id('overlay').click();await complete();
      assert.equal(await id('then').getAttribute('src'),items[area].ref);
      assert.equal(await id('range').inputValue(),'50');
      await page.evaluate(()=>window.scrollTo(0,0));
      await page.screenshot({path:join(dest,'gallery-aligned.png')});
      await id('pairMode').click();
      await page.waitForFunction(()=>['concept','render'].every(id=>document.getElementById(id).naturalWidth===757));
      assert(!(await id('overlay').isVisible()));
      await page.evaluate(()=>window.scrollTo(0,0));
      await page.screenshot({path:join(dest,'gallery-together.png')});
      await page.keyboard.press('Escape');
      await id('overlay').click();await complete();
      assert.equal(await id('then').getAttribute('src'),items[area].before);
      await id('next').click();await complete();
      assert(!(await id('overlay').isVisible()));
    }
    if(area>=0){
      await page.goto(pathToFileURL(resolve(base,'LIGHT.html')).href);
      await complete();
      assert.equal(await id('then').getAttribute('src'),items[area].ref);
      assert.equal(await id('range').inputValue(),'50');
      assert.equal(await id('new').textContent(),'В игре');
      await id('overlay').click();await complete();
      assert.equal(await id('then').getAttribute('src'),items[area].before);
      await page.goto(file.href+'?ref#water');await page.waitForSelector('#pair:visible');
      assert.equal(await id('concept').getAttribute('src'),items[area].ref);
      await page.goto(file.href+'?align#water');await complete();
      if(fs.existsSync(join(base,'Glow.mp4'))){
        assert(await id('lamps').isVisible());
        assert.equal(await id('lamps').getAttribute('href'),'Glow.mp4');
      }
      assert.equal(await id('then').getAttribute('src'),items[area].ref);
    }
    const light=items.findIndex(v=>v.id==='lampTrue');
    if(items[light].change){
      await page.evaluate(k=>show(k),light);await complete();await id('new').click();
      await id('dayTime').click();await complete();
      assert.equal(await id('range').inputValue(),'0');
      assert((await id('now').getAttribute('src')).endsWith('/dusk/lampTrue.png'));
      assert((await id('then').getAttribute('src')).endsWith('/dusk/lampTrue.png'));
      await id('dayTime').click();await complete();
      assert.equal(await id('now').getAttribute('src'),items[light].after);
      for(const s of items)if(s.change)assert.equal(items.find(t=>t.id===s.change).change,s.id);
    }
    for(let w of [1280,768,390,320]){
      await page.setViewportSize({width:w,height:w<720?844:800});
      for(let tab of await page.locator('#tabs button').all()){
        await tab.click();await complete();
        assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'overflow '+w);
      }
      if(w===390){
        await page.evaluate(()=>{show(0);window.scrollTo(0,0)});
        await complete();
        await page.screenshot({path:join(dest,'gallery-phone.png')});
      }
    }
    if(!process.argv.includes('--preview')){
      for(let link of await page.locator('header a').all()){
        const target=join(base,await link.getAttribute('href'));
        assert(fs.statSync(target).size>500,target)
      }
    }
    assert.deepEqual(bad,[]);
    console.log("PASS",items.length,"views,",items.filter(s=>s.before).length,"matched pairs, slider, keys, links, 5 widths");
  }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
