// Run only through the disposable two-client loopback fixture in test.cjs.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function atlas({names,profiles,guestInput,command,tp,inv,logout,stop,start,launch}){
    assert.equal(names.length,2);
    const [a,b]=names;
    const book='luckygroundwork:field_atlas';
    const home='Приют',west='Рудник',east='Перевал';
    const x=1729,z=-1569;
    const travel=(who,dx)=>tp(who,[x+.5+dx,145,z+.5,0,-90].join(' '));
    const known=(view,pin)=>Buffer.from(view.terrain,'base64')[pin.z*128+pin.x]!==0;
    const labels=view=>view.pins.map(p=>p.label).sort();

    async function read(who,expected=()=>true){
        const until=Date.now()+10000;
        let view;
        do {
            await guestInput(who,'atlas-state');
            view=JSON.parse(fs.readFileSync(path.join(profiles,who,'atlas-view.json'),'utf8'));
            if(view && expected(view)){
                const terrain=Buffer.from(view.terrain,'base64');
                assert.equal(terrain.length,128*128);
                assert(terrain.some(Boolean),'empty atlas');
                return view;
            }
            await sleep(120);
        }while(Date.now()<until);
        throw Error('Atlas did not update for '+who+' ('+(view?labels(view):'screen closed')+')');
    }
    async function open(who){
        await guestInput(who,'atlas-open');
        return read(who);
    }
    async function save(who,label){
        await guestInput(who,'atlas-label '+Buffer.from(label).toString('hex'));
        await guestInput(who,'atlas-save');
        return read(who,view=>labels(view).includes(label));
    }
    const close=who=>guestInput(who,'atlas-close');
    function unchanged(actual,expected){
        assert.equal(actual.id,expected.id);
        assert.deepEqual(actual.pins,expected.pins);
        assert(actual.terrain===expected.terrain,'explored terrain changed');
    }
    async function compare(views){
        for(const who of names){
            unchanged(await open(who),views[who]);
            await close(who);
        }
    }

    // Keep both survival players safe on a level path, independent of the terrain below.
    await command('gamerule doMobSpawning false');
    await command('time set day',/Set the time/);
    await command('weather clear');
    await command('clear @a');
    await command('forceload add '+[x-145,z-5,x+145,z+5].join(' '));
    await sleep(2800);
    await command('fill '+[x-145,144,z-5,x+145,144,z+5].join(' ')+' stone',/Successfully filled/);
    await travel(a,0);
    await travel(b,4);
    await command('item replace entity '+a+' weapon.mainhand with '+book);
    await sleep(2000);
    assert.deepEqual((await open(a)).pins,[]);
    const original=await save(a,home);
    assert.deepEqual(labels(original),[home]);
    assert(known(original,original.pins[0]));
    await close(a);

    await command('item replace entity '+a+' weapon.offhand with '+book);
    await sleep(500);
    await guestInput(a,'atlas-copy');
    await sleep(600);
    const paired=(await inv(a)).split('entity data: ').at(-1);
    assert.equal(paired.split('FrostAtlas').length-1,2,'two bound books expected');
    await guestInput(a,'atlas-copy');
    await sleep(500);
    assert.equal((await inv(a)).split('entity data: ').at(-1),paired,'wrote over a non-empty book');
    // Drop the offhand stack vertically. Move the receiver to the origin before pickup.
    await guestInput(a,'atlas-drop');
    await travel(a,-4);
    await travel(b,0);
    await sleep(3200);
    for(const who of names)assert.equal((await inv(who)).split(book).length-1,1,'one book per player');
    const copy=await open(b);
    assert.notEqual(copy.id,original.id,'shared book identity');
    assert.deepEqual(copy.pins,original.pins);
    assert(copy.terrain===original.terrain,'copy did not reproduce the original map');
    await guestInput(b,'atlas-erase');
    await read(b,v=>v.pins.length===0);
    await close(b);
    assert.deepEqual((await open(a)).pins,original.pins);
    await close(a);
    console.log('FROST ATLAS COPY PASS distinct IDs, overwrite refused, physical handoff, same map and independent deletion');

    // Take the players along opposite directions, sampling intermediate map cells.
    for(const distance of [42,84,140]){
        await travel(a,-distance);
        await travel(b,distance);
        await sleep(2000);
    }
    const views={};
    for(const [who,label] of [[a,west],[b,east]]){
        await open(who);
        views[who]=await save(who,label);
        if(who===a){
            await guestInput(a,'atlas-wide');
            await sleep(650);
            await guestInput(a,'atlas-photo');
            await sleep(850);
            assert(fs.existsSync(path.join(profiles,a,'screenshots','atlas.png')));
        }
        await close(who);
    }
    assert.equal(views[a].id,original.id);
    assert.equal(views[b].id,copy.id);
    assert.deepEqual(labels(views[a]),[home,west].sort());
    assert.deepEqual(labels(views[b]),[east]);
    for(const [owner,other,label] of [[a,b,west],[b,a,east]]){
        const place=views[owner].pins.find(p=>p.label===label);
        assert(!known(original,place) && known(views[owner],place) && !known(views[other],place),
            'exploration not independent at '+label);
    }
    console.log('FROST ATLAS TRAVEL PASS private discoveries and markers in both directions');

    await command('frost pause',/FROST PAUSE START/);
    for(const who of names)assert(!(await inv(who)).includes(book),'book leaked into lobby');
    await command('frost resume',/FROST PAUSE END/);
    await sleep(1500);
    await compare(views);
    console.log('FROST ATLAS LOBBY PASS distinct books restored');
    for(const who of names)await logout(who);
    await stop();
    await start();
    await Promise.all(names.map(who=>launch(who)));
    await sleep(3500);
    await compare(views);
    console.log('FROST ATLAS RESTART PASS both IDs, marker lists and every terrain byte survived');
    for(const who of names)await logout(who);
};
