param([string]$Output)
$ErrorActionPreference='Stop'
$stage=(Resolve-Path "$PSScriptRoot/..").Path
$base=(Resolve-Path "$stage/../11-lucky-survival").Path
$jdk=(Resolve-Path "$stage/../../../jdk-21.0.13.1+2/bin").Path
$neo="$base/neoforge-client/libraries/net/neoforged/neoforge/21.8.57"
$cp=@("$neo/neoforge-21.8.57-client.jar","$neo/neoforge-21.8.57-universal.jar") +
    @(Get-ChildItem "$base/neoforge-preview/libraries" -Filter '*.jar' -Recurse -File |
      Where-Object {$_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.8.57*'} |
      ForEach-Object FullName)
$out=(New-Item -ItemType Directory "$stage/runs/client-classes-$([Guid]::NewGuid().ToString('N'))").FullName
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none -cp ($cp -join ';') -d $out "$PSScriptRoot/clientmod/InputProbe.java"
if($LASTEXITCODE){throw 'Input probe compile failed'}
New-Item -ItemType Directory "$out/META-INF" | Out-Null
Copy-Item "$PSScriptRoot/clientmod/neoforge.mods.toml" "$out/META-INF"
if(!$Output){$Output="$stage/runs/lucky-client-probe.jar"}
& "$jdk/jar.exe" --create --file $Output -C $out .
if($LASTEXITCODE){throw 'Input probe packaging failed'}
