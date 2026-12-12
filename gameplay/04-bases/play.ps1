$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$folder=Join-Path $root 'build/preview-2776323872ff411e8a70fe2d29455d90'
$java=Join-Path (Split-Path $root) 'jdk-21.0.13.1+2/bin/java.exe'
if((Get-Item -LiteralPath $folder).Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'Unexpected link'}
$sha=(Get-Content "$PSScriptRoot/SHA256SUMS.txt" -First 1).Split(' ')[0]
if((Get-FileHash "$folder/plugins/NewYearGate-bases.jar").Hash -ne $sha){throw 'Plugin mismatch'}
if((Get-FileHash "$folder/paper.jar").Hash -ne (Get-FileHash (Join-Path (Split-Path $root) 'paper-1.21.11-132.jar')).Hash){throw 'Paper mismatch'}
$socket=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
try{$socket.Start();$port=$socket.LocalEndpoint.Port}finally{$socket.Stop()}
Write-Output "127.0.0.1:$port"
Push-Location -LiteralPath $folder
try{& $java -Xms256m -Xmx2g -jar paper.jar --host 127.0.0.1 --port $port nogui}finally{Pop-Location}



