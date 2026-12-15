param([Parameter(Mandatory)][string]$Tree)
$ErrorActionPreference='Stop'
function Edit($file,$from,$to){
 $f="$Tree/groundwork/$file"
 $s=[IO.File]::ReadAllText($f)
 if(!$s.Contains($from)){throw "Stage 21 mismatch: $file / $from"}
 [IO.File]::WriteAllText($f,$s.Replace($from,$to))
}
Copy-Item "$PSScriptRoot/groundwork/*.java" "$Tree/groundwork" -Force
Edit 'Groundwork.java' 'level.getWorldBorder().getSize()==BORDER' 'ExpandedLuck.accepts(level)'
Edit 'Integrated.java' 'private boolean failed;' 'private boolean failed; private ExpandedLuck expanded;'
Edit 'Integrated.java' 'server.overworld().getWorldBorder().getSize() != 1700' '!ExpandedLuck.accepts(server.overworld())'
Edit 'Integrated.java' 'wild.load();' ('wild.load();'+[char]10+'            if(ExpandedLuck.ENABLED){ExpandedLuck.resize(server.overworld());expanded=new ExpandedLuck(server.overworld(),sites,root);}')
Edit 'Integrated.java' 'arena.level().getWorldBorder().setCenter(0,0);' 'arena.level().getWorldBorder().setCenter(0,0); if(expanded!=null)arena.level().getWorldBorder().setSize(1700);'
Edit 'Integrated.java' 'if (end!=null) end.getWorldBorder().setCenter(0,0);' 'if (end!=null){end.getWorldBorder().setCenter(0,0);if(expanded!=null)end.getWorldBorder().setSize(1700);}'
Edit 'Integrated.java' 'if(crowTowerPending&&!arena.active()){' 'if(expanded!=null&&!arena.active()) expanded.tick(); if(crowTowerPending&&!arena.active()){'
Edit 'FishingPier.java' 'level.getWorldBorder().getSize()!=1700' '!ExpandedLuck.accepts(level)'
Edit 'BeaverMine.java' 'l.getWorldBorder().getSize()!=1700' '!ExpandedLuck.accepts(l)'
Edit 'Talisman.java' '!(item instanceof Mockingbird)' '!(item instanceof Mockingbird) && !AtlasSealBridge.northernBook(stack)'
Edit 'neoforge.mods.toml' 'version="0.9.0"' 'version="0.9.1"'

# GeckoLib's DefaultedEntityGeoModel resolves entity animations below animations/entity.
$anim="$Tree/groundwork/assets/luckygroundwork/animations"
if(!(Test-Path "$anim/walrus_fisherman.animation.json")){throw 'Walrus animation missing'}
Copy-Item "$anim/walrus_fisherman.animation.json" "$anim/entity/walrus_fisherman.animation.json" -Force
& "$PSScriptRoot/Apply-Skills.ps1" -Tree $Tree
& "$PSScriptRoot/Apply-QuestHooks.ps1" -Tree $Tree

& "$PSScriptRoot/Apply-ServerAudit.ps1" -Tree $Tree
