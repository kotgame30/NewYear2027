param(
    [Parameter(Mandatory)][string]$JdkDirectory,
    [Parameter(Mandatory)][string]$ServerDirectory,
    [Parameter(Mandatory)][string]$ClientDirectory,
    [Parameter(Mandatory)][string]$WinterSetup,
    [Parameter(Mandatory)][string]$ModDirectory,
    [Parameter(Mandatory)][string]$ModJar,
    [Parameter(Mandatory)][string]$TestDirectory,
    [ValidateSet('signal','cooldown','outcomes','normal','atlas','bird','talisman','trust','privacy','six')][string]$Mode='signal',
    [ValidateSet('11','12','21','22')][string]$Votes='21',
    [switch]$WithCharacters
)
$ErrorActionPreference='Stop'
$base=(Resolve-Path "$PSScriptRoot/../13-frost-1211").Path
$java=(Resolve-Path "$JdkDirectory/bin/java.exe").Path
$server=(Resolve-Path $ServerDirectory).Path
$client=(Resolve-Path $ClientDirectory).Path
$setup=(Resolve-Path $WinterSetup).Path
if(!(Select-String '^eula=true$' "$server/eula.txt" -Quiet)){throw 'Use a prepared server with accepted EULA'}
$mapHash=if($Mode -in 'trust','privacy','six'){'A4A352010FFD63C53158869B6742E055C9BFDAB2ADA85F2D8A64BE3C7B577FFD'}else{'5F7B4C3F1E78CF7AE936E64E9595E10D20FB5950BD41B3B61F1FF3B91E2976EC'}
if((Get-FileHash "$setup/Frost1211.zip").Hash -ne $mapHash){throw 'Unexpected Deep Winter map for this scenario'}
$lockHash=if($Mode -in 'privacy','six'){'B5B38B18DF3A47125BD166FB7072AB558F26A4FAD540BEE02638A410F99CF0FF'}else{'AB2754BCC64FDBAC0D51AF3701A9DEB5BE3E0FD39A959377DC7AE2FD689E41A7'}
if((Get-FileHash "$setup/mods.lock.json").Hash -ne $lockHash){throw 'Wrong mod lock for this test'}
$root=(New-Item -ItemType Directory (Join-Path $TestDirectory ("test-$Mode-"+[guid]::NewGuid().ToString('N').Substring(0,8)))).FullName
Write-Output "Loopback test in $root"
$mods=(New-Item -ItemType Directory "$root/mods").FullName
$count=if($Mode -eq 'six'){6}else{2}
$clients=foreach($i in 1..$count){
    $name="LuckyLocal$i"
    (New-Item -ItemType Directory "$root/profiles/$name/mods").FullName
}
foreach($entry in (Get-Content "$setup/mods.lock.json" -Raw | ConvertFrom-Json)){
    $file=Join-Path $ModDirectory $entry.file
    if((Get-FileHash -LiteralPath $file -Algorithm SHA512).Hash -ne $entry.sha512){throw "Wrong mod: $file"}
    foreach($dest in @($mods)+$clients){Copy-Item -LiteralPath $file -Destination $dest}
}
Copy-Item -LiteralPath "$server/libraries","$server/eula.txt","$base/probe","$base/groundwork" -Destination $root -Recurse
Copy-Item -Path "$PSScriptRoot/probe/*.cjs" -Destination "$root/probe"
if($Mode -eq 'trust'){
    if((Get-FileHash "$setup/FrostNorthernAtlas.jar").Hash -ne '51AAD69096D576A13BC249AC8C32F6E85FAA7635DB24D2939036A2CD68E4571C'){throw 'Expected Northern Atlas from 0.9.3'}
    foreach($dest in @($mods)+$clients){Copy-Item -LiteralPath "$setup/FrostNorthernAtlas.jar" -Destination $dest}
    Copy-Item -LiteralPath "$PSScriptRoot/../22-trust/probe/trust.cjs" -Destination "$root/probe"
    Set-Content -LiteralPath "$root/trust-votes" -Value $Votes -Encoding ASCII
}
if($Mode -in 'privacy','six'){
    if((Get-FileHash "$setup/FrostNorthernAtlas.jar").Hash -ne 'D1971E0E98EAB73492AE1EA83F3476C3EB2EB1D4E7E2063BCD93E933880E8A17'){throw 'Expected Northern Atlas from 0.9.6'}
    foreach($dest in @($mods)+$clients){Copy-Item -LiteralPath "$setup/FrostNorthernAtlas.jar" -Destination $dest}
    if($Mode -eq 'six'){Copy-Item -LiteralPath "$PSScriptRoot/../22-trust/probe/six.cjs" -Destination "$root/probe"}
    else{Copy-Item -LiteralPath "$PSScriptRoot/../25-privacy/privacy.cjs" -Destination "$root/probe"}
}
if($Mode -in 'bird','talisman','trust','privacy','six' -or $WithCharacters){
    Copy-Item -Path "$PSScriptRoot/../20-keepsakes/probe/*.cjs" -Destination "$root/probe"
    New-Item -ItemType File "$root/beaver-fixture"|Out-Null
}
Copy-Item -LiteralPath "$setup/config-defaults" -Destination "$root/config" -Recurse
Copy-Item -LiteralPath $ModJar -Destination "$root/LuckyGroundwork.jar"
Copy-Item -LiteralPath $ModJar -Destination "$mods/LuckyGroundwork.jar"
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::ExtractToDirectory("$setup/Frost1211.zip",$root)
New-Item -ItemType File "$root/test-fixture","$root/deep-winter-fixture"|Out-Null
& "$root/probe/build-client.ps1" -JdkDirectory $JdkDirectory -ClientDirectory $client -LibrariesDirectory "$server/libraries" -Output "$root/lucky-client-probe.jar"
if($LASTEXITCODE){throw 'Client probe build failed'}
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
view-distance=$(if($Mode -eq 'six'){3}else{5})
simulation-distance=$(if($Mode -eq 'six'){3}else{4})
"@
& node "$root/probe/test.cjs" $root $java $client $count $Mode
if($LASTEXITCODE){throw "Deep Winter test failed. See $root"}
