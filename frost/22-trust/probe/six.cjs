// Real local clients. Read the pairing from their menus, never from the survival journal.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async({names,profiles,guestInput,command,tp,inv,logout,lines,find,health,world,clientLines})=>{
    assert.equal(names.length,6);
    assert.equal(new Set(names).size,6);
    const all=(group,f)=>Promise.all(group.map(f));
    const status=()=>command('frost trust status',/FROST TRUST STATUS/);
    const phase=async(who,n,choice)=>{
        const deadline=Date.now()+25000;
        let v;
        do{
            await guestInput(who,'trust-state');
            v=JSON.parse(fs.readFileSync(path.join(profiles,who,'trust-view.json'),'utf8'));
            if(v&&!v.paused&&v.phase===n&&(choice===undefined||choice===v.choice))return v;
            await sleep(220);
        }while(Date.now()<deadline);
        throw Error('Expected phase '+n+' for '+who+', got '+JSON.stringify(v));
    };
    const press=(who,x,y)=>guestInput(who,'trust-press '+x+' '+y);
    // Console-only observations. Separate the two dimensions without sending chat to any participant.
    async function roster(){
        const positions=new Map();
        for(const dim of ['minecraft:overworld','luckygroundwork:arena']){
            const from=lines.length;
            await command('execute as @a at @s if dimension '+dim+' run data get entity @s Pos');
            await status(); // fence for the console responses
            for(const line of lines.slice(from)){
                const m=line.match(/(LuckyLocal[1-6]) has the following entity data: \[(-?[\d.]+)d,/);
                if(!m)continue;
                assert(!positions.has(m[1]),'duplicate in roster');
                positions.set(m[1],{dim,x:Number(m[2])});
            }
        }
        assert.equal(positions.size,6,'missing player positions');
        return positions;
    }
    await command('gamerule doMobSpawning false');
    await command('frost resume',/FROST TRUST GATHER LOCKED/);
    // Every guest must be able to ring without operator intervention.
    const gathering=[...(await roster()).values()];
    assert(gathering.every(p=>p.dim==='luckygroundwork:arena'));
    assert.equal(new Set(gathering.map(p=>p.x.toFixed(1))).size,6,'overlapping gathering positions');
    async function ring(who,count){
        const from=lines.length;
        await guestInput(who,'trust-bell');
        await find(new RegExp('FROST READY count='+count+'$'),from,10);
    }
    await ring(names[0],1);
    await ring(names[0],0);
    for(const [i,who] of names.slice(0,5).entries())await ring(who,i+1);
    await command('frost trust status',/FROST TRUST STATUS gather .*online=6 ready=5\/6/);
    await command('frost trust start',/FROST TRUST REFUSED/);
    await ring(names[5],6);
    await command('frost trust status',/FROST TRUST STATUS gather .*online=6 ready=6\/6/);
    // Step back for a picture only after all six natural arrivals have been checked.
    await command('execute in luckygroundwork:arena run tp '+names[0]+' -47.5 101 6 180 -12',/Teleported/);
    await guestInput(names[0],'talisman-clean');
    await sleep(700);
    await guestInput(names[0],'trust-photo gathering');
    await sleep(600);
    console.log('FROST SIX GATHER PASS persistent lodge, six positions, ready toggle, 5/6 refusal and manual launch');
    fs.writeFileSync(path.join(world,'frost-trust.properties'),
        'exit.seconds=4\nprotection.seconds=16\ntrust=bread:6,torch:12,iron_ingot:2\nbetray=bread:10,torch:24,iron_ingot:3\n');
    await command('frost trust start',/FROST TRUST START size=6/,45);
    await command('frost trust start',/FROST TRUST REFUSED/);
    const pair=new Map(await all(names,async who=>{
        const v=await phase(who,0,0);
        assert.equal(v.outcome,0);
        assert(names.includes(v.title)&&who!==v.title);
        return [who,v.title];
    }));
    const chambers=[...(await roster()).values()];
    assert(chambers.every(p=>p.dim==='luckygroundwork:arena'));
    const rooms=chambers.map(p=>p.x).sort((a,b)=>a-b);
    for(let i=1;i<rooms.length;i++)assert(rooms[i]-rooms[i-1]>160,'chambers not isolated');
    const pairs=[];
    for(const [who,other] of pair){
        assert.equal(pair.get(other),who,'non-reciprocal pair');
        if(who<other)pairs.push([who,other]);
    }
    assert.equal(pairs.length,3);
    const seats=pairs.flat();
    const votes=[1,1,2,1,2,2], outcomes=[1,1,2,3,4,4], picks=[1,2,3,0,0,0];
    const rank=[1,1,0,2,2,2];
    console.log('FROST SIX PAIRS PASS six occupants, three reciprocal pairs, six isolated halls');
    await guestInput(seats[0],'trust-chat secretabc');
    await guestInput(seats[0],'trust-msg '+seats[1]);
    await all(seats,(who,i)=>press(who,votes[i]===1?82:230,107));
    await all(seats,(who,i)=>phase(who,0,votes[i]));
    await sleep(800);
    // Two pairs have sealed both decisions. Even they must wait for the last participant.
    const early=seats.slice(0,5),last=seats[5];
    await all(early,who=>press(who,156,183));
    await all(early,async(who,i)=>assert.equal((await phase(who,1,votes[i])).outcome,0));
    assert.equal((await phase(last,0,2)).outcome,0);
    assert(!clientLines.some(s=>!s.startsWith('['+seats[0]+']')&&/secretabc|privateabc/.test(s)));
    await press(last,156,183);
    await all(seats,async(who,i)=>{
        const result=await phase(who,2,votes[i]);
        assert.equal(result.title,pair.get(who));
        assert.equal(result.outcome,outcomes[i]);
    });
    console.log('FROST SIX VOTE PASS no early reveal or chat, all four individual outcomes');
    await sleep(750);
    await all(early,(who,i)=>picks[i]?press(who,58+98*(picks[i]-1),135):press(who,156,183));
    await all(early,async(who,i)=>assert.equal((await phase(who,3)).reward,picks[i]));
    await all(early,who=>guestInput(who,'trust-packet 23'));
    await all(early,async(who,i)=>assert.equal((await phase(who,3)).reward,picks[i]));
    const from=lines.length;
    await press(last,156,183);
    const released=new Set();
    let tick;
    for(let i=1;i<=6;i++){
        const line=await find(new RegExp('FROST TRUST RELEASE '+i+'/6 tick=\\d+'),from,40);
        const now=Number(line.match(/tick=(\d+)/)[1]);
        if(i>1)assert.equal(now-tick,80,'unexpected exit interval');
        tick=now;
        const positions=await roster();
        const outside=seats.filter(who=>positions.get(who).dim==='minecraft:overworld');
        assert(outside.every(who=>Math.abs(positions.get(who).x-1680)<=14),'outside the common shelter');
        assert.equal(outside.length,i,'not one return to the common shelter per turn');
        const next=outside.filter(who=>!released.has(who));
        assert.equal(next.length,1);
        assert.equal(rank[seats.indexOf(next[0])],[0,1,1,2,2,2][i-1],'incorrect priority');
        released.add(next[0]);
    }
    assert.match(await status(),/done.*shield=true/);
    console.log('FROST SIX EXIT PASS 1-2-3 priority, one return every 80 ticks');
    await command('frost trust start',/FROST TRUST REFUSED/);
    await all(seats,async(who,i)=>{
        // AtlasMod.tick issues the first atlas every 20 player ticks after the guest is released.
        let items=await inv(who);
        const until=Date.now()+2500;
        while(!items.includes('northern_atlas')&&Date.now()<until){
            await sleep(180);
            items=await inv(who);
        }
        assert.equal(items.split('northern_atlas').length-1,1);
        for(const [j,id] of ['bread','torch','iron_ingot'].entries()){
            const count=i===j?[6,12,3][j]:0;
            assert.equal(items.split('"minecraft:'+id+'"').length-1,count?1:0);
            if(count){
                const found=await command('clear '+who+' minecraft:'+id+' 0',
                    new RegExp('Found \\d+ matching item.*'+who));
                assert(found.includes('Found '+count+' '),found);
            }
        }
    });
    assert(!lines.some(s=>s.includes('has made the advancement [Acquire Hardware]')));
    console.log('FROST SIX REWARDS PASS six atlases, three distinct prizes, three empty bonuses, no duplicate payouts');
    await command('forceload add 1720 -1658 1748 -1643');
    await command('fill 1720 154 -1658 1748 154 -1643 stone',/Successfully filled/);
    const a=seats[2],b=seats[3];
    await tp(a,'1723.5 155 -1650.5');
    await tp(b,'1725.5 155 -1650.5');
    await command('effect clear @a');
    await sleep(1000);
    const hp=await health(b);
    const hit=()=>command('damage '+b+' 3 minecraft:player_attack by '+a);
    await hit();
    await sleep(350);
    assert.equal(await health(b),hp);
    const deadline=Date.now()+35000;
    while(!(await status()).includes('shield=false')){
        assert(Date.now()<deadline,'PvP shield did not expire');
        await sleep(850);
    }
    await hit();
    assert(await health(b)<hp);
    console.log('FROST SIX SHIELD PASS shared PvP grace after the sixth exit, then normal damage');
    for(const who of names)await logout(who);
};
