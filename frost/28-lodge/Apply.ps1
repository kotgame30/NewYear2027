param([Parameter(Mandatory)][string]$Tree)
$ErrorActionPreference='Stop'
$root=Join-Path $Tree 'groundwork'
function Update-PartySource([string]$name, [string]$old, [string]$new) {
    $file=Join-Path $root "$name.java"
    $text=[IO.File]::ReadAllText($file)
    if($text.IndexOf($old) -lt 0 -or $text.IndexOf($old) -ne $text.LastIndexOf($old)){throw "Unexpected 0.9.7 base in $name, looking for $old"}
    [IO.File]::WriteAllText($file,$text.Replace($old,$new))
}
Copy-Item -LiteralPath "$PSScriptRoot/LodgeParty.java" -Destination $root
# Command registration precedes ServerStartedEvent, so the launch flag selects the tree.
Update-PartySource Integrated 'var manifest = root.resolve("lucky-sites.tsv");' @'
try { LodgeParty.validate(root,server.getServerDirectory()); }
        catch (IOException mismatch) { fail(mismatch); return; }
        var manifest = root.resolve("lucky-sites.tsv");
'@
Update-PartySource Integrated 'store = new SurvivalStore(server);' @'
store = new SurvivalStore(server);
            if (arena.party==null && store.view().getBoolean("lodgeParty"))
                throw new IOException("Lodge save in campaign");
