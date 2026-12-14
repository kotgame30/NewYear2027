const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {createInterface}=require('node:readline');
const {spawn}=require('node:child_process');
const {setTimeout:sleep}=require('node:timers/promises');
const [root,java,assets,n='1']=process.argv.slice(2);
const names=Array.from({length:Number(n)},(_,i)=>'LuckyLocal'+(i+1));
assert(['1','2'].includes(n));
const [a,b]=names;
const profiles=path.join(root,'profiles');
const props=path.join(root,'server.properties');
const port=fs.readFileSync(props,'utf8').match(/^server-port=(\d+)\r?$/m)[1];
const world=path.join(root,'Frost1211');
const config=fs.readFileSync(path.join(__dirname,'../groundwork/lucky-integrated.properties'),'utf8')
    .replace('coin.per-thousand=65','coin.per-thousand=1000')
    .replace('firework.percent=15','firework.percent=100')
    .replace('wild.interval-seconds=90','wild.interval-seconds=0')
    .replace('winter.interval-seconds=900','winter.interval-seconds=0')
    .replace('event.interval-seconds=900','event.interval-seconds=0');
assert.match(fs.readFileSync(props,'utf8'),/^server-ip=127\.0\.0\.1\r?$/m);
assert.match(fs.readFileSync(props,'utf8'),/^online-mode=false\r?$/m);
assert(fs.existsSync(path.join(root,'test-fixture')));
fs.writeFileSync(path.join(world,'lucky-integrated.properties'),config);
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
    boot=spawn(java,['-Xms512m','-Xmx3g','-XX:ActiveProcessorCount=6','-Dfile.encoding=UTF-8',
        '@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui'],{cwd:root,windowsHide:true});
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
async function main(){
    await start();
    await command('gamerule reducedDebugInfo',/reducedDebugInfo is currently set to: true/);
    await Promise.all(names.map(name=>launch(name)));
    await sleep(3500);
    console.log('FROST CLIENT PASS '+names.length);
    await command('effect give @a minecraft:resistance 240 4 true',/Applied effect/);
    if(b){
        const from=lines.length;
        await guestInput(a,'offer-pact');
        await sleep(500);
        await guestInput(b,'accept-pact');
        await find(/FROST PACT formed/,from);
        console.log('FROST PACT PASS two clients');
    }
    await showcase();
    const rows=fs.readFileSync(path.join(world,'lucky-sites.tsv'),'utf8').trim().split(/\r?\n/).slice(1)
        .map(row=>row.split('\t')).sort((p,q)=>dist(p)-dist(q));
    function dist([x,y,z]){return Math.hypot(Number(x)-1680,Number(z)+1571);}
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
        if(roll.includes('ECHO')){
            await tp(a,'1674.5 66 -1579.5');
            await find(new RegExp('FROST CIRCLE ECHO inside='+(names.length-1)),from);
        }else if(roll.includes('SHARE')){
            await find(new RegExp('FROST CIRCLE SHARE inside='+names.length),from);
        }
        assert.equal(lines.slice(from).filter(l=>l.includes('FROST LUCK tier=')).length,1);
        console.log('FROST MINING PASS '+types[i]);
    }
    await sleep(7000);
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
    await start();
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
