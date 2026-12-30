// Exports the card content, at the exact logical pixel dimensions of the Atlas.
// Run with Node + playwright + sharp. The input site is opened read-only.
const fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url');
const {chromium}=require('playwright'),sharp=require('sharp');
const root=path.resolve(process.argv[2]||path.resolve(__dirname,'../../../FolioAudit16/Aurora05'));
const revised=process.argv.includes('--relinked');
const survival=process.argv.includes("--survival");
const melee=process.argv.includes("--melee");
const single=process.argv.find(s=>s.startsWith('--skill='))?.slice(8);
const defense=process.argv.includes('--defense');
const firearms=process.argv.includes('--firearms');
const archery=process.argv.includes('--archery');
const chosen=(row,i)=>archery?row.ref.startsWith('4.11.')||row.ref==='5.2.20':firearms?row.ref.startsWith('4.3.'):defense?(row.ref.startsWith('4.8.')||['5.2.05','5.2.06','5.2.14','5.2.16'].includes(row.ref)):revised?['5.2.02','5.2.03','5.2.07','5.2.09','5.2.10','5.2.14','5.2.16'].includes(row.ref):single?row.id===single:survival?row.id.startsWith("fw.survival."):!melee||i>=9&&i<=27;
const dir=path.join(__dirname,'res/assets/frosteye/textures/skills');
fs.mkdirSync(dir,{recursive:true});
const browserStart=()=>chromium.launch({channel:'msedge',headless:true});
const css=[
'*,*::before,*::after{transition:none!important;animation:none!important}',
'html,body,#stage,#stage aside {background:transparent!important;box-shadow:none!important}',
'#stage>:not(aside),#stage aside>:not(.scroll),#stage aside .scroll>:is(h3,.req,.gate,.alternative),#stage aside::before,#stage aside::after{opacity:0!important}',
'#stage aside .scroll>a{display:none!important}',
'#stage aside .scroll{scrollbar-width:none!important}'
].join('\n');

async function load(browser){
 const page=await browser.newPage({viewport:{width:1672,height:941},deviceScaleFactor:1});
 page.on('pageerror',e=>console.warn('Atlas JS:',e.message));
 await page.goto(pathToFileURL(path.join(root,'index.html')).href+'?skill=alchemy.identify',{waitUntil:'load'});
 await page.evaluate(async()=>{show=true;await document.fonts.ready});
 await page.addStyleTag({content:css});
 return page;
}

