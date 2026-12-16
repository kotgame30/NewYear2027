param([Parameter(Mandatory)][string]$Tree)
$ErrorActionPreference='Stop'
function Set-TrustHook($file,$from,$to){
    $path="$Tree/groundwork/$file"
    $text=[IO.File]::ReadAllText($path)
    if($text.IndexOf($from) -lt 0 -or $text.IndexOf($from) -ne $text.LastIndexOf($from)){
        throw "Stage 22 mismatch in $file at $from"
    }
    [IO.File]::WriteAllText($path,$text.Replace($from,$to))
}
Copy-Item -Path "$PSScriptRoot/groundwork/*" -Destination "$Tree/groundwork" -Recurse -Force
Set-TrustHook 'neoforge.mods.toml' 'version="0.9.1"' 'version="0.9.3-trust.1"'
Set-TrustHook 'luckygroundwork.mixins.json' '"WorldFreezeMixin"' '"WorldFreezeMixin", "TrustNoticeMixin", "DeathNoticeMixin"'
Set-TrustHook 'Integrated.java' 'var debug = server.overworld().getGameRules()' @'
server.overworld().getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false,server);
            var debug = server.overworld().getGameRules()
'@
Set-TrustHook 'WinterStats.java' 'if (show) mod.server.getPlayerList().broadcastSystemMessage(text,false);' '// Organizer summary stays in the server console.'
Set-TrustHook 'Integrated.java' 'public static boolean freezes(Level level) {' @'
public static boolean privateAwards() { return operational(); }
    public static boolean freezes(Level level) {
'@
Set-TrustHook 'Groundwork.java' 'TalismanMenu.register(modBus);' 'TalismanMenu.register(modBus); TrustMenu.register(modBus);'
# AtlasMod issues the northern atlas before the lodge takes its snapshot.
Set-TrustHook 'Integrated.java' 'bus.addListener(this::join);' 'bus.addListener(EventPriority.LOWEST,this::join);'
Set-TrustHook 'Integrated.java' 'arena.start(freshWorld);' 'arena.start(freshWorld); arena.trust.load();'
Set-TrustHook 'Arena.java' 'Arena(Integrated mod) { this.mod=mod; }' @'
final TrustCampaign trust;
    Arena(Integrated mod) { this.mod=mod; trust=new TrustCampaign(mod,this); }
    boolean inLodge(){return paused;}
    void leaveLodge() throws IOException {
        endState(null);
        paused=false;
        readyGuests.clear();
    }
    void reschedule(){schedule();}
'@
Set-TrustHook 'Arena.java' 'return running || paused;' 'return running || paused || trust.frozen();'
Set-TrustHook 'Arena.java' 'if (active() || announcement>0' 'if (trust.playing() || active() || announcement>0'
Set-TrustHook 'Arena.java' 'void tick() {' @'
void tick() {
        boolean intro=trust.playing();
        trust.tick();
        if(intro)return;
'@
foreach($name in 'pause','resume'){
    Set-TrustHook 'Arena.java' "private int $name() {" "private int $name() { if(trust.playing())return 0;"
}
Set-TrustHook 'Arena.java' 'boolean join(ServerPlayer p) {' @'
boolean join(ServerPlayer p) {
        if(trust.playing()){
            try {return trust.join(p);}
            catch(Exception e){mod.fail(e);return false;}
        }
'@
Set-TrustHook 'Arena.java' 'void leave(ServerPlayer p) {' 'void leave(ServerPlayer p) { trust.leave(p);'
Set-TrustHook 'Arena.java' 'void shutdown() {' 'void shutdown() { try{trust.checkpoint();}catch(IOException e){Integrated.error("Trust checkpoint",e);}'
Set-TrustHook 'Arena.java' 'if (active() || event.getEntity().level()==arena)' @'
if (trust.protectedNow() && event.getSource().getEntity() instanceof ServerPlayer source
                && event.getEntity() instanceof ServerPlayer target && source!=target) {
            event.setCanceled(true);
            return;
        }
        if (active() || event.getEntity().level()==arena)
'@
foreach($signature in 'void prepareGuest','boolean alreadyRestored','void restore'){
    Set-TrustHook 'Arena.java' "private $signature(" "$signature("
}
