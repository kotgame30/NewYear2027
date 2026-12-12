$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$runtime=Split-Path $root
$jdk="$runtime/jdk-21.0.13.1+2/bin"
$base="$root/gameplay/02-economy/NewYearGate-economy.jar"
if((Get-FileHash $base).Hash -ne 'B359EAA3816D1ED010A5594DA1A93B94A5BF9658AA4031F1C550C124286DCD87'){throw 'Unexpected baseline'}
$libs=(Get-ChildItem "$runtime/libraries" -Filter '*.jar' -Recurse -File).FullName -join ';'
$classes=New-Item -ItemType Directory "$PSScriptRoot/classes-$([guid]::NewGuid().ToString('N'))"
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none -cp "$base;$libs" -d $classes.FullName (Get-ChildItem "$PSScriptRoot/ny/*.java").FullName
if($LASTEXITCODE){throw 'Compile error'}
$jar="$PSScriptRoot/NewYearGate-phases.jar"
Copy-Item "$PSScriptRoot/plugin.yml" $classes.FullName
Copy-Item $base $jar -Force
& "$jdk/jar.exe" uf $jar -C $classes.FullName .
if($LASTEXITCODE){throw 'Jar error'}




Get-FileHash $jar,"$PSScriptRoot/WinterCity.zip","$PSScriptRoot/WinterSignals.zip","$PSScriptRoot/config.yml"|ForEach-Object {$_.Hash+"  "+(Split-Path $_.Path -Leaf)}|Set-Content "$PSScriptRoot/SHA256SUMS.txt"


