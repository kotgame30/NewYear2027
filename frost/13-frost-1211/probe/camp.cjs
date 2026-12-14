// Compare equal numbers of console-triggered placement attempts on the disposable server.
// One survival player, automatic timers disabled. This is not a measurement of travel time.
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function camp({names,guestInput,command,tp,logout,stop,start,launch,lines,find}){
    assert.equal(names.length,1);
    const [guest]=names;
    const base=[1680,-1576], camp=[base[0]+320,base[1]];
    const sites=[], trials=16, tolerance=Math.SQRT1_2+1e-8;
    const types=['lucky_block','aurora_block','eclipse_block'];
    const checkBlock=(coords,type)=>command('execute if block '+coords+' '+type+' run say CAMP_BLOCK_OK',/CAMP_BLOCK_OK/);

    // Keep x/z fixed without modifying the ground in the 48–88 block sampling annulus.
    // Teleport first to let the central chunk load. Every test stop gets the same wait.
    async function stand([x,z]){
        await tp(guest,[x+.5,318,z+.5].join(' '));
        await sleep(900);
        await command('setblock '+[x,312,z].join(' ')+' glass',/Changed the block|Could not set the block/);
        await tp(guest,[x+.5,313,z+.5].join(' '));
        await sleep(3000);
        await command('execute positioned '+[x+.5,313,z+.5].join(' ')+' if entity @a[name='+guest+',distance=..0.2] run say CAMP_STILL',/CAMP_STILL/);
    }

    async function checkTotal(){
        const line=await command('frost wild status',/FROST WILD total=/);
        assert.match(line,new RegExp('FROST WILD total='+sites.length+' limit=96 ticks=0 '));
    }

    async function attempt([cx,cz]){
        const line=await command('frost wild spawn',/FROST WILD (spawned|skipped)/);
        if(line.includes('skipped'))return false;
        const match=line.match(/spawned=(\d+) luck=(-?\d+) site=(-?\d+),(-?\d+),(-?\d+)/);
        assert(match,'expected wild spawn record');
        const [count,luck,x,y,z]=match.slice(1).map(Number);
        assert.equal(count,sites.length+1);
        const distance=Math.hypot(x-cx,z-cz);
        assert(distance>=48-tolerance && distance<=88+tolerance,'outside rounded placement radius');
        assert(Math.hypot(x-base[0],z-base[1])>=100,'inside the central exclusion');
        const separation=sites.map(old=>Math.hypot(x-old.x,z-old.z));
        assert(separation.every(d=>d>=32),'violated minimum separation');
        assert(separation.filter(d=>d<180).length<6,'overcrowded neighbourhood');
        const tier=luck===0?0:luck>0?1:2;
        const coords=[x,y,z].join(' ');
        await checkBlock(coords,'luckygroundwork:'+types[tier]);
        sites.push({x,y,z,coords,tier});
        return true;
    }

    async function mine(site){
        const {x,y,z,coords,tier}=site;
        await tp(guest,[x+.5,y+1,z+.5].join(' '));
        await sleep(2300);
        const from=lines.length;
        await guestInput(guest,'mine '+coords);
        await find(new RegExp('FROST LUCK tier='+tier+' outcome='),from);
        await find(new RegExp('LUCKY COIN GRANT '+guest+' count=1'),from);
        await checkBlock(coords,'air');
        assert.equal(lines.slice(from).filter(s=>s.includes('FROST LUCK tier=')).length,1);
    }

    await command('gamerule doMobSpawning false');
    await command('time set day',/Set the time/);
    await command('weather clear');
    await checkTotal();
    await tp(guest,'1680.5 66 -1570.5');
    await sleep(3000);
    assert.equal(await attempt([1680,-1571]),false,'spawned from shared shelter');
    await stand(camp);
    for(let i=0;i<trials;i++)await attempt(camp);
    const fixed=sites.length;
    assert(fixed<=6,'stationary six-site cap');
    await checkTotal();
    console.log('FROST CAMP FIXED PASS shelter=0/1 stationary='+fixed+'/'+trials);

    if(fixed){
        await mine(sites[0]);
        await stand(camp);
    }
    await command('frost pause',/FROST PAUSE START/);
    assert.equal(await attempt(camp),false,'spawn during pause');
    await command('frost resume',/FROST PAUSE END/);
    await sleep(1500);
    await checkTotal();
    await logout(guest);
    await stop();
    const from=lines.length;
    await start();
    await find(new RegExp('FROST WILD loaded='+fixed+' '),from);
    await launch(guest);
    await sleep(3500);
    await command('effect give @a minecraft:resistance 240 4 true',/Applied effect/);
    if(fixed){
        // The mined position may be beyond the camp's five-chunk view after restart.
        const {x,y,z,coords}=sites[0];
        await tp(guest,[x+.5,y+1,z+.5].join(' '));
        await sleep(2100);
        await checkBlock(coords,'air');
    }
    await stand(camp);
    await checkTotal();
    for(let i=0;i<4;i++)await attempt(camp);
    assert(sites.length<=6,'opening or restart reset the local cap');
    const after=sites.length;
    console.log('FROST CAMP RESTART PASS retained='+fixed+' newAfterRestart='+(after-fixed)+'/4');

    for(let i=0;i<trials;i++){
        const angle=2*Math.PI*i/trials;
        const stopAt=[base[0]+Math.round(620*Math.cos(angle)),base[1]+Math.round(620*Math.sin(angle))];
        await stand(stopAt);
        await attempt(stopAt);
    }
    const moving=sites.length-after;
    await checkTotal();
    assert(sites.length>0,'no suitable ground observed anywhere, mining inconclusive');
    if(!fixed)await mine(sites[0]);
    console.log('FROST CAMP PASS attemptsEach='+trials+' stationary='+fixed+' travelling='+moving+
        ' mined=1. Manual placements, not discoveries or hourly rates.');
    await logout(guest);
};
