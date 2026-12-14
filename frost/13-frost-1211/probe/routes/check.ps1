param(
    [Parameter(Mandatory=$true)][string]$JdkDirectory,
    [string]$ServerDirectory
)
$ErrorActionPreference='Stop'
$stageRoot=(Resolve-Path -LiteralPath "$PSScriptRoot/../..").Path
if (!$ServerDirectory) { $ServerDirectory="$stageRoot/runtime" }
$jdk=(Resolve-Path -LiteralPath "$JdkDirectory/bin").Path
$server=(Resolve-Path -LiteralPath $ServerDirectory).Path
$world="$server/Frost1211"
if (!(Test-Path "$world/lucky-sites.tsv") -or (Test-Path "$world/lucky-integrated.nbt") -or
    @(Get-ChildItem "$world/playerdata" -Filter '*.dat' -ErrorAction SilentlyContinue).Count) {
    throw 'Use an unplayed, stopped Frost1211 map only.'
}
if (!(Test-Path "$server/eula.txt") -or !(Select-String '^eula=true$' "$server/eula.txt" -Quiet)) {
    throw 'Expected an existing test server with accepted EULA.'
}
if ((Get-FileHash "$stageRoot/LuckyGroundwork.jar").Hash -ne ((Get-Content "$stageRoot/SHA256SUMS.txt" -First 1) -split ' ')[0]) {
    throw 'Mismatched server mod'
}
$libs="$server/libraries"
$neo="$libs/net/neoforged/neoforge/21.1.268"
$cp=@("$neo/neoforge-21.1.268-server.jar","$neo/neoforge-21.1.268-universal.jar",
    "$libs/net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar")
$cp+=@(Get-ChildItem -LiteralPath $libs -Filter '*.jar' -Recurse -File |
    Where-Object { $_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.1.268*' } |
    ForEach-Object FullName)
$root=(New-Item -ItemType Directory "$stageRoot/runs/terrain-$([guid]::NewGuid().ToString('N').Substring(0,8))").FullName
Write-Output "Local terrain test in $root"
New-Item -ItemType Directory "$root/classes/META-INF","$root/mods"|Out-Null
$arguments='-cp "'+($cp -join ';').Replace('\','/')+'"'
[IO.File]::WriteAllText("$root/compile.args",$arguments)
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$root/compile.args" -d "$root/classes" "$PSScriptRoot/RouteProbe.java" "$PSScriptRoot/LuckyRoutes.java"
if ($LASTEXITCODE) {throw 'Route probe compile failed'}
Copy-Item "$PSScriptRoot/neoforge.mods.toml" "$root/classes/META-INF"
& "$jdk/jar.exe" --create --file "$root/mods/RouteProbe.jar" -C "$root/classes" .
if ($LASTEXITCODE) {throw 'Route probe packaging failed'}
Copy-Item -LiteralPath "$stageRoot/LuckyGroundwork.jar" -Destination "$root/mods"
Copy-Item -LiteralPath $libs,$world,"$server/eula.txt" -Destination $root -Recurse
New-Item -ItemType File "$root/routes-fixture"|Out-Null
$socket=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
try{$socket.Start();$available=$socket.LocalEndpoint.Port}finally{$socket.Stop()}
Set-Content "$root/server.properties" -Encoding ASCII @"
server-ip=127.0.0.1
server-port=$available
online-mode=true
level-name=Frost1211
level-seed=20270101
spawn-protection=0
white-list=true
max-players=1
view-distance=4
simulation-distance=3
max-tick-time=180000
"@
& node "$PSScriptRoot/run.cjs" $root "$jdk/java.exe" $available
if ($LASTEXITCODE) {throw "Terrain test failed. See $root/routes.log"}
