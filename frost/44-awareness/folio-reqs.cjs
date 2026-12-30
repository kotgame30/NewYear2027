// Build-time only: node folio-reqs.cjs <Aurora05>. Needs sharp, Playwright and Edge.
// One transparent strip per prerequisite, independent of the clickable action.
const fs=require('node:fs'),path=require('node:path'),{pathToFileURL}=require('node:url');
const sharp=require('sharp'),{chromium}=require('playwright');
const source=path.resolve(process.argv[2]||path.resolve(__dirname,'../../../FolioAudit16/Aurora05'));
const output=path.join(__dirname,'res/assets/frosteye/textures/reqs');
const stats=require('./res/assets/frosteye/textures/skills/stats.json');
const tree=require('./res/assets/frosteye/textures/skills/tree.json');
const width=1672,height=941;
const refs=new Map(stats.map((s,i)=>[s.ref,i]));
const rows=new Map();
for(const skill of stats)for(const card of skill.ranks)for(const r of card.req){
 const i=refs.get(r.ref);
 if(i===undefined||r.rank<1||r.rank>=stats[i].count)throw Error('Unknown requirement '+JSON.stringify(r));
 for(let lv=0;lv<=r.rank;lv++){
  const key='row'+tree[i].nativeIndex+'_'+(lv===r.rank?'met':lv+'_'+r.rank);
  rows.set(key,{key,i,lv,need:r.rank});
 }
}
const css=`
*,*::before,*::after{transition:none!important;animation:none!important}
html,body,#stage,#stage aside {background:transparent!important;box-shadow:none!important}
#stage>:not(aside),#stage aside>:not(.scroll,.bottom),#stage aside::before,#stage aside::after,
#stage .bottom>:not(.status){opacity:0!important}
#stage aside .scroll{position:absolute!important;inset:0!important;width:100%!important;
  height:100%!important;overflow:visible!important;padding:0!important;background:none!important}
#stage aside .scroll>*{position:absolute!important;left:29px!important;width:466px!important;margin:0!important}
#stage aside .bottom{position:absolute!important;bottom:14px!important;left:17px!important;width:490px!important}
#stage aside .scroll .req button:first-child span{white-space:nowrap;line-height:23.9375px}
#stage .scroll .req button:first-child span>i{display:block;width:max-content;font-style:normal;transform-origin:left center}
#stage aside .scroll .req.noaction button:last-child{display:none!important}
#stage aside .scroll .req.actiononly{border-top-color:transparent!important}
#stage aside .scroll .req.actiononly button:first-child{visibility:hidden!important}
`;
async function run(){
 fs.mkdirSync(output,{recursive:true});
 const browser=await chromium.launch({channel:'msedge',headless:true});
 try{
  const p=await browser.newPage({viewport:{width,height},deviceScaleFactor:1});
  await p.goto(pathToFileURL(path.join(source,'index.html')).href+'?skill=alchemy.identify');
  await p.evaluate(async refs=>{
   if(all.length!==refs.length||all.some((x,i)=>x.ref!==refs[i]))throw Error('Different catalogue order');
   show=true;reduced=true;clearMotion();ranks={};pts=136;
   sel=all.find(x=>x.name==='Великий синтез');b=sel.b;render();
   await document.fonts.ready;
  },stats.map(x=>x.ref));
  await p.addStyleTag({content:css});
  const shot=async()=>{
   await p.evaluate(async()=>{
    await document.fonts.ready;
    await Promise.all([...document.querySelectorAll('aside .scroll img')].map(img=>img.decode()));
   });
   return p.screenshot({omitBackground:true,animations:'disabled'});
  };
  let written=0;
  const save=async(png,name,left,top,w,h)=>{
   const data=await sharp(png).extract({left,top,width:w,height:h}).ensureAlpha().png().toBuffer();
   const pixels=await sharp(data).raw().toBuffer();
   const alpha=(x,y)=>pixels[(y*w+x)*4+3];
   if(!pixels.some((v,i)=>i%4===3&&v>150))throw Error('Empty sprite '+name);
   if(name.startsWith('row')){
    if(alpha(0,0)<120||alpha(w-1,1)!==255||alpha(23,30)!==255||alpha(0,h-1))throw Error('Row bounds '+name);
    if(!name.endsWith('_met')){
     const safeX=name.split('_')[1]==='0'?307:295;
     for(let y=3;y<h;y++)for(let x=safeX;x<w;x++)if(alpha(x,y))throw Error('Button overlap '+name);
    }
   }
   if(process.argv.includes('--archery')&&!/^row(159|16[0-9]|170)_/.test(name))return;
   if(process.argv.includes('--firearms')&&!/^row(28|29|3[0-9])_/.test(name))return;
   if(process.argv.includes('--defense')&&!/^row1(0[67]|1[0-6])_/.test(name))return;
   if(process.argv.includes('--missing')&&fs.existsSync(path.join(output,name+'.png')))return;
   fs.writeFileSync(path.join(output,name+'.png'),data);
   ++written;
  };
  await p.evaluate(()=>{
   const sc=document.querySelector('aside .scroll');
   const title=sc.querySelector('h3').outerHTML;
   const base=sc.querySelector('.req').outerHTML;
   sc.innerHTML=title+title.replace('Условия изучения','И один из навыков')+'<div class="alternative">или</div>';
   [...sc.children].forEach((el,i)=>el.style.top=(20+i*32)+'px');
   for(let n=0;n<11;n++){
    sc.insertAdjacentHTML('beforeend',base);
    const row=sc.lastElementChild,btn=row.lastElementChild;
    row.classList.add('actiononly');row.style.top=(120+n*60)+'px';
    if(n){btn.className='quick';btn.innerHTML=(n<=5?'Изучить':'Улучшить')+' <b>◆ '+((n-1)%5+1)+'</b>'}
   }
  });
  const boxes=await p.evaluate(()=>[...document.querySelectorAll('aside .scroll>*')].map(el=>{
   const target=el.matches('.req')?el.lastElementChild:el;
   const r=target.getBoundingClientRect();
   return [r.x,r.y,r.width,r.height].map(Math.round);
  }));
  const names=['heading','oneof','or','route',...['learn','upgrade'].flatMap(x=>[1,2,3,4,5].map(c=>x+c))];
  const sheet=await shot();
  for(let i=0;i<names.length;i++){
   const [x,y,w,h]=boxes[i];
   if(w!==([466,466,466,121][i]??(i<9?159:171))||h!==(i<2?29:i===2?24:47))throw Error('Button bounds '+names[i]+' '+boxes[i]);
   if(i===2)await save(sheet,names[i],x,y-Math.floor((24-h)/2),466,24);
   else await save(sheet,names[i],x,y,w,h);
  }
  console.log('Actions',boxes);
  for(let cost=1;cost<=5;cost++){
   const box=await p.evaluate(c=>{
    const el=document.querySelector('aside .status');el.querySelector('strong').textContent='◆ '+c;
    const r=el.getBoundingClientRect();return [r.x,r.y,r.width,r.height].map(Math.round);
   },cost);
   if(box.join()!=='1167,866,478,55')throw Error('Status bounds '+box);
   await save(await shot(),'cost'+cost,...box);
  }
  await p.addStyleTag({content:'#stage aside .bottom{opacity:0!important}'});
  const entries=[...rows.values()].filter(r=>process.argv.includes('--archery')?/^row(159|16[0-9]|170)_/.test(r.key):process.argv.includes('--firearms')?/^row(28|29|3[0-9])_/.test(r.key):process.argv.includes('--defense')?/^row1(0[67]|1[0-6])_/.test(r.key):!process.argv.includes('--missing')||!fs.existsSync(path.join(output,r.key+'.png')));
  for(let start=0;start<entries.length;start+=13){
   const batch=entries.slice(start,start+13);
   const boxes=await p.evaluate(batch=>{
    const sc=document.querySelector('aside .scroll');
    sc.replaceChildren();sc.scrollTop=0;
    return batch.map(({i,lv,need},j)=>{
     const skill=all[i];
     ranks={[skill.ref]:lv};
     sc.insertAdjacentHTML('beforeend',requirement({id:skill.ref,rank:need}));
     const row=sc.lastElementChild;
     row.classList.add('noaction');row.style.top=(20+j*62)+'px';
     const label=row.querySelector('button span'),name=document.createElement('i');
     name.textContent=label.firstChild.textContent;label.firstChild.replaceWith(name);
     // Keep the 46px portrait and level line unchanged. Fit only very long names.
     const room=lv>=need?355:lv?230:242;
     if(name.offsetWidth>room){
      name.style.fontSize=Math.max(17,21*room/name.offsetWidth)+'px';
      if(name.offsetWidth>room)name.style.transform='scaleX('+room/name.offsetWidth+')';
     }
     if(row.classList.contains('met')!==(lv>=need))throw Error('Wrong rank '+i);
     const r=row.getBoundingClientRect();
     return [r.x,r.y,r.width,r.height].map(Math.round);
    });
   },batch);
   const sheet=await shot();
   for(let j=0;j<batch.length;j++){
    const box=boxes[j];
    if(box[0]!==1173||box[2]!==466||box[3]!==59)throw Error('Row bounds '+batch[j].key+' '+box);
    await save(sheet,batch[j].key,...box);
   }
  }
  console.log('Exported',written,'sprites including',entries.length,'rows.');
 }finally{await browser.close()}
}
run().catch(e=>{console.error(e);process.exitCode=1});
