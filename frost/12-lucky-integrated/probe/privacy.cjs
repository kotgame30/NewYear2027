// Run only through the disposable loopback fixture in exploration.cjs.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function privacy({root,names,users,join,start,stop,command,find,lines,pos,data,tp}){
    const [a,b]=names;
    const file=path.join(root,'WinterSurvival','lucky-integrated.properties');
    const config=fs.readFileSync(file,'utf8');
    const key='world.reduced-debug-info=true';
    assert(config.includes(key));
    const inventory=async n=>(await data(n,'Inventory')).split('entity data: ').at(-1);
    const inventories=()=>Promise.all(names.map(inventory));
    async function disconnect(n){
        const from=lines.length;
        users.get(n).end();
        await find(new RegExp(n+' left the game'),from);
        users.delete(n);
    }
    async function checkLogin(reduced){
        await Promise.all(names.map(join));
        await sleep(1200);
        await command('gamerule reducedDebugInfo',new RegExp('reducedDebugInfo is currently set to: '+reduced));
        await command('gamerule locatorBar',/locatorBar is currently set to: false/);
        for(const n of names)assert.equal(users.get(n).reducedDebugInfo,reduced,n+' login packet');
    }
    await checkLogin(true);
    await tp(a,'1674.5 66 -1579.5');
    await command('give '+a+' minecraft:amethyst_shard 4',/Gave/);
    await command('give '+b+' minecraft:diamond 3',/Gave/);
    await command('setblock 1696 100 -1576 minecraft:obsidian',/Changed the block/);
    const before=await inventories(),here=await pos(a);
    assert.match(before[0],/amethyst_shard/);
    assert.match(before[1],/diamond/);
    await command('frost pause',/FROST PAUSE START/);
    await disconnect(a);
    await join(a);
    await sleep(750);
    assert.equal(users.get(a).reducedDebugInfo,true);
    for(const n of names){
        await command('execute as '+n+' at @s if dimension luckygroundwork:arena unless data entity @s Inventory[0] run say LODGE EMPTY '+n,new RegExp('LODGE EMPTY '+n));
    }
    await disconnect(b);
    await command('frost resume',/FROST PAUSE END/);
    assert.equal(await inventory(a),before[0]);
    assert.equal(await pos(a),here);
    console.log('FROST PRIVACY PASS default, lobby reconnect and inventory isolation');
    async function restartWith(next,reduced){
        await command('save-all flush',/Saved the game/);
        await Promise.all([...users.keys()].map(disconnect));
        await stop();
        fs.writeFileSync(file,next);
        await start();
        await checkLogin(reduced);
        await command('execute if block 1696 100 -1576 minecraft:obsidian run say MARK-OK',/MARK-OK/);
        assert.deepEqual(await inventories(),before);
        assert.equal(await pos(a),here);
    }
    await restartWith(config.replace(key,'world.reduced-debug-info=false'),false);
    console.log('FROST PRIVACY PASS explicit opt-out, return of offline player, world and inventory');
    // Simulate an older config and a world whose saved rule is false.
    await restartWith(config.replace(key,''),true);
    console.log('FROST PRIVACY PASS old config, restored default after restart, no duplicate items');
};
