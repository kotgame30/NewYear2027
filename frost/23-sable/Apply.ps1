param([Parameter(Mandatory)][string]$Tree,[Parameter(Mandatory)][string]$BackpackJar)
$ErrorActionPreference='Stop'
function Edit($name,$old,$replacement){
 $file="$Tree/groundwork/$name";$t=[IO.File]::ReadAllText($file)
 if([regex]::Matches($t,[regex]::Escape($old)).Count-ne 1){throw "Sable hook mismatch: $name ($old)"}
 [IO.File]::WriteAllText($file,$t.Replace($old,$replacement))
}
Copy-Item "$PSScriptRoot/groundwork/*" "$Tree/groundwork" -Recurse -Force
Edit 'Groundwork.java' 'TalismanMenu.register(modBus); TrustMenu.register(modBus);' 'TalismanMenu.register(modBus); TrustMenu.register(modBus); SableTailor.register(modBus); modBus.addListener(SableGate::pack); new SableWorkshop();'
Edit 'NpcBuildGuard.java' 'BANYA, CROW, WALRUS' 'BANYA, CROW, WALRUS, SABLE'
Edit 'NpcBuildGuard.java' 'case WALRUS ->' ('case SABLE -> SableWorkshop.contains(p);'+[char]10+'   case WALRUS ->')
Edit 'NpcBuildGuard.java' '  NeoForge.EVENT_BUS.addListener(this::use);' @'
  NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,this::guardBackpack);
  NeoForge.EVENT_BUS.addListener(this::use);
'@
Edit 'NpcBuildGuard.java' ' private void use(PlayerInteractEvent.RightClickBlock e){' @'
 private void guardBackpack(PlayerInteractEvent.RightClickBlock e){
  if(!(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer player))return;
  var item=e.getItemStack().getItem();
  if(!(item instanceof BlockItem)||!net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("travelersbackpack"))return;
  if(e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&!player.isCrouching())return;
  // Resolve the actual place coordinate before the mod runs its custom place() and consumes the stack.
  var use=new net.minecraft.world.item.context.UseOnContext(player,e.getHand(),e.getHitVec());
  var target=new net.minecraft.world.item.context.BlockPlaceContext(use).getClickedPos();
  var s=site(e.getLevel(),target);
  if(s==null)return;
  e.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
  e.setCanceled(true);
  int slot=e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND?player.getInventory().selected:net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND;
  player.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(-2,0,slot,e.getItemStack().copy()));
  player.displayClientMessage(net.minecraft.network.chat.Component.literal("Здесь нельзя поставить рюкзак. Он остался у тебя."),true);
  trace(s,"backpack-place-blocked",target);
 }
 private void use(PlayerInteractEvent.RightClickBlock e){
'@
$modsPath="$Tree/groundwork/neoforge.mods.toml"
[IO.File]::WriteAllText($modsPath,[IO.File]::ReadAllText($modsPath).Replace('version="0.9.3-trust.1"','version="0.9.6-opening.1"'))
Add-Content -LiteralPath $modsPath -Encoding utf8 -Value @'
[[dependencies.luckygroundwork]]
modId="travelersbackpack"
type="required"
versionRange="[10.1.41]"
ordering="AFTER"
side="BOTH"
'@
if((Get-FileHash $BackpackJar -Algorithm SHA512).Hash -ine '3ccd52fd53286ef109fec63b246a4031ad71e830d2ac112a339b50fb087cebe991dd8a7662a2cf2cca82098627c0d0b17fcf33765dd3b88bde3211ee7f078ec0'){throw 'Unpinned Traveler Backpack JAR'}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$pack="$Tree/groundwork/data/frost_sable_gate"
New-Item $pack -ItemType Directory -Force | Out-Null
[IO.File]::WriteAllText("$pack/pack.mcmeta",'{"pack":{"pack_format":48,"description":"FROST WAR Sable Workshop rules"}}')
$jar=[IO.Compression.ZipFile]::OpenRead($BackpackJar)
try{
 foreach($entry in $jar.Entries){
  if($entry.FullName -notmatch '^data/travelersbackpack/(recipe|loot_modifiers)/[a-z0-9_/.]+\.json$'){continue}
  $to="$pack/$($entry.FullName)"
  New-Item (Split-Path $to) -ItemType Directory -Force | Out-Null
  $reader=[IO.StreamReader]::new($entry.Open());try{$data=$reader.ReadToEnd()|ConvertFrom-Json -AsHashtable}finally{$reader.Dispose()}
  if($entry.FullName -match '/recipe/'){
   $data['neoforge:conditions']=@(@{type='neoforge:false'})
  }else{
   if($data['type'] -ne 'travelersbackpack:add_item'){continue}
   $data['conditions']=@([ordered]@{chance=0.0;condition='minecraft:random_chance'})
  }
  [IO.File]::WriteAllText($to,($data|ConvertTo-Json -Depth 30 -Compress))
 }
}finally{$jar.Dispose()}
