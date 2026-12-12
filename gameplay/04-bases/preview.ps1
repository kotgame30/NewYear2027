param([switch]$PrepareOnly)
$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$runtime=Split-Path $root
$prefix=[IO.Path]::GetFullPath($runtime).TrimEnd('\') + '\'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$java="$runtime/jdk-21.0.13.1+2/bin/java.exe"
foreach($line in Get-Content "$PSScriptRoot/SHA256SUMS.txt"){
    $hash,$name=$line -split '  '
    if((Get-FileHash -LiteralPath "$PSScriptRoot/$name").Hash -ne $hash){throw "Hash mismatch: $name"}
}
$folder=(New-Item -ItemType Directory "$root/build/preview-$([guid]::NewGuid().ToString('N'))").FullName
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/WinterCity.zip",$folder)
New-Item -ItemType Directory "$folder/plugins/NewYearGate"|Out-Null
Copy-Item "$PSScriptRoot/config.yml" "$folder/plugins/NewYearGate"
Copy-Item "$PSScriptRoot/NewYearGate-bases.jar" "$folder/plugins"
Copy-Item "$runtime/paper-1.21.11-132.jar" "$folder/paper.jar"
foreach ($directory in @('cache', 'libraries', 'versions')) {
    foreach ($file in Get-ChildItem -LiteralPath (Join-Path $runtime $directory) -Recurse -File -Filter '*.jar') {
        $source = [IO.Path]::GetFullPath($file.FullName)
        if (!$source.StartsWith($prefix, [StringComparison]::OrdinalIgnoreCase)) { throw "Unexpected source: $source" }
        $relative = $source.Substring($prefix.Length)
        $dest = Join-Path $folder $relative
        if (Test-Path -LiteralPath $dest) { continue }
        New-Item -ItemType Directory -Path (Split-Path -Parent $dest) -Force | Out-Null
        Copy-Item -LiteralPath $file.FullName -Destination $dest
    }
}
$socket=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
try{$socket.Start();$port=$socket.LocalEndpoint.Port}finally{$socket.Stop()}
Set-Content "$folder/server.properties" @"
level-name=NewYear2027
server-ip=127.0.0.1
server-port=$port
online-mode=false
enable-rcon=false
enable-query=false
allow-nether=false
generate-structures=false
view-distance=6
simulation-distance=3
"@
Set-Content "$folder/bukkit.yml" "settings:`n  allow-end: false"
Set-Content "$folder/eula.txt" 'eula=true'
Write-Output $folder
Write-Output "127.0.0.1:$port"
if($PrepareOnly){return}
Push-Location -LiteralPath $folder
try{& $java -Xms256m -Xmx2g -jar paper.jar --host 127.0.0.1 --port $port nogui}finally{Pop-Location}




