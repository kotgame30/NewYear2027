param(
    [Parameter(Mandatory)][string]$JdkDirectory,
    [Parameter(Mandatory)][string]$LibrariesDirectory,
    [Parameter(Mandatory)][string]$ClientDirectory,
    [Parameter(Mandatory)][string]$GeckoLibJar,
    [Parameter(Mandatory)][string]$OutputDirectory,
    [string]$SableBackpackJar,
    [switch]$CheckRules,
    [switch]$WithBlueWatch,
    [switch]$WithLodge,
    [switch]$WithSeason,
    [ValidateSet('0.8.9','0.8.10','0.9.0','0.9.1','0.9.3-trust.1')][string]$Edition='0.8.9'
)
$ErrorActionPreference='Stop'
$base=(Resolve-Path "$PSScriptRoot/../13-frost-1211").Path
$overlay=(Resolve-Path "$PSScriptRoot/../16-yeti-and-crow/overlay").Path
$work=(New-Item -ItemType Directory (Join-Path ([IO.Path]::GetTempPath()) ('frost-signal-'+[Guid]::NewGuid().ToString('N')))).FullName
# Use the exact source order of Build-YetiAndCrow. Only patch a fresh copy.
Copy-Item -LiteralPath "$base/groundwork","$base/probe" -Destination $work -Recurse
Copy-Item -Path "$overlay/*" -Destination $work -Recurse -Force
Copy-Item -Path "$PSScriptRoot/../17-lucky-signal/groundwork/*.java" -Destination "$work/groundwork"
# Git for Windows can check out both the sources and the patch with CRLF.
foreach($path in @("$PSScriptRoot/../17-lucky-signal/hooks.patch") + @(Get-ChildItem "$work/groundwork/*" -File -Include '*.java','*.properties','*.toml','*.json' | ForEach-Object FullName)){
    $file=if($path -like '*.patch'){"$work/hooks.patch"}else{$path}
    [IO.File]::WriteAllText($file,[IO.File]::ReadAllText($path).Replace("`r`n","`n"))
}
& git -C $work apply --no-index --whitespace=error hooks.patch
if($LASTEXITCODE){throw 'Stage 13/16 source mismatch. Review hooks.patch.'}
Copy-Item -Path "$PSScriptRoot/../18-walrus/overlay/*" -Destination $work -Recurse -Force
$common="$work/groundwork/Groundwork.java"
$t=[IO.File]::ReadAllText($common)
if(-not $t.Contains('CrowCounter.register(modBus);') -or -not $t.Contains('new Integrated();')){throw 'Stage 16 NPC hook mismatch'}
$t=$t.Replace('CrowCounter.register(modBus);',"CrowCounter.register(modBus);"+[char]10+"        WalrusFisherman.register(modBus);").Replace('new Integrated();',"new Integrated();"+[char]10+'        if(Boolean.getBoolean("frost.walrus"))new FishingPier();')
[IO.File]::WriteAllText($common,$t)
$toml="$work/groundwork/neoforge.mods.toml"
$v=[IO.File]::ReadAllText($toml)
if(-not $v.Contains('version="0.8.7"')){throw 'Stage 17 version mismatch'}
[IO.File]::WriteAllText($toml,$v.Replace('version="0.8.7"','version="0.8.9"'))
Copy-Item -Path "$PSScriptRoot/overlay/*" -Destination $work -Recurse -Force
$common="$work/groundwork/Groundwork.java"
$t=[IO.File]::ReadAllText($common)
if(-not $t.Contains('WalrusFisherman.register(modBus);') -or -not $t.Contains('new FishingPier();')){throw 'Stage 18 NPC hook mismatch'}
$t=$t.Replace('WalrusFisherman.register(modBus);',"WalrusFisherman.register(modBus);"+[char]10+"        BeaverMiner.register(modBus); BeaverProp.register(modBus); BeaverMenu.register(modBus);").Replace('new FishingPier();',"new FishingPier();"+[char]10+'        new NpcBuildGuard(); if(Boolean.getBoolean("frost.beaver"))new BeaverMine();')
[IO.File]::WriteAllText($common,$t)
$routes="$work/groundwork/Integrated.java"
$t=[IO.File]::ReadAllText($routes)
if(-not $t.Contains('if(CrowTower.ensure(server.overworld()))crowTowerPending=false;') -or -not $t.Contains('if(BathHouse.ensure(server.overworld())){banyaReady=true;banyaPending=false;}')){throw 'Stage 16 guard hooks mismatch'}
$t=$t.Replace('if(CrowTower.ensure(server.overworld()))crowTowerPending=false;','if(CrowTower.ensure(server.overworld())){crowTowerPending=false;NpcBuildGuard.enable(server.overworld(),NpcBuildGuard.Site.CROW);}')
$t=$t.Replace('if(BathHouse.ensure(server.overworld())){banyaReady=true;banyaPending=false;}','if(BathHouse.ensure(server.overworld())){banyaReady=true;banyaPending=false;NpcBuildGuard.enable(server.overworld(),NpcBuildGuard.Site.BANYA);}')
[IO.File]::WriteAllText($routes,$t)
$pier="$work/groundwork/FishingPier.java"
$t=[IO.File]::ReadAllText($pier)
if(-not $t.Contains('ready=true;')){throw 'Stage 18 guard hook mismatch'}
[IO.File]::WriteAllText($pier,$t.Replace('ready=true;','ready=true;NpcBuildGuard.enable(level,NpcBuildGuard.Site.WALRUS);'))
if ($Edition -ne '0.8.9') {
    & "$PSScriptRoot/../20-keepsakes/Apply.ps1" -Tree $work -Edition $(if($Edition -in '0.9.1','0.9.3-trust.1'){'0.9.0'}else{$Edition})
}
if ($Edition -in '0.9.1','0.9.3-trust.1') { & "$PSScriptRoot/../21-wide-atlas/Apply.ps1" -Tree $work }
if ($Edition -eq '0.9.3-trust.1') {
    & "$PSScriptRoot/../22-trust/Apply.ps1" -Tree $work
    if ($CheckRules) {
        & "$JdkDirectory/bin/javac.exe" --release 21 -encoding UTF-8 -proc:none -d "$work/check" "$work/groundwork/TrustRules.java" "$PSScriptRoot/../22-trust/probe/TrustCheck.java"
        if($LASTEXITCODE){throw 'Trust rules compilation failed'}
        & "$JdkDirectory/bin/java.exe" -ea -cp "$work/check" groundwork.TrustCheck
        if($LASTEXITCODE){throw 'Trust rules check failed'}
    }
}
if($SableBackpackJar){if($Edition -ne '0.9.3-trust.1'){throw 'Sable requires the Trust base'}; & "$PSScriptRoot/../23-sable/Apply.ps1" -Tree $work -BackpackJar $SableBackpackJar}
if ($WithBlueWatch) {
    if (!$SableBackpackJar) { throw 'Blue Watch requires the Sable overlay' }
    $api = [IO.File]::ReadAllText($routes)
    $gate = 'static boolean questAvailable(ServerPlayer p)'
    if (!$api.Contains('    '+$gate)) { throw 'Campaign availability check changed' }
    [IO.File]::WriteAllText($routes,$api.Replace('    '+$gate,'    public '+$gate))
    $metadata = [IO.File]::ReadAllText($toml)
    if (!$metadata.Contains('version="0.9.6-opening.1"')) { throw 'Unexpected campaign base' }
    [IO.File]::WriteAllText($toml,$metadata.Replace('version="0.9.6-opening.1"','version="0.9.7"'))
}
if ($WithLodge) {
    if (!$WithBlueWatch) { throw 'Lodge requires the Blue Watch overlay' }
    & "$PSScriptRoot/../28-lodge/Apply.ps1" -Tree $work
    [IO.File]::WriteAllText($toml,[IO.File]::ReadAllText($toml).Replace('version="0.9.7"','version="0.9.8"'))
}
if ($WithSeason) {
    if (!$WithLodge) { throw 'Campaign rotation requires the Lodge overlay' }
    & python -B "$PSScriptRoot/../44-season/apply.py" $work
    if ($LASTEXITCODE) { throw 'Campaign overlay failed' }
}
& "$work/build.ps1" -JdkDirectory $JdkDirectory -LibrariesDirectory $LibrariesDirectory -OutputDirectory $OutputDirectory -ClientDirectory $ClientDirectory -GeckoLibJar $GeckoLibJar -CheckRules:$CheckRules
if ($CheckRules) {
    $bin=(Resolve-Path "$JdkDirectory/bin").Path
    & "$bin/javac.exe" --release 21 -encoding UTF-8 -proc:none -d "$work/check" "$work/groundwork/SignalRound.java" "$work/groundwork/LuckyTable.java" "$PSScriptRoot/../17-lucky-signal/probe/SignalCheck.java"
    if($LASTEXITCODE){throw 'Signal check compile failed'}
    & "$bin/java.exe" -ea -cp "$work/check" groundwork.SignalCheck "$work/groundwork/lucky-integrated.properties" "$base/groundwork/lucky-integrated.properties"
    if($LASTEXITCODE){throw 'Signal check failed'}
}

if($CheckRules){
 $bin=(Resolve-Path "$JdkDirectory/bin").Path
 & "$bin/javac.exe" --release 21 -encoding UTF-8 -proc:none -d "$work/check" "$work/groundwork/BeaverRound.java" "$PSScriptRoot/probe/BeaverCheck.java"
 if($LASTEXITCODE){throw 'Beaver check compile failed'}
 & "$bin/java.exe" -ea -cp "$work/check" groundwork.BeaverCheck
 if($LASTEXITCODE){throw 'Beaver check failed'}
}
