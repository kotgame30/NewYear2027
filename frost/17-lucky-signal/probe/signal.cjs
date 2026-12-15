// Real client input and server state in the throw-away Deep Winter fixture.
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function signal({names,profiles,guestInput,command,tp,inv,data,logout,stop,start,
    launch,lines,find,world,clientLines}){
    const [a,b]=names;
    const rows=fs.readFileSync(path.join(world,'lucky-sites.tsv'),'utf8').trim().split(/\r?\n/).slice(1)
        .map(row=>row.split('\t')).sort((p,q)=>distance(p)-distance(q));
    function distance([x,y,z]){return Math.hypot(+x-1680,+z+1576);}
    const count=async(name,n)=>{
        const slots=(await inv(name)).match(/\{[^{}]*minecraft:amethyst_shard[^{}]*\}/g)||[];
        assert.equal(slots.reduce((sum,s)=>sum+Number(s.match(/count: (\d+)/)[1]),0),n);
    };
    const hold=name=>guestInput(name,'crouch');
    const release=name=>guestInput(name,'stand');
    const finished=from=>lines.slice(from).filter(l=>l.startsWith('FROST SIGNAL '));
    async function open(type,index=0){
        const [x,y,z]=rows.filter(r=>r[3]===type)[index].slice(0,3).map(Number);
        await tp(a,[x+.5,y+1,z+.5].join(' '));
        await sleep(2000);
        // Keep the registered block. Flatten only the test copy so both zones are accessible.
        await command('fill '+[x-9,y-1,z-9,x+9,y-1,z+9].join(' ')+' snow_block');
        await command('fill '+[x-9,y+1,z-9,x+9,y+5,z+9].join(' ')+' air');
        await command('fill '+[x-9,y,z+1,x+9,y,z+9].join(' ')+' air');
        await tp(a,[x+.5,y+1,z+.5,0,20].join(' '));
        await tp(b,[x+.5,y,z+6.5,180,13].join(' '));
        await sleep(1500);
        const from=lines.length;
        await guestInput(a,'mine '+[x,y,z].join(' '));
        await find(/FROST LUCK tier=\d outcome=SIGNAL row=signal/,from);
        return {from,x,y,z};
    }
    async function check(from,result){
        await find(new RegExp('^FROST SIGNAL '+result),from,28);
        for (const name of names)await release(name);
        assert.equal(finished(from).length,1);
        assert.equal(lines.slice(from).filter(l=>l.includes('FROST LUCK tier=')).length,1);
    }

    await command('gamerule doMobSpawning false');
    await command('time set day');
    await command('weather clear');
    await command('clear @a');
    for (const name of names)await guestInput(name,'leaf');
    console.log('FROST LEAVES PASS Weather2 particle on both clients');
    const first=await open('NORMAL');
    await sleep(3600);
    await hold(a);
    await hold(b);
    await sleep(800);
    await guestInput(b,'photo');
    await check(first.from,'PAIR');
    for(const name of names){
        await count(name,1);
        assert.match(await data(name,'active_effects'),/minecraft:night_vision/);
        const log=fs.readFileSync(path.join(profiles,name,'logs','latest.log'),'utf8');
        assert(log.includes('Перекличка • Присядь у блока') && log.includes('Вдвоём 2 с • центр и кольцо'));
    }
    assert(fs.existsSync(path.join(profiles,b,'screenshots','frost-blocks.png')));
    console.log('FROST SIGNAL PAIR PASS one shard and night vision each, client hints and screenshot');

    await command('effect clear @a minecraft:night_vision');
    const solo=await open('FAVORABLE');
    // A spectator can never fill the second seat.
    await command('gamemode spectator '+b,/Set .*game mode/);
    await hold(b);
    await hold(a);
    await check(solo.from,'SOLO');
    await command('gamemode survival '+b,/Set .*game mode/);
    await count(a,2);
    await count(b,1);
    for(const name of names)assert.doesNotMatch(await data(name,'active_effects'),/minecraft:night_vision/);
    console.log('FROST SIGNAL SOLO PASS spectator excluded, no bonus effect');

    const empty=await open('VOLATILE');
    await hold(b);
    await hold(a);
    await sleep(600);
    await release(a);
    await check(empty.from,'TIMEOUT');
    await count(a,2);
    await count(b,1);
    console.log('FROST SIGNAL TIMEOUT PASS interrupted pair, no extra payout');

    const paused=await open('NORMAL',1);
    await command('frost pause',/FROST PAUSE START/);
    await sleep(19000);
    assert.equal(finished(paused.from).length,0);
    await command('frost resume',/FROST PAUSE END/);
    await sleep(1000);
    // Non-opener can take the centre.
    await tp(a,[paused.x+.5,paused.y,paused.z+6.5].join(' '));
    await tp(b,[paused.x+.5,paused.y,paused.z+.5].join(' '));
    await hold(b);
    await check(paused.from,'SOLO');
    await count(a,2);
    await count(b,2);
    console.log('FROST SIGNAL LOBBY PASS 19 s pause, non-opener took centre');

    const interrupted=await open('FAVORABLE',1);
    for(const name of names)await logout(name);
    await stop();
    await start();
    await Promise.all(names.map(name=>launch(name)));
    await sleep(2500);
    await hold(a);
    await hold(b);
    await sleep(4500);
    assert.equal(finished(interrupted.from).length,0);
    await count(a,2);
    await count(b,2);
    const spot=[interrupted.x,interrupted.y,interrupted.z].join(' ');
    await command('execute if block '+spot+' air run say USED',/USED/);
    console.log('FROST SIGNAL RESTART PASS interrupted event gone, opened block gone, inventories unchanged');
    for (const name of names)await release(name);
    await command('clear '+a);
    await command('give '+a+' minecraft:dirt 2304',/Gave .*LuckyLocal1/);
    assert.equal((await inv(a)).split('minecraft:dirt').length-1,36);
    const full=await open('VOLATILE',1);
    await hold(a);
    await check(full.from,'SOLO');
    await count(a,0);
    await count(b,2);
    const dropped='@e[type=minecraft:item,distance=..5,nbt={Item:{id:"minecraft:amethyst_shard",count:1}}]';
    await command('execute at '+a+' if entity '+dropped+' run say DROPPED',/DROPPED/);
    console.log('FROST SIGNAL FULL PASS shard on ground beside full inventory');
    assert(!clientLines.some(line=>line.includes('NoSuchMethodError')),'client dependency mismatch');
    for(const name of names)await logout(name);
};
