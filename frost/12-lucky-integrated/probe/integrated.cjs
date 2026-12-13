const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {createInterface}=require('node:readline');
const {spawn}=require('node:child_process');
const {setTimeout:sleep}=require('node:timers/promises');
const [root,java,assets,n,focus]=process.argv.slice(2);
const names=Array.from({length:Number(n)},(_,i)=>'LuckyLocal'+(i+1));
const [a,b,c]=names;
const profiles=path.join(root,'profiles');
const props=path.join(root,'server.properties');
const port=fs.readFileSync(props,'utf8').match(/^server-port=(\d+)\r?$/m)[1];
const world=path.join(root,'WinterSurvival');
const config=fs.readFileSync(path.join(__dirname,'../groundwork/lucky-integrated.properties'),'utf8')
    .replace('coin.per-thousand=65','coin.per-thousand=1000')
    .replace('event.interval-seconds=2700','event.interval-seconds='+(focus==='automatic'?5:0))
    .replace('event.warning-seconds=25','event.warning-seconds=2')
    .replace('event.limit-seconds=120','event.limit-seconds='+(focus==='automatic'?10:65))
    .replace('event.combat-delay-seconds=45','event.combat-delay-seconds=0');
fs.writeFileSync(path.join(world,'lucky-integrated.properties'),config);
assert.match(fs.readFileSync(props,'utf8'),/^server-ip=127\.0\.0\.1\r?$/m);
const lines=[];
const clientLines=[];
const clients=new Map();
let boot;
function read(proc,sink,tag=''){
    for (const input of [proc.stdout,proc.stderr])createInterface({input}).on('line',line=>{
        sink.push(tag+line);
        console.log(tag+line);
        if(tag && /^Local client PID (\d+)$/.test(line))proc.java=+line.split(' ').at(-1);
    });
}
async function find(regex,from=0,seconds=25,sink=lines){
    const end=Date.now()+seconds*1000;
    do {
        const found=sink.slice(from).find(line=>regex.test(line));
        if(found)return found;
        if(boot?.exitCode!==null)throw Error('Server exited: '+boot?.exitCode);
        await sleep(100);
    }while(Date.now()<end);
    throw Error('Timed out: '+regex);
}
async function start(){
    const from=lines.length;
    boot=spawn(java,['-Xms512m','-Xmx3g','-XX:ActiveProcessorCount=6','-Dfile.encoding=UTF-8',
        '@libraries/net/neoforged/neoforge/21.8.57/win_args.txt','nogui'],{cwd:root,windowsHide:true});
    read(boot,lines);
    await find(new RegExp('Starting Minecraft server on 127.0.0.1:'+port),from,140);
    await find(/LUCKY INTEGRATED READY sites=288 offers=4/,from,140);
}
async function stop(){
    if(!boot || boot.exitCode!==null)return;
    const from=lines.length;
    const done=new Promise(resolve=>boot.once('close',resolve));
    boot.stdin.write('stop\n');
    let timer;
    try {
        await Promise.race([done,new Promise((_,reject)=>{timer=setTimeout(()=>reject(Error('Fixture did not stop')),60000);})]);
    } finally {clearTimeout(timer);}
    assert.equal(boot.exitCode,0);
    assert(lines.slice(from).some(l=>l.includes('All dimensions are saved')));
}
function command(text,expect,seconds){
    const from=lines.length;
    boot.stdin.write(text+'\n');
    return expect?find(expect,from,seconds):Promise.resolve();
}
function launch(name,expect='joined the game'){
    const from=lines.length;
    const isolatedMod=path.join(root,'lucky-client-probe.jar');
    const proc=spawn(process.execPath,[path.join(__dirname,'client.cjs'),assets,java,port,name,profiles,
        fs.existsSync(isolatedMod)?isolatedMod:path.join(__dirname,'../runs/lucky-client-probe.jar')],{windowsHide:true});
    clients.set(name,proc);
    read(proc,clientLines,'['+name+'] ');
    return find(new RegExp(name+' '+expect),from,190);
}
function quit(name){
    const proc=clients.get(name);
    if(!proc)return;
    if(proc.java)try{process.kill(proc.java);}catch(e){if(e.code!=='ESRCH')throw e;}
    if(proc.exitCode===null)proc.kill();
    clients.delete(name);
}
function input(name,line){
    const file=path.join(profiles,name,'probe-input.txt');
    fs.writeFileSync(file+'.new',line);
    fs.renameSync(file+'.new',file);
}
const tp=(name,where)=>command('tp '+name+' '+where,new RegExp('Teleported '+name));
const data=(name,field)=>command('data get entity '+name+' '+field,new RegExp(name+' has the following entity data'));
const inv=name=>data(name,'Inventory');
const pos=name=>data(name,'Pos').then(line=>line.slice(line.indexOf('[' ,line.indexOf(name+' has'))));
const health=name=>data(name,'Health').then(line=>+line.match(/([\d.]+)f$/)[1]);
const give=(name,item)=>command('give '+name+' '+item,new RegExp('Gave .*'+name));
const set=(coordinates,block)=>command('setblock '+coordinates+' '+block,/Changed the block|Could not set the block/);

