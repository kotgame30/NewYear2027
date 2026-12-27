// Optional smoke test of the offline viewer in a clean, headless profile.
const {chromium} = require('playwright')
const assert = require('node:assert/strict')
const path = require('node:path')
const fs = require('node:fs/promises')
const {pathToFileURL} = require('node:url')
const run = path.resolve(__dirname, '../../../runs')
const name = process.argv[2] || 'evidence'
assert.match(name,/^[a-zA-Z0-9-]+$/)
const url = pathToFileURL(path.resolve(run,name,'index.html')).href
async function test(){
  const profile = await fs.mkdtemp(path.join(run,'viewer-'))
  let ctx
  try {
    ctx = await chromium.launchPersistentContext(profile,{
      channel:'msedge',headless:true,offline:true,viewport:{width:1440,height:910},
      args:['--disable-gpu','--disable-sync','--disable-background-networking','--no-default-browser-check']
    })
    let faults=[]
    let page = ctx.pages()[0]
    page.on('pageerror', e =>faults.push(e.message))
    page.on('requestfailed', r=>{if(!r.url().endsWith('.ogg')&&!r.url().endsWith('.mp4'))faults.push(r.url())})
    page.on('request', r=>{if(/^https?:/.test(r.url()))faults.push(r.url())})
    page.setDefaultTimeout(7500)
    if(name==='saves'||name==='savesBaseline'){
      const scenario=name==='saves'?'frozen':'second'
      const dir=path.join(run,'saveTrial')
      const checksum=async file=>require('crypto').createHash('sha256').update(await fs.readFile(file)).digest('hex')
      const file=path.resolve(run,'FrostWar-Lynx-Saves.html')
      const truth=JSON.parse((await fs.readFile(path.join(run,'before','storage.json'),'utf8')).replace(/"seed": (-?\d+)\b/g,'"seed": "$1"'))
      const luck=JSON.parse(await fs.readFile(path.join(run,'before','lucky.json'),'utf8'))
      const model=require('./saves.js')
      async function inputs(name){
        const map={}
        for(let key of model.expected){
          const p=path.join(dir,name,key)
          try{map[key]=await checksum(p)}catch(error){if(key!=='entities/r.8.0.mca')throw error}
        }
        return map
      }
      const pins=[await inputs('one'),await inputs(scenario)]
      await page.goto(pathToFileURL(file).href)
      await page.setInputFiles('#old',path.join(dir,'one'))
      await page.setInputFiles('#next',path.join(dir,scenario))
      await page.waitForSelector('#test:enabled')
      await page.click('#test')
      await page.waitForSelector('#out:not([hidden]), #status.warn',{timeout:120000})
      assert.equal(await page.locator('#status.warn').count(),0,await page.textContent('#status'))
      const r=await page.evaluate(()=>model)
      assert.equal(r.changed,0,JSON.stringify(r.entries.slice(0,2)))
      assert.equal(r.shared,111)
      assert.deepEqual(r.chunks,[1517,1517])
      assert.deepEqual(r.left,r.right)
      assert.deepEqual(r.left,{storage:92,lucky:19,table:89,seed:47})
      for(const row of r.entries){
        assert.deepEqual(row.old,row.next)
        const {id,kind,pos,table,seed}=row.old
        if(kind==='lucky')assert.ok(luck.some(k=>k.slice(0,3)+''===pos+''&&k[3]===id))
        else{
          const matches=truth.filter(b=>b.id===id&&b.kind===kind&&b.pos+''===pos+'')
          assert.equal(matches.length,1)
          assert.deepEqual([matches[0].table,matches[0].seed],[table,seed])
        }
      }
      const match='1127146112830289196'
      await page.fill('#find',match)
      await page.click('#rows summary')
      assert.equal(await page.locator('#rows details').count(),1)
      assert.match(await page.locator('#rows details').textContent(),new RegExp(match))
      await page.locator('#verdict').scrollIntoViewIfNeeded()
      for(const width of [1440,1080,768,412,375,320]){
        await page.setViewportSize({width,height:950})
        assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth<=1))
        if([1440,375].includes(width))await page.screenshot({path:path.join(run,'viewer-save-'+width+'.png')})
      }
      await page.check('#delta')
      assert.equal(await page.locator('#rows details').count(),0)
      await page.click('#clear')
      assert.equal(await page.isDisabled('#test'),true)
      // Independent, tiny in-memory records. No .mca is changed. Difference
      // of one beyond JS's safe integer precision must not be rounded away.
      const utf=s=>{const b=Buffer.from(s);return Buffer.concat([Buffer.of(b.length>>8,b.length&255),b])}
      const record=(n,count=1,reverse=false)=>{
        const bytes=Buffer.alloc(8);bytes.writeBigInt64BE(n)
        const fields=[
          Buffer.concat([Buffer.of(8),utf('id'),utf('minecraft:chest')]),
          Buffer.concat([Buffer.of(4),utf('LootTableSeed'),bytes]),
          Buffer.concat([Buffer.of(9),utf('Items'),Buffer.of(10,0,0,0,1,1),utf('Slot'),Buffer.of(2,8),utf('id'),utf('minecraft:snowball'),Buffer.of(1),utf('count'),Buffer.of(count,0)])
        ]
        let stream=Buffer.concat([Buffer.of(10,0,0,9),utf('block_entities'),Buffer.of(10,0,0,0,1),...(reverse?fields.reverse():fields),Buffer.of(0,0)])
        const m=new model.Reader(stream).root().get('block_entities').v[0]
        return model.register(m,'block','same',[1,2,3])
      }
      const old=record(9223372036854775806n)
      const compare=other=>model.compare(new Map([['same',old]]),new Map([['same',other]])).entries[0].why
      assert.deepEqual(compare(record(9223372036854775807n)),['LootTableSeed'])
      assert.deepEqual(compare(record(9223372036854775806n,2)),['Содержимое'])
      assert.deepEqual(compare(record(9223372036854775806n,1,true)),[])
      assert.deepEqual(compare({...old,props:'different'}),['Состояние блока'])
      assert.deepEqual(compare({...old,id:'different'}),['Тип'])
      assert.deepEqual(compare({...old,pos:[1,3,3]}),['Координаты'])
      assert.deepEqual(compare({...old,table:'different'}),['LootTable'])
      assert.deepEqual(compare({...old,body:'different'}),['Поля NBT'])
      assert.equal(model.compare(new Map(),new Map([['same',old]])).changed,1)
      assert.equal(model.compare(new Map([['same',old]]),new Map()).changed,1)
      assert.throws(()=>new model.Reader(Buffer.of(10,0,0,4,0,0,0)).root())
      await assert.rejects(()=>model.inspect({},()=>{}))
      assert.deepEqual(pins,[await inputs('one'),await inputs(scenario)])
      assert.deepEqual(faults,[])
      if(name==='saves')await fs.writeFile(path.join(run,'save-check.json'),JSON.stringify({
        summary:{storage:r.left.storage,seeds:r.left.seed,lucky:r.left.lucky,matched:r.shared,different:r.changed},
        chunks:r.chunks,entityChunks:r.entityChunks,unchanged_inputs:true,sha256_inputs:pins,viewer:await checksum(file),
        probes:['int64','slot count','compound order','block state','ID','position','table','NBT','addition','removal','truncated','missing region']
      },null,2)+'\n')
      console.log('PASS offline comparison',scenario,r.shared,'matching records. 12 checks, 6 viewport widths, unchanged files.')
      return
    }
    async function fightCheck(){
      await page.locator('#whole').click()
      const entry=await page.evaluate(()=>data.combats.findIndex(m=>m.clip==='pendulum'&&m.key==='E2'))
      assert.ok(entry>=0)
      await page.selectOption('#encounter',String(entry))
      const [m,n]=await page.evaluate(i=>{
        const m=data.combats[i]
        return [m,data.otherCombats.find(n=>n.title===m.title)]
      },entry)
      assert.ok(!m.behind&&n.behind)
      async function seek(clip,folder){
        await page.waitForFunction(([expected,folder])=>{
          const video=document.querySelector('#walk')
          return video.readyState>=2&&video.getAttribute('src')===folder+'/walk.mp4'&&Math.abs(video.currentTime-expected)<1
        },[clip.open,folder])
        await page.click('#markFrame')
        const after=async f=>{
          await page.waitForFunction(value=>{
            const v=document.querySelector('#walk')
            return +document.querySelector('#walkCounter').dataset.frame===value&&v.paused&&!v.seeking&&v.readyState>=2&&Math.floor(v.currentTime*20+.0001)===value
          },f)
        }
        let index=Math.round(clip.at*20)
        await after(index)
        await page.click('#walkNext');await after(index+1)
        await page.click('#walkBack');await after(index)
        assert.match(await page.textContent('#advice'),/четыре/)
        assert.ok(await page.locator('#skirmish').isVisible())
      }
      await page.click('#review');await seek(m,'trail')
      await page.click('#reverseAngle');await seek(n,'detour')
      assert.equal(await page.getAttribute('#detour','aria-pressed'),'true')
      await page.locator('#logbook').screenshot({path:path.join(run,'viewer-grip.png')})
      await page.click('#reverseAngle');await seek(m,'trail')
      await page.click('#still')
      for(let w of [390,320,1380]){
        await page.setViewportSize({width:w,height:985})
        assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth<=1),'fight exceeds '+w)
      }
      console.log('PASS matching pendulum in both perspectives, step controls and pause')
    }
    async function follow(alt=false){
      const t=alt?205.5:121
      const goal=await page.evaluate(({t,alt})=>{
        const i=data.journal.findIndex(r=>r.at>=t)
        const [x,y,z,hp]=(alt?data.trackTwo:data.track).steps[Math.floor(t*4)]
        const stamp=String(Math.floor(t/60)).padStart(2,'0')+':'+String(Math.floor(t%60)).padStart(2,'0')
        return {stamp,i,name:data.journal[i].title,stop:data.journal[i].stamp,
                coords:[x,y,z].map(v=>v.toFixed(1)).join(', '),hp:hp.toFixed(1).replace('.',',')}
      },{t,alt})
      await page.locator('#walk').evaluate((v,t)=>{v.pause();v.currentTime=t},t)
      await page.waitForFunction(s=>!document.querySelector('#walk').seeking&&document.querySelector('#trackPin').textContent.startsWith(s),goal.stamp)
      assert.equal(await page.locator('#travel').inputValue(),String(goal.i))
      assert.equal(await page.locator('#trailName').textContent(),goal.name)
      const text=await page.locator('#trailHP').textContent()
      assert.ok(text.includes(goal.coords)&&text.includes(goal.hp+' из 20'),text)
      assert.ok((await page.locator('#trailTag').textContent()).includes(goal.stamp))
      await page.locator('#still').click()
      assert.ok((await page.locator('#trackPin').textContent()).startsWith(goal.stop))
    }
    async function compareMotions(){
      await page.goto(url+'#liveLight')
      const screen=page.locator('#glassView')
      await page.waitForFunction(()=>document.querySelector('#glassView')?.dataset.frame==='0')
      const scenes=await page.evaluate(()=>data.lightWalk.scenes)
      assert.equal(scenes.length,6)
      const wait=async n=>page.waitForFunction(f=>Number(document.querySelector('#glassView').dataset.frame)===f,n)
      for(let i=0;i<scenes.length;i++){
        const s=scenes[i]
        await page.locator('#lanternPlace').selectOption(String(i))
        await wait(s.at)
        await page.locator('#frameNext').click()
        await wait(s.at+1)
        const x=await page.evaluate(f=>data.lightWalk.x[f],s.at+1)
        assert.equal(await page.locator('#glassSplit').inputValue(),String(x))
        await page.locator('#frameBack').click()
        await wait(s.at)
      }
      await page.locator('#lanternPlace').selectOption('0')
      await wait(0)
      for(let id of ['glassOff','glassOn']){
        await page.locator('#'+id).click()
        const pos=id==='glassOff'?1280:0
        assert.equal(await page.locator('#glassSplit').inputValue(),String(pos))
        await screen.screenshot({path:path.join(run,'viewer-'+id+'.png')})
      }
      await page.locator('#glassSplit').press('ArrowRight')
      assert.equal(await page.locator('#glassSplit').inputValue(),'1')
      await page.locator('#glassFollow').click()
      await page.locator('#filmGo').click()
      await page.waitForFunction(()=>Number(document.querySelector('#glassView').dataset.frame)>8)
      await page.locator('#filmGo').click()
      assert.equal(await page.locator('#twinLight').evaluate(v=>v.paused),true)
      await page.locator('#liveLight').screenshot({path:path.join(run,'viewer-glasswalk.png')})
      await page.locator('#glassSeek').press('End')
      await wait(await page.evaluate(()=>data.lightWalk.frames-1))
      assert.equal(await page.locator('#frameNext').isDisabled(),true)
      await page.locator('#glassSeek').press('Home')
      await wait(0)
      await page.setViewportSize({width:375,height:840})
      assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1))
      await page.locator('#liveLight').screenshot({path:path.join(run,'viewer-glasswalk-mobile.png')})
      await page.setViewportSize({width:1440,height:910})
      assert.deepEqual(faults,[])
      console.log('PASS six synchronous light comparisons, tracking, pause, still step, endpoints, mobile')
    }
    async function instruments(folder){
      const book=pathToFileURL(path.resolve(run,folder,'proof','instruments.html')).href
      const fixture=JSON.parse(await fs.readFile(path.join(run,folder,'proof','instruments.json'),'utf8'))
      await page.goto(book)
      const station=page.locator('#rooms button')
      assert.equal(await station.count(),3)
      for(let variant=0;variant<4;variant++){
        await page.locator('#cycle').selectOption({index:variant})
        for(let i=0;i<3;i++){
          await station.nth(i).click()
          await page.locator('#restart').click()
          const source=await page.locator('#photo').evaluate(async n=>{await n.decode();return n.naturalWidth})
          assert.equal(source,1280)
          if(!variant){
            await page.screenshot({path:path.join(run,'viewer-board-'+i+'.png')})
            await page.locator('#show').click()
            assert.equal(await page.locator('#hint').isVisible(),true)
          }
          const seq=i===1?fixture.lamps[variant].map(o=>Number(o.side===1)):fixture.solution[i][fixture.starts[variant][i]]
          const keys=page.locator('#devices button')
          if(i===1){
            await keys.nth(seq[0]).click()
            await keys.nth(1-seq[1]).click()
            assert.match(await page.locator('#readout').textContent(),/0 из 4/)
          }
          for(let n of seq)await keys.nth(n).click()
          assert.equal(await keys.first().isDisabled(),true)
          if(i!==1)await page.locator('#commit').click()
          assert.equal(await station.nth(i).getAttribute('data-done'),'yes')
        }
        assert.equal(await page.locator('#advance').textContent(),'Следующий круг')
      }
      await page.locator('#advance').click()
      assert.equal(await page.locator('#cycle').evaluate(e=>e.selectedIndex),0)
      for(let width of [320,375,780,860,1024,1440]){
        await page.setViewportSize({width,height:890})
        const more=await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth)
        assert.ok(more<=1,'excess '+more+' at '+width)
        if(width===375)await page.screenshot({path:path.join(run,'viewer-board-mobile.png')})
      }
      for(let [i,id]of ['west','lookout','left1'].entries()){
        await page.goto(book)
        await station.nth(i).click()
        await page.locator('#go').click()
        await page.waitForURL('**/index.html#trail-'+id)
        assert.equal(await page.evaluate(()=>data.journal[Number(document.querySelector('#travel').value)].key),id)
        await page.locator('#openDrill').click()
        await page.waitForURL('**/proof/instruments.html#*')
        assert.equal(await station.nth(i).getAttribute('aria-pressed'),'true')
      }
      assert.deepEqual(faults,[])
      console.log('PASS 12 mechanism trials, wrong echo, four rotations, gallery links, compact views')
    }
    if(name==='instruments'){await instruments('frameReview');return}
    async function guide(link,full){
      await page.goto(link+'#QA')
      await page.waitForSelector('#QA:not([hidden])')
      assert.equal(await page.locator('#QA .segment').count(),7)
      if(full){
        assert.equal(await page.locator('#QA a[href="revisions.json"]').count(),1)
        assert.equal(await page.locator('#QA .figures').count(),2)
        assert.equal(await page.locator('#QA meter').count(),56)
        assert.equal(await page.locator('#QA .reserves tr td a').count(),14)
      }
      assert.equal(await page.locator('article').count(),6)
      for(let width of [1440,1080,768,412,375,320]){
        await page.setViewportSize({width,height:920})
        for(let id of ['README','CHANGELOG','REFERENCES','AUDIT','BUILD','QA']){
          await page.locator('nav [data-doc="'+id+'"]').click()
          await page.waitForSelector('#'+id+':not([hidden])')
          let excess=await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth)
          assert.ok(excess<=1,id+' excess '+excess+' at '+width)
        }
        if(width===1440||width===375)await page.screenshot({path:path.join(run,'viewer-report-'+width+'.png')})
      }
      await page.locator('#QA aside a').first().click()
      await page.waitForURL(/#QA-1$/)
      await page.waitForFunction(()=>Math.abs(document.getElementById('QA-1').getBoundingClientRect().top)<80)
      await page.setViewportSize({width:1440,height:910})
      assert.deepEqual(faults,[])
      console.log('PASS 6 readable notes, measured timing and tables on desktop and phone widths')
    }
    if(name==='guide'){
      await guide(pathToFileURL(path.resolve(run,'guide-test','guide.html')).href,false)
      return
    }
    if(name==='start'||name==='preview'){
      let src=name==='preview'?'test-start':'FrostWar-Lynx'
      const home=pathToFileURL(path.resolve(run,src+'.html')).href
      await page.goto(home)
      for(let img of await page.locator('#glass img').all())
        assert.equal(await img.evaluate(async e=>{await e.decode();return e.naturalWidth}),1280)
      for(let opacity of ['0','1']){
        await page.locator('#toggle').press('Enter')
        assert.equal(await page.locator('#lit').evaluate(n=>getComputedStyle(n).opacity),opacity)
      }
      await page.evaluate(()=>document.querySelector('video').play())
      await page.waitForFunction(()=>document.querySelector('video').currentTime>.08)
      await page.evaluate(()=>document.querySelector('video').pause())
      for(let width of [1440,1080,915,781,768,412,375,320]){
        await page.setViewportSize({width,height:855})
        let excess=await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth)
        assert.ok(excess<=1,'excess '+excess+' at '+width)
        if(width===1440||width===375)await page.screenshot({path:path.join(run,'viewer-'+name+'-'+width+'.png')})
      }
      await page.locator('.cta').click()
      assert.match(page.url(),/#launch$/)
      if(name==='start'){
        await guide(pathToFileURL(path.resolve(run,'evidence','proof','guide.html')).href,true)
        for(let id of ['logbook','detourRun','reference','liveLight','A3']){
          await page.goto(home)
          await page.locator('a[href$="#'+id+'"]').first().click()
          await page.waitForURL('**/evidence/index.html#'+id)
          if(id==='A3')assert.equal(await page.locator('#zone').inputValue(),'0')
          else if(id==='detourRun'){
            await page.waitForFunction(()=>document.querySelector('#detour').getAttribute('aria-pressed')==='true')
            assert.equal(await page.locator('#waypoints option').count(),67)
          }
          else await page.waitForFunction(id=>Math.abs(document.getElementById(id).getBoundingClientRect().top)<80,id)
        }
      }
      assert.deepEqual(faults,[])
      console.log('PASS home page, lighting switch, playback and small screens')
      return
    }
    const images = async()=>page.locator('#stage img').evaluateAll(async ns=>{
      for (let n of ns) await n.decode()
      return ns.map(i=>[i.naturalWidth,i.naturalHeight])
    })
    await page.goto(pathToFileURL(path.resolve(run,'FrostWar-Lynx-Lights.html')).href)
    for(let i=0;i<7;i++){
      await page.locator('#rooms button').nth(i).click()
      assert.deepEqual(await images(),[[1280,720],[1280,720]])
      if(i===4){
        await page.locator('#angles button').nth(1).click()
        assert.deepEqual(await images(),[[1280,720],[1280,720]])
        assert.match(page.url(),/#L5-2$/)
      }
    }
    await page.locator('#rooms button').first().click()
    await page.locator('#detail button').last().click()
    assert.equal(await page.locator('#split').inputValue(),'0')
    await page.locator('#split').fill('25')
    await images()
    await page.screenshot({path:path.join(run,'viewer-lights-only.png')})
    assert.deepEqual(faults,[])
    if(await page.locator('#lampsReference').count()){
      let ref=await page.locator('#lampsReference img').evaluateAll(async ns=>{
        for(let i of ns)await i.decode()
        return ns.map(i=>[i.naturalWidth,i.naturalHeight])
      })
      assert.deepEqual(ref,[[757,505],[1280,720]])
      if(await page.locator('#fireSite').count()){
        const choices=await page.locator('#fireSite option').count()
        assert.equal(choices,5)
        const source=await page.getAttribute('#exampleShot','src')
        let pictures=new Set
        for(let i=0;i<choices;i++){
          await page.selectOption('#fireSite',String(i))
          for(const k of ['fireOld','fireNow']){
            await page.click('#'+k)
            assert.equal(await page.getAttribute('#'+k,'aria-pressed'),'true')
            const url=await page.locator('#sceneShot').evaluate(async image=>{
              await image.decode()
              if(image.naturalWidth!==1280||image.naturalHeight!==720)throw Error('cropped')
              return image.src
            })
            assert.equal(source,await page.getAttribute('#exampleShot','src'))
            pictures.add(url)
          }
        }
        assert.equal(pictures.size,10)
        await page.selectOption('#fireSite','0')
        for(const width of [1440,390,320,1380]){
          await page.setViewportSize({width,height:950})
          assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth<=1))
        }
        await page.locator('#sceneShot').evaluate(el=>el.decode())
        console.log('PASS five sunset compositions toggled independently')
      }
      await page.locator('#lampsReference').screenshot({path:path.join(run,'viewer-dusk.png')})
    }
    console.log('PASS self-contained lighting sheet, 16 full-size captures')
    if(name==='lights')return
    async function checkSheets(){
      await page.goto(url)
      const board=page.locator('#referencePair')
      const optionsSeen=new Set()
      let plates=0
      for(let i=0;i<7;i++){
        await page.locator('#zone').selectOption(String(i))
        const rooms=page.locator('#rooms button')
        const views=await rooms.count()
        for(let j=0;j<views;j++){
          await rooms.nth(j).click()
          await page.locator('#study').click()
          await board.waitFor({state:'visible'})
          const id=await rooms.nth(j).textContent()
          const selected=await page.locator('#sheetSelect').inputValue()
          if(id==='M6')assert.equal(selected,'-1')
          if(id==='L7'&&await page.locator('#plates a').count()===18)assert.equal(selected,'17')
          assert.ok((await page.locator('#pairTitle').textContent()).startsWith(id+' · '))
          const check=async()=>{
            const widths=await board.locator('img').evaluateAll(async ns=>Promise.all(ns.map(async n=>{await n.decode();return n.naturalWidth})))
            assert.equal(widths[1],1280);assert.ok(widths[0]>=480)
          }
          await check()
          if(['B3','C5','M6','L7'].includes(id)){
            await page.screenshot({path:path.join(run,'viewer-pair-'+id+'.png')})
            if(id==='L7'){
              await page.setViewportSize({width:375,height:815})
              await page.screenshot({path:path.join(run,'viewer-pair-mobile.png')})
              assert.ok(await board.evaluate(el=>el.scrollWidth-el.clientWidth<2))
              await page.setViewportSize({width:1440,height:910})
            }
          }
          const selector=page.locator('#sheetSelect')
          for(let key of await selector.locator('option').evaluateAll(ns=>ns.map(n=>n.value))){
            if(!optionsSeen.has(key)){
              await selector.selectOption(key);await check();optionsSeen.add(key)
            }
          }
          if(id==='M7')await page.locator('#viewSelect').selectOption('2')
          if(id==='L7')await page.keyboard.press('Escape')
          else await page.locator('#closeStudy').click()
          await board.waitFor({state:'hidden'})
          if(id==='M7')await page.waitForFunction(()=>location.hash==='#M7-3')
          plates++
        }
      }
      assert.equal(plates,47)
      assert.equal(optionsSeen.size,1+await page.locator('#plates a').count())
      assert.deepEqual(faults,[])
      console.log('PASS 47 reference comparisons with',optionsSeen.size-1,'sheets and the original W11 model')
    }
    if(name==='motionReview'){await compareMotions();return}
    if(name==='frameReview'){
      await checkSheets()
      await fightCheck()
      await page.locator('#steps button').nth(2).click()
      await page.locator('#moving').click()
      await page.waitForFunction(()=>document.querySelector('#walk').readyState>=2&&document.querySelector('#walk').currentTime>60)
      await page.locator('#cueNext').click()
      await page.waitForFunction(()=>document.querySelector('#cueText').dataset.playing==='yes')
      await page.locator('#walk').evaluate(n=>n.pause())
      await page.locator('#logbook').screenshot({path:path.join(run,'viewer-heard.png')})
      assert.deepEqual(faults,[])
      await follow()
      console.log('PASS timed sound, direct chapter seek, position and map tracking')
      if(await page.locator('#glassView').count())await compareMotions()
      return
    }
    const inventory=path.resolve(run,...(name==='loot'?['FrostWar-Lynx-Loot.html']:[name,'proof','inventory.html']))
    await page.goto(pathToFileURL(inventory).href)
    const buttons=page.locator('#choices button')
    assert.equal(await buttons.count(),6)
    assert.equal(await page.locator('#items tbody tr').count(),4)
    await page.screenshot({path:path.join(run,'viewer-stock.png')})
    await buttons.nth(1).click()
    assert.equal(await page.locator('#items tbody tr').count(),0)
    assert.match(await page.locator('#nbt').textContent(),/Items:\[\]/)
    if(await page.locator('#round').isVisible()){
      await page.locator('#round button').last().click()
      assert.match(await page.locator('#hashLabel').textContent(),/savedW11/)
      assert.equal(await page.locator('#items tbody tr').count(),0)
      await buttons.nth(4).click()
      assert.match(await page.locator('#title').textContent(),/резервуар/)
      assert.ok(await page.locator('tbody tr.supply').count()>0)
      await page.screenshot({path:path.join(run,'viewer-stock-repeat.png')})
      await page.locator('#round button').first().click()
      assert.equal(await page.locator('#items tbody tr').count(),3)
    }
    await page.fill('#query','Алмазный меч')
    assert.equal(await buttons.count(),1)
    assert.equal(await page.locator('#title').textContent(),'Насосная')
    await page.locator('nav button').nth(1).click()
    assert.equal(await buttons.count(),92)
    await page.fill('#query','1127146112830289196')
    assert.equal(await buttons.count(),1)
    assert.equal(await page.locator('dd').nth(1).textContent(),'1127146112830289196')
    await page.setViewportSize({width:360,height:800})
    await page.click('#raw summary')
    await page.screenshot({path:path.join(run,'viewer-seed.png'),fullPage:true})
    assert.ok(await page.evaluate(()=>document.body.scrollWidth<=360))
    await page.locator('nav button').nth(2).click()
    assert.equal(await buttons.count(),19)
    await page.fill('#query','luckygroundwork')
    assert.equal(await buttons.count(),19)
    await page.locator('nav button').first().click()
    assert.ok(await page.evaluate(()=>document.body.scrollWidth<=360))
    await page.setViewportSize({width:1440,height:910})
    assert.deepEqual(faults,[])
    console.log('PASS stock, exact 64-bit seed, empty hatch, lucky blocks, search and mobile width')
    if(name==='loot')return
    await checkSheets()
    await page.goto(url)
    assert.deepEqual(await images(),[[1280,720],[1280,720]])
    await page.locator('#toLight').click()
    assert.equal(await page.locator('#zone').inputValue(),'6')
    assert.match(await page.locator('#name').textContent(),/Фонарь/)
    await page.locator('#detail button').last().click()
    assert.equal(await page.locator('#split').inputValue(),'0')
    await page.locator('#detail button').first().click()
    assert.equal(await page.locator('#split').inputValue(),'100')
    await page.locator('#was').click()
    assert.equal(await page.locator('#split').inputValue(),'100')
    await page.locator('#half').click()
    assert.equal(await page.locator('#split').inputValue(),'50')
    await page.locator('#is').click()
    assert.equal(await page.locator('#split').inputValue(),'0')
    await page.locator('#half').click()
    await page.locator('#toLight').click()
    await images()
    await page.screenshot({path:path.join(run,'viewer-lens.png')})
    await instruments(name)
    await compareMotions()
    await page.goto(url)
    let pairs=0,sections=0
    for(let i=0;i<7;i++){
      await page.locator('#zone').selectOption(String(i))
      const rooms=page.locator('#rooms button')
      const count=await rooms.count()
      for(let j=0;j<count;j++){
        await rooms.nth(j).click()
        const angles=page.locator('#angles button')
        const views=Math.max(1,await angles.count())
        for(let k=0;k<views;k++){
          if(k)await angles.nth(k).click()
          assert.deepEqual(await images(),[[1280,720],[1280,720]])
          pairs++
        }
        sections++
      }
    }
    assert.equal(sections,47)
    assert.equal(pairs,102)
    const trail=page.locator('#waypoints')
    const length=await trail.locator('option').count()
    assert.equal(length,70)
    await trail.scrollIntoViewIfNeeded()
    const menus=[]
    for(let i=0;i<length;i++){
      await trail.selectOption(String(i))
      assert.equal(await page.locator('#travel').inputValue(),String(i))
      if(await page.locator('#trailMenu').isVisible())menus.push(await page.locator('#trailMenu').getAttribute('href'))
      assert.equal(await page.locator('#trailPic').evaluate(async n=>{await n.decode();return n.naturalWidth}),1280)
    }
    assert.equal(menus.length,6)
    for(let f of menus)assert.ok((await fs.stat(path.join(run,name,f))).size>10000)
    await page.locator('#steps button').nth(2).click()
    assert.match(await page.locator('#trailName').textContent(),/льду/)
    await page.locator('#moving').click()
    await page.waitForFunction(()=>document.querySelector('#walk').readyState>=2&&document.querySelector('#walk').currentTime>60)
    assert.equal(await page.locator('#trailPic').isVisible(),false)
    assert.equal(await page.locator('#heard').isVisible(),true)
    await page.locator('#cueNext').click()
    await page.waitForFunction(()=>document.querySelector('#cueText').dataset.playing==='yes')
    await page.locator('#steps button').nth(6).click()
    await page.waitForFunction(()=>document.querySelector('#walk').currentTime>document.querySelector('#walk').duration/2)
    await follow()
    assert.equal(await page.locator('#walk').evaluate(n=>n.paused),true)
    await fightCheck()
    const tactics=await page.locator('#encounter option').count()
    assert.ok(tactics>=7)
    await page.locator('#encounter').selectOption(String(tactics-1))
    await page.locator('#review').click()
    await page.waitForFunction(()=>document.querySelector('#walk').readyState>=2)
    assert.equal(await page.locator('#walk').isVisible(),true)
    await page.locator('#slow').click()
    assert.equal(await page.locator('#walk').evaluate(n=>n.playbackRate),.5)
    await page.locator('#slow').click()
    await page.locator('#logbook').screenshot({path:path.join(run,'viewer-combat.png')})
    await page.locator('#still').click()
    await page.locator('#topo').press('End')
    assert.match(await page.locator('#trackPin').textContent(),/Снова в овраге/)
    await page.locator('#profile').press('Home')
    assert.equal(await page.locator('#travel').inputValue(),'0')
    await page.locator('#profile').click()
    assert.ok(Number(await page.locator('#travel').inputValue())>2)
    await page.locator('#steps button').nth(6).click()
    await page.locator('#routeView').screenshot({path:path.join(run,'viewer-track.png')})
    const mainTitle=await page.locator('#trailName').textContent()
    await page.locator('#detour').click()
    assert.equal(await page.locator('#trailName').textContent(),mainTitle)
    assert.equal(await page.locator('#skirmish').isVisible(),true)
    assert.equal(await page.locator('#walk').getAttribute('src'),'detour/walk.mp4')
    assert.equal(await page.locator('#fullRun').getAttribute('href'),'detour/walk.mp4')
    assert.equal(await page.locator('#courtLink a').getAttribute('href'),'detour/court.mp4')
    await page.locator('#moving').click()
    await page.waitForFunction(()=>document.querySelector('#walk').readyState>=2&&document.querySelector('#walk').currentTime>60)
    await follow(true)
    assert.equal(await page.locator('#downloadRoute').getAttribute('href'),'proof/alternate.csv')
    const alt=await trail.locator('option').count()
    assert.equal(alt,67)
    for(let i=0;i<alt;i++){
      await trail.selectOption(String(i))
      assert.equal(await page.locator('#trailMenu').isVisible(),false)
      assert.equal(await page.locator('#trailPic').evaluate(async n=>{await n.decode();return n.naturalWidth}),1280)
    }
    await page.locator('#steps button').nth(1).click()
    assert.match(await page.locator('#trackPin').textContent(),/Крыша казарм/)
    await page.locator('#profile').press('ArrowRight')
    assert.equal(await page.locator('#travel').inputValue(),'10')
    await page.locator('#logbook').screenshot({path:path.join(run,'viewer-detour.png')})
    await page.locator('#whole').click()
    assert.equal(await page.locator('#moving').isVisible(),true)
    assert.equal(await page.locator('#walk').getAttribute('src'),'trail/walk.mp4')
    assert.equal(await page.locator('#skirmish').isVisible(),true)
    assert.equal(await trail.locator('option').count(),length)
    assert.equal(await page.locator('#downloadRoute').getAttribute('href'),'proof/steps.csv')
    const referenceCount=await fs.stat(path.join(run,'light-reference.png')).then(()=>18).catch(()=>17)
    assert.equal(await page.locator('#plates a').count(),referenceCount)
    for(let pic of await page.locator('#plates img').all())
      assert.ok(await pic.evaluate(async e=>{await e.decode();return e.naturalWidth>100}))
    assert.equal(await page.locator('#sfx button').count(),16)
    await page.locator('#sfx button').first().click()
    await page.waitForFunction(()=>document.querySelector('audio').readyState>=2)
    await page.evaluate(()=>document.querySelector('video').play())
    await page.waitForFunction(()=>document.querySelector('video').currentTime>.08)
    await page.evaluate(()=>document.querySelector('video').pause())
    await page.goto(url.split('#')[0]+'?again=1#E2-3')
    assert.equal(await page.locator('#zone').inputValue(),'4')
    assert.match(await page.locator('#fresh').getAttribute('src'),/E2b\.png/)
    await images()
    for(let width of [1440,1024,810,768,412,360]){
      await page.setViewportSize({width,height:915})
      let excess=await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth)
      assert.ok(excess<=1,'horizontal scroll at '+width+' by '+excess)
      if(width===412)await page.screenshot({path:path.join(run,'viewer-mobile.png')})
    }
    assert.deepEqual(faults,[])
    console.log('PASS offline gallery',pairs,'image pairs,',sections,'items, 16 SFX,',referenceCount,'references, 70 + 67 trail captures, 6 menus, video, audio, mobile and desktop')
  }finally{
    if(ctx)await ctx.close()
    if(path.dirname(profile)===run&&/^viewer-[A-Za-z0-9]+$/.test(path.basename(profile))&&
        await fs.realpath(profile)===profile)await fs.rm(profile,{recursive:true,maxRetries:4,retryDelay:200})
  }
}
test().catch(err=>{console.error(err);process.exitCode=1})
