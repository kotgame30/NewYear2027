param([switch]$Groundwork)
$ErrorActionPreference='Stop'
$runtime=(Resolve-Path "$PSScriptRoot/../../../..").Path
$stage=(Resolve-Path "$PSScriptRoot/..").Path
$jdk="$runtime/jdk-21.0.13.1+2/bin"
$server="$stage/neoforge-preview"
$neo="$server/libraries/net/neoforged/neoforge/21.8.57"
$cp=@("$neo/neoforge-21.8.57-server.jar","$neo/neoforge-21.8.57-universal.jar",
      "$stage/vendor-local/lucky-block-neoforge-1.21.6-13.0.jar") +
    @(Get-ChildItem "$server/libraries" -Filter '*.jar' -Recurse -File |
      Where-Object {$_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.8.57*'} |
      ForEach-Object FullName)
$classes=(New-Item -ItemType Directory "$stage/runs/probe-$([guid]::NewGuid().ToString('N'))").FullName
$source=if($Groundwork){"$stage/groundwork"}else{$PSScriptRoot}
$sources=(Get-ChildItem -LiteralPath $source -Filter '*.java' -File).FullName
$jar=if($Groundwork){"$stage/LuckyGroundwork.jar"}else{"$stage/runs/lucky-probe.jar"}
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none -cp ($cp -join ';') -d $classes $sources
if($LASTEXITCODE){throw 'Probe compile failed'}
New-Item -ItemType Directory "$classes/META-INF" | Out-Null
Copy-Item "$source/neoforge.mods.toml" "$classes/META-INF"
if($Groundwork){Copy-Item -LiteralPath "$source/luckygroundwork.mixins.json" -Destination $classes}
& "$jdk/jar.exe" --create --file $jar -C $classes .
if($LASTEXITCODE){throw 'Probe packaging failed'}
