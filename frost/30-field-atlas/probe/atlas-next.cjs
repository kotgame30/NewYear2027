// Run through a disposable 0.9.10 two-client fixture. All ink comes from held books.
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async({names,profiles,guestInput:input,command,logout,inv})=>{
  const [a,b]=names;
  assert(b,'Need two clients');
  const tag=process.env.FROST_QA_ATLAS_STYLE;
  const X=1533,Z=-1135,Y=160,CX=186,CZ=228;
  const id='luckygroundwork:field_atlas';
  const hex=s=>Buffer.from(s).toString('hex');
  const button=(key,who=a)=>input(who,'atlas-button '+key);
  const close=(who=a)=>input(who,'atlas-close');
  const spot=(x,z)=>input(a,'atlas-cell '+x+' '+z);
  const photo=async(name,who=a)=>{
    await input(who,'talisman-clean');
    await sleep(420);
    await input(who,'trust-photo '+tag+'-'+name);
    const file=path.join(profiles,who,'screenshots',tag+'-'+name+'.png');
    for(let n=0;n<16&&!fs.existsSync(file);n++)await sleep(125);
    assert(fs.existsSync(file),file);
  };
  const state=async(who=a,check=()=>true)=>{
    let v;
    for(let tries=0;tries<24;tries++){
      await input(who,'atlas-state');
      v=JSON.parse(fs.readFileSync(path.join(profiles,who,'atlas-view.json'),'utf8'));
      if(v&&check(v))return v;
      await sleep(140);
    }
    throw Error('Atlas state missing '+JSON.stringify(v&&{pins:v.pins.map(p=>[p.label,p.rooms?.length]),diag:v.diag}));
  };
  const open=async(who=a)=>{await input(who,'atlas-open');await sleep(520);return state(who);};
  const go=async(dx=0,dz=0,up=0,who=a,yaw=-90,pitch=0)=>{
    await command('execute in minecraft:overworld run tp '+who+' '+[X+dx+.5,Y+up+.25,Z+dz+.5,yaw,pitch].join(' '),
      new RegExp('Teleported '+who),18);
    await sleep(620);
  };
  const fill=(x0,y0,z0,x1,y1,z1,block)=>command('execute in minecraft:overworld run fill '+
    [X+x0,Y+y0,Z+z0,X+x1,Y+y1,Z+z1,block].join(' '),/Successfully filled|No blocks were filled/,18);
  const stairs=(x,y,z,dir)=>command('execute in minecraft:overworld run setblock '+
    [X+x,Y+y,Z+z,'minecraft:stone_stairs[facing='+dir+',half=bottom,shape=straight]'].join(' '),/Changed the block|Could not set the block/,18);
  const pin=(v,x,z)=>v?.pins.find(p=>p.x===x&&p.z===z);
  const anchor=v=>pin(v,CX,CZ);
  const cells=v=>Buffer.from(v.terrain,'base64');
  const checked=(v,x,z)=>cells(v)[z*394+x]!==0;
  async function mark(x,z,kind,label){
    await spot(x,z);
    await input(a,'atlas-kind '+kind);
    await input(a,'atlas-label '+hex(label));
    await button('save');
    return state(a,v=>pin(v,x,z)?.label===label && pin(v,x,z)?.kind===kind);
  }
  async function editor(){await input(a,'atlas-key 70 0');}
  async function schema(){
    const view=await open();
    if(view.diag?.panel==='DUNGEON')return view;
    await spot(CX,CZ);
    await button('dungeon');
    return state(a,v=>v.diag?.panel==='DUNGEON');
  }
  async function room(dx,dz,dy,label,secret=false){
    await go(dx,dz,dy);
    await schema();
    await button('dungeonCapture');
    await input(a,'atlas-room-text 0 '+hex(label));
    if(secret)await input(a,'atlas-room-text 3 '+hex('Служебное решение на оригинале'));
    await button('roomSave');
    await state(a,v=>anchor(v)?.rooms?.some(p=>p.label===label&&p.floor===dy/3));
    await close();
  }

  await command('frost resume');await command('difficulty peaceful');
  await command('gamerule doMobSpawning false');await command('gamerule fallDamage false');
  await command('time set 6000');await command('weather clear');
  for(const name of names){await input(name,'respawn');await command('gamemode survival '+name);}
  if(process.env.ATLAS_NEXT_RESUME!=='1'){
  for(const name of names)await command('clear '+name);
  await command('forceload add '+[X-18,Z-13,X+34,Z+28].join(' '));await sleep(1100);
  await fill(-17,-1,-11,32,-1,27,'minecraft:stone');
  await go();await go(-5,0,0,b);
  await command('item replace entity '+a+' weapon.mainhand with '+id,/Replaced a slot/);
  const fresh=await open();
  assert.equal(fresh.pins.length,0);
  assert(cells(fresh).filter(Boolean).length<110);
  await photo('first-opening');
  await close();

  // A pass through neighbouring natural chunks reads only this book and loaded terrain.
  const pathRange=[
    [-144,-126],[-90,-126],[-36,-126],[18,-126],[72,-126],[126,-126],[180,-126],
    [180,-72],[126,-72],[72,-72],[18,-72],[-36,-72],[-90,-72],[-144,-72],
    [-144,-18],[-90,-18],[-36,-18],[18,-18],[72,-18],[126,-18],[180,-18],
    [180,36],[126,36],[72,36],[18,36],[-36,36],[-90,36],[-144,36],
    [-144,90],[-90,90],[-36,90],[18,90],[72,90],[126,90],[180,90],
    [180,144],[126,144],[72,144],[18,144],[-36,144],[-90,144],[-144,144]
  ];
  for(const [x,z] of pathRange)await go(x,z,85);
  await go();
  const landscape=await open();
  assert.equal(landscape.id,fresh.id);
  const measured=cells(landscape).filter(Boolean).length;
  assert(measured>300,'New book should contain an actual surveyed district. Got '+measured);
  await input(a,'atlas-wide');
  await photo('district');
  await input(a,'atlas-zoom');
  await mark(CX,CZ,1,'Соляные штольни');
  for(const [x,z,k,l] of [
    [-5,3,5,'Зимний спуск'],[-2,1,5,'Ледяная кромка'],[1,2,5,'Переправа'],[6,-3,5,'Гребень'],
    [-4,-4,1,'Лагерь у сосен'],[-5,5,3,'Полынья'],[4,-1,2,'Крутой склон'],[3,3,4,'Настоящий склад'],
    [2,-4,1,'Смотровая'],[1,-6,2,'Снежный карниз'],[-2,5,4,'Сундук разведчика']
  ])await mark(CX+x,CZ+z,k,l);
  const detailed=await state();
  assert.equal(detailed.pins.length,12);
  await editor();
  await input(a,'atlas-wide');
  await photo('waypoints');
  await input(a,'atlas-resize 320 240');
  await photo('compact');
  await input(a,'atlas-normal');
  await close();
  console.log('NEXT WORLD PASS '+measured+' visited cells, first-open view, route and 12 marks through the editor');

  // Three connected levels, distinct chambers, two stair flights, and an isolated unvisited room.
  await fill(-11,0,-10,31,9,26,'minecraft:air');
  await fill(-10,-1,-8,9,-1,9,'minecraft:stone');
  await fill(12,2,-8,29,2,8,'minecraft:stone');
  await fill(12,5,12,30,5,25,'minecraft:stone');
  await fill(-9,0,-8,9,2,-8,'minecraft:stone_bricks');
  await fill(-9,0,9,9,2,9,'minecraft:stone_bricks');
  await fill(-2,0,-7,-2,2,-3,'minecraft:stone_bricks');
  await fill(-2,0,2,-2,2,8,'minecraft:stone_bricks');
  await fill(12,3,-8,29,5,-8,'minecraft:stone_bricks');
  await fill(24,3,-7,24,5,-2,'minecraft:stone_bricks');
  await fill(24,3,2,24,5,8,'minecraft:stone_bricks');
  await fill(12,6,12,12,8,25,'minecraft:stone_bricks');
  await fill(29,6,12,29,8,25,'minecraft:stone_bricks');
  await fill(13,6,24,28,8,24,'minecraft:stone_bricks');
  await fill(19,6,17,19,8,23,'minecraft:stone_bricks');
  // Air below a ledge would otherwise be flat here; these are the two wing connections.
  for(let i=0;i<3;i++){for(let j=0;j<i;j++)await fill(9+i,j,0,9+i,j,0,'minecraft:stone');await stairs(9+i,i,0,'east');}
  for(let i=0;i<3;i++){for(let j=0;j<i;j++)await fill(20,3+j,9+i,20,3+j,9+i,'minecraft:stone');await stairs(20,3+i,9+i,'south');}
  await go();await schema();await button('dungeonSurvey');await sleep(720);
  for(const [dx,dz,dy] of [
    [-7,-5,0],[-7,3,0],[-3,5,0],[0,4,0],[3,4,0],[6,-4,0],[8,0,0],
    [14,0,3],[16,-4,3],[20,-4,3],[22,0,3],[26,0,3],[26,5,3],[20,6,3],[20,8,3],
    [20,13,6],[24,14,6],[26,18,6],[25,22,6],[18,14,6],[16,18,6],[16,21,6]
  ])await go(dx,dz,dy);
  await schema();
  const drawn=(await state(a,v=>anchor(v)?.survey?.length>80));
  const survey=anchor(drawn).survey;
  const floors=new Set(survey.map(p=>Math.floor(p/22500)-12));
  assert(floors.has(0)&&floors.has(1)&&floors.has(2),[...floors]);
  await button('dungeonSurvey');await sleep(650);await close();
  await room(8,0,0,'Нижний марш');
  await room(14,0,3,'Верхний марш');
  await room(20,8,3,'На галерею');
  await room(20,13,6,'Выход к залу');
  await room(25,22,6,'Кованый затвор',true);
  console.log('NEXT DUNGEON PASS '+survey.length+' visible walkable blocks on three floors in a branched complex');
  }
  await go(24,16,6);await schema();
  await button('dungeonLocate');await sleep(550);
  await input(a,'atlas-dungeon-floor 2');
  await input(a,'atlas-key 86 0');
  await photo('floor-upper');
  await button('dungeonPreviousFloor');await input(a,'atlas-key 86 0');
  await photo('floor-middle');
  await button('dungeonPreviousFloor');await input(a,'atlas-key 86 0');
  await photo('floor-lower');
  await close();
  console.log('NEXT FLOOR UI PASS located upper level, switched between three surveyed plans');

  await go();await command('item replace entity '+a+' weapon.offhand with '+id,/Replaced a slot/);
  await sleep(650);
  const original=await open();
  await editor();await button('copy');await button('allPins');
  await spot(CX+3,CZ+3); // exclude the real stash before printing
  await button('print');await input(a,'atlas-check-panel REVIEW');
  await button('reviewFolios');
  await photo('proof');
  await button('proofToggle');await photo('held-back');
  await button('proofToggle');
  await button('reviewEdit');
  const draft=await state(a,v=>v.id!==original.id && !!anchor(v));
  assert(!pin(draft,CX+3,CZ+3),'An excluded mark leaked');
  assert.deepEqual(anchor(draft).survey,anchor(original).survey);
  assert(!anchor(draft).rooms.some(r=>r.answer),'Default print leaked an answer');
  await mark(CX+3,CZ+3,4,'Обманный склад');
  await photo('draft');
  await close();
  await input(a,'atlas-swap');await sleep(650);
  const checkedOriginal=await open();
  assert.equal(checkedOriginal.id,original.id);
  assert.equal(pin(checkedOriginal,CX+3,CZ+3).label,'Настоящий склад');
  assert(anchor(checkedOriginal).rooms.some(r=>r.answer==='Служебное решение на оригинале'));
  await close();

  // Sell the altered physical copy through its normal pickup path.
  await go(0,0,0,a,0,85);
  await input(a,'atlas-drop');
  const dropped='@e[type=minecraft:item,x='+X+',y='+Y+',z='+Z+',distance=..4,nbt={Item:{id:"'+id+'"}},sort=nearest,limit=1]';
  await command('execute in minecraft:overworld run data get entity '+dropped+' Item',/has the following entity data/,12);
  await go(-5,0);
  await command('execute in minecraft:overworld run tp '+b+' '+dropped,new RegExp('Teleported '+b),12);
  let picked=false;
  for(let i=0;i<16&&!picked;i++){await sleep(235);picked=(await inv(b)).includes(id);}
  assert(picked,'The other player did not pick the printed book up');
  const received=await open(b);
  assert.equal(received.id,draft.id);
  assert.equal(pin(received,CX+3,CZ+3).label,'Обманный склад');
  assert(!received.pins.some(m=>m.label==='Настоящий склад' || m.rooms?.some(r=>r.answer)));
  assert(!received.pending);
  assert(checked(received,CX,CZ));
  await photo('received',b);
  await close(b);
  console.log('NEXT TRADE PASS excluded mark, independent altered copy, real handoff and private dungeon answer');
  await logout(a);await logout(b);
};
