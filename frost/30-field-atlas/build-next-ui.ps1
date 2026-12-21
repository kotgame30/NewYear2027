param(
    [Parameter(Mandatory)][string]$JdkDirectory,
    [Parameter(Mandatory)][string]$ClientDirectory,
    [Parameter(Mandatory)][string]$InkCore,
    [Parameter(Mandatory)][string]$OutputDirectory
)
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath "$PSScriptRoot/../13-frost-1211").Path
$ink=(Resolve-Path -LiteralPath $InkCore).Path
$jdk=(Resolve-Path -LiteralPath "$JdkDirectory/bin").Path
$libs=(Resolve-Path -LiteralPath "$ClientDirectory/libraries").Path
$neo="$libs/net/neoforged/neoforge/21.1.268"
$required=@("$neo/neoforge-21.1.268-client.jar","$neo/neoforge-21.1.268-universal.jar",
    "$libs/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar")
$classpath=@($ink)+@(Resolve-Path -LiteralPath $required | ForEach-Object Path)+@(
    Get-ChildItem -LiteralPath $libs -Filter '*.jar' -Recurse -File |
    Where-Object { $_.FullName -notmatch 'net[\\/]minecraft[\\/](server|client)[\\/]|net[\\/]neoforged[\\/]neoforge[\\/]' } |
    Sort-Object FullName | ForEach-Object FullName)
if(Test-Path -LiteralPath $OutputDirectory){throw 'Use a new output directory'}
$output=(New-Item -ItemType Directory -Path $OutputDirectory).FullName
$classes=(New-Item -ItemType Directory -Path "$output/classes").FullName
function Quote-JavacPath([string]$value){'"'+$value.Replace('\','/')+'"'}
$source=@(Get-ChildItem -LiteralPath "$root/groundwork/ui" -File -Filter 'Atlas*.java' |
    Sort-Object Name | ForEach-Object {Quote-JavacPath $_.FullName})
$arguments=@('--release','21','-encoding','UTF-8','-proc:none','-cp',(Quote-JavacPath ($classpath -join ';')),
    '-d',(Quote-JavacPath $classes))+$source
[IO.File]::WriteAllLines("$output/javac.args",$arguments,[Text.UTF8Encoding]::new($false))
& "$jdk/javac.exe" "@$output/javac.args"
if($LASTEXITCODE){throw 'Atlas UI did not compile'}
& python -B "$PSScriptRoot/overlay-next-ui.py" $ink $classes "$root/groundwork/assets" "$output/LuckyGroundwork.jar"
if($LASTEXITCODE){throw 'Atlas UI overlay failed'}
