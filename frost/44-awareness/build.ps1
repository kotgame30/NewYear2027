param([string]$Lab="$PSScriptRoot/../../../EyeLab",[string]$Classpath="$PSScriptRoot/../../../CombatLab/test/classpath.txt")
$ErrorActionPreference="Stop"
if(!$PSBoundParameters.ContainsKey("Classpath")){
 & "$PSScriptRoot/points.ps1" -Lab $Lab -Base "$PSScriptRoot/../../../EyeLab/Points/base/FrostNorthernAtlas.jar"
 return
}
$classes="$Lab/classes"
# Avoid packaging stale cards if the caller reuses an R5 build directory.
if(Test-Path -LiteralPath $classes){$classes=Join-Path $Lab ('classes-'+[Guid]::NewGuid().ToString('N'))}
New-Item -ItemType Directory -Force "$classes/META-INF","$classes/assets/frosteye/sounds"|Out-Null
& javac -proc:none --release 21 -encoding UTF-8 "@$Classpath" -d $classes (Get-ChildItem "$PSScriptRoot/src" -Recurse -Filter *.java).FullName
if($LASTEXITCODE){throw "compile"}
'modLoader="javafml"
loaderVersion="[4,)"
license="All Rights Reserved"
[[mods]]
modId="frosteye"
version="1.0.0"
displayName="Frost War · Awareness"
[[mixins]]
config="frosteye.mixins.json"
[[dependencies.frosteye]]
modId="frosttracks"
type="required"
versionRange="[1.1.0,)"
ordering="AFTER"
side="BOTH"
[[dependencies.frosteye]]
modId="frostwar"
type="required"
versionRange="[0.2.0,)"
ordering="NONE"
side="BOTH"
[[dependencies.frosteye]]
modId="tacz"
type="required"
versionRange="[1.2.0-hotfix2]"
ordering="AFTER"
side="BOTH"
[[dependencies.frosteye]]
modId="playeranimator"
type="required"
versionRange="[2.0.4,3)"
ordering="NONE"
side="CLIENT"'|Set-Content "$classes/META-INF/neoforge.mods.toml" -Encoding utf8
'{"required":true,"minVersion":"0.8","package":"fw.aware.mixin","compatibilityLevel":"JAVA_21","client":["BackpackKey","VeilBody","VeilHand","StepMotion","StepPose","ThrowLayer","MarkOutline","LungeTarget","BladeLayer","PourLayer","BottleSpin","TrailPackScreen","TrailCellPos","TrailPrice","GunAimLocal","GunKick","GunMotion","GunFoley","GunGrip","GunComparison","GunReadout","ArrowStreak","ArrowInFlight"],"mixins":["BowAccess","GunAiming","GunReloadClock","GunReloadRemaining","GunSwap","GunSpread","GunFlight","Post","Rooftop","Dog","Stage","Garden","Forest","Den","FrostDisk","Range","SmokeSight","ShadowSwing","LungeHand","ForgeEdge","CausticPace","TrailFood","TrailPotion","TrailSnow","FoundGear","FallenGear","FittedLayer","MoonBuffer","TrailRoots","TrailPack","PackUnload","InterruptCast","SpellDelay","CampMeal","MedicTrade"],"injectors":{"defaultRequire":1}}'|Set-Content "$classes/frosteye.mixins.json" -Encoding utf8
'{"detected":{"sounds":["frosteye:detected"]},"atlas_click":{"sounds":["frosteye:atlas_click"]},"atlas_learn":{"sounds":["frosteye:atlas_learn"]},"atlas_slot":{"sounds":["frosteye:atlas_slot"]},"atlas_discovery":{"sounds":["frosteye:atlas_discovery"]},"atlas_branch":{"sounds":["frosteye:atlas_branch"]}}'|Set-Content "$classes/assets/frosteye/sounds.json" -Encoding utf8
Copy-Item "$PSScriptRoot/detected.ogg" "$classes/assets/frosteye/sounds" -Force
Copy-Item "$PSScriptRoot/AUDIO.txt" "$classes/META-INF" -Force
New-Item -ItemType Directory -Force "$classes/assets/frosteye/textures"|Out-Null
Copy-Item "$PSScriptRoot/vapor.png" "$classes/assets/frosteye/textures" -Force
New-Item -ItemType Directory -Force "$classes/assets/frosteye/lang"|Out-Null
'{"key.frosteye.slot1":"Способность 1","key.frosteye.slot2":"Способность 2","key.frosteye.slot3":"Способность 3","key.frosteye.cloak":"Маскировка","key.frosteye.mark":"Теневая метка","key.frosteye.rush":"Теневой наскок","key.frosteye.step":"Короткий скачок","item.frosteye.throwing_knife":"Метательный кинжал","key.frosteye.throw":"Метание кинжала","entity.frosteye.flying_knife":"Летящий кинжал","item.frosteye.dagger":"Кинжал","item.frosteye.northern_claymore":"Северный клеймор","effect.frosteye.rime_cut":"Морозный разрез","item.frosteye.short_sword":"Короткий меч"}'|Set-Content "$classes/assets/frosteye/lang/ru_ru.json" -Encoding utf8
'{"key.frosteye.slot1":"Ability 1","key.frosteye.slot2":"Ability 2","key.frosteye.slot3":"Ability 3","key.frosteye.cloak":"Camouflage","key.frosteye.mark":"Shadow mark","key.frosteye.rush":"Shadow rush","key.frosteye.step":"Short step","item.frosteye.throwing_knife":"Throwing knife","key.frosteye.throw":"Throw knife","entity.frosteye.flying_knife":"Flying knife","item.frosteye.dagger":"Dagger","item.frosteye.northern_claymore":"Northern Claymore","effect.frosteye.rime_cut":"Rime Cut","item.frosteye.short_sword":"Short sword"}'|Set-Content "$classes/assets/frosteye/lang/en_us.json" -Encoding utf8
# The atlas is a native collection of components. Do not ship obsolete prototype backgrounds.
$classes=(Resolve-Path $classes).Path
foreach($asset in Get-ChildItem -LiteralPath "$PSScriptRoot/res" -Recurse -File) {
 $path=$asset.FullName.Substring($PSScriptRoot.Length+5).Replace('\','/')
 # Keep the six redrawn alchemy emblems also used by legacy atlas references.
 if($path -match 'textures/folio/' -and $path -notmatch 'textures/folio/icon(4|8|12|13|14|15)\.png$'){continue}
 if($path -match 'textures/skills/(tab|bg)\d+\.png$'){continue}
 # Preserve source art for older builds. IDs 117..139 have no live Atlas entry.
 if($path -match 'textures/folio2/(nav|map|title)[89]\.png$'){continue}
 if($path -match 'textures/(?:skills/(?:[ai]|body)|reqs/row)(11[789]|12[0-9]|13[0-9])(?:_|\.)'){continue}
 $to=Join-Path $classes $path
 [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($to))
 [IO.File]::Copy($asset.FullName,$to,$true)
 if($path -match 'textures/(folio2|reqs|combopage|skills/body).+\.png$'){
  [IO.File]::WriteAllText("$to.mcmeta",'{"texture":{"blur":true,"clamp":true}}')
 }
}
# The combat payload triggers local sound events. Merge with the existing atlas UI sounds.
$soundFile="$classes/assets/frosteye/sounds.json"
$original=[IO.File]::ReadAllText($soundFile).Trim()
$magic=[IO.File]::ReadAllText("$classes/assets/frosteye/arcana/sounds.json").Trim()
[IO.File]::WriteAllText($soundFile,($original.Substring(0,$original.Length-1)+','+$magic.Substring(1)))
[IO.File]::Copy("$PSScriptRoot/magic-art/SOURCES.md","$classes/META-INF/ARCANA-SFX.md",$true)
foreach($lang in @('ru_ru','en_us')){
 $path="$classes/assets/frosteye/lang/$lang.json"
 $names=if($lang -eq 'ru_ru'){'"entity.frosteye.eidolon":"Призрачный спутник","entity.frosteye.ice_span":"Ледяной настил","item.frosteye.linen_wrap":"Льняной бинт","item.frosteye.balm_kit":"Аптечка с бальзамом","item.frosteye.antidote_kit":"Аптечка с противоядием","item.frosteye.metal_part":"Оружейная деталь","item.frosteye.sugar_buffer":"Буфер подвижности","item.frosteye.honey_buffer":"Буфер силы","item.frosteye.amber_sediment":"Янтарный осадок","item.frosteye.field_tent":"Походная палатка","item.frosteye.camp_pot":"Дымный котелок","item.frosteye.camp_soup":"Дымная похлёбка","item.frosteye.quartz_sample":"Кварцевый образец","item.frosteye.frozen_lantern":"Путевой огонь"'}else{'"entity.frosteye.eidolon":"Spirit companion","entity.frosteye.ice_span":"Frost crossing","item.frosteye.linen_wrap":"Linen wrap","item.frosteye.balm_kit":"Balm kit","item.frosteye.antidote_kit":"Antidote kit","item.frosteye.metal_part":"Salvaged fitting","item.frosteye.sugar_buffer":"Motion buffer","item.frosteye.honey_buffer":"Vigor buffer","item.frosteye.amber_sediment":"Amber sediment","item.frosteye.field_tent":"Field tent","item.frosteye.camp_pot":"Camp pot","item.frosteye.camp_soup":"Camp stew","item.frosteye.quartz_sample":"Quartz template","item.frosteye.frozen_lantern":"Frost lantern"'}
 $content=[IO.File]::ReadAllText($path).Trim()
 [IO.File]::WriteAllText($path,($content.Substring(0,$content.Length-1)+','+$names+'}'))
}
& jar --create --file "$Lab/FrostEye-1.0.0.jar" -C $classes .
if($LASTEXITCODE){throw "jar"}
