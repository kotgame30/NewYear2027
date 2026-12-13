param([switch]$Probe)
$ErrorActionPreference='Stop'
$runtime=(Resolve-Path "$PSScriptRoot/../../..").Path
$base=(Resolve-Path "$PSScriptRoot/../11-lucky-survival").Path
$jdk="$runtime/jdk-21.0.13.1+2/bin"
$server="$base/neoforge-preview"
$neo="$server/libraries/net/neoforged/neoforge/21.8.57"
$cp=@("$neo/neoforge-21.8.57-server.jar","$neo/neoforge-21.8.57-universal.jar",
      "$base/vendor-local/lucky-block-neoforge-1.21.6-13.0.jar") +
    @(Get-ChildItem "$server/libraries" -Filter '*.jar' -Recurse -File |
      Where-Object {$_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.8.57*'} |
      ForEach-Object FullName)
$classes=(New-Item -ItemType Directory "$PSScriptRoot/runs/classes-$([guid]::NewGuid().ToString('N'))").FullName
$source=if($Probe){"$PSScriptRoot/probe"}else{"$PSScriptRoot/groundwork"}
$sources=(Get-ChildItem -LiteralPath $source -Filter '*.java' -File).FullName
$jar=if($Probe){"$PSScriptRoot/runs/lucky-probe.jar"}else{"$PSScriptRoot/LuckyGroundwork.jar"}
if($Probe){$cp+=("$PSScriptRoot/LuckyGroundwork.jar")}
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none -cp ($cp -join ';') -d $classes $sources
if($LASTEXITCODE){throw 'Compile failed'}
New-Item -ItemType Directory "$classes/META-INF" | Out-Null
Copy-Item "$source/neoforge.mods.toml" "$classes/META-INF"
if(!$Probe){
    Copy-Item "$source/luckygroundwork.mixins.json","$source/lucky-integrated.properties" $classes
    if(Test-Path "$source/data"){Copy-Item "$source/data" $classes -Recurse}
}
& "$jdk/jar.exe" --create --file $jar -C $classes .
if($LASTEXITCODE){throw 'Packaging failed'}
if(!$Probe){
    Get-FileHash $jar,"$PSScriptRoot/WinterSurvival.zip","$PSScriptRoot/lucky-sites.tsv" |
        ForEach-Object {$_.Hash+"  "+(Split-Path $_.Path -Leaf)} | Set-Content "$PSScriptRoot/SHA256SUMS.txt"
}
