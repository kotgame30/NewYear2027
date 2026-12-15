
param([Parameter(Mandatory)][string]$GroundworkJar,[Parameter(Mandatory)][string]$WeatherJar,[switch]$QA,[string]$JdkDirectory='E:/NewYear2027/jdk-21.0.13.1+2',[string]$LibrariesDirectory='E:/NewYear2027/FrostWar-DeepWinter-Grinch/server/libraries',[string]$ClientDirectory="$env:APPDATA/.minecraft")
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
$jdk=(Resolve-Path "$JdkDirectory/bin").Path
$libs=(Resolve-Path $LibrariesDirectory).Path
$neo="$libs/net/neoforged/neoforge/21.1.268"
$base=@(Get-ChildItem -LiteralPath $libs -Filter '*.jar' -Recurse -File | Where-Object { $_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.1.268*' } | Sort-Object FullName | ForEach-Object FullName)
$server=@((Resolve-Path -LiteralPath $GroundworkJar).Path,(Resolve-Path -LiteralPath $WeatherJar).Path,"$neo/neoforge-21.1.268-server.jar","$neo/neoforge-21.1.268-universal.jar","$libs/net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar")+$base
$cl=(Resolve-Path "$ClientDirectory/libraries").Path
$cn="$cl/net/neoforged/neoforge/21.1.268"
$work=(New-Item -ItemType Directory "$root/build/$([Guid]::NewGuid().ToString('N'))" -Force).FullName
$classes=(New-Item -ItemType Directory "$work/classes").FullName
$client=@($classes,"$cn/neoforge-21.1.268-client.jar","$cn/neoforge-21.1.268-universal.jar","$cl/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar")+$base
function Compile($flavor,$cp,$dir){
 foreach($p in $cp){if(!(Test-Path -LiteralPath $p)){throw "Missing compile dependency: $p"}}
 [IO.File]::WriteAllText("$work/$flavor.args",'-cp "'+($cp -join ';').Replace('\','/')+'"')
 $files=@((Get-ChildItem -LiteralPath "$root/$dir" -Filter '*.java' -File).FullName)
 if($QA -and $flavor -eq 'client'){$files+= "$root/qa/AtlasQa.java"}
 & "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$work/$flavor.args" -d $classes $files
 if($LASTEXITCODE){throw "$flavor compile failed"}
}
Compile server $server src
Compile client $client ui
if(!(Test-Path "$root/resources/assets/frostwar/models/item/northern_atlas.json") -or !(Test-Path "$root/resources/assets/frostwar/textures/item/northern_atlas.png")) {
 if($env:FROST_ATLAS_CHECK_ONLY -eq 'yes'){Write-Output 'ATLAS_COMPILE_PASS';return}
 throw 'Missing approved atlas model or texture'
}
Copy-Item -Path "$root/resources/*" -Destination $classes -Recurse
& "$jdk/jar.exe" --create --date=2000-01-01T00:00:00Z --file "$work/FrostNorthernAtlas.jar" -C $classes .
if($LASTEXITCODE){ throw 'Jar packaging failed' }
New-Item -ItemType Directory "$root/out" -Force | Out-Null
$name=if($QA){'FrostNorthernAtlas-QA.jar'}else{'FrostNorthernAtlas.jar'}
Copy-Item "$work/FrostNorthernAtlas.jar" "$root/out/$name" -Force
Get-FileHash "$root/out/$name"
