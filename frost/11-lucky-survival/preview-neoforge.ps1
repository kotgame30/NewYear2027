param([switch]$PrepareOnly)
$ErrorActionPreference='Stop'
$runtime=(Resolve-Path "$PSScriptRoot/../../..").Path
$java="$runtime/jdk-21.0.13.1+2/bin/java.exe"
if (!(Test-Path -LiteralPath $java -PathType Leaf)){throw 'Java 21 from the project runtime is required'}
foreach($line in Get-Content "$PSScriptRoot/SHA256SUMS.txt"){
    $hash,$name=$line -split '  ',2
    if((Get-FileHash -LiteralPath "$PSScriptRoot/$name").Hash -ne $hash){throw "Hash mismatch: $name"}
}
$required=@{
    'neoforge-21.8.57-installer.jar'='12EEA65D823B1E1E2D3133D5B48ACEF7881F7D66AD1C585772AE1FE1851D4311'
    'lucky-block-neoforge-1.21.6-13.0.jar'='E4C8A2750B2084B511D0DF9105267727926FC8206094D3F5BA7D5F8B21ACC3C6'
    'kotlinforforge-5.12.0-all.jar'='095AED94F21B4E55895B21EA957750AE3AB829FBCFC6D3C66A3489F5F1128D46'
}
foreach($name in $required.Keys){
    $item="$PSScriptRoot/vendor-local/$name"
    if(!(Test-Path -LiteralPath $item -PathType Leaf)){throw "Download $name separately from the official page in README"}
    if((Get-FileHash -LiteralPath $item).Hash -ne $required[$name]){throw "Unexpected dependency hash: $name"}
}
$parent=(New-Item -ItemType Directory -Force "$PSScriptRoot/runs").FullName
$folder=(New-Item -ItemType Directory "$parent/preview-$([guid]::NewGuid().ToString('N'))").FullName
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/WinterSurvival.zip",$folder)
$cached="$PSScriptRoot/neoforge-preview/libraries"
if(Test-Path -LiteralPath "$cached/net/neoforged/neoforge/21.8.57/win_args.txt"){
    Copy-Item -LiteralPath $cached -Destination $folder -Recurse
}else{
    Push-Location -LiteralPath $folder
    try {
        & $java -jar "$PSScriptRoot/vendor-local/neoforge-21.8.57-installer.jar" --installServer
        if($LASTEXITCODE){throw 'NeoForge installation failed'}
    } finally {Pop-Location}
}
$mods=(New-Item -ItemType Directory "$folder/mods").FullName
Copy-Item -LiteralPath "$PSScriptRoot/LuckyGroundwork.jar","$PSScriptRoot/vendor-local/lucky-block-neoforge-1.21.6-13.0.jar","$PSScriptRoot/vendor-local/kotlinforforge-5.12.0-all.jar" -Destination $mods
$socket=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
try{$socket.Start();$port=$socket.LocalEndpoint.Port}finally{$socket.Stop()}
Set-Content -LiteralPath "$folder/server.properties" -Encoding Ascii -Value @"
level-name=WinterSurvival
level-seed=20270101
gamemode=survival
difficulty=normal
pvp=true
spawn-protection=0
server-ip=127.0.0.1
server-port=$port
online-mode=false
enable-rcon=false
enable-query=false
management-server-enabled=false
view-distance=5
simulation-distance=4
pause-when-empty-seconds=-1
"@
Set-Content -LiteralPath "$folder/eula.txt" -Encoding Ascii -Value 'eula=true'
Write-Output $folder
Write-Output "127.0.0.1:$port"
if($PrepareOnly){return}
Push-Location -LiteralPath $folder
try{
    & $java -Xms512m -Xmx3g -XX:ActiveProcessorCount=6 '@libraries/net/neoforged/neoforge/21.8.57/win_args.txt' nogui
    if($LASTEXITCODE){throw 'NeoForge failed'}
}finally{Pop-Location}
