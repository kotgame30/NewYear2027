// Build-time only. Export individual, transparent UI sprites from Aurora CSS and SVG.
const fs=require('fs'),path=require('path'),sharp=require('sharp');
const root=path.resolve(process.argv[2]),out=__dirname+'/res/assets/frosteye/textures/folio2/';
fs.mkdirSync(out,{recursive:true});
(async()=>{
 const browser=await require('playwright').chromium.launch({channel:'msedge'});
 try{
 const page=await browser.newPage({viewport:{width:1672,height:941}});
 await page.goto(require('url').pathToFileURL(root+'/index.html').href+'?skill=alchemy.identify');
 await page.waitForTimeout(500);
 await page.evaluate(()=>{reduced=true;clearMotion();ranks={'4.7.1':1};pts=136;go(6);});
 await page.addStyleTag({content:'*,*::before,*::after{transition:none!important;animation:none!important} canvas,.oldScene,#exhibit{display:none!important}html,body{background:transparent!important}'});
 const shoot=async()=>{await page.evaluate(async()=>{await document.fonts.ready;await Promise.all([...document.images].map(x=>x.decode().catch(()=>{})))});return page.screenshot({omitBackground:true})};
 const defense=process.argv.includes('--defense'),firearms=process.argv.includes('--firearms');
 const archery=process.argv.includes('--archery');
 const snap=async(name,img,x,y,w,h)=>defense||firearms||archery&&!/^(nav\d+|title11|map11|archery\w+)$/.test(name)?null:sharp(img).extract({left:x,top:y,width:w,height:h}).png().toFile(out+name+'.png');
 const sty=async content=>{await page.evaluate(css=>{let e=document.querySelector('#sliceStyle')||document.createElement('style');e.id='sliceStyle';document.head.append(e);e.textContent=css},content)};
 const only=async sel=>sty('body *{visibility:hidden!important}'+sel.split(',').map(s=>s+','+s+' *').join(',')+'{visibility:visible!important}');
 const go=async(br,school)=>page.evaluate(([n,s])=>{go(n,all.find(y=>y.b===n&&(!s||s===y.school)));clearMotion()},[br,school]);
 await page.mouse.move(1666,4);
 if(archery){
  await page.evaluate(()=>{for(const a of all)if(a.b===11||a.ref==='5.2.20')a.nativeIndex=a.b===11?158+Number(a.ref.split('.').pop()):171});
 }
 if(archery||process.argv.includes('--tabs')){
  await only('nav');
  for(const br of await page.evaluate(()=>catalog.branchIds)){
   await go(br,br===3?'frost':null);
   const geometry=await page.evaluate(()=>[...document.querySelectorAll('nav button')].map(e=>[e.offsetTop,e.offsetHeight,e.offsetWidth]));
   const ids=await page.evaluate(()=>catalog.branchIds.slice(0,-1)),eight=ids.length===8;
   if(geometry.length!==ids.length||geometry.some(([y,h,w],index)=>y!==12+(eight?106:122)*index||h!==(eight?95:105)||w!==(br!==10&&ids[index]===br?144:114)))throw Error('Bookmark alignment '+br+' '+JSON.stringify(geometry));
   await snap('nav'+br,await shoot(),0,80,161,861);
  }
  console.log('Exported bookmarks');if(!archery)return;
  await go(11);
  await only('.bowPath,#bowBook');
  const box=await page.evaluate(()=>{let r=document.querySelector('#bowBook').getBoundingClientRect();return [r.x,r.y,r.width,r.height]});
  console.log('Archery book',box);
  await snap('archery_legend',await shoot(),140,80,980,110);
  // Fill the two unused rectangles at the bottom of the native discovery sprite sheet.
  await only('.discovery .prize,.discovery .caption');
  await page.evaluate(async()=>{
   const div=document.createElement('div');div.className='discovery';div.id='bowReveal';
   div.innerHTML='<div class="focus" style="--shine:#d397ff;left:540px;top:230px"><div class="prize"><img></div><div class="caption"><div>✦ Книга найдена ✦</div></div></div>';
   const x=by('5.2.20');div.querySelector('.caption').append(x.name);
   div.querySelector('img').src=x.icon;document.querySelector('#map').append(div);
   await div.querySelector('img').decode();await document.fonts.ready;
  });
  const prizes=await shoot();
  const leaves=path.join(out,'../bookscene/leaves.png');
  const crop=(left,top,width,height)=>sharp(prizes).extract({left,top,width,height}).png().toBuffer();
  // Replace the reserved cells including their alpha, also on repeated builds.
  const sheet=await sharp(fs.readFileSync(leaves)).ensureAlpha().raw().toBuffer({resolveWithObject:true});
  for(const [x,y,tile] of [[802,1190,await crop(462,184,156,156)],[530,1928,await crop(205,466,670,102)]]){
    const patch=await sharp(tile).ensureAlpha().raw().toBuffer({resolveWithObject:true});
    const {width:w,height:h}=patch.info;
    if(x+w>sheet.info.width||y+h>sheet.info.height)throw Error('Book sprite overflow');
    for(let i=0;i<h;i++)patch.data.copy(sheet.data,((y+i)*sheet.info.width+x)*4,i*w*4,(i+1)*w*4);
  }
  const book=await sharp(sheet.data,{raw:sheet.info}).png().toBuffer();
  fs.writeFileSync(leaves,book);
  await page.evaluate(()=>document.querySelector('#bowReveal').remove());
  await sty('');
 }
 let img=await shoot();
 await snap('header',img,0,0,1672,80);
 await sty('#map>*{visibility:hidden!important}aside>*{visibility:hidden!important}');
 img=await shoot();await snap('paper',img,1140,80,532,861);
 const layout=[],map=await page.evaluate(()=>catalog.branchIds),schools=['frost','rune','spirit','fire','dark','heal'];
 for(let br of map){
  if(archery?br!==11&&br!==10:firearms?br!==2:defense&&br!==7&&br!==10)continue;
  await go(br,schools[0]);
  await sty('#map>*{visibility:hidden!important}');
  await snap('map'+br,await shoot(),0,80,1140,861);
  await only('nav,.summary h1');
  img=await shoot();
  await snap('nav'+br,img,0,80,161,861);await snap('title'+br,img,400,80,467,82);
  await sty('');
  for(let sc of br==3?schools:[null]){
   if(sc)await go(3,sc);
   const coords=await page.evaluate(()=>{
    let nodes=[...document.querySelectorAll('.node')],vals=[];
    for(const n of nodes){
     let a=by(n.dataset.skill);let {x,y,width,height}=n.getBoundingClientRect();
     const index=a.nativeIndex,rect=el=>{let r=el.getBoundingClientRect();return [r.x,r.y,r.width,r.height].map(Math.round)};
     let label=[...document.querySelectorAll('.spellLabel')].find(l=>l.textContent===a.name);
     const links=[...document.querySelectorAll('path[data-to="'+a.ref+'"]')].map(path=>{
      let p=path.getAttribute('d').match(/-?[.0-9]+/g).map(Number),coords=[];
      for(let j=0;j<p.length;j+=2){
       let pt=new DOMPoint(p[j],p[j+1]).matrixTransform(path.getScreenCTM());coords.push(Math.round(pt.x),Math.round(pt.y))
      }return {from:by(path.dataset.from).nativeIndex,to:index,xy:coords}
     })
     vals.push({index,x:Math.round(x+width/2),y:Math.round(y+height/2),size:Math.round(width/(n.classList.contains('chosen')&&a.b!=10?1.075:1)),label:label?rect(label):null,links,rarity:a.book?.kind||'',kind:a.book?.kind||a.type})
    }return vals;
   })
   for(const a of coords)layout[a.index]=a;
   if(sc){
    await only('.spellLabel,#schoolTabs,#masterOpen');
    img=await shoot();
    for(let n of coords){let [x,y,w,h]=n.label;await snap('label'+n.index,img,x,y,w,h)}
    await snap('schools'+schools.indexOf(sc),img,150,161,966,50);
    await sty('');
   }
  }
 }
 if(archery){
  const tree=require(out+'../skills/tree.json'),before=require(out+'layout.json');
  const merged=tree.map(({nativeIndex:id,b},k)=>b===10||b===11?layout[id]:before[k]);
  if(merged.some((v,i)=>!v||v.index!==tree[i].nativeIndex))throw Error('Missing archery layout');
  const links=require(out+'links.json').filter(p=>p.to<159);
  for(const a of merged)if(a.index>=159)for(const edge of a.links)links.push({...edge,extra:false});
  if(links.filter(e=>e.to>=159).length!==9)throw Error('Missing bow routes');
  fs.writeFileSync(out+'layout.json',JSON.stringify(merged)+'\n');
  fs.writeFileSync(out+'links.json',JSON.stringify(links)+'\n');return;
 }
 if(defense||firearms){
   const old=require(out+'layout.json');
   for(let i=0;i<old.length;i++){let id=old[i].index;if(firearms?id>=28&&id<=39:id>=106&&id<=116||id===144)old[i]=layout[id]}
   fs.writeFileSync(out+'layout.json',JSON.stringify(old)+'\n');return;
 }
 fs.writeFileSync(out+'layout.json',JSON.stringify(layout.filter(Boolean)));
 console.log('layout',layout.length,layout[91]);
 await go(10);img=await shoot();await snap('special',img,0,0,1672,80);
 await snap('sealedcard',img,1140,80,532,861);
 await only('.node');img=await shoot();await snap('book',img,layout[141].x-75,layout[141].y-75,150,150);
 await go(6);
 await only('footer');await snap('slots',await shoot(),344,811,558,130);
 await sty('body *{visibility:hidden!important} footer,footer *{visibility:visible!important}footer .plus{visibility:hidden!important}');
 await snap('slotsempty',await shoot(),344,811,558,130);
 await sty('body *{visibility:hidden!important} #points,#points *{visibility:visible!important}#points b{visibility:hidden!important}');
 await snap('points',await shoot(),926,90,201,65);
 await sty('body *{visibility:hidden!important} aside .hero,aside .hero>div{visibility:visible!important}aside .hero>img,aside .hero>div{visibility:hidden!important}');
 await snap('border',await shoot(),1157,97,498,256);
 await only('aside .hero>div');
 const badges={};
 for(let [key,txt] of Object.entries(await page.evaluate(()=>({...types,uncommon:'Необычная',rare:'Редкая',epic:'Эпическая',legendary:'Легендарная'})))){
   let [x,y,w,h]=await page.evaluate(([key,txt])=>{document.querySelector('aside').dataset.kind=key;let d=document.querySelector('aside .hero>div');d.textContent=txt;let r=d.getBoundingClientRect();return [r.x,r.y,r.width,r.height].map(Math.round)},[key,txt]);
   badges[key]=[w,h];await snap('badge'+key,await shoot(),x,y,w,h)
 }
 fs.writeFileSync(out+'badges.json',JSON.stringify(badges));
 await go(6);
 // Reuse the production styles in isolation, each frame a separate state.
 await sty('body *{visibility:hidden!important}.node[data-skill="4.7.1"],.node[data-skill="4.7.1"] *{visibility:visible!important}.node[data-skill="4.7.1"] img{visibility:hidden!important}');
 for(let kind of ['locked','affordable','learned','learned affordable','normal','uncommon','rare','epic','legendary'])for(let chosen of [false,true]){
   await page.evaluate(([k,c])=>{
     const n=document.querySelector('[data-skill="4.7.1"]');
     let spec=!!['uncommon','rare','epic','legendary'].includes(k)
     n.className='node '+(spec?'specialization ':'')+k+(c?' chosen':'');
     if(!window.proto)window.proto=n.innerHTML;
     n.innerHTML=window.proto+(k==='locked'?'<b></b>':k.includes('affordable')?document.querySelector('[data-skill="4.7.2"] .rise').outerHTML:'');
   },[kind,chosen]);
   await snap('node'+kind.replace(' ','')+(chosen?'on':''),await shoot(),layout[91].x-85,layout[91].y-85,170,170)
 }
 await go(6);
 await only('aside .bottom');
 for(let size=1;size<=3;size++)for(let rank=0;rank<=size;rank++){
  await page.evaluate(([size,r])=>{let grade=document.querySelector('.grade');grade.querySelector('strong').textContent=r+' / '+size;grade.querySelector('.rank').innerHTML=Array.from({length:size},(_,i)=>'<i class="'+(i<r?'full':'')+'">✦</i>').join('')},[size,rank]);
  await snap('grade'+size+rank,await shoot(),1161,826,490,52);
 }
 await snap('full',await shoot(),1161,878,490,45);
 await go(0);await only('aside .bottom .action');
 for(let i=1;i<=5;i++)for(let label of ['learn','upgrade']){
   await page.evaluate(([label,cost])=>{let btn=document.querySelector('.bottom .action');btn.innerHTML=(label=='learn'?'Изучить':'Улучшить')+'<span>◆ '+cost+'</span>'},[label,i]);
   await snap(label+i,await shoot(),1161,856,490,68);
 }
 console.log('exported',badges);
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1})
