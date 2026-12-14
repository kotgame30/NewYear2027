// Isolated protocol guests on a throwaway map. Targets come from console logs only.
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function wild({names,focus,users,join,start,stop,command,find,lines,data,tp}){
    const [a,b,c]=names;
    let seq=1;
    const chat=(name,cmd)=>users.get(name).write('chat_command',{command:cmd});
    const drops=()=>lines.filter(l=>l.includes('FROST RELIC drop='));
    const spawned=()=>lines.filter(l=>l.includes('FROST WILD spawned='));
    const grants=()=>lines.filter(l=>l.includes('LUCKY COIN GRANT'));
    const site=i=>spawned()[i].match(/site=(-?\d+,-?\d+,-?\d+)/)[1].split(',').map(Number);
    async function move([x,y,z]){
        for(const who of [a,b])await tp(who,[x+.5,y+1,z+.5].join(' '));
        await sleep(900);
    }
    async function pact(){
        const from=lines.length;
        chat(a,'pact invite '+b);
        await sleep(400);
        chat(b,'pact accept '+a);
        await find(/FROST PACT formed/,from);
    }
    async function open(who,point,registered=true){
        const [x,y,z]=point;
        await move(point);
        const from=lines.length;
        const client=users.get(who);
        const dig=status=>client.write('block_dig',{status,location:{x,y,z},face:1,sequence:seq++});
        dig(0);
        await sleep(900);
        dig(2);
        await sleep(1000);
        await command('execute unless block '+point.join(' ')+' lucky:lucky_block run say OPENED',/OPENED/);
        if(registered)await find(/FROST RELIC drop=/,from,6);
        else assert(!lines.slice(from).some(l=>l.includes('FROST RELIC drop=')));
    }
    await Promise.all(names.map(join));
    await sleep(1400);
    await command('frost wild status',new RegExp('total=0 limit=6 .*guns='+(focus==='plus')));
    chat(c,'frost wild spawn');
    await move([1093,63,-1357]);
    await tp(c,'1093.5 64 -1356.5');
    await command('effect give @a minecraft:resistance 600 4 true',/Applied effect/);
    await command('effect give @a minecraft:fire_resistance 600 0 true',/Applied effect/);
    if(focus==='wild')await find(/FROST WILD spawned=1 /,0,45);
    for(let i=0;i<45 && spawned().length<6;i++)await command('frost wild spawn',/WILD (spawned|skipped)/);
    assert.equal(spawned().length,6);
    await command('frost wild spawn',/WILD skipped/);
    const points=spawned().map((_,i)=>site(i));
    assert.equal(new Set(points.map(String)).size,6);
    for(const [x,,z] of points){
        assert(Math.hypot(x-1680,z+1576)>99);
        assert(Math.hypot(x-1093,z+1357)>31);
    }
    console.log('FROST WILD PASS six distinct sites, shelter buffer and finite cap');
    if(focus==='plus'){
        await open(a,site(0));
        assert.match(drops()[0],/gun_mods:gun/);
        await command('execute if entity @e[type=item,nbt={Item:{id:"gun_mods:gun"}}] run say ITEM_OK');
        const inv=await Promise.all([a,b].map(n=>data(n,'Inventory')));
        assert(lines.some(l=>l.includes('ITEM_OK'))||inv.some(s=>s.includes('gun_mods:gun')));
        const cooldowns=[];
        const client=users.get(c);
        client.on('set_cooldown',p=>cooldowns.push(p));
        await command('item replace entity '+c+' hotbar.0 with gun_mods:gun',/Replaced/);
        client.write('held_item_slot',{slotId:0});
        await sleep(400);
        for(let i=0;i<2;i++){
            client.write('use_item',{hand:0,sequence:seq++,rotation:{x:0,y:0}});
            await sleep(450);
        }
        assert.equal(cooldowns.filter(p=>p.cooldownGroup==='gun_mods:gun' && p.cooldownTicks===40).length,1);
        await command('list',/There are 3|There are 6/);
        console.log('FROST PLUS PASS registered GunsMod loot and server cooldown');
        return;
    }
    async function rune(item,mark,expected){
        await command('item replace entity '+a+' hotbar.0 with minecraft:'+item+'[minecraft:custom_data={frost_rune:"'+mark+'"}]',/Replaced/);
        const from=lines.length;
        users.get(a).write('held_item_slot',{slotId:0});
        await sleep(300);
        users.get(a).write('use_item',{hand:0,sequence:seq++,rotation:{x:0,y:0}});
        await find(new RegExp('RELIC cast='+mark),from,5);
        await sleep(350);
        assert.match(await data(a,'active_effects'),new RegExp(expected));
        assert(!(await data(a,'Inventory')).includes('frost_rune'));
    }
    await rune('echo_shard','veil','invisibility');
    await rune('prismarine_shard','flare','glowing');
    assert.match(await data(b,'active_effects'),/glowing/);
    console.log('FROST RUNES PASS single-use veil and shared reveal');
    await pact();
    await open(a,site(0));
    await find(/PACT contribution ready=false/);
    const from=lines.length;
    for(const client of users.values())client.end();
    await Promise.all(names.map(n=>find(new RegExp(n+' left the game'),from)));
    users.clear();
    await stop();
    await start();
    await find(/WILD loaded=6/,from);
    await Promise.all(names.map(join));
    await sleep(1300);
    await open(b,site(1));
    await find(/PACT contribution ready=true/,from);
    chat(a,'pact steal');
    await sleep(1000);
    assert.equal(grants().length,0);
    await sleep(10200);
    chat(a,'pact split');
    await find(/PACT settled=split/,from);
    chat(b,'pact steal');
    await find(/COIN GRANT LuckyLocal1 count=1/,from);
    await find(/COIN GRANT LuckyLocal2 count=1/,from);
    await sleep(2300);
    assert.equal(grants().length,2);
    console.log('FROST PACT PASS restart, both contributions, delay, split and no double settlement');
    await pact();
    await open(a,site(2));
    await open(b,site(3));
    await sleep(11000);
    const steal=lines.length;
    chat(b,'pact steal');
    await find(/PACT settled=steal/,steal);
    await find(/COIN GRANT LuckyLocal2 count=2/,steal);
    assert.match(await data(b,'active_effects'),/glowing/);
    chat(a,'pact split');
    await sleep(1300);
    assert.equal(grants().length,3);
    const old=site(3);
    await command('setblock '+old.join(' ')+' lucky:lucky_block',/Changed the block/);
    await open(a,old,false);
    assert.equal(drops().length,4);
    console.log('FROST BETRAYAL PASS exclusive payout, glowing mark, no reward from replacement');
};
