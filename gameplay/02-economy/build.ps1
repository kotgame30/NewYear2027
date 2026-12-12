$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$runtime=Split-Path $root
$jdk="$runtime/jdk-21.0.13.1+2/bin"
$base="$root/gameplay/01-contracts/NewYearGate-contracts.jar"
if((Get-FileHash $base).Hash -ne '646EB56FEBE87274C3B9ABC885C70EC8CA90E2668D971E02C34A6B5974689357'){throw 'Unexpected baseline'}
$libs=(Get-ChildItem "$runtime/libraries" -Filter '*.jar' -Recurse -File).FullName -join ';'
$classes=New-Item -ItemType Directory "$PSScriptRoot/classes-$([guid]::NewGuid().ToString('N'))"
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none -cp "$base;$libs" -d $classes.FullName (Get-ChildItem "$PSScriptRoot/ny/*.java").FullName
if($LASTEXITCODE){throw 'Compile error'}
$jar="$PSScriptRoot/NewYearGate-economy.jar"
Copy-Item "$PSScriptRoot/plugin.yml" $classes.FullName
Copy-Item $base $jar -Force
& "$jdk/jar.exe" uf $jar -C $classes.FullName .
if($LASTEXITCODE){throw 'Jar error'}




Get-FileHash $jar,"$PSScriptRoot/WinterCity.zip","$PSScriptRoot/WinterSignals.zip","$PSScriptRoot/config.yml"|ForEach-Object {$_.Hash+"  "+(Split-Path $_.Path -Leaf)}|Set-Content "$PSScriptRoot/SHA256SUMS.txt"

