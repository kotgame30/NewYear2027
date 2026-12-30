/* Export the approved local Northern Atlas into native data/transparent body textures.
   Run with node specializations.cjs <directory containing Specializations.html>. */
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict')
const {chromium}=require('playwright'),{pathToFileURL}=require('url'),sharp=require('sharp')
const src=path.resolve(process.argv[2]),dir=path.join(__dirname,'res/assets/frosteye'),out=dir+'/textures/chapters'
fs.mkdirSync(out,{recursive:true})
const put=(key,name)=>fs.copyFileSync(path.join(src,key),out+'/'+name+'.png')
const base=JSON.parse(fs.readFileSync(dir+'/textures/skills/tree.json','utf8'))
const overrides=Object.fromEntries(base.map(x=>[x.nativeIndex,x]))
async function page(browser){
 const p=await browser.newPage({viewport:{width:1672,height:941},reducedMotion:'reduce'})
 p.on('pageerror',e=>{throw e})
 await p.goto(pathToFileURL(src+'/Specializations.html').href)
 await p.evaluate(async()=>{reduced=true;clearMotion();await document.fonts.ready})
 await p.addStyleTag({content:'*,*::before,*::after{transition:none!important;animation:none!important}html,body,#stage,#stage aside {background:transparent!important;box-shadow:none!important}#stage>:not(aside),#stage aside>:not(.scroll),#stage aside .require21,#stage aside::before,#stage aside::after{opacity:0!important}#stage aside .scroll{scrollbar-width:none!important}'})
 return p
}
async function run(){
 const browser=await chromium.launch({channel:'msedge'})
 try{
  const P=await Promise.all([page(browser),page(browser),page(browser)])
  const [volumes,indices]=await P[0].evaluate(()=>[window.catalog.specializations21.volumes, Object.fromEntries(all.filter(x=>x.b!==10).map(x=>[x.ref,x.b===11?158+Number(x.ref.split('.').pop()):x.nativeIndex]))])
  let child=173
  assert.equal(volumes.length,21)
  const jobs=[],codex=[],IDs=new Set()
  for(const v of volumes){
   const id=v.index<=19?139+v.index:v.index===20?171:172
   v.idNum=id
   put(v.icon,'book'+id);put(v.art,'portrait'+id)
   await sharp(path.join(src,v.bg)).resize(1140,861,{fit:'cover',position:'centre'}).png().toFile(out+'/map'+id+'.png')
   const pos=await P[0].evaluate(ref=>{
    Special21.overview(true)
    const el=document.querySelector('[data-skill="'+ref+'"]')
    return [parseFloat(el.style.left),parseFloat(el.style.top)]
   },v.ref)
   const cover=await sharp(path.join(src,v.art)).metadata()
   const book={aspect:cover.width/cover.height,number:v.index,id,key:v.id,name:v.name,kind:v.kind,trial:v.trial,task:v.task,intro:v.intro,gate:v.gate,price:v.points,
    x:Math.round(pos[0]),y:Math.round(pos[1]+80),nodes:[]}
   for(const y of v.nodes)indices[y.ref]=y.index===1?id:child++
   const geom=await P[0].evaluate(key=>{
     const v=Special21.shelf(key);Special21.enter(v,v.nodes[0])
     return v.nodes.map(y=>{
      const el=document.querySelector('[data-skill="'+y.ref+'"]')
      const edges=[...document.querySelectorAll('path[data-to="'+y.ref+'"]')].map(e=>[e.dataset.from,e.getAttribute('d').match(/-?[\d.]+/g).map(Number)])
      return {x:Math.round(parseFloat(el.style.left)),y:Math.round(parseFloat(el.style.top)+80),size:parseInt(el.style.width),edges}
     })
   },v.key)
   const requirements=rows=>rows.map(r=>{let key=indices[r.id];assert.ok(Number.isInteger(key),r.id);return [key,r.rank]})
   for(const [k,y] of v.nodes.entries()){
    const n=indices[y.ref],g=geom[k],edges=g.edges.map(([from,xy])=>{
     const coords=xy.map((x,i)=>Math.round(x)+(i%2===1?80:0))
     if(coords.length===4)coords.splice(2,0,Math.round((coords[0]+coords[2])/2),Math.round((coords[1]+coords[3])/2))
     return {from:indices[from],to:n,xy:coords}
    })
    const extra=k?[]:requirements(v.rank2Requires),req=k?y.prereq.map(requirements):[requirements(v.requires)]
    const node={id:n,chapter:id,number:k+1,key:y.id,name:y.name,type:y.type,cost:y.cost,req,extra,base:y.basis==='current',x:g.x,y:g.y,size:g.size,edges,rows:[]}
    if(node.base){
      const o=overrides[n];assert.deepEqual(o.cost,node.cost)
      if(n!==143){if(JSON.stringify(o.req)!==JSON.stringify(node.req))console.log('gate',o.name,o.req,node.req);assert.deepEqual(o.extra,node.extra)}
    }
    assert.ok(!IDs.has(n));IDs.add(n);book.nodes.push(node)
    put(y.icon,'i'+n);put(y.art,'a'+n)
    for(let lv=0;lv<=node.cost.length;lv++)jobs.push({key:v.key,idx:k,lv,node})
   }
   codex.push(book)
  }
  assert.equal(IDs.size,108);assert.equal(jobs.length,246);assert.equal(child,260)
  put('assets/archery/codex.png','codex')
  await Promise.all(P.map(async(p,idx)=>{
   for(let j=idx;j<jobs.length;j+=P.length){
    const {key,idx:k,lv,node}=jobs[j]
    const row=await p.evaluate(([key,k,r])=>{
     const v=Special21.shelf(key),y=v.nodes[k];ranks={[y.ref]:r};Special21.enter(v,y)
     const sc=$('.scroll');sc.scrollTop=0
     const bb=sc.getBoundingClientRect(),hh=$('.limit').getBoundingClientRect().bottom
     const y0=Math.floor(bb.y),h=Math.ceil(hh-y0)+2
     return {x:Math.round(bb.x),y:y0,w:Math.round(bb.width),h,heroH:Math.round($('.hero').getBoundingClientRect().height),bottomY:Math.round($('.bottom').getBoundingClientRect().y)}
    },[key,k,lv])
    assert.equal(row.w,490);assert.ok(row.h>120&&row.y+row.h<=row.bottomY+4,JSON.stringify(row))
    const {x,y,w:width,h:height}=row
    const png=await p.screenshot({clip:{x,y,width,height},omitBackground:true,animations:'disabled'})
    const {data,info}=await sharp(png).ensureAlpha().raw().toBuffer({resolveWithObject:true})
    let ink=0
    for(let k=3;k<data.length;k+=4)if(data[k]>100)ink++
    assert.ok(ink>600&&ink<info.width*info.height*.65,'Bad alpha '+node.key)
    fs.writeFileSync(out+'/body'+node.id+'_'+lv+'.png',png)
    node.rows[lv]=row
   }
  }))
  fs.writeFileSync(dir+'/chapters.json',JSON.stringify(codex)+'\n')
  console.log('Native chapter export complete',codex.length,IDs.size,jobs.length)
 }finally{await browser.close()}
}
run().catch(e=>{console.error(e);process.exit(1)})
