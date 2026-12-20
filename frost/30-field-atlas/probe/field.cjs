// Test-Winter.ps1 -Mode field. All map data comes from two stock survival inventories
// and the real client screen. No fixture writes an atlas, a packet or a map pixel.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function field({names,profiles,guestInput:input,command,tp,inv,logout,stop,start,launch}){
    assert.equal(names.length,2);
    const [a,b]=names;
    const book='luckygroundwork:field_atlas', size=394;
    // Frozen channel between snowy chestnut woods, highlands and plains in Deep Winter.
    const x=1533,z=-1135,cx=186,cz=228;
    const home=(who,dx=0,pitch=32)=>tp(who,[x+.5+dx,128,z+.5,0,pitch].join(' '));
    const cells=v=>Buffer.from(v.terrain,'base64');
    const known=(v,col,row)=>cells(v)[row*size+col]>0;
    const snapshot=who=>JSON.parse(fs.readFileSync(path.join(profiles,who,'atlas-view.json'),'utf8'));
    const inventory=async who=>(await inv(who)).split('entity data: ').at(-1);
    const cell=(who,col,row)=>input(who,'atlas-cell '+col+' '+row);
    const click=(who,button)=>input(who,'atlas-button '+button);
    const close=who=>input(who,'atlas-close');
    async function read(who,predicate=()=>true){
        const until=Date.now()+10000;
        let view;
        do {
            await input(who,'atlas-state');
            view=snapshot(who);
            if(view && predicate(view)){
                assert.equal(cells(view).length,size*size);
                return view;
            }
            await sleep(120);
        }while(Date.now()<until);
        throw Error('Atlas did not update for '+who+' ('+(view?view.pins.map(p=>p.label):'screen closed')+')');
    }
    async function open(who){
        await input(who,'atlas-open');
        return read(who);
    }
    async function mark(who,col,row,kind,label){
        await cell(who,col,row);
        await input(who,'atlas-kind '+kind);
        await input(who,'atlas-label '+Buffer.from(label).toString('hex'));
        await click(who,'save');
        return read(who,v=>v.pins.some(p=>p.x===col && p.z===row && p.label===label && p.kind===kind));
    }
    async function photo(who,name,hud=false){
        await input(who,'talisman-clean');
        await input(who,hud?'show':'hide');
        await sleep(650);
        await input(who,'trust-photo '+name);
        const filename=path.join(profiles,who,'screenshots',name+'.png');
        for(let i=0;i<30 && !fs.existsSync(filename);i++)await sleep(100);
        assert(fs.existsSync(filename),'Missing '+name);
        await input(who,'show');
    }
    function unchanged(actual,expected){
        assert.equal(actual.id,expected.id);
        assert.deepEqual(actual.pins,expected.pins);
        assert(cells(actual).equals(cells(expected)),'terrain changed in '+expected.id);
    }
    async function compare(views){
        for(const who of names){
            unchanged(await open(who),views[who]);
            await close(who);
        }
    }

    await command('gamerule doMobSpawning false');
    await command('gamerule doDaylightCycle false');
    await command('time set day',/Set the time/);
    await command('weather clear');
    await command('clear @a');
    await command('effect give @a slow_falling infinite 0 true');
    await command('effect give @a resistance infinite 4 true');
    await command('forceload add '+[x-5,z-5,x+5,z+5].join(' '));
    await sleep(2800);
    await command('fill '+[x-5,127,z-5,x+5,127,z+5].join(' ')+' spruce_planks',/Successfully filled/);
    await command('fill '+[x-5,128,z-5,x+5,133,z+5].join(' ')+' air');
    await home(a);
    await home(b,4);
    for(const id of ['book','paper','ink_sac'])
        await command('give '+a+' minecraft:'+id+' 2',new RegExp('Gave .*'+a));
    await sleep(1400);
    await input(a,'atlas-grid');
    for(const hand of ['main','off']){
        await sleep(700);
        await input(a,'atlas-result '+hand);
    }
    await sleep(500);
    const crafted=await inventory(a);
    assert.equal(crafted.split(book).length-1,2);
    assert.doesNotMatch(crafted,/FrostAtlas|minecraft:(book|paper|ink_sac)/);
    const initial=await open(a);
    assert.deepEqual(initial.pins,[]);
    assert(known(initial,cx,cz));
    await close(a);
    console.log('FIELD CRAFT PASS two clean books, first use creates a single page');

    // Only part of each corner cell lies inside the border. All four must be reachable.
    for(const [px,pz,col,row] of [[-1067,-4323,0,0],[4427,-4323,393,0],[4427,1171,393,393],[-1067,1171,0,393]]){
        assert(!known(initial,col,row));
        await tp(a,[px,245,pz,0,0].join(' '));
        await sleep(2300);
        const edge=await open(a);
        assert(known(edge,col,row),'unmapped corner '+col+','+row);
        assert.equal(edge.firstX,col===0?0:size-edge.span);
        assert.equal(edge.firstZ,row===0?0:size-edge.span);
        if(col===0 && row===0)await mark(a,col,row,4,'Зимовье');
        await close(a);
    }
    console.log('FIELD BORDER PASS all four partial edge cells and a corner marker');

    // Survey the estuary in winding passes. The dwell time spans two 10-tick samples.
    for(const [dx,dz] of [
        [-10,-7],[-6,-6],[-2,-7],[2,-7],[6,-6],[10,-5],
        [7,-2],[3,-3],[-1,-3],[-5,-2],[-9,-2],
        [-9,2],[-5,2],[-1,1],[3,1],[7,2],
        [7,6],[3,6],[-1,5],[-5,6],[-9,6],[-7,10],[-3,10],[1,9]
    ]){
        await tp(a,[x+dx*14,245,z+dz*14,0,0].join(' '));
        await sleep(dx===-10?2600:1050);
    }
    await home(a);
    await sleep(1800);
    const survey=await open(a);
    assert.equal(survey.id,initial.id);
    assert.equal(survey.span,16);
    assert.equal(survey.firstX,cx-8);
    assert.equal(survey.firstZ,cz-8);
    assert(cells(survey).filter(Boolean).length>210,'incomplete survey');
    for(const [dx,dz,kind,label] of [
        [-5,-4,1,'Сосновый стан'],[2,-5,2,'Обрыв'],[4,3,4,'Схрон'],
        [-5,3,3,'Полынья'],[-3,1,5,'Спуск'],[1,1,5,'Переправа'],[5,-1,5,'Дозор']
    ]){
        assert(known(survey,cx+dx,cz+dz),'missed survey waypoint '+label);
        await mark(a,cx+dx,cz+dz,kind,label);
    }
    await input(a,'atlas-compact');
    await sleep(350);
    await input(a,'atlas-normal');
    const original=await read(a);
    assert.equal(original.pins.length,8);
    await sleep(1900); // Let the save notification fade before the first screenshot.
    await photo(a,'field-survey');
    await input(a,'atlas-zoom');
    const near=await read(a);
    assert(near.span<survey.span);
    await photo(a,'field-near');
    let wide=near;
    for(let i=0;wide.span<size && i<10;i++){
        await input(a,'atlas-wide');
        wide=await read(a);
    }
    assert.equal(wide.span,size);
    assert.equal(wide.firstX,0);
    assert.equal(wide.firstZ,0);
    await photo(a,'field-world');
    await cell(a,cx,cz);
    const district=await read(a);
    assert.equal(district.span,16,'world overview did not reopen the district');
    unchanged(district,original);
    assert(district.firstX<=cx && cx<district.firstX+16 && district.firstZ<=cz && cz<district.firstZ+16);
    await close(a);
    console.log('FIELD CHART PASS five marker types, compact layout, zoom and full map, surveyed cells='+cells(original).filter(Boolean).length);

    // Print just the final leg of the route. Hand it over before opening the copy.
    const viewport=await open(a);
    unchanged(viewport,original);
    assert.equal(viewport.span,16);
    await click(a,'copy');
    await cell(a,cx+1,cz+1);
    await cell(a,cx+5,cz-1);
    await photo(a,'field-print');
    await click(a,'print');
    await sleep(1000);
    unchanged(await read(a),original);
    await close(a);
    const paired=await inventory(a);
    assert.equal(paired.split('FrostAtlas').length-1,2,'print did not bind the blank book');
    await input(a,'atlas-copy');
    await sleep(650);
    assert.equal(await inventory(a),paired,'overwrote a non-empty book');
    await home(a,0,-90);
    await sleep(500);
    await input(a,'atlas-drop');
    await home(a,-4);
    await home(b);
    await sleep(3200);
    for(const who of names)assert.equal((await inventory(who)).split(book).length-1,1,'one book per player');
    const sale=await open(b);
    assert.notEqual(sale.id.slice(0,6),original.id.slice(0,6),'shared book stamp');
    assert.deepEqual(sale.pins,original.pins.filter(p=>['Переправа','Дозор'].includes(p.label)));
    const expected=Buffer.alloc(size*size),source=cells(original);
    for(let row=viewport.firstZ;row<viewport.firstZ+viewport.span;row++){
        const offset=row*size+viewport.firstX;
        source.copy(expected,offset,offset,offset+viewport.span);
    }
    assert(!source.equals(expected),'nothing to crop');
    assert(cells(sale).equals(expected),'terrain leak or missing cell in sale copy');
    await photo(b,'field-received');
    await cell(b,cx+1,cz+1);
    await click(b,'erase');
    await read(b,v=>v.pins.length===1 && v.pins[0].label==='Дозор');
    await cell(b,cx+5,cz-1);
    await click(b,'erase');
    await read(b,v=>!v.pins.length);
    await close(b);
    unchanged(await open(a),original);
    await close(a);
    console.log('FIELD PRINT PASS physical handoff, exact crop, two selected waypoints, overwrite refused, independent deletion');

    await tp(b,[x+560,245,z,0,0].join(' '));
    await sleep(2500);
    await open(b);
    const east=await mark(b,cx+40,cz,5,'Восточный путь');
    assert.notEqual(east.firstX,viewport.firstX);
    await click(b,'bookmark');
    const area=await read(b);
    assert.deepEqual([area.firstX,area.firstZ,area.span],[viewport.firstX,viewport.firstZ,viewport.span]);
    console.log('FIELD BOOKMARK PASS return to printed area from the new discovery');
    await close(b);
    await home(b);
    await sleep(1800);
    const views={[a]:original,[b]:await open(b)};
    assert.equal(views[b].id,sale.id);
    assert(known(views[b],cx+40,cz) && !known(original,cx+40,cz));
    assert.deepEqual(views[b].pins.map(p=>p.label),['Восточный путь']);
    await close(b);
    unchanged(await open(a),original);
    // Pausing saves newly visited boundary chunks synchronously, including on slow disks.
    await command('frost pause',/FROST PAUSE START/,90);
    await sleep(1500);
    await input(a,'atlas-state');
    assert.equal(snapshot(a),null,'atlas stayed open in lobby');
    for(const who of names)assert(!(await inventory(who)).includes(book),'book leaked into lobby');
    await command('frost resume',/FROST PAUSE END/,90);
    await sleep(1800);
    await compare(views);
    console.log('FIELD LOBBY PASS private exploration, open screen closed, both books restored');

    for(const who of names)await logout(who);
    await stop();
    await start();
    await Promise.all(names.map(who=>launch(who)));
    await sleep(3500);
    await compare(views);
    console.log('FIELD RESTART PASS both book IDs, annotations and every terrain byte survived');

    // Two extra blanks in the disposable fixture, leaving both players' originals in place.
    for(const who of names){
        assert.doesNotMatch(await inventory(who),/Slot: -106b/);
        await command('item replace entity '+who+' weapon.offhand with '+book);
        await sleep(850);
        assert.equal((await inventory(who)).split(book).length-1,2);
        if(who===a){
            unchanged(await open(a),original);
            await click(a,'copy');
            await input(a,'atlas-check-count 0');
            await click(a,'scope');
            await click(a,'allPins');
            await input(a,'atlas-check-count '+original.pins.length);
            await click(a,'allPins');
            await input(a,'atlas-check-count 0');
            await click(a,'print');
            await sleep(900);
            await close(a);
        }else{
            await input(b,'atlas-copy');
            await sleep(900);
        }
        assert.equal((await inventory(who)).split('FrostAtlas').length-1,2);
        await input(who,'atlas-swap');
        await sleep(600);
        const duplicate=await open(who);
        assert.notEqual(duplicate.id,views[who].id);
        assert(cells(duplicate).equals(cells(views[who])),'full copy lost terrain');
        assert.deepEqual(duplicate.pins,who===a?[]:views[b].pins);
        await close(who);
        await input(who,'atlas-swap');
        await sleep(600);
    }
    await compare(views);
    console.log('FIELD FULL PASS opt-in, select and clear all, whole terrain without pins, legacy Shift-use keeps annotations');

    // M13. Discard only the two extra copies created above in this disposable world.
    function bearing(who,next,n,total,from={x:cx,z:cz}){
        return input(who,['atlas-bearing',n,total,next.x-from.x,next.z-from.z,Buffer.from(next.label).toString('hex')].join(' '));
    }
    async function guide(who,direction,screenPhoto){
        await click(who,'guide');
        if(screenPhoto)await photo(who,screenPhoto);
        await click(who,direction);
        await sleep(600);
        await input(who,'atlas-state');
        assert.equal(snapshot(who),null,'navigation left the book open');
        if(direction==='stopGuide')await input(who,'atlas-bearing off');
    }
    await home(a);
    await home(b,4);
    for(const who of names){
        await command('item replace entity '+who+' weapon.offhand with '+(who===a?book:'minecraft:air'));
    }
    await sleep(900);
    assert.equal((await inventory(a)).split('FrostAtlas').length-1,1);
    assert.equal((await inventory(b)).split(book).length-1,1);
    await input(b,'atlas-swap'); // Keep the buyer's eastern survey safe in the other hand.
    await sleep(500);
    assert.match(await inventory(b),/Slot: -106b/);

    unchanged(await open(a),original);
    await cell(a,cx-5,cz+3);
    await guide(a,'backward','field-guide');
    await bearing(a,original.pins.find(p=>p.label==='Дозор'),1,3);
    await photo(a,'field-return-hud',true);
    await open(a);
    await guide(a,'stopGuide');
    await open(a);
    await cell(a,cx-5,cz-4);
    await guide(a,'direct');
    await bearing(a,original.pins.find(p=>p.label==='Сосновый стан'),1,1);
    await input(a,'atlas-swap');
    await sleep(600);
    await input(a,'atlas-bearing off');
    await input(a,'atlas-swap');
    await sleep(650);
    await input(a,'atlas-bearing off');
    console.log('FIELD GUIDE PASS reverse route, stop, direct destination and cancellation on swap');

    const pathPins=original.pins.filter(p=>p.kind===5);
    assert.equal(pathPins.length,3);
    unchanged(await open(a),original);
    await click(a,'copy');
    await click(a,'allPins');
    await photo(a,'field-seal');
    await click(a,'seal');
    await sleep(900);
    unchanged(await read(a),original);
    await close(a);
    assert.equal((await inventory(a)).split('FrostAtlas').length-1,2);
    await home(a,0,-90);
    await sleep(500);
    await input(a,'atlas-drop');
    await home(a,4); // Behind the reader, outside the expedition HUD screenshot.
    await tp(b,[x+.5,128,z+.5,66,8].join(' '));
    await sleep(3200);
    assert.equal((await inventory(a)).split(book).length-1,1);
    assert.equal((await inventory(b)).split('FrostAtlas').length-1,2);
    const journey=await open(b);
    assert.notEqual(journey.id,original.id);
    assert.notEqual(journey.id,views[b].id);
    function stage(view,index){
        assert.equal(view.id,journey.id);
        assert.equal(view.pending,false,'unrevealed names reached the client');
        assert.deepEqual([view.stage,view.stages],index?[index,3]:[0,0]);
        assert.deepEqual(view.pins,pathPins.slice(0,index||3));
    }
    stage(journey,1);
    assert(known(journey,cx,cz));
    assert(!known(journey,cx-5,cz-4) && !known(journey,0,0),'sealed route leaked the original terrain');
    await photo(b,'field-sealed');
    await guide(b,'forward','field-expedition');
    await bearing(b,pathPins[0],1,3);
    await tp(b,[x+.5,128,z+5.25,44,32].join(' '));
    await sleep(900);
    await photo(b,'field-compass',true);
    const visit=async pin=>{
        await tp(b,[x+14*(pin.x-cx)+.5,160,z+14*(pin.z-cz)+.5,0,8].join(' '));
        await sleep(1300);
    };
    // Passing the final waypoint out of order must not open the next seal.
    await visit(pathPins[2]);
    stage(await open(b),1);
    await close(b);
    for(let i=0;i<pathPins.length;i++){
        await visit(pathPins[i]);
        if(i<2)await bearing(b,pathPins[i+1],i+2,3,pathPins[i]);
        else await input(b,'atlas-bearing off');
        const checkpoint=await open(b);
        stage(checkpoint,i===2?0:i+2);
        await close(b);
        if(i===0){
            // Restart with the last point still sealed. A book keeps its progress, the HUD is per session.
            await home(b);
            await sleep(1250);
            const saved=await open(b);
            stage(saved,2);
            await close(b);
            for(const who of names)await logout(who);
            await stop();
            await start();
            await Promise.all(names.map(who=>launch(who)));
            await sleep(3500);
            await input(b,'atlas-bearing off');
            const restored=await open(b);
            stage(restored,2);
            unchanged(restored,saved);
            await guide(b,'forward');
            await bearing(b,pathPins[1],2,3);
            console.log('FIELD MIDPOINT PASS server restart on stage 2, compass reset, last point still private');
        }
    }
    console.log('FIELD SEALED PASS physical handoff, first point only, wrong order ignored, stages 1/2/3 and unsealed');

    // The completed expedition has neither the eastern note nor the seller's old terrain.
    // At a real table import the other hand into this same page; verify both copies byte by byte.
    await home(b);
    await command('setblock '+[x+2,128,z+1].join(' ')+' minecraft:cartography_table',/Changed the block/);
    await sleep(1800);
    const finished=await open(b);
    stage(finished,0);
    assert(!known(finished,cx+40,cz));
    await click(b,'compare');
    await sleep(750);
    await click(b,'scope');
    await sleep(400);
    await click(b,'allPins');
    await photo(b,'field-compare');
    await click(b,'combine');
    const merged=await read(b,v=>v.pins.some(p=>p.label==='Восточный путь'));
    assert.equal(merged.id,journey.id);
    assert.deepEqual(merged.pins,[...pathPins,...views[b].pins]);
    const union=cells(finished),eastCells=cells(views[b]);
    for(let i=0;i<union.length;i++)if(!union[i])union[i]=eastCells[i];
    assert(cells(merged).equals(union),'merge changed known cells or missed terrain');
    await close(b);
    await input(b,'atlas-swap');
    await sleep(750);
    await compare(views);
    await input(b,'atlas-swap');
    await sleep(750);
    unchanged(await open(b),merged);
    await close(b);
    console.log('FIELD MERGE PASS eastern survey merged at cartography table, both source books still independent');
    for(const who of names)await logout(who);
};
