param(
    [Parameter(Mandatory)][string]$JdkDirectory,
    [Parameter(Mandatory)][string]$ClientDirectory,
    [Parameter(Mandatory)][string]$LibrariesDirectory,
    [Parameter(Mandatory)][string]$GeckoLibJar,
    [Parameter(Mandatory)][string]$OutputDirectory
)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
$jdk=(Resolve-Path "$JdkDirectory/bin").Path
$dest=(Resolve-Path $OutputDirectory).Path
$mc=(Resolve-Path "$ClientDirectory/libraries").Path
$neo="$mc/net/neoforged/neoforge/21.1.268"
$cp=@("$neo/neoforge-21.1.268-client.jar","$neo/neoforge-21.1.268-universal.jar","$mc/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar","$dest/LuckyGroundwork.jar",(Resolve-Path $GeckoLibJar).Path)
$cp+=@(Get-ChildItem $LibrariesDirectory -Filter '*.jar' -Recurse -File | Where-Object {$_.FullName -notmatch 'net\\minecraft\\server\\|neoforged\\neoforge\\21.1.268'}| Sort-Object FullName | ForEach-Object FullName)
$cp+=@(Get-ChildItem "$mc/org/lwjgl" -Filter '*.jar' -Recurse -File |Where-Object {$_.FullName -notmatch 'natives'}|Sort-Object FullName |ForEach-Object FullName)
$build=New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) ('frost-lynx-'+[guid]::NewGuid().ToString('N')))
[IO.File]::WriteAllText("$build/cp.args",'-cp "'+($cp -join ';').Replace('\','/')+'"')
$files=(Get-ChildItem "$root/src" -Recurse -Filter *.java -File | Sort-Object FullName).FullName
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$build/cp.args" -d "$build/bin" $files
if($LASTEXITCODE){throw 'Blue Watch compilation failed'}
& "$jdk/jar.exe" --create --date=2000-01-01T00:00:00Z --file "$dest/FrostLynx.jar" -C "$build/bin" . -C "$root/resources" .
if($LASTEXITCODE){throw 'Blue Watch packaging failed'}
Get-FileHash "$dest/FrostLynx.jar" | ForEach-Object Hash
