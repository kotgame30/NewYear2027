param(
    [string]$Output,
    [string]$JdkDirectory="$PSScriptRoot/../../../../jdk-21.0.13.1+2",
    [string]$ClientDirectory="$PSScriptRoot/../client",
    [string]$LibrariesDirectory="$PSScriptRoot/../runtime/libraries"
)
$ErrorActionPreference='Stop'
$stage=(Resolve-Path "$PSScriptRoot/..").Path
$jdk=(Resolve-Path -LiteralPath "$JdkDirectory/bin").Path
$neo="$ClientDirectory/libraries/net/neoforged/neoforge/21.1.268"
$cp=@("$neo/neoforge-21.1.268-client.jar","$neo/neoforge-21.1.268-universal.jar","$ClientDirectory/libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar") +
    @(Get-ChildItem -LiteralPath $LibrariesDirectory -Filter '*.jar' -Recurse -File |
      Where-Object {$_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.1.268*'} |
      ForEach-Object FullName)
$out=(New-Item -ItemType Directory "$stage/runs/client-classes-$([Guid]::NewGuid().ToString('N'))").FullName
$arguments = '-cp "' + ($cp -join ';').Replace('\','/') + '"'
[IO.File]::WriteAllText("$out.args", $arguments)
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$out.args" -d $out "$PSScriptRoot/clientmod/InputProbe.java"
if($LASTEXITCODE){throw 'Input probe compile failed'}
New-Item -ItemType Directory "$out/META-INF" | Out-Null
Copy-Item "$PSScriptRoot/clientmod/neoforge.mods.toml" "$out/META-INF"
if(!$Output){$Output="$stage/runs/lucky-client-probe.jar"}
& "$jdk/jar.exe" --create --file $Output -C $out .
if($LASTEXITCODE){throw 'Input probe packaging failed'}
