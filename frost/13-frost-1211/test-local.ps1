param(
    [Parameter(Mandatory=$true)][string]$JdkDirectory,
    [Parameter(Mandatory=$true)][string]$ClientDirectory,
    [ValidateSet(1,2)][int]$Players=2,
    [switch]$CheckEcho,
    [switch]$CheckOutcomes,
    [switch]$CheckAtlas,
    [string]$ServerDirectory="$PSScriptRoot/runtime"
)
$ErrorActionPreference='Stop'
if ($CheckEcho -and $Players -ne 2){throw 'Use two guests for the Echo comparison'}
if ($CheckOutcomes -and ($CheckEcho -or $Players -ne 2)){throw 'Use -CheckOutcomes alone with two guests'}
if ($CheckAtlas -and ($CheckEcho -or $CheckOutcomes -or $Players -ne 2)){throw 'Use -CheckAtlas alone with two guests'}
$java=(Resolve-Path "$JdkDirectory/bin/java.exe").Path
$client=(Resolve-Path -LiteralPath $ClientDirectory).Path
$server=(Resolve-Path -LiteralPath $ServerDirectory).Path
if (!(Test-Path "$server/Frost1211/lucky-sites.tsv") -or (Test-Path "$server/Frost1211/lucky-integrated.nbt")) {
    throw 'Only use a clean, prepared map before its first play session.'
}
if (@(Get-ChildItem "$server/Frost1211/playerdata" -Filter '*.dat' -ErrorAction SilentlyContinue).Count) {
    throw 'Test requires an unplayed world.'
}
$root=(New-Item -ItemType Directory "$PSScriptRoot/runs/check-$([guid]::NewGuid().ToString('N').Substring(0,8))").FullName
Write-Output "Loopback test in $root"
New-Item -ItemType Directory "$root/mods"|Out-Null
Copy-Item "$server/libraries","$server/Frost1211" -Destination $root -Recurse
Copy-Item "$PSScriptRoot/LuckyGroundwork.jar" "$root/mods"
Copy-Item "$server/eula.txt" $root
New-Item -ItemType File "$root/test-fixture"|Out-Null
& "$PSScriptRoot/probe/build-client.ps1" -JdkDirectory $JdkDirectory -ClientDirectory $client -LibrariesDirectory "$server/libraries" -Output "$root/lucky-client-probe.jar"
if ($LASTEXITCODE) {throw 'Client probe build failed'}
& node "$PSScriptRoot/probe/client.cjs" $client $java prepare
if ($LASTEXITCODE) {throw 'Client preparation failed'}
$socket=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
try{$socket.Start();$available=$socket.LocalEndpoint.Port}finally{$socket.Stop()}
Set-Content "$root/server.properties" -Encoding ASCII @"
server-ip=127.0.0.1
server-port=$available
online-mode=false
level-name=Frost1211
level-seed=20270101
spawn-protection=0
enforce-secure-profile=false
view-distance=5
simulation-distance=4
"@
$mode=if($CheckEcho){'echo'}elseif($CheckOutcomes){'outcomes'}elseif($CheckAtlas){'atlas'}else{'normal'}
& node "$PSScriptRoot/probe/test.cjs" $root $java $client $Players $mode
if ($LASTEXITCODE) {throw "Local test failed. See $root"}
