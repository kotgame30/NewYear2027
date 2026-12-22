param(
 [Parameter(Mandatory)][string]$JdkDirectory,
 [Parameter(Mandatory)][string]$NeoLibraries,
 [Parameter(Mandatory)][string]$AntiqueAtlas,
 [Parameter(Mandatory)][string]$UnionLib,
 [Parameter(Mandatory)][string]$OutputDirectory
)
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath $PSScriptRoot).Path
$jdk=(Resolve-Path -LiteralPath "$JdkDirectory/bin").Path
$libs=(Resolve-Path -LiteralPath $NeoLibraries).Path
$neo="$libs/net/neoforged/neoforge/21.1.268"
$files=@((Resolve-Path -LiteralPath $AntiqueAtlas).Path,(Resolve-Path -LiteralPath $UnionLib).Path,
 "$neo/neoforge-21.1.268-client.jar","$neo/neoforge-21.1.268-universal.jar",
 "$libs/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar")
$cp=$files+@(Get-ChildItem -LiteralPath $libs -Filter '*.jar' -Recurse -File |
 Where-Object { $_.FullName -notmatch 'net[\\/]minecraft[\\/](server|client)[\\/]|net[\\/]neoforged[\\/]neoforge[\\/]' } |
 ForEach-Object FullName)
if(Test-Path -LiteralPath $OutputDirectory){throw 'Use a new output directory'}
$out=(New-Item -ItemType Directory -Path $OutputDirectory).FullName
$classes=(New-Item -ItemType Directory -Path "$out/classes").FullName
function quote([string]$s){'"'+$s.Replace('\','/')+'"'}
$src=@(Get-ChildItem "$root/src" -Recurse -Filter '*.java' -File|Sort-Object FullName|ForEach-Object {quote $_.FullName})
$argsFile=Join-Path $out 'javac.args'
[IO.File]::WriteAllLines($argsFile,@('--release','21','-encoding','UTF-8','-proc:none','-cp',(quote ($cp -join ';')),'-d',(quote $classes))+$src,[Text.UTF8Encoding]::new($false));
& "$jdk/javac.exe" "@$argsFile"
if($LASTEXITCODE){throw 'Compilation failed'}
# Stable archive timestamps allow a byte comparison with the tested build on the same JDK.
& "$jdk/jar.exe" --create --date=2026-12-22T00:00:00Z --file "$out/Frost-Private-Antique-Atlas-0.8.1.jar" -C $classes . -C "$root/resources" .
if($LASTEXITCODE){throw 'Packaging failed'}
