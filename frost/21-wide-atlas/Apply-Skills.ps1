param([Parameter(Mandatory)][string]$Tree)
$ErrorActionPreference='Stop'
function Edit($file,$from,$to){
 $f="$Tree/groundwork/$file";$s=[IO.File]::ReadAllText($f)
 if(!$s.Contains($from)){throw "Skills source mismatch: $file / $from"}
 [IO.File]::WriteAllText($f,$s.Replace($from,$to))
}
Edit 'Pacts.java' '    private ServerPlayer member' @'
    boolean skillPaired(ServerPlayer a, ServerPlayer b) {
        if(!eligible(a)||!eligible(b)||a==b)return false;
        var tag=find(mod.store.view(),a.getUUID());
        return tag!=null&&(b.getStringUUID().equals(tag.getString("a"))||b.getStringUUID().equals(tag.getString("b")));
    }
    private ServerPlayer member
'@
Edit 'Integrated.java' '    static boolean operational()' @'
    static boolean skillPaired(ServerPlayer a,ServerPlayer b) {
        return current!=null&&current.ready()&&current.pacts.skillPaired(a,b);
    }
    static boolean operational()
'@
Edit 'Integrated.java' '            history.putInt(outcome.id(),' @'
            var owner=server.getPlayerList().getPlayer(hit.player());
            int luck=SkillBridge.value(owner,15);
            if(luck>0 && level.random.nextInt(100)<luck)
                outcome=settings.outcomes().skillReroll(outcome,hit.tier(),fresh,level.canSeeSky(pos),history::getInt,level.random::nextInt);
            history.putInt(outcome.id(),
'@
Edit 'LuckyTable.java' '    Row pick(' @'
    Row skillReroll(Row original,int tier,boolean wild,boolean sky,ToIntFunction<String> used,IntUnaryOperator random){
        if(!Set.of("echo","frost","steps","choir").contains(original.id()))return original;
        int n=0;
        for(var r:rows)if(safeForSkill(r))n+=r.weight(tier,wild,sky,used);
        if(n<=0)return original;
        int pick=random.applyAsInt(n);
        for(var r:rows)if(safeForSkill(r)){
            pick-=r.weight(tier,wild,sky,used);if(pick<0)return r;
        }
        return original;
    }
    private static boolean safeForSkill(Row row){
        return row.effect()==Effect.NONE && (row.id().equals("cache")||row.id().equals("feast"));
    }
    Row pick(
'@

Edit 'Integrated.java' '    static boolean operational()' @'
    static int skillLuckyPoints(ServerPlayer p){
        if(p==null||current==null||!current.ready())return 0;
        return current.store.view().getCompound("skillLuckyPoints").getInt(p.getStringUUID());
    }
    static boolean operational()
'@
Edit 'Integrated.java' '            fortune.open(level,pos,hit.tier(),hit.player(),outcome,settings.luckWarning());' @'
            if(skillPoint && owner!=null)SkillBridge.luckyAwarded.accept(owner);
            fortune.open(level,pos,hit.tier(),hit.player(),outcome,settings.luckWarning());
'@
Edit 'Integrated.java' '            var progress=pacts.opened(next,hit.player());' @'
            // Only confirmed, first-time server-registered block openings reach this transaction.
            boolean skillPoint=SkillBridge.rollPoint();
            if(skillPoint){
                var points=SurvivalStore.child(next,"skillLuckyPoints");
                String playerId=hit.player().toString();
                points.putInt(playerId,points.getInt(playerId)+1);
            }
            var progress=pacts.opened(next,hit.player());
'@
