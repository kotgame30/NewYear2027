// Disposable Deep Winter server only. Requires -Dfrost.previewTrace=true.
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function cooldown({names,guestInput,command,tp,inv,data,logout,lines,find,give,health}){
    assert.equal(names.length,2);
    const [a,b]=names;
    const bath='1655.5 65 -1568.5';
    const tower='1679.5 77 -1597.6 180 30';
    const warmth=/FROST BANYA WARMTH/;
    const trade=/FROST CROW TRADED cost=1 /;
    const occurred=(mark,event)=>lines.slice(mark).some(line=>event.test(line));
    const clock=async()=>Number((await command('time query gametime',/The time is \d+/)).match(/The time is (\d+)/)[1]);
    async function waitUntil(tick){
        const timeout=Date.now()+15000;
        while(await clock()<tick){
            assert(Date.now()<timeout,'server game time stalled');
            await sleep(250);
        }
    }
    async function enterBath(who){
        const mark=lines.length;
        await tp(who,bath);
        await find(warmth,mark,8);
        assert.match(await data(who,'active_effects'),/minecraft:regeneration/);
    }
    async function approach(who){
        await tp(who,tower);
        await give(who,'minecraft:amethyst_shard 3');
        await sleep(1200);
        const held=await data(who,'SelectedItem');
        assert.match(held,/minecraft:amethyst_shard/);
        assert.match(held,/count: 3\b/);
    }
    async function exchange(who){
        await approach(who);
        const mark=lines.length;
        await guestInput(who,'crow');
        await find(trade,mark,8);
        assert.match(await data(who,'SelectedItem'),/count: 2\b/);
    }

    await command('gamerule doMobSpawning false');
    await command('gamerule keepInventory false');
    await command('gamerule doImmediateRespawn false');
    await command('clear @a');
    const begun=await clock();
    await enterBath(a);
    await exchange(a);
    const firstTrade=await clock();
    // Nothing to pick up at the counter on the second visit.
    await command('clear '+a);
    await command('kill '+a,new RegExp('Killed '+a));
    await sleep(1500);
    await guestInput(a,'respawn');
    await sleep(1500);
    assert(await health(a)>0,'guest did not respawn');

    const returnBath=lines.length;
    await tp(a,bath);
    await waitUntil(await clock()+25); // Warmth is checked once per 20 ticks.
    assert(await clock()-begun<1800,'bath cooldown already expired');
    const bathOK=!occurred(returnBath,warmth);
    console.log('FROST BANYA COOLDOWN '+(bathOK?'PASS held after death':'FAIL second warmth after death'));

    await approach(a);
    await waitUntil(firstTrade+55); // The shared animation lock lasts 50 ticks.
    const inventory=async()=> (await inv(a)).split('entity data: ').at(-1);
    const before=await inventory();
    const returnCrow=lines.length;
    await guestInput(a,'crow');
    await waitUntil(await clock()+15);
    assert(await clock()-begun<1200,'trade cooldown already expired');
    const crowOK=!occurred(returnCrow,trade) && before===await inventory();
    console.log('FROST CROW COOLDOWN '+(crowOK?'PASS held after death':'FAIL repeat exchange after death'));

    // A different guest must still be able to use both stations immediately.
    await tp(a,'1674.5 66 -1579.5');
    await enterBath(b);
    if(!crowOK)await waitUntil(await clock()+55);
    await exchange(b);
    console.log('FROST COOLDOWN CONTROL PASS second guest warmed up and paid one shard');
    for(const who of names)await logout(who);
    assert(bathOK && crowOK,'personal cooldowns must survive player replacement');
};
