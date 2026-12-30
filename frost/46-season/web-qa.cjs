const fs=require('fs'),path=require('path'),{pathToFileURL}=require('url'),{chromium}=require('playwright')
;(async()=>{
let browser=await chromium.launch({executablePath:process.env.QA_BROWSER||'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',headless:true,args:['--disable-extensions','--disable-gpu','--allow-file-access-from-files']})
try{
const rp=process.env.S12ROOT||path.resolve(__dirname,'..'),out=process.argv[3]||rp+'/results/planner',local=process.argv[2]||rp+'/web'
fs.mkdirSync(out,{recursive:true})
const page=await browser.newPage({viewport:{width:1440,height:840},reducedMotion:'reduce'}),log=[]
page.setDefaultTimeout(3000)
page.on('pageerror',e=>{log.push('ERR '+e);if(log.length<6)console.log(e.message,e.stack?.slice(0,200))})
page.on('requestfailed',r=>{if(!r.url().includes('data:'))log.push('res '+r.url().slice(0,150))})
const visit=async(n='Season.html',site=local)=>{let [file,part]=n.split('#');await page.goto(pathToFileURL(site+'/'+file).href+(part?'#'+part:''));await page.evaluate(()=>document.fonts.ready)}
const click=key=>page.locator('[data-season-action="'+key+'"]').click(), sc=async n=>{await page.waitForTimeout(360);await page.screenshot({path:out+'/'+n+'.png'})},run=arg=>page.evaluate(arg), read=async s=>page.locator(s).first().textContent()

let count=0
const check=(v,what)=>{if(!v)throw Error('Failed '+what);count++}
for (const n of ['index.html','Archer.html','Northern-Archer.html','Specializations.html','Sniper.html#books/duelist','Season.html']){
  await visit(n)
  check(await run('typeof Season12==="object" && pts===3 && spent()===0 && all.filter(x=>!x.book).length===237 && catalog.specializations21.volumes.length===21'),n)
  if(n.startsWith('Sniper')){await sc('01-duelist');check(await run('Special21.view(sel).gate===22&&!ready(Special21.view(sel).nodes[0])'),'gate not bypassed by browsing')}
}
await visit('Field.html')
check(await run('pts===3&&$(".field figure img").src.endsWith("field-1.png")&&$(".s12Paper h2").textContent==="Исследование мира"'),'direct field atlas')
await click('course/4')
check(await run('pts===3&&$(".field figure img").src.endsWith("field-4.png")'),'direct field redirects')
await sc('00-field')
await click('stopChart')
check(await run('!!$(".survey")&&!$(".field figure")&&pts===3'),'stop yields list')
await visit('Season.html')
await sc('02-start')
await click('costs')
const prices=await page.locator('.s12Price b').allTextContents()
check(JSON.stringify(prices.map(p=>Number(p.split('/')[1])))===JSON.stringify([38,72,48,161,48,50,48,42,26,31,26,27,27,24]),'all tree prices')
await sc('02-budget');await page.locator('.costs .s12Main').click()
for(let i=0;i<12;i++){
  await click('item/'+i)
  const data=await run('((el)=>[el.clientHeight,el.scrollHeight])($(".s12Tasks"))')
  check(data[1]<=data[0]+1,'no clipped task '+i)
}
await click('item/5');await click('goal/2');check(await run('pts')===7,'first clear')
await click('item/6');await click('goal/2');check(await run('pts')===8,'repeat')
await click('item/5');await click('goal/2');check(await run('pts')===3,'dependency')
await click('item/7');await click('goal/7');check(await run('pts')===11,'honors')
check(!await run('/(?:День \\d|резерв|завтра|лимит|сегодня)/i.test($("#seasonPanel").textContent)') && !await run('"caps" in seasonSource'),'no calendar')
await click('start');await click('max')
check(await run('pts===80 && Season12.investment()===0 && $(".s13Progress").getAttribute("aria-valuenow")==="80"'),'all 80 immediately')
await sc('03-all')
await click('start');await click('item/4')
check(await run('!/\\b[XYZ]\\s*-?\\d/i.test($(".s12Tasks").innerText)&&document.querySelectorAll(".survey [data-season-action]").length===8'),'eight places, no coordinates')
await sc('04-start')
for(let i=0;i<8;i++){
  await click('course/'+i)
  const img=page.locator('.field figure img')
  await img.evaluate(im=>im.decode())
  check(await img.evaluate(im=>im.naturalWidth===1600&&im.naturalHeight===900)&&await run('pts')===3+i,'real chart '+i+' with no click credit')
  check((await img.getAttribute('src')).endsWith('field-'+i+'.png'),'matching destination '+i)
  if(i===1){
    await sc('04-chart')
    await page.keyboard.press('Escape')
    check(await run('pts===4 && !!$(".survey")&&!$(".field figure")'),'back to list')
    await click('course/1')
  }
  await click('goal/'+i)
  check(await run('pts')===4+i,'visit '+i)
}
await click('course/6');await click('course/2')
check(await run('pts===11 && $(".field figure img").src.endsWith("field-2.png")'),'redirect')
await click('goal/2');check(await run('pts')===10,'uncheck in preview')
for(const how of ['back','stopChart','closeChart']){
  await click('course/2');await click(how)
  check(await run('!$(".field figure")&&pts===10'),'stop preview '+how)
}
check(await run('pts')===10,'back without award')
await click('active');check(await run('pts')===70,'active target')
await click('item/4');await sc('04-landmarks')
await click('close')
await page.locator('aside .action').first().click()
check(await run('pts===69&&rank(sel)===1'),'buy via click')
await page.locator('#points').click()
await click('scroll')
await click('confirm')
await click('cancel')
check(await run('pts===69&&rank(sel)===1'),'cancel untouched')
await click('confirm')
await click('apply')
check(await run('pts===70&&rank(sel)===0'),'refund')
await click('scroll')
check(await page.locator('[data-season-action="skip"]').count()===1,'cooldown')
await click('skip');await click('income');await click('close')
const details=await run(()=>{
  const chapters=catalog.specializations21.volumes, M=new Map(all.filter(x=>!x.book).map(x=>[x.nativeIndex,x]))
  const e=seasonSource.nodes
  const get=id=>M.get(id)
  let visited=0,levels=0
  for(const [k,v]of Object.entries(e)){
    const x=get(+k)
    if(!x||String(x.cost)!==String(v[3]))throw Error('missing price '+k)
    visited++;levels+=x.cost.length
  }
  show=true
  function own(id,r=1){const x=get(id);if(rank(x)>=r)return
    for(const [pre,l] of e[id][4][0]||[])own(pre,l)
    if(r>1)for(const [pre,l]of e[id][5])own(pre,l)
    while(rank(x)<r){if(!ready(x))throw Error('gate '+id);ranks[x.ref]=rank(x)+1}}
  own(92);own(100);own(96);own(93);own(7);own(106,2);own(107);own(114)
  for(const id of [0,1,9,10,40,47,54,61,72,76])if(spent()<22)own(id)
  own(143,2);own(140)
  if(ready(get(144)))throw Error('third spec')
  const p=Season12.plan(6)
  if(p.deps<2||p.after[143]||p.after[140]||!p.after[106])throw Error('cascade')
  const active=get(96)
  slots[0]=active.id
  books.add(chapters[3].ref)
  pts=70-Season12.investment()
  if(pts<0)throw Error('overspending')
  go(6,get(96))
  return {visited,levels,spent:Season12.investment(),refund:p.refund,deps:p.deps,remaining:70-Season12.investment()+p.refund}
})
check(details.visited===237&&details.levels===387,'price parity')
await page.locator('#points').click();await click('scroll');await click('scope/6')
await sc('05-preview');await click('confirm');await sc('06-confirm');await click('apply')
check(await run('pts')===details.remaining,'selective refund total')
check(await run('!slots[0]&&books.size>=1&&Season12.investment(6)===0&&Season12.investment(143)===0&&Season12.investment(140)===0'),'binding and retained book')
await click('scroll');await click('skip');await click('scope/999');await click('confirm');await click('apply')
check(await run('pts===70&&Season12.investment()===0'),'full refund')
await click('close')
await page.setViewportSize({width:1280,height:720})
await visit('Season.html');await click('max');await click('item/3');await sc('07-720p')
check(await run('pts===80'),'max immediate small');await click('start');await click('item/4');await click('course/7');await sc('08-720p')
check(!log.length,'no errors '+log.join(' ').slice(0,200))
let report=JSON.stringify({count,details,log},null,2);fs.writeFileSync(out+'/web-qa.json',report);console.log(report)

console.log('Errors',log.length,log.slice(0,4))
}finally{await browser.close()}})().catch(e=>{console.error(e);process.exitCode=1})