'@
Update-PartySource Integrated 'if (ready() && event.getEntity() instanceof ServerPlayer p && arena.join(p)) {' @'
if (ready() && event.getEntity() instanceof ServerPlayer p) {
            if (!arena.join(p)) {
                if (!p.hasDisconnected()) syncBorder(p);
                return;
            }
'@
Update-PartySource SkillBridge 'return Integrated.freezes(p.level());' 'return LodgeParty.ENABLED || Integrated.freezes(p.level());'
Update-PartySource Integrated 'arena.start(freshWorld); arena.trust.load();' 'arena.start(freshWorld); if(arena.party==null) arena.trust.load();'
Update-PartySource Integrated 'private void respawned(PlayerEvent.PlayerRespawnEvent event) {' @'
private void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (ready() && arena.party!=null && event.getEntity() instanceof ServerPlayer p) arena.party.arrive(p);
'@
Update-PartySource TrustCampaign 'private void commands(RegisterCommandsEvent e){' 'private void commands(RegisterCommandsEvent e){ if (arena.party!=null) return;'
Update-PartySource Arena 'final TrustCampaign trust;' @'
final TrustCampaign trust;
    final LodgeParty party;
    void startPartyRace(List<ServerPlayer> group) throws IOException {
        course(group.size());
        running=true;
        started=now();
        crossed.clear();
        withdrew.clear();
        int lane=0;
        for(var p:group) {
            prepareGuest(p);
            if(!p.teleportTo(arena,lane++*3+1.5,FLOOR+1,1.5,Set.of(),0,0))
                throw new IOException("Unable to reach the ice");
            p.resetFallDistance();
            p.sendSystemMessage(Component.literal("Старт! Через голубую черту к золотому финишу. Выйти — /race leave."));
        }
    }
    void endPartyRace() { running=false; crossed.clear(); withdrew.clear(); }
'@
Update-PartySource Arena 'this.mod=mod; trust=' 'this.mod=mod; party=LodgeParty.ENABLED ? new LodgeParty(mod,this) : null; trust='
Update-PartySource Arena 'return running || paused || trust.frozen();' 'return party!=null || running || paused || trust.frozen();'
Update-PartySource Arena 'WinterLodge.build(arena);' 'WinterLodge.build(arena); if (party!=null) {party.open();return;}'
Update-PartySource Arena 'void commands(RegisterCommandsEvent event) {' 'void commands(RegisterCommandsEvent event) { if(party!=null){party.commands(event);return;}'
Update-PartySource Arena 'void tick() {' 'void tick() { if(party!=null){party.tick(running);return;}'
Update-PartySource Arena 'if (!pending(player)) throw new IOException("Missing guest snapshot");' 'if (party==null && !pending(player)) throw new IOException("Missing guest snapshot");'
Update-PartySource Arena 'private void score()' 'void score()'
Update-PartySource Arena 'p.level()==arena && pending(p)' 'p.level()==arena && (party==null ? pending(p) : p.isAlive() && !p.hasDisconnected() && party.participating(p))'
Update-PartySource Arena 'private void finish(ServerPlayer winner,String message) {' 'private void finish(ServerPlayer winner,String message) { if(party!=null){party.finish(winner,message);return;}'
Update-PartySource Arena 'boolean join(ServerPlayer p) {' 'boolean join(ServerPlayer p) { if(party!=null){party.arrive(p);return false;}'
Update-PartySource Arena 'void leave(ServerPlayer p) {' 'void leave(ServerPlayer p) { if(party!=null){party.leave(p);return;}'
Update-PartySource Arena 'void shutdown() {' 'void shutdown() { if (party!=null) return;'

# Use ticks of the survival world, which do not advance in the lodge. Persist only active locks.
Update-PartySource Arena '    private long now()' @'
    private long survivalTick() { return mod.server.overworld().getGameTime(); }
    void saveCombat(CompoundTag journal) {
        long now=survivalTick(), limit=mod.settings.combatDelay()*20L;
        var active=new CompoundTag();
        combat.forEach((id,hit)->{
            if(hit<=now && now-hit<limit)active.putLong(id.toString(),hit);
        });
        if(active.isEmpty())journal.remove("lastCombat");
        else journal.put("lastCombat",active);
    }
    private void loadCombat(){
        combat.clear();
        var last=mod.store.view().getCompound("lastCombat");
        for(String key:last.getAllKeys()){
            long hit=last.getLong(key);
            if(hit>=0 && hit<=survivalTick() && survivalTick()-hit<mod.settings.combatDelay()*20L)
                combat.put(UUID.fromString(key),hit);
        }
    }
    private long now()
'@
Update-PartySource Arena 'if (party!=null) {party.open();return;}' 'if (party!=null) {party.open();return;} loadCombat();'
Update-PartySource Arena 'combat.put(a.getUUID(),now());' 'combat.put(a.getUUID(),survivalTick());'
Update-PartySource Arena 'combat.put(b.getUUID(),now());' 'combat.put(b.getUUID(),survivalTick());'
Update-PartySource Arena 'mod.settings.combatDelay()*20L>now()' 'mod.settings.combatDelay()*20L>survivalTick()'
Update-PartySource Arena 'chat("Забег отложен. Нужны готовые игроки вне боя.");' 'System.out.println("FROST SPRINT DEFERRED"); chat("Забег отложен. Нужны готовые игроки вне боя.");'
Update-PartySource Integrated 'if (ready()) winter.save();' 'if (ready() && arena.party==null) winter.saveOnStop();'
Update-PartySource WinterEvents 'void save() { commit(mod.store.edit()); }' @'
void save() { commit(mod.store.edit()); }
    void saveOnStop() {
        var next=mod.store.edit();
        mod.wild.saveClock(next);
        mod.arena.saveCombat(next);
        commit(next);
    }
'@
Update-PartySource WildLuck 'remaining=interval();' @'
var record=mod.store.view();
        int period=interval(), saved=record.getInt("wildClockTicks");
        remaining=record.getInt("wildClockPeriod")==period && saved>0 && saved<=period ? saved : period;
'@
Update-PartySource WildLuck '    private int interval()' @'
    void saveClock(net.minecraft.nbt.CompoundTag record) {
        record.putInt("wildClockPeriod",interval());
        record.putInt("wildClockTicks",remaining);
    }

    private int interval()
'@
$method=[IO.File]::ReadAllText("$PSScriptRoot/Return.java.txt")
Update-PartySource Arena '    void restore(ServerPlayer p)' ($method+"`n    void restore(ServerPlayer p)")
Update-PartySource Arena '            p.load(record.getCompound("snapshot"));' ('            var home=returnPoint(destination,record);' + "`n" + '            p.load(record.getCompound("snapshot"));')
Update-PartySource Arena 'p.teleportTo(destination,record.getDouble("x"),record.getDouble("y"),record.getDouble("z"),' 'p.teleportTo(destination,home.x,home.y,home.z,'