async function main(){
    await start();
    await Promise.all(names.map(name=>launch(name)));
    assert.deepEqual(JSON.parse(fs.readFileSync(path.join(root,'ops.json'),'utf8')),[]);
    await command('list',new RegExp('There are '+n+' of a max'));
    await sleep(2000);
    if(focus==='automatic'){
        await find(new RegExp('LUCKY EVENT START runners='+n),0,100);
        await find(/LUCKY EVENT RETURN winner=none/,0,30);
        assert(!lines.some(line=>line.includes('LUCKY COIN GRANT')));
        console.log('LUCKY AUTOMATIC PASS scheduled event, timeout and no prize');
        return;
    }
    if(focus==='raid'){
        await give(b,'minecraft:emerald 2');
        await raid();
        return;
    }
    if(focus==='interruptions'){
        await interruptions();
        return;
    }
    if(n==='3'){
        await command('gamerule keepInventory true',/keepInventory.*true/);
        await economy();
        await command('gamerule keepInventory false',/keepInventory.*false/);
    }
    await event();
    if(n==='3') {
        await raid();
        await interruptions();
    }
    console.log('LUCKY INTEGRATED PASS '+n+' simultaneous ordinary NeoForge guests');
}

async function economy(){
    const vendor=await command('data get entity @e[type=minecraft:villager,tag=lucky_shelter_vendor,limit=1] Pos',/has the following entity data/);
    const shopY=+vendor.match(/([\d.]+)d, -1576\.5d/)[1];
    const shop='1682.5 '+shopY+' -1574.5';
    await tp(b,shop);
    input(b,'shop');
    await find(/\[LuckyLocal2\] LUCKY CLIENT INPUT shop/,0,20,clientLines);
    await sleep(600);
    input(b,'buy 11');
    await find(/\[LuckyLocal2\] LUCKY CLIENT INPUT buy 11/,0,20,clientLines);
    await sleep(600);
    assert(!/Чай следопыта/.test(await inv(b)));
    input(b,'close');
    const rows=fs.readFileSync(path.join(world,'lucky-sites.tsv'),'utf8').trim().split(/\r?\n/).slice(1)
        .map(row=>row.split('\t')).sort((p,q)=>dist(p)-dist(q));
    function dist([x,y,z]){return Math.hypot(Number(x)-1680,Number(z)+1576);}
    const [x,y,z]=rows[0].map(Number);
    await tp(a,(x+.5)+' '+(y+1)+' '+(z+.5));
    await tp(b,(x+.5)+' '+(y+1)+' '+(z+.5));
    await sleep(1400);
    const grantFrom=lines.length;
    input(a,'mine '+[x,y,z].join(' '));
    input(b,'mine '+[x,y,z].join(' '));
    const grant=await find(/LUCKY COIN GRANT LuckyLocal[12] count=1/,grantFrom,30);
    const recipient=grant.match(/LuckyLocal[12]/)[0];
    for (const name of [a,b])await safeReturn(name,shop);
    await sleep(1300);
    assert.equal(lines.slice(grantFrom).filter(l=>l.includes('LUCKY COIN GRANT')).length,1);
    const coinInventory=await inv(recipient);
    const coinSlot=coinInventory.match(/lucky_coin:\s*1b\}\}, count: 1, Slot: (\d+)b/);
    assert(coinSlot,'mapped grant is one coin');
    const slot=+coinSlot[1];
    if(slot<36){
        const from=slot<9?'hotbar.'+slot:'inventory.'+(slot-9);
        await command('item replace entity '+recipient+' weapon.offhand from entity '+recipient+' '+from,/Replaced a slot/);
        await command('item replace entity '+recipient+' '+from+' with minecraft:air',/Replaced a slot/);
    }
    await sleep(700);
    input(recipient,'shop');
    await sleep(650);
    input(recipient,'buy 11 twice');
    await find(new RegExp('LUCKY SHOP PURCHASE '+recipient+' remaining=0'),0,20);
    await sleep(800);
    const inventory=await inv(recipient);
    assert.match(inventory,/potion/);
    assert(!/lucky_coin/.test(inventory));
    assert.equal(lines.slice(grantFrom).filter(l=>l.includes('LUCKY SHOP PURCHASE')).length,1);
    input(recipient,'close');
    const left=lines.length;
    quit(recipient);
    await find(new RegExp(recipient+' left the game'),left);
    await launch(recipient);
    assert.match(await inv(recipient),/potion/);
    console.log('LUCKY ECONOMY PASS concurrent mapped native mining, one physical coin, insufficient funds, real menu purchase and reconnect');
}

