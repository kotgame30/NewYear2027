param(
 [Parameter(Mandatory)][string]$JdkDirectory,
 [Parameter(Mandatory)][string]$ClientLibraries,
 [Parameter(Mandatory)][string]$ServerLibraries,
 [Parameter(Mandatory)][string]$GameMods,
 [Parameter(Mandatory)][string]$OutputDirectory,
 [switch]$Tests
)
$ErrorActionPreference="Stop"
$paths=@{}
foreach($pair in @(@("java",$JdkDirectory),@("client",$ClientLibraries),@("server",$ServerLibraries),@("mods",$GameMods))){
 $paths[$pair[0]]=(Resolve-Path -LiteralPath $pair[1]).ProviderPath
}
$jdk=Join-Path $paths.java 'bin'
$neo=Join-Path $paths.client 'net/neoforged/neoforge/21.1.268'
$classpath=@(
 "$neo/neoforge-21.1.268-client.jar",
 "$neo/neoforge-21.1.268-universal.jar",
 (Join-Path $paths.client 'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar')
)
foreach($p in $classpath){if(![IO.File]::Exists($p)){throw "Missing $p"}}
$classpath+=@(Get-ChildItem -LiteralPath $paths.server -Filter '*.jar' -Recurse -File | Where-Object FullName -NotMatch 'net\\minecraft\\server\\|neoforged\\neoforge\\21.1.268' | Sort-Object FullName | ForEach-Object FullName)
$classpath+=@(Get-ChildItem -LiteralPath $paths.mods -Filter '*.jar' -File | Where-Object Name -NotIn 'FrostTheatre.jar','EntrActe.jar','LastStitch.jar' | Sort-Object FullName | ForEach-Object FullName)
$classpath+=@(Get-ChildItem -LiteralPath (Join-Path $paths.client 'org/lwjgl') -Filter '*.jar' -Recurse -File | Where-Object Name -NotMatch 'natives' | Sort-Object FullName | ForEach-Object FullName)
$work=(New-Item -ItemType Directory -Path $OutputDirectory -Force).FullName
$suite=(New-Item -ItemType Directory -Path (Join-Path $work ('compile-'+[guid]::NewGuid().ToString('N'))) -Force).FullName
$arg=Join-Path $suite 'classpath.args'
function write-args($items){
 [IO.File]::WriteAllText($arg,('-cp "'+($items -join ';').Replace('\','/')+'"'))
}
foreach($unit in @(@('stitch','LastStitch.jar'),@('entracte','EntrActe.jar'),@('theatre','FrostTheatre.jar'))){
 $from=Join-Path $PSScriptRoot $unit[0]
 $out=(New-Item -ItemType Directory -Path (Join-Path $suite $unit[0])).FullName
 $jar=Join-Path $work $unit[1]
 $files=@(Get-ChildItem -LiteralPath (Join-Path $from 'src') -Filter *.java -Recurse -File | Sort-Object FullName | ForEach-Object FullName)
 write-args $classpath
 & "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$arg" -d $out $files
 if($LASTEXITCODE){throw "Compilation failed: $($unit[0])"}
 & "$jdk/jar.exe" --create --date=2000-01-01T00:00:00Z --file $jar -C $out . -C (Join-Path $from 'resources') .
 if($LASTEXITCODE){throw "Packaging failed: $($unit[0])"}
 $classpath+=@($jar)
 Get-FileHash -LiteralPath $jar
}
if($Tests){
 $out=(New-Item -ItemType Directory -Path (Join-Path $suite 'checks')).FullName
 write-args (@($out)+$classpath)
 $inputs=@(Get-ChildItem -LiteralPath "$PSScriptRoot/checks" -Filter *.java -File | Sort-Object FullName | ForEach-Object FullName)
 & "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$arg" -d $out $inputs
 if($LASTEXITCODE){throw 'Regression tests did not compile'}
 foreach($f in $inputs){
  $body=[IO.File]::ReadAllText($f)
  if($body -notmatch 'static void main\('){continue}
  $pkg=[regex]::Match($body,'(?m)^package ([\w.]+);').Groups[1].Value
  $name=[IO.Path]::GetFileNameWithoutExtension($f)
  & "$jdk/java.exe" "@$arg" "$pkg.$name"
  if($LASTEXITCODE){throw "Regression failed: $name"}
 }
}