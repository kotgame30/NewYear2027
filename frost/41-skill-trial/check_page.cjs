/* Browser regression for the generated local report. No external requests or profile. */
const {chromium}=require('playwright')
const assert=require('node:assert/strict')
const {pathToFileURL}=require('node:url')
const fs=require('node:fs'),path=require('node:path')
;(async()=>{
 const root=path.resolve(process.env.FW041_ROOT)
 const file=pathToFileURL(path.join(root,'Index.html')).href
 const browser=await chromium.launch({executablePath:process.env.FW041_BROWSER,headless:true,
     args:['--disable-background-networking','--disable-sync']})
 try {
 const context=await browser.newContext({locale:'ru-RU',reducedMotion:'reduce'})
 const errors=[]
 await context.route('**/*',r=>r.request().url().startsWith('file://')?r.continue():r.abort())
 const page=await context.newPage()
 page.on('pageerror',e=>errors.push(String(e)))
 await page.goto(file)
 for(const width of [1440,1024,768,390,320]){
   await page.setViewportSize({width,height:width>990?945:870})
   await page.evaluate(()=>window.scrollTo(0,0))
   await page.screenshot({path:path.join(root,'QA','guide-'+width+'.png')})
   const check=async()=>assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth),width)
   await check()
   await page.evaluate(()=>{for(const t of document.querySelectorAll('details')) t.open=true})
   await check()
   assert.equal(await page.locator('.capture').count(),24)
   assert.equal(await page.locator('#gifts .cell').count(),6)
   assert.equal(await page.locator('#heads tr').count(),4)
   assert.equal(await page.locator('#times tr').count(),6)
   assert.equal(await page.locator('#profiles tr').count(),5)
   assert.match(await page.locator('#diagnostics').innerText(),/UnionLib.*402/)
   for(const link of await page.locator('a[href],img').evaluateAll(ns=>ns.map(n=>n.getAttribute('href')||n.getAttribute('src')))){
     if(link.startsWith('#'))assert.equal(await page.locator(link).count(),1)
     else assert(fs.existsSync(path.resolve(root,link)),link)
   }
   for (const k of ['body','head','iron'])for (const d of ['3','10','25']){
     await page.locator('[data-mode="'+k+'"]').click()
     await page.locator('[data-dist="'+d+'"]').click()
     assert.equal(await page.locator('button[aria-pressed=true]').count(),2)
     assert.equal(await page.locator('.val').count(),3)
     if(k==='iron'&&d==='3')assert.equal(await page.locator('.val').first().innerText(),'1,92 HP')
     if(k==='body'&&d==='10')assert.match(await page.locator('.val').last().innerText(),/^[34],/)
     await check()
   }
   await page.evaluate(()=>{for(const t of document.querySelectorAll('details')) t.open=false})
   await page.locator('[data-mode=body]').click()
   await page.locator('[data-dist="3"]').click()
   await page.evaluate(()=>window.scrollTo(0,0))
   console.log(width,'px OK')
 }
 assert.deepEqual(errors,[])
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