async function safeReturn(name,where){
    if(await health(name)<=0){
        input(name,'respawn');
        await sleep(800);
        assert(await health(name)>0);
    }
    await tp(name,where);
}

async function event(){
    // Keep the position probe away from spawn collisions and the trader.
    await tp(a,'1686.5 66 -1579.5');
    await sleep(600);
    const safePos = await pos(a);
    await set('1696 100 -1576','minecraft:stone');
    await give(a,'minecraft:diamond 3');
    await give(b,'minecraft:emerald 2');
    const aBefore=await inv(a),bBefore=await inv(b),healthBefore=await health(a);
    const begin=lines.length;
    await command('luckyevent start',new RegExp('LUCKY EVENT START runners='+n),45);
    await command('execute as '+a+' at @s if dimension luckygroundwork:arena run say ARENA DIMENSION',/ARENA DIMENSION/);
    await command('execute in minecraft:overworld run setblock 1696 100 -1576 minecraft:obsidian',/Could not set the block/);
    const arenaInv=await command('execute as '+a+' unless data entity @s Inventory[0] run say ARENA EMPTY',/ARENA EMPTY/);
    assert(arenaInv);
    input(a,'run');
    await find(/LUCKY EVENT RETURN winner=LuckyLocal1/,begin,35);
    await find(/LUCKY COIN GRANT LuckyLocal1 count=1/,begin);
    assert.match(await inv(a),/minecraft:diamond/);
    assert.match(await inv(b),/minecraft:emerald/);
    assert(aBefore.includes('minecraft:diamond') && bBefore.includes('minecraft:emerald'));
    assert.equal(await health(a),healthBefore);
    assert.equal(await pos(a),safePos);
    await command('execute if block 1696 100 -1576 minecraft:stone run say WORLD FROZEN',/WORLD FROZEN/);
    assert.match(await inv(a),/lucky_coin/);

    await command('luckyevent start',new RegExp('LUCKY EVENT START runners='+n),45);
    const leave=lines.length;
    quit(c);
    await find(new RegExp(c+' left the game'),leave);
    await stop();
    names.forEach(quit);
    await start();
    await Promise.all(names.map(name=>launch(name)));
    assert.match(await inv(a),/minecraft:diamond/);
    assert.match(await inv(a),/lucky_coin/);
    assert.match(await inv(b),/minecraft:emerald/);
    for (const name of names)
        await command('execute as '+name+' at @s if dimension minecraft:overworld run say RETURNED '+name,new RegExp('RETURNED '+name));
    const end=lines.length;
    await command('luckyevent start',new RegExp('LUCKY EVENT START runners='+n),45);
    await command('luckyevent cancel',/LUCKY EVENT RETURN winner=none/);
    assert.equal(lines.slice(end).filter(l=>l.includes('LUCKY COIN GRANT')).length,0);
    console.log('LUCKY EVENT PASS '+n+' actual modded guests; prize; position, health and inventory return; cancellation and restart with offline participant');
}

