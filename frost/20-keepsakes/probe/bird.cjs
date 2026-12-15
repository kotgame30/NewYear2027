// Run only with Test-Winter.ps1 -Mode bird on two isolated loopback clients.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function bird({names,profiles,guestInput,command,tp,inv,data,logout,lines,
    find,give,clientLines,world}){
    assert.equal(names.length,2);
    const [a,b]=names;
    const id='luckygroundwork:mockingbird';
    const x=1728,y=155,z=-1650;
    const travel=(who,dx,dz=0,yaw=0)=>tp(who,[x+.5+dx,y,z+.5+dz,yaw,0].join(' '));
    const clock=async()=>Number((await command('time query gametime',/The time is \d+/)).match(/The time is (\d+)/)[1]);
    const audio=(who,mark)=>clientLines.slice(mark).filter(s=>s.startsWith('['+who+'] FROST BIRD AUDIO '))
        .map(line=>line.split(' ').slice(4)).map(([key,...pos])=>({key,pos:pos.map(Number)}));
    const activation=()=>lines.filter(l=>/^FROST BIRD (CALL|DECOY)$/.test(l)).length;
    async function waitTicks(until){
        const end=Date.now()+45000;
        while(await clock()<until){
            assert(Date.now()<end,'server clock stalled');
            await sleep(600);
        }
    }
    async function play(name,decoy=false){
        const from=lines.length;
        await guestInput(name,decoy?'bird-decoy':'bird-use');
        await find(decoy?/^FROST BIRD DECOY$/:/^FROST BIRD CALL$/,from,6);
        return clock();
    }
    const whistle='minecraft:block.note_block.flute';
    const chest='minecraft:block.chest.open';

    await command('gamerule doMobSpawning false');
    await command('gamerule doWeatherCycle false');
    await command('time set day');
    await command('weather clear');
    await command('clear @a');
    await command('forceload add '+[x-5,z-5,x+86,z+17].join(' '));
    for (const item of ['copper_ingot','feather','redstone','amethyst_shard'])await give(a,'minecraft:'+item);
    await sleep(1700);
    await guestInput(a,'bird-grid');
    await sleep(800);
    await guestInput(a,'bird-take');
    await sleep(600);
    const crafted=await inv(a);
    assert.equal(crafted.split(id).length-1,1);
    assert.doesNotMatch(crafted,/minecraft:(copper_ingot|feather|redstone|amethyst_shard)/);
    assert((await data(a,'SelectedItem')).includes(id));
    await guestInput(a,'bird-menu');
    await sleep(650);
    await guestInput(a,'photo');
    await sleep(700);
    await guestInput(a,'close');
    assert(fs.existsSync(path.join(profiles,a,'screenshots','frost-blocks.png')));
    console.log('FROST BIRD CRAFT PASS 2x2 grid, recipe result, material cost and screenshot');

    // The players are still inside the protected starting square.
    await guestInput(a,'bird-use');
    await guestInput(a,'bird-decoy');
    await sleep(950);
    assert.equal(activation(),0);
    console.log('FROST BIRD SHELTER PASS both modes refused');
    await give(b,id);
    await command('fill '+[x-5,y-1,z-5,x+86,y-1,z+17].join(' ')+' stone',/Successfully filled/);
    await command('fill '+[x-5,y,z-5,x+86,y+4,z+17].join(' ')+' air');
    await command('fill '+[x,y-1,z+1,x,y-1,z+4].join(' ')+' snow_block',/Successfully filled/);
    await command('fill '+[x,y,z+5,x,y,z+8].join(' ')+' spruce_planks',/Successfully filled/);
    await travel(a,48);
    await travel(b,0);
    await sleep(1700);

    const mark=clientLines.length;
    const first=await play(a);
    await guestInput(a,'bird-decoy');
    await sleep(1400);
    for(const who of names)assert.deepEqual(audio(who,mark).map(s=>s.key),[whistle,whistle,whistle]);
    assert.equal(activation(),1);
    console.log('FROST BIRD CALL PASS three notes at 48 blocks, immediate repeat refused');

    await travel(a,2,6);
    await sleep(800);
    const walk=clientLines.length;
    const second=await play(b,true);
    await travel(b,80,0,180);
    await command('frost pause',/FROST PAUSE START/);
    await sleep(5800);
    assert.deepEqual(audio(a,walk),[]);
    await command('frost resume',/FROST PAUSE END/);
    await sleep(1700);
    assert.deepEqual(audio(a,walk),[],'delay elapsed in lobby');
    await waitTicks(second+190);
    await sleep(450);
    const route=audio(a,walk);
    assert.equal(route.length,13,JSON.stringify(route));
    for(let i=0;i<12;i++){
        const expected=['snow','wood','stone'][Math.floor(i/4)];
        assert.equal(route[i].key,'minecraft:block.'+expected+'.step');
        assert.deepEqual(route[i].pos,[x+.5,y+.5+(expected==='wood'?1:0),z+1.5+i]);
    }
    assert.equal(route[12].key,chest);
    assert.deepEqual(route[12].pos,route[11].pos);
    assert.deepEqual(audio(b,walk),[],'sound followed the owner');
    await command('execute if block '+[x,y,z+12].join(' ')+' air run say NO_CHEST',/NO_CHEST/);
    for (const who of names)assert((await data(who,'SelectedItem')).includes(id));
    console.log('FROST BIRD DECOY PASS delay paused, 12 steps across snow, raised wood and stone, sound only at original path');

    await travel(a,0);
    await command('fill '+[x-1,y,z+4,x+1,y+2,z+4].join(' ')+' stone',/Successfully filled/);
    // Exercise server cooldown after vanilla's item overlay may have elapsed in the lobby.
    await guestInput(a,'bird-use');
    await sleep(400);
    assert.equal(activation(),2);
    await waitTicks(Math.max(first,second)+515);
    const wall=clientLines.length;
    const blocked=await play(a,true);
    await waitTicks(blocked+185);
    await sleep(500);
    assert.deepEqual(audio(a,wall).map(s=>s.key),Array(3).fill('minecraft:block.snow.step'));
    console.log('FROST BIRD WALL PASS trail stops before a wall, no false chest');

    const far=clientLines.length;
    await play(b);
    await sleep(1600);
    assert.deepEqual(audio(b,far).map(s=>s.key),[whistle,whistle,whistle]);
    assert.deepEqual(audio(a,far),[],'whistle escaped its radius');
    assert.equal(activation(),4);
    console.log('FROST BIRD RANGE PASS no notes at 80 blocks, both whistles reusable');
    for (const who of names)await logout(who);
    assert(fs.readdirSync(path.join(world,'advancements')).some(file=>{
        const json=JSON.parse(fs.readFileSync(path.join(world,'advancements',file),'utf8'));
        return json['luckygroundwork:recipes/misc/mockingbird']?.done;
    }),'recipe advancement missing');
    console.log('FROST BIRD BOOK PASS recipe advancement saved');
};
