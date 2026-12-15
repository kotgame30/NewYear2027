// Standalone copy only. No chat or inventory shortcuts are needed to play.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');
module.exports=async({names,profiles,guestInput,command,tp,inv,data,logout,stop,start,launch,lines,find,give,health,world,clientLines})=>{
    const [a,b]=names;
    const votes=fs.readFileSync(path.join(world,'../trust-votes'),'ascii').trim();
    const deep=votes==='21';
    assert(/^[12]{2}$/.test(votes));
    const input=guestInput;
    const settings=path.join(world,'frost-trust.properties');
    const config='exit.seconds=5\nprotection.seconds=16\ntrust=bread:6,torch:12,iron_ingot:2\nbetray=bread:10,torch:24,iron_ingot:3\n';
    const view=async who=>{
        await input(who,'trust-state');
        return JSON.parse(fs.readFileSync(path.join(profiles,who,'trust-view.json'),'utf8'));
    };
    async function read(who,check,title){
        const deadline=Date.now()+15000;
        let v;
        do{
            v=await view(who);
            if(check(v))return v;
            await sleep(220);
        }while(Date.now()<deadline);
        throw Error(title+' '+who+' '+JSON.stringify(v));
    }
    async function photo(who,name){
        await input(who,'talisman-clean');
        await sleep(450);
        await input(who,'trust-photo '+name);
        await sleep(600);
        assert(fs.existsSync(path.join(profiles,who,'screenshots',name+'.png')));
    }
    const phase=(who,n)=>read(who,v=>v&&v.phase===n&&!v.paused,'phase '+n);
    const press=async(who,x,y)=>{
        await input(who,'trust-press '+x+' '+y);
        await sleep(600);
    };
    async function decide(who,digit){
        await press(who,digit==='1'?82:230,107);
        await read(who,v=>v&&v.phase===0&&v.choice===+digit&&!v.outcome,'draft');
        await sleep(500);
        await press(who,156,183);
    }
    const closed=who=>read(who,v=>!v,'menu still open');
    const status=()=>command('frost trust status',/FROST TRUST STATUS/);
    const kickOff=()=>command('frost trust start',/FROST TRUST START size=2/);
    const where=(who,dim)=>command('execute as '+who+' at @s if dimension '+dim+' run say CHECK_DIM_'+who,new RegExp('CHECK_DIM_'+who));
    await command('gamerule doMobSpawning false');
    if(votes!=='12'){
        await tp(a,'1680.5 66 -1570.5');
        await tp(b,'1677.5 66 -1572.5');
        await give(a,'minecraft:amethyst_shard 4');
        await sleep(1200);
        assert.match(await inv(a),/northern_atlas/);
        await command('frost pause',/FROST PAUSE START guests=2/);
    }
    await sleep(1500);
    fs.writeFileSync(settings,config.replace('iron_ingot:2','diamond:2'));
    await command('frost trust start',/FROST TRUST REFUSED/);
    assert.match(await status(),/idle/);
    fs.writeFileSync(settings,config);
    await kickOff();
    await sleep(2200);
    await photo(a,'chamber');
    await command('frost resume');
    await command('frost trust start',/FROST TRUST REFUSED/);
    const one=await phase(a,0),two=await phase(b,0);
    assert.equal(one.title,b);
    assert.equal(two.title,a);
    assert(!one.choice&&!two.choice&&!one.outcome&&!two.outcome);
    await input(a,'trust-packet 11');
    await sleep(350);
    assert.deepEqual(await view(a),one);
    await photo(a,'decision');
    await input(a,'close');
    await closed(a);
    await input(a,'trust-desk');
    await phase(a,0);
    await input(a,'trust-chat secretabc');
    await input(a,'trust-msg '+b);
    await sleep(500);
    assert(!clientLines.some(s=>s.startsWith('['+b+']')&&/secretabc|privateabc/.test(s)));
    console.log('FROST TRUST PRIVACY PASS partner, real lectern, no chat or whisper, two-step confirmation');
    await decide(a,votes[0]);
    const sealed=await phase(a,1);
    await input(a,'trust-packet 12');
    await input(a,'trust-packet 11');
    await sleep(300);
    assert.deepEqual(await view(a),sealed);
    assert.deepEqual(await view(b),two);
    if(deep){
        await logout(b);
        await read(a,v=>v&&v.phase===1&&v.paused,'freeze on missing player');
        await logout(a);
        await stop();
        fs.writeFileSync(settings,config.replace('iron_ingot:3','iron_ingot:4'));
        await start();
        await Promise.all(names.map(who=>launch(who)));
        assert.deepEqual(await phase(a,1),sealed);
        assert.deepEqual(await phase(b,0),two);
        console.log('FROST TRUST RESTORE PASS sealed and undecided guests, paused/restarted, same partners and votes');
    }
    await decide(b,votes[1]);
    const results=[await phase(a,2),await phase(b,2)];
    assert.deepEqual(results.map(r=>r.outcome),{'11':[1,1],'12':[3,2],'21':[2,3],'22':[4,4]}[votes]);
    await photo(a,'result');
    await photo(b,'other');
    let waiting;
    for(const [i,who] of names.entries()){
        const earns=results[i].outcome<=2;
        if(!earns)await input(who,'trust-packet 22');
        if(earns)await input(who,'trust-packet 20');
        await sleep(300);
        assert.equal((await view(who)).phase,2);
        if(earns)await press(who,254,135);
        else await press(who,156,183);
        await input(who,'trust-packet 23');
        waiting=await read(who,v=>v&&v.phase>=3,'queue');
        assert.equal(waiting.reward,earns?3:0);
        if(i===0&&votes==='11'){
            // First selection is in the saved survival snapshot, no item exists in the lodge.
            assert.doesNotMatch(await inv(a),/minecraft:iron_ingot/);
            for(const member of names)await logout(member);
            await stop();
            await start();
            await Promise.all(names.map(member=>launch(member)));
            assert.equal((await phase(a,3)).reward,3);
            assert.equal((await phase(b,2)).outcome,1);
            await input(a,'trust-packet 22');
            await sleep(500);
            assert.equal((await view(a)).reward,3);
            console.log('FROST TRUST CLAIM PASS restart between reward selections, no replacement of claimed item');
        }
    }
    const first=(await view(a)).phase===4?a:b;
    const last=first===a?b:a;
    if(votes[0]!==votes[1])assert.equal(first,votes[0]==='2'?a:b);
    if(votes==='22'){
        await photo(first,'gate');
        await logout(last);
        await read(first,v=>v&&v.paused,'offline queue');
        await sleep(5200);
        await where(first,'luckygroundwork:arena');
        await launch(last);
        console.log('FROST TRUST QUEUE PASS offline countdown held longer than the configured gap');
    }
    await closed(first);
    await where(first,'minecraft:overworld');
    await where(last,'luckygroundwork:arena');
    await phase(last,4);
    await closed(last);
    await where(last,'minecraft:overworld');
    assert.match(await status(),/done.*shield=true/);
    await command('frost trust start',/FROST TRUST REFUSED/);
    async function checkInventory(){
        for(const [i,who] of names.entries()){
            const items=await inv(who);
            assert.equal(items.split('"minecraft:iron_ingot"').length-1,results[i].outcome<=2?1:0);
            if(results[i].outcome<=2){
                const amount=results[i].outcome===2?3:2;
                const count=await command('clear '+who+' minecraft:iron_ingot 0',/Found \d+ matching item/);
                assert(count.includes('Found '+amount+' '),count);
            }
            assert.equal(items.split('northern_atlas').length-1,1);
        }
        if(votes!=='12')assert.match(await inv(a),/amethyst_shard/);
    }
    await checkInventory();
    assert(!lines.some(s=>s.includes('has made the advancement [Acquire Hardware]')),'public prize announcement');
    for(const [i,who] of names.entries()){
        if(results[i].outcome<=2)await command('execute if entity @a[name='+who+',advancements={minecraft:story/smelt_iron=true}] run say PRIVATE_ADV_OK',/PRIVATE_ADV_OK/);
    }
    console.log('FROST TRUST EXIT PASS '+votes+' personal results, chosen rewards once, staged exit, original atlas');
    await command('forceload add 1720 -1658 1748 -1643');
    await command('fill 1720 154 -1658 1748 154 -1643 stone',/Successfully filled/);
    await tp(a,'1723.5 155 -1650.5');
    await tp(b,'1725.5 155 -1650.5');
    await command('effect clear @a');
    await sleep(1000);
    const hp=await health(b);
    await command('damage '+b+' 3 minecraft:player_attack by '+a);
    await sleep(350);
    assert.equal(await health(b),hp);
    const limit=Date.now()+25000;
    while(!(await status()).includes('shield=false')){
        assert(Date.now()<limit,'PvP shield did not expire');
        await sleep(800);
    }
    await command('damage '+b+' 3 minecraft:player_attack by '+a);
    assert(await health(b)<hp);
    console.log('FROST TRUST SHIELD PASS PvP blocked then restored after last exit');
    for(const who of names)await logout(who);
    if(deep){
        await stop();
        await start();
        await Promise.all(names.map(who=>launch(who)));
        await sleep(2500);
        await command('frost trust start',/FROST TRUST REFUSED/);
        assert.match(await status(),/done/);
        await checkInventory();
        await command('frost pause',/FROST PAUSE START guests=2/);
        await command('frost resume',/FROST PAUSE END/);
        await checkInventory();
        for(const who of names)await logout(who);
        console.log('FROST TRUST COMPLETE PASS restart and ordinary lodge, no second payout');
    }
};
