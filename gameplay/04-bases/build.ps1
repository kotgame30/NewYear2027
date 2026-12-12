$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$runtime=Split-Path $root
$jdk="$runtime/jdk-21.0.13.1+2/bin"
$base="$root/gameplay/03-phases/NewYearGate-phases.jar"
if((Get-FileHash $base).Hash -ne '2DB44981BF84193299F6BF27FA1887E29249F1907B17CFBE4640D3E78874D262'){throw 'Unexpected baseline'}
$libs=(Get-ChildItem "$runtime/libraries" -Filter '*.jar' -Recurse -File).FullName -join ';'
$classes=New-Item -ItemType Directory "$PSScriptRoot/classes-$([guid]::NewGuid().ToString('N'))"
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none -cp "$base;$libs" -d $classes.FullName (Get-ChildItem "$PSScriptRoot/ny/*.java").FullName
if($LASTEXITCODE){throw 'Compile error'}
$jar="$PSScriptRoot/NewYearGate-bases.jar"
Copy-Item "$PSScriptRoot/plugin.yml" $classes.FullName
Copy-Item $base $jar -Force
& "$jdk/jar.exe" uf $jar -C $classes.FullName .
if($LASTEXITCODE){throw 'Jar error'}




Get-FileHash $jar,"$PSScriptRoot/WinterCity.zip","$PSScriptRoot/WinterSignals.zip","$PSScriptRoot/config.yml"|ForEach-Object {$_.Hash+"  "+(Split-Path $_.Path -Leaf)}|Set-Content "$PSScriptRoot/SHA256SUMS.txt"



