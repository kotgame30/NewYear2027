const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {createInterface}=require('node:readline');
const {spawn}=require('node:child_process');
const {setTimeout:sleep}=require('node:timers/promises');
const [root,java,assets,n='1',mode='normal']=process.argv.slice(2);
const names=Array.from({length:Number(n)},(_,i)=>'LuckyLocal'+(i+1));
assert(mode==='six'?n==='6':['1','2'].includes(n));
const [a,b]=names;
const profiles=path.join(root,'profiles');
const props=path.join(root,'server.properties');
const port=fs.readFileSync(props,'utf8').match(/^server-port=(\d+)\r?$/m)[1];
const world=path.join(root,'Frost1211');
const winter=fs.existsSync(path.join(root,'deep-winter-fixture'));
const characters=winter && fs.existsSync(path.join(root,'beaver-fixture'));
const config=fs.readFileSync(path.join(__dirname,'../groundwork/lucky-integrated.properties'),'utf8')
    .replace('coin.per-thousand=65','coin.per-thousand=1000')
    .replace('firework.percent=15','firework.percent=100')
    .replace('wild.interval-seconds=90','wild.interval-seconds=0')
    .replace('winter.interval-seconds=900','winter.interval-seconds=0')
    .replace(/^event\.interval-seconds=\d+/m,'event.interval-seconds=0');
