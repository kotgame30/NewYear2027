// Run only through the disposable two-client loopback fixture in test.cjs.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function atlas({names,profiles,guestInput,command,tp,inv,logout,stop,start,launch}){
    assert.equal(names.length,2);
    const [a,b]=names;
    const book='luckygroundwork:field_atlas';
    const home='Приют',west='Рудник',east='Перевал',secret='Подвал';
    const x=1729,z=-1569;
    const travel=(who,dx)=>tp(who,[x+.5+dx,145,z+.5,0,-90].join(' '));
    const known=(view,pin)=>{
        const bytes=Buffer.from(view.terrain,'base64');
        return bytes[pin.z*Math.sqrt(bytes.length)+pin.x]!==0;
    };
    const labels=view=>view.pins.map(p=>p.label).sort();

    async function read(who,expected=()=>true){
        const until=Date.now()+10000;
        let view;
        do {
            await guestInput(who,'atlas-state');
            view=JSON.parse(fs.readFileSync(path.join(profiles,who,'atlas-view.json'),'utf8'));
            if(view && expected(view)){
                const terrain=Buffer.from(view.terrain,'base64');
                assert([128*128,394*394].includes(terrain.length));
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
    for(const id of ['book','paper','ink_sac'])
        await command('give '+a+' minecraft:'+id+' 2',new RegExp('Gave .*'+a));
    await sleep(2000);
    await guestInput(a,'atlas-grid');
    for(const hand of ['main','off']){
        await sleep(700); // The server updates the crafting result after every craft.
        await guestInput(a,'atlas-result '+hand);
    }
    await sleep(500);
    const crafted=await inv(a);
    assert.equal(crafted.split(book).length-1,2,'two crafted field atlases');
    assert.doesNotMatch(crafted,/FrostAtlas|minecraft:(book|paper|ink_sac)/);
    console.log('FROST ATLAS CRAFT PASS client recipe and two blank books from the 2x2 grid');
    assert.deepEqual((await open(a)).pins,[]);
    const publicPage=await save(a,home);
    assert.deepEqual(labels(publicPage),[home]);
    assert(known(publicPage,publicPage.pins[0]));
    await guestInput(a,'atlas-spot');
    await guestInput(a,'atlas-kind 4');
    await save(a,'界'.repeat(22));
    await guestInput(a,'atlas-compact');
    await sleep(600);
    await guestInput(a,'atlas-normal');
    const original=await save(a,secret);
    assert.deepEqual(labels(original),[home,secret].sort());
    await close(a);

    assert.equal((await inv(a)).split('FrostAtlas').length-1,1,'offhand atlas must still be blank');
    await sleep(500);
    await guestInput(a,'atlas-copy');
    await sleep(600);
    const paired=(await inv(a)).split('entity data: ').at(-1);
    assert.equal(paired.split('FrostAtlas').length-1,2,'two bound books expected');
    await guestInput(a,'atlas-copy');
    await sleep(500);
    assert.equal((await inv(a)).split('entity data: ').at(-1),paired,'wrote over a non-empty book');
    // The seller first removes a private note from the sale copy via the regular map UI.
    await guestInput(a,'atlas-swap');
    await sleep(500);
    const sale=await open(a);
    assert.notEqual(sale.id.slice(0,6),original.id.slice(0,6));
    assert.deepEqual(sale.pins,original.pins);
    assert.equal(sale.terrain,original.terrain);
    await guestInput(a,'atlas-spot');
    await guestInput(a,'atlas-erase');
    await read(a,v=>v.pins.length===1 && labels(v)[0]===home);
    await close(a);
    await guestInput(a,'atlas-swap');
    await sleep(500);
    unchanged(await open(a),original);
    await close(a);
    console.log('FROST ATLAS REDACT PASS compact GUI, rename, separate stamps and private note removed before sale');
    // Drop the offhand stack vertically. Move the receiver to the origin before pickup.
    await guestInput(a,'atlas-drop');
    await travel(a,-4);
    await travel(b,0);
    await sleep(3200);
    for(const who of names)assert.equal((await inv(who)).split(book).length-1,1,'one book per player');
    const copy=await open(b);
    assert.notEqual(copy.id,original.id,'shared book identity');
    assert.equal(copy.id,sale.id);
    assert.deepEqual(copy.pins,publicPage.pins);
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
        if(distance===84){
            await open(a);
            await guestInput(a,'atlas-kind 3');
            await guestInput(a,'atlas-spot');
            const middle=await save(a,'Ключ');
            assert.equal(middle.pins.find(pin=>pin.label==='Ключ').kind,3);
            await close(a);
        }
    }
    const views={};
    for(const [who,label] of [[a,west],[b,east]]){
        await open(who);
        await guestInput(who,who===a?'atlas-kind 4':'atlas-kind 5');
        views[who]=await save(who,label);
        if(who===a){
            await sleep(2000);
            await guestInput(a,'atlas-near');
            await sleep(650);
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
    assert.deepEqual(labels(views[a]),[home,secret,west,'Ключ'].sort());
    assert.deepEqual(labels(views[b]),[east]);
    for(const [owner,other,label] of [[a,b,west],[b,a,east]]){
        const place=views[owner].pins.find(p=>p.label===label);
        assert(!known(original,place) && known(views[owner],place) && !known(views[other],place),
            'exploration not independent at '+label);
    }
    console.log('FROST ATLAS TRAVEL PASS private discoveries and markers in both directions');

    await open(a);
    await command('frost pause',/FROST PAUSE START/);
    await sleep(1200);
    await guestInput(a,'atlas-state');
    assert.equal(JSON.parse(fs.readFileSync(path.join(profiles,a,'atlas-view.json'),'utf8')),null,'atlas stayed open in lobby');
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
    // A real drop in the disposable world. Keep B's original copy away from the active slot.
    await guestInput(b,'atlas-swap');
    await sleep(550);
    assert.match(await inv(b),/Slot: -106b/);
    await command('gamerule keepInventory false');
    await command('gamerule doImmediateRespawn true');
    await command('kill '+a,/Killed LuckyLocal1/);
    await sleep(1800);
    assert(!(await inv(a)).includes(book),'owner retained a book on death');
    const dropped='@e[type=minecraft:item,nbt={Item:{id:"'+book+'"}},limit=1]';
    await command('execute as '+dropped+' at @s run tp '+b+' ~ ~ ~',/Teleported LuckyLocal2/);
    await sleep(2200);
    assert.equal((await inv(b)).split(book).length-1,2,'other player could not pick up lost book');
    const looted=await open(b);
    assert.equal(looted.id,views[a].id);
    assert.deepEqual(looted.pins,views[a].pins);
    await close(b);
    await travel(b,140);
    await sleep(1500);
    await guestInput(b,'atlas-swap');
    await sleep(650);
    unchanged(await open(b),views[b]);
    await close(b);
    console.log('FROST ATLAS LOSS PASS real drop, new holder reads markers, spare copy did not record the trip');
    for(const who of names)await logout(who);
};
