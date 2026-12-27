// Read the local generated pages. No network access or changes to the user's browser profile.
const {chromium}=require('playwright');
const {join,resolve}=require('node:path');
const {pathToFileURL,fileURLToPath}=require('node:url');
const assert=require('node:assert/strict');
const fs=require('node:fs');
(async()=>{
  const [base,dest,browserPath]=process.argv.slice(2);
  const browser=await chromium.launch({executablePath:browserPath, headless:true, args:['--disable-gpu','--mute-audio']});
  try {
    let bad=[],checked=0;
    const page=await browser.newPage({viewport:{width:1440,height:960}});
    await page.route(/https?:.*/,route=>{bad.push(route.request().url());route.abort()});
    page.on('pageerror',err=>bad.push(err.message));
    const files=['PLAY','CHANGELOG','SOUNDS','BUILD','INTEGRATION','ART_DIRECTION','AUDIT'];
    if(fs.existsSync(resolve(base,'LOOT.html'))||!process.argv.includes('--preview'))files.push('LOOT');
    if(!process.argv.includes('--preview'))files.push('QA');
    for(const file of files){
      const path=pathToFileURL(resolve(base,file+'.html'));
      await page.goto(path.href);
      await page.waitForFunction(()=>document.querySelector('.cover img').naturalWidth===1280);
      assert.equal(await page.locator('.menu [aria-current]').getAttribute('href'),file+'.html');
      assert.equal(await page.locator('aside nav a').count(),await page.locator('article h2').count());
      const links=await page.locator('a').evaluateAll(arr=>arr.map(a=>a.href));
      for(const link of links){
        const loc=new URL(link);
        assert.equal(loc.protocol,'file:');
        const target=fileURLToPath(loc);
        assert(fs.existsSync(target)&&fs.statSync(target).size>0,target);
        if(loc.hash&&target===fileURLToPath(path))assert.equal(await page.locator(loc.hash).count(),1);
        checked++;
      }
      for(const w of [1440,810,390,320]){
        await page.setViewportSize({width:w,height:w<720?844:936});
        assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'overflow '+file+' '+w);
        if(w===1440&&['SOUNDS','QA','PLAY','ART_DIRECTION'].includes(file))
          await page.screenshot({path:join(dest,'page-'+file+'.png')});
      }
      if(file==='ART_DIRECTION'&&!process.argv.includes('--preview')){
        const hrefs=await page.locator('.plates a').evaluateAll(nodes=>nodes.map(el=>el.href));
        assert.equal(hrefs.length,23,'22 reference sheets and the original lamp crop');
        const pairs=await browser.newPage({viewport:{width:1280,height:910}});
        await pairs.route(/https?:.*/,route=>{bad.push(route.request().url());route.abort()});
        pairs.on('pageerror',err=>bad.push(err.message));
        for(const href of hrefs){
          await pairs.goto(href);
          // A second plate may differ by hash only.
          await pairs.reload();
          await pairs.waitForSelector('#pair:visible');
          await pairs.waitForFunction(()=>['concept','render'].every(k=>document.getElementById(k).naturalWidth>0));
          assert.equal(await pairs.evaluate(()=>data[index].id),new URL(href).hash.slice(1));
        }
        await pairs.close();
      }
      if(file==='LOOT'){
        const bins=page.locator('details.bin');
        const count=await bins.count();
        assert(count===11||(process.argv.includes('--preview')&&count===10));
        for(const bin of await bins.all()){
          await bin.locator('summary').first().click();
          assert.equal(await bin.locator('.slots span').count(),27);
          assert.equal(await bin.locator('td:nth-child(2)').count(),await bin.locator('.same,.fresh').count());
          await bin.locator('.raw summary').click();assert(await bin.locator('pre').isVisible());
          assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'bin overflow');
        }
        await page.setViewportSize({width:1440,height:1040});
        await page.evaluate(()=>window.scrollTo(0,0));
        await page.screenshot({path:join(dest,'page-LOOT.png')});
      }
      if(file==='SOUNDS'){
        assert.equal(await page.locator('button[data-src]').count(),16);
        const ok=await page.evaluate(async()=>Promise.all([...document.querySelectorAll('button[data-src]')].map(btn=>new Promise(resolve=>{
          const el=new Audio(btn.dataset.src);
          el.onloadedmetadata=()=>resolve(el.duration);
          el.onerror=()=>resolve(0);
        }))));
        assert(ok.every(t=>t>.04&&t<12),ok);
        const one=page.locator('button[data-src]').first();
        await one.click();
        await page.waitForFunction(()=>player&&!player.paused);
        await one.click();
        assert.equal(await one.getAttribute('aria-pressed'),'false');
        assert.equal(await page.locator('#status').textContent(),'');
      }
    }
    assert.deepEqual(bad,[]);
    console.log("PASS",files.length,"guides,",checked,"links, 16 audio clips and player, 4 widths");
  }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
