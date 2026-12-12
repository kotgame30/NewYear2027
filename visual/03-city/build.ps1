$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$runtime=Split-Path $root
$jdk="$runtime/jdk-21.0.13.1+2/bin"
$base="$root/visual/02-demo/NewYearGate-demo.jar"
if((Get-FileHash $base).Hash -ne '95DE2294CDAE95C785FE7922A6E42D04DC397E6B293D83453CB45DA4F05F34D9'){throw 'Unexpected baseline'}
$libs=(Get-ChildItem "$runtime/libraries" -Filter '*.jar' -Recurse -File).FullName -join ';'
$classes=New-Item -ItemType Directory "$root/build/demo-$([guid]::NewGuid().ToString('N'))"
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none -cp "$base;$libs" -d $classes.FullName (Get-ChildItem "$PSScriptRoot/ny/*.java").FullName
if($LASTEXITCODE){throw 'Compile error'}
$jar="$PSScriptRoot/NewYearGate-city.jar"
Copy-Item $base $jar -Force
& "$jdk/jar.exe" uf $jar -C $classes.FullName .
if($LASTEXITCODE){throw 'Jar error'}