async function raid(){
    await sleep(3500);
    const inventory=await inv(b);
    assert.match(inventory,/minecraft:emerald/);
    await command('damage '+b+' 4 minecraft:player_attack by '+a,/invulnerable|Applied/);
    const [x,y,z]=[1704,130,-1576];
    await command('fill 1699 129 -1580 1710 129 -1572 minecraft:stone',/Successfully filled/);
    await set([x+2,y,z].join(' '),'minecraft:oak_planks');
    await set([x+3,y,z].join(' '),'minecraft:chest');
    await command('item replace block '+[x+3,y,z].join(' ')+' container.0 with minecraft:iron_ingot 2',/Replaced a slot/);
    await tp(a,(x+.5)+' '+y+' '+(z+.5));
    await tp(b,(x+1.5)+' '+y+' '+(z+.5));
    await sleep(1600);
    input(a,'mine '+[x+2,y,z].join(' '));
    await sleep(4700);
    await command('execute if block '+[x+2,y,z].join(' ')+' minecraft:air run say RAID WALL BROKEN',/RAID WALL BROKEN/);
    await tp(a,(x+2.5)+' '+y+' '+(z+.5));
    await sleep(300);
    input(a,'chest '+[x+3,y,z].join(' '));
    await sleep(750);
    input(a,'take');
    await sleep(650);
    assert.match(await inv(a),/minecraft:iron_ingot/);
    input(a,'close');
    await command('damage '+b+' 100 minecraft:player_attack by '+a,/Applied 100.*damage/);
    await sleep(1100);
    input(b,'respawn');
    await find(/LUCKY RECOVERY KIT LuckyLocal2/,0,20);
    assert.match(await inv(b),/minecraft:stone_axe/);
    assert(!/minecraft:emerald/.test(await inv(b)));
    const dropped=await command('data get entity @e[type=minecraft:item,nbt={Item:{id:"minecraft:emerald"}},limit=1] Pos',
        /has the following entity data: \[/);
    const location=dropped.match(/\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]$/);
    assert(location,'emerald drop is physically present');
    await tp(a,location.slice(1).join(' '));
    await sleep(3200);
    assert.match(await inv(a),/minecraft:emerald/);
    await tp(b,(x+.5)+' '+y+' '+(z+.5));
    await sleep(4500);
    const before=await health(b);
    await command('damage '+b+' 4 minecraft:player_attack by '+a,/invulnerable|Applied/);
    assert.equal(await health(b),before);
    await command('damage '+a+' 4 minecraft:player_attack by '+b,/Applied .*damage/);
    const lostShield=lines.length;
    await command('damage '+b+' 100 minecraft:player_attack by '+a,/Applied 100.*damage/);
    await sleep(800);
    input(b,'respawn');
    await sleep(1300);
    assert(!lines.slice(lostShield).some(line=>line.includes('LUCKY RECOVERY KIT')));
    assert(!/minecraft:stone_axe/.test(await inv(b)));
    console.log('LUCKY RAID PASS native wall destruction, chest interaction and theft, loss and pickup of death drops, shield cancels on attack and once-per-window kit');
}

async function interruptions(){
    await tp(a,'1686.5 66 -1579.5');
    await sleep(600);
    const original=await pos(a);
    await give(a,'minecraft:copper_ingot 3');
    const initial=lines.length;
    await command('luckyevent start',/LUCKY EVENT START runners=3/,45);
    await command('execute in luckygroundwork:arena run tp @a 1.5 101 17.5',/Teleported .* entities/);
    await sleep(400);
    await command('execute in luckygroundwork:arena run tp @a 1.5 101 31.5',/Teleported .* entities/);
    await find(/LUCKY EVENT RETURN winner=none/,initial);
    assert(!lines.slice(initial).some(l=>l.includes('LUCKY COIN GRANT')));

    await command('luckyevent start',/LUCKY EVENT START runners=3/,45);
    const lost=lines.length;
    quit(c);
    await find(new RegExp(c+' left the game'),lost);
    await launch(c,'lost connection:');
    quit(c);
    await command('list',/There are 2 of a max/);
    const exit=new Promise(resolve=>boot.once('close',resolve));
    assert(boot.kill(),'interrupt owned test server');
    await exit;
    names.forEach(quit);
    const restart=lines.length;
    await start();
    await find(/LUCKY EVENT interrupted; queued original states/,restart);
    await Promise.all(names.map(name=>launch(name)));
    assert.equal(await pos(a),original);
    assert.match(await inv(a),/minecraft:copper_ingot/);
    assert(!lines.slice(restart).some(l=>l.includes('LUCKY COIN GRANT')));
    console.log('LUCKY EVENT INTERRUPTION PASS same-tick draw, rejoin blocked while active, journal returns inventory and position after owned process interruption');
}

main().catch(e=>{console.error(e);process.exitCode=1;}).finally(async()=>{
    names.forEach(quit);
    try{await stop();}catch(e){console.error(e);process.exitCode=1;}
});