assert.match(fs.readFileSync(props,'utf8'),/^server-ip=127\.0\.0\.1\r?$/m);
assert.match(fs.readFileSync(props,'utf8'),/^online-mode=false\r?$/m);
assert(fs.existsSync(path.join(root,'test-fixture')));
// Only change the scratch world. Exercise the same parser and registry as a real server.
function writeRules(second=false){
    if(winter && ['cooldown','bird','talisman','trust','privacy','six','field'].includes(mode))return;
    if(winter && mode==='signal'){
        const file=path.join(world,'lucky-integrated.properties');
        const originals=fs.readFileSync(file,'utf8');
        assert(!originals.includes('lucky.outcome.signal='));
        const rules=originals.replace(/^lucky\.outcome\.(\w+)=.*$/gm,'lucky.outcome.$1=off')
            .replace('coin.per-thousand=65','coin.per-thousand=0')
            .replace('firework.percent=15','firework.percent=100')
            .replace('wild.interval-seconds=90','wild.interval-seconds=0');
        fs.writeFileSync(file,rules);
        return;
    }
    let active=config;
    if(mode==='outcomes'){
        const forced=second?{choir:'1,0,0',share:'0,1,0',echo:'0,0,1',diamond_echo:'0,0,10000'}
                           :{frost:'1,0,0',steps:'0,1,0',diamond_echo:'0,0,1'};
        active=config.replace('coin.per-thousand=1000','coin.per-thousand=0')
            .replace('wild.original-bonus-percent=20','wild.original-bonus-percent=100')
            .replace(/^lucky\.outcome\.(\w+)=([^\r\n]+)/gm,(_,id,rule)=>{
                const fields=rule.split('|');
                fields[0]=forced[id];
                if(id==='diamond_echo')fields[5]=second?'1':'0';
                return 'lucky.outcome.'+id+'='+(forced[id]?fields.join('|'):'off');
            });
        if(winter)active+='\nlucky.outcome.signal=off\n';
    }
    fs.writeFileSync(path.join(world,'lucky-integrated.properties'),active);
}
writeRules();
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
        if(sink===lines && [...clients.values()].some(p=>p.exitCode!==null))throw Error('Local client exited early');
        if(boot?.exitCode!==null)throw Error('Server exited: '+boot?.exitCode);
        await sleep(100);
    }while(Date.now()<end);
    throw Error('Timed out: '+regex);
}
async function start(){
    const from=lines.length;
    const jvm=mode==='six'?['-Xms384m','-Xmx1750m','-XX:ActiveProcessorCount=4','-XX:+UseSerialGC']:['-Xms512m','-Xmx3g','-XX:ActiveProcessorCount=6'];
    boot=spawn(java,[...jvm,'-Dfile.encoding=UTF-8',
        ...(winter?['-Dfrost.greenMerchant=true','-Dfrost.banya=true','-Dfrost.crowTower=true','-Dfrost.previewTrace=true']:[]),
        ...(characters?['-Dfrost.walrus=true','-Dfrost.beaver=true']:[]),
        ...(characters && mode==='trust'?['-Dfrost.expand5500=true','-Dfrost.trust.test=true']:[]),
        ...(characters && ['privacy','six','field'].includes(mode)?['-Dfrost.expand5500=true']:[]),
        ...(characters && mode==='talisman' && boot?['-Dfrost.talismans=1']:[]),
        '@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui'],{cwd:root,windowsHide:true});
    read(boot,lines);
    await find(new RegExp('Starting Minecraft server on 127.0.0.1:'+port),from,140);
    await find(['trust','privacy','six','field'].includes(mode)?/LUCKY INTEGRATED READY sites=3015 offers=4/:/LUCKY INTEGRATED READY sites=288 offers=4/,from,140);
    if(winter && !(mode==='trust' && lines.slice(0,from).some(s=>s.includes('FROST TRUST START')))
              && !(mode==='field' && from>0)
              && !(mode==='six' && lines.slice(0,from).some(s=>s.includes('FROST TRUST GATHER OPEN')))){
        const ready=['GREEN MERCHANT','BANYA','CROW TOWER'];
        if(characters)ready.push('WALRUS','BEAVER');
        for(const label of ready)await find(new RegExp('FROST '+label+' READY'),from,60);
        if(characters)console.log('FROST CHARACTERS PASS walrus and beaver');
        console.log('FROST DEEP WINTER PASS merchant, banya and tower');
    }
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
        fs.existsSync(isolatedMod)?isolatedMod:path.join(__dirname,'../runs/lucky-client-probe.jar')],{
            windowsHide:true,env:{...process.env,FROST_PROBE_RU:characters?'1':'0',FROST_PROBE_SIX:mode==='six'?'1':'0',
                FROST_PROBE_FIELD:mode==='field'?'1':'0'}});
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
async function guestInput(name,action){
    const from=clientLines.length;
    input(name,action);
    await find(new RegExp('\\['+name+'\\] LUCKY CLIENT INPUT '+action+'$'),from,20,clientLines);
}
const tp=(name,where)=>command('tp '+name+' '+where,new RegExp('Teleported '+name));
const data=(name,field)=>command('data get entity '+name+' '+field,new RegExp(name+' has the following entity data'));
const inv=name=>data(name,'Inventory');
const pos=name=>data(name,'Pos').then(line=>line.slice(line.indexOf('[' ,line.indexOf(name+' has'))));
const health=name=>data(name,'Health').then(line=>+line.match(/([\d.]+)f$/)[1]);
const give=(name,item)=>command('give '+name+' '+item,new RegExp('Gave .*'+name));
const set=(coordinates,block)=>command('setblock '+coordinates+' '+block,/Changed the block|Could not set the block/);

