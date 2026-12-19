    // A confirmed player disconnects. Their choice remains private and immutable.
    const returning=early[1];
    await logout(returning);
    await sleep(900);
    assert.match(await status(),/vote.*paused=true/);
    // The operator status reports the survival clock (always paused in the halls).
    // Only the guest view reports the state of this vote.
    let halted;
    for(let i=0;i<20;i++){
        await guestInput(last,'trust-state');
        halted=JSON.parse(fs.readFileSync(path.join(profiles,last,'trust-view.json'),'utf8'));
        if(halted && halted.paused)break;
        await sleep(220);
    }
    assert.equal(halted.paused,true);
    assert.equal(halted.outcome,0);
    await launch(returning);
    await sleep(1300);
    const sealed=await phase(returning,1,votes[1]);
    assert.equal(sealed.title,pair.get(returning));
    assert.equal(sealed.outcome,0);
    assert.equal(sealed.paused,false);
    assert.equal((await phase(last,0,2)).outcome,0);
    console.log('K17 reconnect PASS original pair and sealed vote, no early result');
    await command('tick query');
