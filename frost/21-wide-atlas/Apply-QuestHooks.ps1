param([Parameter(Mandatory)][string]$Tree)
$ErrorActionPreference='Stop'
function Edit([string]$name,[string]$from,[string]$to,[int]$expected=1){
 $path=Join-Path $Tree "groundwork/$name.java"
 $source=[IO.File]::ReadAllText($path).Replace([string]([char]13)+[char]10,[string][char]10)
 if([regex]::Matches($source,[regex]::Escape($from)).Count -ne $expected){throw "Quest hook mismatch: $name / $from"}
 [IO.File]::WriteAllText($path,$source.Replace($from,$to.Replace([string]([char]13)+[char]10,[string][char]10)))
}
Copy-Item -LiteralPath "$PSScriptRoot/QuestBridge.java" -Destination "$Tree/groundwork/QuestBridge.java" -Force
Edit 'Integrated' '            fortune.open(level,pos,hit.tier(),hit.player(),outcome,settings.luckWarning());' @'
            fortune.open(level,pos,hit.tier(),hit.player(),outcome,settings.luckWarning());
            if(owner!=null)QuestBridge.luckyOpened.accept(owner);
'@
Edit 'Integrated' '    private boolean openShop(Player actor,net.minecraft.world.entity.Entity target) {' @'
    static boolean questMerchantTarget(net.minecraft.world.entity.Entity target){
        return target!=null&&target.getTags().contains(VENDOR);
    }
    private boolean questShopClick(Player actor,net.minecraft.world.entity.Entity target){
        if(questMerchantTarget(target)&&actor instanceof ServerPlayer p&&QuestBridge.merchantConversation.test(p,target)){
            if(target instanceof GreenMerchant merchant)merchant.greet();
            return true;
        }
        return openShop(actor,target);
    }
    static void questShop(ServerPlayer p,net.minecraft.world.entity.Entity target){
        if(current!=null)current.openShop(p,target);
    }
    private boolean openShop(Player actor,net.minecraft.world.entity.Entity target) {
'@
Edit 'CrowCounter' '        world.playSound(null,blockPosition(),SoundEvents.ITEM_PICKUP,SoundSource.NEUTRAL,.48f,.78f);' @'
        world.playSound(null,blockPosition(),SoundEvents.ITEM_PICKUP,SoundSource.NEUTRAL,.48f,.78f);
        if(amethystPayment)QuestBridge.crowTrade.accept(p);
'@
Edit 'BathHouse' '        if(!player.startRiding(seat,true)){seat.discard();return false;}' @'
        if(!player.startRiding(seat,true)){seat.discard();return false;}
        var fire=level.getBlockState(HEARTH);
        if(fire.is(Blocks.CAMPFIRE)&&fire.getValue(CampfireBlock.LIT))QuestBridge.bathSat.accept(player);
'@
Edit 'FishingPier' '    private static boolean hole(BlockPos p){' @'
    static boolean questHole(BlockPos p){
        return p.getY()>=61&&p.getY()<=63&&hole(new BlockPos(p.getX(),62,p.getZ()));
    }
    private static boolean hole(BlockPos p){
'@
Edit 'FishingPier' '        p.displayClientMessage(Component.literal("\u041c\u043e\u0440\u0436:' @'
        questGreeting(p);
    }
    static void questGreeting(ServerPlayer p){
        p.displayClientMessage(Component.literal("\u041c\u043e\u0440\u0436:
'@
Edit 'BeaverMine' ' BeaverMine(){' @'
 private static BeaverMine questMine;
 BeaverMine(){
  questMine=this;
'@
Edit 'BeaverMine' ' private void talk(PlayerInteractEvent.EntityInteract e){' @'
 static int questEntrance(ServerPlayer p){
  if(!here(p.serverLevel()))return -1;
  double z=p.getZ()-Z,y=p.getY()-Y;
  if(z<0.7||z>4.5||y<-1||y>2.5)return -1;
  for(int r=0;r<LANES.length;r++)if(Math.abs(p.getX()-(X+LANES[r]+.5))<=1.5)return r;
  return -1;
 }
 static void questChoose(ServerPlayer player,BeaverMiner miner){
  if(questMine!=null&&questMine.ready&&here(player.serverLevel()))questMine.openChoices(player,miner);
 }
 private void talk(PlayerInteractEvent.EntityInteract e){
'@
Edit 'BeaverMine' '  if(e.getHand()!=InteractionHand.MAIN_HAND)return;' @'
  if(e.getHand()!=InteractionHand.MAIN_HAND)return;
  openChoices(player,miner);
 }
 private void openChoices(ServerPlayer player,BeaverMiner miner){
'@

Edit 'Integrated' 'openShop(event.getEntity(),event.getTarget())' 'questShopClick(event.getEntity(),event.getTarget())' 2