async function showcase(){
    // Build a display on the disposable copy only. Do not touch the site manifest.
    await command('time set day',/Set the time/);
    await command('weather clear');
    await tp(a,'1237.5 76 -2214.5');
    await sleep(2200);
    await command('fill 1229 68 -2227 1245 68 -2211 snow_block',/Successfully filled/);
    await command('fill 1229 69 -2227 1245 76 -2211 air');
    await command('setblock 1235 69 -2220 luckygroundwork:lucky_block',/Changed the block/);
    await command('setblock 1237 69 -2220 luckygroundwork:aurora_block',/Changed the block/);
    await command('setblock 1239 69 -2220 luckygroundwork:eclipse_block',/Changed the block/);
    await tp(a,'1237.5 69 -2216.25 180 15');
    await guestInput(a,'hide');
    await sleep(1800);
    await guestInput(a,'photo');
    await sleep(1000);
    await guestInput(a,'show');
    assert(fs.existsSync(path.join(profiles,a,'screenshots','frost-blocks.png')));
}
async function logout(name){
    const from=lines.length;
    await guestInput(name,'logout');
    await find(new RegExp(name+' left the game'),from);
    quit(name);
}
async function echoCheck(rows){
    // Sample actual outcomes without changing the shipped odds or injecting commands into the mod.
    for(const row of rows.filter(r=>r[3]==='VOLATILE').slice(0,20)){
        const [x,y,z]=row.slice(0,3).map(Number);
        for(const who of names)await tp(who,[x+.5,y+1,z+.5].join(' '));
        await sleep(2200);
        const from=lines.length;
        await guestInput(a,'mine '+[x,y,z].join(' '));
        const roll=await find(/FROST LUCK tier=2 outcome=/,from);
        if(!roll.includes('ECHO'))continue;
        await tp(a,'1674.5 66 -1579.5');
        await find(/FROST CIRCLE ECHO inside=1/,from);
        const escaped=await data(a,'active_effects'),remained=await data(b,'active_effects');
        assert.doesNotMatch(escaped,/minecraft:glowing/);
        assert.match(remained,/minecraft:glowing/);
        console.log('FROST ECHO PASS outside guest safe, inside guest glowing');
        await tp(b,[x+.5,y+1,z+.5].join(' '));
        await command('setblock '+[x,y,z].join(' ')+' luckygroundwork:eclipse_block',/Changed the block/);
        await sleep(1000);
        const again=lines.length;
        await guestInput(b,'mine '+[x,y,z].join(' '));
        await sleep(1800);
        await command('execute if block '+[x,y,z].join(' ')+' air run say BROKEN',/BROKEN/);
        assert(!lines.slice(again).some(s=>s.includes('FROST LUCK tier=')||s.includes('LUCKY COIN GRANT')));
        console.log('FROST USED PASS replacement did not pay again');
        return;
    }
    throw Error('Inconclusive: no Echo in 20 random openings');
}
async function outcomes(rows){
    // The test clients walk on a short, level exit path on the disposable map.
    async function open(type,expected,second=false){
        const [x,y,z]=rows.filter(r=>r[3]===type)[second?1:0].slice(0,3).map(Number);
        await tp(a,[x+.5,y+1,z+.5].join(' '));
        await sleep(1800);
        await command('fill '+[x-1,y-1,z+1,x+1,y-1,z+14].join(' ')+' stone');
        await command('fill '+[x-1,y,z+1,x+1,y+3,z+14].join(' ')+' air');
        await tp(a,[x+.5,y,z+2.5,0,12].join(' '));
        await tp(b,[x+.5,y+1,z+.5,0,18].join(' '));
        await sleep(1700);
        const from=lines.length;
        await guestInput(b,'mine '+[x,y,z].join(' '));
        const roll=await find(/FROST LUCK tier=/,from);
        assert(roll.includes('row='+expected),roll);
        return from;
    }
    await command('gamerule doMobSpawning false');
    let from=await open('NORMAL','frost');
    await guestInput(a,'retreat');
    await sleep(1200);
    await guestInput(b,'photo');
    await find(/FROST CIRCLE FROST inside=1/,from);
    assert.doesNotMatch(await data(a,'active_effects'),/minecraft:slowness/);
    assert.match(await data(b,'active_effects'),/minecraft:slowness/);
    console.log('FROST ESCAPE PASS walking clear, other player slowed');
    from=await open('FAVORABLE','steps');
    await find(/FROST TRAIL STEPS complete/,from);
    await sleep(2300);
    assert.doesNotMatch(await data(b,'active_effects'),/minecraft:slowness/);
    for(const name of names)assert.doesNotMatch(await inv(name),/minecraft:(echo_shard|prismarine_shard|ender_pearl|golden_apple)/);
    console.log('FROST STEPS PASS trail, no bonus and slowness expired');
    await echoCheck(rows);
    assert.match((await inv(a))+(await inv(b)),/minecraft:diamond/);
    for(const name of names)await logout(name);
    await stop();
    writeRules(true);
    await start();
    await Promise.all(names.map(name=>launch(name)));
    await sleep(3000);
    await command('effect give @a minecraft:resistance 240 4 true',/Applied effect/);
    from=await open('NORMAL','choir',true);
    await find(/FROST TRAIL CHOIR complete/,from);
    console.log('FROST CHOIR PASS');
    from=await open('FAVORABLE','share',true);
    await find(/FROST CIRCLE SHARE inside=2/,from);
    for(const name of names)assert.match(await inv(name),/minecraft:emerald/);
    console.log('FROST SHARE PASS both received emeralds');
    for(const name of names)await command('clear '+name+' minecraft:diamond');
    from=await open('VOLATILE','echo',true);
    await command('frost pause',/FROST PAUSE START/);
    await sleep(7000);
    assert(!lines.slice(from).some(l=>l.includes('FROST CIRCLE ECHO')));
    await command('frost resume',/FROST PAUSE END/);
    await find(/FROST CIRCLE ECHO inside=2/,from);
    for(const name of names)assert.doesNotMatch(await inv(name),/minecraft:diamond/);
    console.log('FROST HISTORY PASS capped outcome after restart, paused circle, no diamond');
    for(const name of names)await logout(name);
}
async function main(){
    await start();
    await command('gamerule reducedDebugInfo',/reducedDebugInfo is currently set to: true/);
    if(mode==='trust'&&fs.readFileSync(path.join(root,'trust-votes'),'ascii').trim()==='12'){
        await command('frost pause',/FROST PAUSE START guests=0/);
    }
    if(mode==='six'){
        await command('frost trust gather',/FROST TRUST GATHER OPEN/);
        await command('frost trust cancel',/FROST TRUST GATHER CANCELLED/);
        await command('frost resume',/FROST PAUSE END/);
        await command('frost trust gather',/FROST TRUST GATHER OPEN/);
        await stop();
        await start();
        await command('frost trust status',/FROST TRUST STATUS gather/);
        await command('frost trust start',/FROST TRUST REFUSED/);
        for(let i=0;i<names.length;i+=2){
            await Promise.all(names.slice(i,i+2).map(name=>launch(name)));
            await sleep(1500);
        }
    }else await Promise.all(names.map(name=>launch(name)));
    await sleep(3500);
    console.log('FROST CLIENT PASS '+names.length);
    if(mode==='field')return require('./field.cjs')({names,profiles,guestInput,command,tp,inv,logout,stop,start,launch});
    if(mode==='six')return require('./six.cjs')({names,profiles,guestInput,command,tp,inv,logout,lines,find,health,world,clientLines});
    if(mode==='privacy')return require('./privacy.cjs')({names,profiles,guestInput,command,tp,logout,clientLines,find,lines});
    if(mode==='trust')return require('./trust.cjs')({names,profiles,guestInput,command,tp,inv,data,logout,stop,start,
        launch,lines,find,give,health,world,clientLines});
    await command('effect give @a minecraft:resistance 240 4 true',/Applied effect/);
    if(mode==='atlas')return require('./atlas.cjs')({names,profiles,guestInput,command,tp,inv,logout,stop,start,launch});
    if(winter && ['signal','cooldown','bird','talisman'].includes(mode)){
        return require('./'+mode+'.cjs')({names,profiles,guestInput,command,tp,inv,data,logout,stop,start,
            launch,lines,find,give,health,world,clientLines});
    }
    if(mode==='camp')return require('./camp.cjs')({names,guestInput,command,tp,logout,stop,start,launch,lines,find});
    if(b && mode==='normal'){
        const from=lines.length;
        await guestInput(a,'offer-pact');
        await sleep(500);
        await guestInput(b,'accept-pact');
        await find(/FROST PACT formed/,from);
        console.log('FROST PACT PASS two clients');
    }
    if(mode!=='outcomes')await showcase();
    const rows=fs.readFileSync(path.join(world,'lucky-sites.tsv'),'utf8').trim().split(/\r?\n/).slice(1)
        .map(row=>row.split('\t')).sort((p,q)=>dist(p)-dist(q));
    function dist([x,y,z]){return Math.hypot(Number(x)-1680,Number(z)+1571);}
    if(mode==='outcomes')return outcomes(rows);
    if(mode==='echo'){
        await echoCheck(rows);
        for(const name of names)await logout(name);
        return;
    }
    const types=['NORMAL','FAVORABLE','VOLATILE'];
    for(let i=0;i<types.length;i++){
        const [x,y,z]=rows.find(r=>r[3]===types[i]).slice(0,3).map(Number);
        const who=i===1 && b?b:a;
        for(const name of names)await tp(name,[x+.5,y+1,z+.5].join(' '));
        await sleep(2300);
        const from=lines.length;
        await guestInput(who,'mine '+[x,y,z].join(' '));
        const roll=await find(new RegExp('FROST LUCK tier='+i+' outcome='),from);
        await find(new RegExp('LUCKY COIN GRANT '+who+' count=1'),from);
        await command('execute if block '+[x,y,z].join(' ')+' air run say BROKEN',/BROKEN/);
        if(roll.includes('FROST row=')){
            await find(new RegExp('FROST CIRCLE FROST inside='+names.length),from);
        }else if(roll.includes('ECHO')){
            await tp(a,'1674.5 66 -1579.5');
            await find(new RegExp('FROST CIRCLE ECHO inside='+(names.length-1)),from);
        }else if(roll.includes('SHARE')){
            await find(new RegExp('FROST CIRCLE SHARE inside='+names.length),from);
        }
        assert.equal(lines.slice(from).filter(l=>l.includes('FROST LUCK tier=')).length,1);
        console.log('FROST MINING PASS '+types[i]);
    }
    if(b){
        await find(/FROST PACT contribution ready=true/);
        await sleep(10500);
        const from=lines.length;
        await guestInput(a,'split-pact');
        await find(/FROST PACT settled=split/,from);
        for(const who of names)await find(new RegExp('LUCKY COIN GRANT '+who+' count=1'),from);
        console.log('FROST SPLIT PASS one coin per player');
    }
    let spawned=false;
    for(let i=0;i<12 && !spawned;i++){
        const response=await command('frost wild spawn',/FROST WILD (spawned|skipped)/);
        spawned=response.includes('spawned=');
    }
    assert(spawned,'wild block on loaded ground');
    await tp(a,'1674.5 66 -1579.5');
    await give(a,'minecraft:amethyst_shard 4');
    const before=(await inv(a)).split('entity data: ').at(-1);
    assert.match(before,/amethyst_shard/);
    await command('frost pause',/FROST PAUSE START/);
    await command('execute as '+a+' at @s if dimension luckygroundwork:arena unless data entity @s Inventory[0] run say LODGE EMPTY',/LODGE EMPTY/);
    await command('frost resume',/FROST PAUSE END/);
    assert.equal((await inv(a)).split('entity data: ').at(-1),before);
    console.log('FROST LOBBY PASS inventory');
    for (const name of names)await logout(name);
    await stop();
    const restarted=lines.length;
    await start();
    await find(/FROST WILD loaded=1 /,restarted);
    console.log('FROST WILD PASS restart');
    await launch(a);
    await sleep(1500);
    assert.equal((await inv(a)).split('entity data: ').at(-1),before);
    console.log('FROST RESTART PASS saved inventory');
    await logout(a);
}
main().catch(e=>{console.error(e);process.exitCode=1;}).finally(async()=>{
    names.forEach(quit);
    try{await stop();}catch(e){console.error(e);process.exitCode=1;}
});