function readCard([i,lv,endurance=0]){
 const item=all[i];ranks={[item.ref]:lv};sel=item;b=item.b;
 if(endurance)ranks[by('fw.survival.endurance').ref]=endurance;
 render();
 const side=document.querySelector('aside'),sc=side.querySelector('.scroll'),hero=side.querySelector('.hero'),foot=side.querySelector('.bottom');
 sc.scrollTop=0;
 const round=x=>Math.round(x*100)/100;
 const dims=el=>{const r=el.getBoundingClientRect();return {x:round(r.x),y:round(r.y),w:round(r.width),h:round(r.height)}};
 const label=el=>el?.textContent?.trim()||'';
 const raw=el=>Array.from(el.childNodes).filter(x=>x.nodeType===3).map(label).join('');
 const rows=[...sc.querySelectorAll('.stats>div')].map(div=>{
  const svg=div.querySelector('svg'),v=div.querySelector('b');
  const [value,next='']=label(v).split('→');
  return {label:raw(div),icon:svg?.querySelector('path:last-child')?.getAttribute('d')||'',value:value.trim(),next:next.trim()};
 });
 const texts=[];
 const it=document.createTreeWalker(side,NodeFilter.SHOW_TEXT);
 while(it.nextNode()){
  const el=it.currentNode,parent=el.parentNode,text=el.textContent.trim();
  if(!text||!parent.getClientRects().length||parent.matches('script,style'))continue;
  const r=document.createRange();r.selectNodeContents(el);
  const c=getComputedStyle(parent);
  texts.push({text,...dims(r),size:parseFloat(c.fontSize),font:c.fontFamily,color:c.color,weight:c.fontWeight,line:c.lineHeight});
 }
 const bodyRect=dims(sc);
 const last=[...sc.children].filter(c=>!c.matches('a,h3,.req,.gate,.alternative')).at(-1);
 const h=Math.ceil(last.getBoundingClientRect().bottom-bodyRect.y+1);
 if(h>bodyRect.h+1)throw new Error('Body taller than scroll '+item.ref+' '+h);
 const reqGroups=req(item).map(group=>group.map(p=>({ref:by(p.id).ref,rank:p.rank,name:by(p.id).name})));
 const info=[...sc.querySelectorAll(':scope>p')];
 const gate=side.querySelector('.gate');
 const gain=side.querySelector('.newPower');
 return {
  name:label(sc.querySelector('.cardName')),kind:label(hero.querySelector('div')),desc:label(info[0]),
  hint:info.slice(1).map(label).join('\n'),power:label(gain),stats:rows,
  req:reqGroups.flat(),reqGroups,gate:item.gate||0,cost:item.cost[lv]??0,
  x:bodyRect.x,y:bodyRect.y,w:bodyRect.w,h,heroH:dims(hero).h,bottomY:dims(foot).y,
  density:side.className,rarity:side.dataset.kind,texts
 };
}
async function run(){
 const browser=await browserStart();
 try{
  const p=await load(browser);
  let out=await p.evaluate(()=>all.map(x=>({ref:x.ref,id:x.id,count:x.cost.length+1,ranks:[]})));
  const indices=await p.evaluate(()=>all.map(x=>x.b===11?158+Number(x.ref.split('.').pop()):x.ref==='5.2.20'?171:x.nativeIndex));
  const treePath=path.join(dir,'tree.json');
  if(fs.existsSync(treePath)){
   const active=JSON.parse(fs.readFileSync(treePath,'utf8'));
   const names=await p.evaluate(()=>all.map(x=>x.name));
   if(active.length!==out.length||active.some((x,i)=>names[i]!==x.name||indices[i]!==x.nativeIndex))throw Error('tree.json order differs from loaded catalogue');
  }
  if(single&&!out.some(chosen))throw Error('Missing skill '+single);
  if(archery||firearms||defense||revised||survival||melee||single){
   const keep=JSON.parse(fs.readFileSync(path.join(dir,'stats.json'),'utf8'));
   if(archery&&out.slice(keep.length).some(x=>!chosen(x))||!archery&&keep.length!==out.length||keep.some((x,i)=>x.id!==out[i].id&&!(defense&&chosen(out[i],i))))throw Error('stats.json order differs from loaded catalogue');
   out=out.map((x,i)=>chosen(x,i)?x:keep[i]);
  }
  const pages=await Promise.all([p,load(browser),load(browser)]);
  let done=0;
  await Promise.all(pages.map(async(page,idx)=>{
   for(let i=idx;i<out.length;i+=pages.length){
    if(!chosen(out[i],i))continue;
    const row=out[i];
    for(let lv=0;lv<row.count;lv++){
     const card=await page.evaluate(readCard,[i,lv]);
     if(card.w!==490||![card.x,card.y,card.w,card.h].every(Number.isInteger))throw Error('Unexpected card geometry '+JSON.stringify([i,lv,card.x,card.y,card.w,card.h]));
     const file='body'+indices[i]+'_'+lv+'.png';
     const png=await page.screenshot({clip:{x:card.x,y:card.y,width:card.w,height:card.h},omitBackground:true,animations:'disabled',timeout:30000});
     const {data,info}=await sharp(png).ensureAlpha().raw().toBuffer({resolveWithObject:true});
     let ink=0;
     for(let q=3;q<data.length;q+=4)if(data[q])ink++;
     if(!ink||ink/(info.width*info.height)>.85||info.width!==card.w||info.height!==card.h)
      throw Error('Unexpected body alpha or size '+file+' '+JSON.stringify(info)+' '+ink);
     fs.writeFileSync(path.join(dir,file),png);
     row.ranks[lv]=card;
     // A learned Endurance changes the step clock. Retain the same native
     // typesetting with the actual discounted figures, including upgrades.
     if(row.ref==='4.3.8'){
      for(let end=1;end<=3;end++){
       const reduced=await page.evaluate(readCard,[i,lv,end]);
       if(card.w!==reduced.w||card.h!==reduced.h)throw Error('Step geometry changed');
       const icon=await page.screenshot({clip:{x:reduced.x,y:reduced.y,width:reduced.w,height:reduced.h},omitBackground:true,animations:'disabled',timeout:30000});
       if(icon.equals(png))throw Error('Missing Endurance bonus');
       fs.writeFileSync(path.join(dir,'body'+indices[i]+'_'+lv+'_end'+end+'.png'),icon);
      }
     }
     if(++done%50===0)console.log('Exported',done);
    }
   }
  }));
  console.log("Generated",done,"native cards");
  fs.writeFileSync(path.join(dir,'stats.json'),JSON.stringify(out));
  let cards=out.flatMap(x=>x.ranks);
  console.log('Skills',out.length,'cards',cards.length,'rows',cards.flatMap(c=>c.stats).length,'maxH',Math.max(...cards.map(c=>c.h)));
 }finally{await browser.close()}
}
run().catch(e=>{console.error(e);process.exitCode=1});
