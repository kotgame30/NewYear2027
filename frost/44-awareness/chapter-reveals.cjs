/* Native title, seal and caption rectangles, using the same DOM fonts and transparent CSS as the reference. */
const path=require('node:path'),fs=require('node:fs'),sharp=require('sharp'),{chromium}=require('playwright')
const {pathToFileURL}=require('node:url')
const dir=path.join(__dirname,'res/assets/frosteye/textures/')
;(async()=>{
 const b=await chromium.launch({channel:'msedge'})
 try{
  const p=await b.newPage({viewport:{width:1672,height:941},reducedMotion:'reduce'})
  await p.goto(pathToFileURL(path.resolve(process.argv[2],'Specializations.html')).href)
  await p.evaluate(async()=>{reduced=true;clearMotion();await document.fonts.ready})
  await p.addStyleTag({content:'*,*::before,*::after{transition:none!important;animation:none!important}html,body,#stage,#map{background:transparent!important;box-shadow:none!important}#stage>:not(#map),#map>:not(.discovery),#stage::before,#stage::after,#map::before,#map::after{opacity:0!important} .discovery{background:transparent!important;inset:0!important;position:absolute!important}'})
  const src=dir+'bookscene/leaves.png'
  const sheet=await sharp(fs.readFileSync(src)).ensureAlpha().raw().toBuffer({resolveWithObject:true})
  const input=JSON.parse(fs.readFileSync(dir+'../chapters.json','utf8'))
  for(const [id,v] of input.entries()){
   const rects=await p.evaluate(async({number,kind})=>{
    const v=Special21.shelf(String(number))
    document.querySelector('#prize11')?.remove()
    const d=document.createElement('div');d.className='discovery';d.id='prize11'
    const color={epic:'#d397ff',rare:'#8ae4ff',legendary:'#ffda75',uncommon:'#adf598'}[kind]
    d.innerHTML='<div class="focus" style="--shine:'+color+';left:540px;top:230px"><div class="prize"><img></div><div class="caption"><div>✦ Книга найдена ✦</div></div></div>'
    d.querySelector('.caption').append(v.name);d.querySelector('img').src=v.icon
    document.querySelector('#map').append(d);await d.querySelector('img').decode();await document.fonts.ready
    return ['.prize','.caption'].map((sel,n)=>{
       const bb=d.querySelector(sel).getBoundingClientRect(),width=n?670:156,height=n?96:156
       return {left:Math.round(bb.left+(bb.width-width)/2),top:Math.round(bb.top+(bb.height-height)/2),width,height}
    })
   },v)
   const png=await p.screenshot({omitBackground:true,animations:'disabled'})
   for(const [i,r] of rects.entries()){
    const x=i?1260:2+160*(id%7),y=i?2+97*id:870+160*Math.floor(id/7)
    const {info,data}=await sharp(png).extract(r).ensureAlpha().raw().toBuffer({resolveWithObject:true})
    if(!data.some((c,j)=>j%4===3&&c>120)||data[3]>160)throw Error('Empty or blocked seal '+id+' '+i)
    for(let k=0;k<info.height;k++)data.copy(sheet.data,((y+k)*sheet.info.width+x)*4,k*info.width*4,(k+1)*info.width*4)
   }
  }
  await sharp(sheet.data,{raw:sheet.info}).png().toFile(dir+'chapters/leaves.png')
  console.log('21 discovery scenes packed.')
 }finally{await b.close()}
})().catch(err=>{console.error(err);process.exit(1)})
